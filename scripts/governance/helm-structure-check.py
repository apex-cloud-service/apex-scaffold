#!/usr/bin/env python3
"""Helm 渲染产物的结构校验 + 跨资源引用一致性校验（BE-073 S5 配套）。

用法：
  python3 helm-structure-check.py <渲染文件> <标签> [<渲染文件> <标签> ...]

校验分两层：

A. 单资源结构
   · 必需顶层字段 apiVersion/kind/metadata/spec
   · apiVersion 与 kind 的合法组合（防用已移除的 API 版本）
   · Deployment：selector、pod/container 级 securityContext、三类探针、
     镜像 tag 不得为 latest/空、pod label 含 app.kubernetes.io/part-of、
     容器端口已声明
   · Service / PDB / NetworkPolicy / HPA / Ingress 的 selector 非空

B. 跨资源引用一致性（实际部署失败的高发点，单看一个资源看不出来）
   · Deployment.spec.selector.matchLabels 必须能匹配自己的 pod template labels
     （不匹配则 ReplicaSet 选不到 Pod，Deployment 永远 0 就绪）
   · Service.spec.selector 必须能选中某个 Deployment 的 pod
   · Service.spec.ports[].targetPort 必须落在目标 pod 的容器端口集合内
   · HPA.spec.scaleTargetRef 必须指向本文件内的 Deployment，且 max >= min >= 1
   · PDB.spec.selector 必须能选中某个 Deployment 的 pod
   · Ingress 后端 Service 与其端口必须存在
   · NetworkPolicy.podSelector 未选中 pod 时给出 INFO（默认拒绝策略属正常）

设计说明：kubeconform 需从 github raw 下载 JSON Schema，受限网络下不可用；
本脚本以「渲染结果 + 项目安全基线 + 跨资源引用」为判据，覆盖 chart 实际会
出错的高频点，**不替代** kubeconform 的完整 schema 校验（有网络时仍建议执行）。
"""
import sys
import yaml

# kind → 允许的 apiVersion 集合（覆盖本项目实际使用范围）
VALID_API = {
    'Deployment': {'apps/v1'},
    'Service': {'v1'},
    'ServiceAccount': {'v1'},
    'Secret': {'v1'},
    'ConfigMap': {'v1'},
    'Namespace': {'v1'},
    'Pod': {'v1'},
    'HorizontalPodAutoscaler': {'autoscaling/v2', 'autoscaling/v1'},
    'PodDisruptionBudget': {'policy/v1'},
    'NetworkPolicy': {'networking.k8s.io/v1'},
    'Ingress': {'networking.k8s.io/v1'},
}

REQUIRED = {
    'Deployment': ['apiVersion', 'kind', 'metadata', 'spec'],
    'Service': ['apiVersion', 'kind', 'metadata', 'spec'],
    'HorizontalPodAutoscaler': ['apiVersion', 'kind', 'metadata', 'spec'],
    'PodDisruptionBudget': ['apiVersion', 'kind', 'metadata', 'spec'],
    'NetworkPolicy': ['apiVersion', 'kind', 'metadata', 'spec'],
    'Ingress': ['apiVersion', 'kind', 'metadata', 'spec'],
    'ServiceAccount': ['apiVersion', 'kind', 'metadata'],
}


def selector_matches(selector: dict, labels: dict) -> bool:
    """判断 label selector（matchLabels 语义）是否匹配一组 labels。"""
    if not selector:
        return False
    return all(labels.get(k) == v for k, v in selector.items())


def check(path: str):
    """校验单个渲染文件，返回 (资源数, 问题列表, 提示列表)。"""
    docs = [d for d in yaml.safe_load_all(open(path)) if d]
    problems = []
    infos = []

    deployments = {}   # name → {'pod_labels': dict, 'ports': set}
    named_port_sets = {}  # name → set of named ports
    services = {}
    hpas = {}
    pdbs = {}
    netpols = {}
    ingresses = {}

    for d in docs:
        kind = d.get('kind')
        api = d.get('apiVersion', '')
        name = (d.get('metadata') or {}).get('name', '?')

        # ---- A1 必需字段 ----
        for f in REQUIRED.get(kind, ['kind', 'apiVersion', 'metadata']):
            if f not in d:
                problems.append(f"{kind}/{name} 缺 {f}")

        # ---- A2 apiVersion 合法性 ----
        if kind in VALID_API and api not in VALID_API[kind]:
            problems.append(f"{kind}/{name} apiVersion={api} 不在允许集 {sorted(VALID_API[kind])}")

        if kind == 'Deployment':
            spec = d.get('spec') or {}
            sel = (spec.get('selector') or {}).get('matchLabels') or {}
            tmpl = spec.get('template') or {}
            pod_labels = (tmpl.get('metadata') or {}).get('labels') or {}
            pod_spec = tmpl.get('spec') or {}

            if not sel:
                problems.append(f"Deployment/{name} selector.matchLabels 为空")
            elif not selector_matches(sel, pod_labels):
                problems.append(f"Deployment/{name} selector {sel} 无法匹配 pod labels {pod_labels}")

            if 'securityContext' not in pod_spec:
                problems.append(f"Deployment/{name} pod 缺 securityContext")

            ports = set()
            named = set()
            for c in pod_spec.get('containers') or []:
                cname = c.get('name', '?')
                if 'securityContext' not in c:
                    problems.append(f"Deployment/{name} container/{cname} 缺 securityContext")
                img = c.get('image', '')
                if img.endswith(':latest') or img.endswith(':'):
                    problems.append(f"Deployment/{name} container/{cname} 镜像 tag 非法: {img}")
                for probe in ('startupProbe', 'livenessProbe', 'readinessProbe'):
                    if probe not in c:
                        problems.append(f"Deployment/{name} container/{cname} 缺 {probe}")
                cports = c.get('ports') or []
                if not cports:
                    problems.append(f"Deployment/{name} container/{cname} 未声明 ports")
                for p in cports:
                    if p.get('containerPort'):
                        ports.add(int(p['containerPort']))
                    if p.get('name'):
                        named.add(p['name'])
                if 'resources' not in c:
                    infos.append(f"Deployment/{name} container/{cname} 未声明 resources")

            if 'app.kubernetes.io/part-of' not in pod_labels:
                problems.append(f"Deployment/{name} pod label 缺 app.kubernetes.io/part-of")

            deployments[name] = {'pod_labels': pod_labels, 'ports': ports}
            named_port_sets[name] = named

        elif kind == 'Service':
            services[name] = d.get('spec') or {}
        elif kind == 'HorizontalPodAutoscaler':
            hpas[name] = d.get('spec') or {}
        elif kind == 'PodDisruptionBudget':
            pdbs[name] = d.get('spec') or {}
        elif kind == 'NetworkPolicy':
            netpols[name] = d.get('spec') or {}
        elif kind == 'Ingress':
            ingresses[name] = d.get('spec') or {}

    # ---- B 跨资源引用一致性 ----
    all_pod_labels = [v['pod_labels'] for v in deployments.values()]

    for name, spec in services.items():
        sel = spec.get('selector') or {}
        if not sel:
            problems.append(f"Service/{name} 无 selector")
            continue
        hit = [dn for dn, dv in deployments.items() if selector_matches(sel, dv['pod_labels'])]
        if not hit:
            problems.append(
                f"Service/{name} selector {sel} 未选中任何 Pod（期望匹配某个 Deployment 的 template labels）"
            )
            continue
        target_ports = set()
        for dn in hit:
            target_ports |= deployments[dn]['ports']
        for p in spec.get('ports') or []:
            tp = p.get('targetPort', p.get('port'))
            if isinstance(tp, str):
                # 命名端口：只要任一命中的 pod 声明了同名端口即合法
                if not any(tp in named_port_sets.get(dn, set()) for dn in hit):
                    problems.append(f"Service/{name} targetPort='{tp}' 命名端口在目标 Pod 中未声明")
                continue
            if int(tp) not in target_ports:
                problems.append(
                    f"Service/{name} targetPort={tp} 不在目标 Pod 的容器端口 {sorted(target_ports)} 中"
                )

    for name, spec in hpas.items():
        target = (spec.get('scaleTargetRef') or {}).get('name')
        if target not in deployments:
            problems.append(
                f"HPA/{name} scaleTargetRef.name={target} 不是本文件内的 Deployment（存在：{sorted(deployments)}）"
            )
        mn, mx = spec.get('minReplicas'), spec.get('maxReplicas')
        if mn is not None and int(mn) < 1:
            problems.append(f"HPA/{name} minReplicas 应 >= 1")
        if mn is not None and mx is not None and int(mx) < int(mn):
            problems.append(f"HPA/{name} maxReplicas({mx}) < minReplicas({mn})")
        if not spec.get('metrics'):
            problems.append(f"HPA/{name} 未声明 metrics")

    for name, spec in pdbs.items():
        sel = (spec.get('selector') or {}).get('matchLabels') or {}
        if not sel:
            problems.append(f"PDB/{name} 无 selector.matchLabels")
        elif not any(selector_matches(sel, lbl) for lbl in all_pod_labels):
            problems.append(f"PDB/{name} selector {sel} 未选中任何 Pod")

    for name, spec in netpols.items():
        if not (spec.get('policyTypes')):
            problems.append(f"NetworkPolicy/{name} 未声明 policyTypes")
        sel = (spec.get('podSelector') or {}).get('matchLabels') or {}
        if sel and not any(selector_matches(sel, lbl) for lbl in all_pod_labels):
            infos.append(f"NetworkPolicy/{name} podSelector {sel} 未选中 pod（默认拒绝策略属正常）")

    for name, spec in ingresses.items():
        for rule in spec.get('rules') or []:
            for p in (rule.get('http') or {}).get('paths') or []:
                backend = (p.get('backend') or {}).get('service') or {}
                svc = backend.get('name')
                if svc not in services:
                    problems.append(f"Ingress/{name} 后端 Service '{svc}' 不存在（存在：{sorted(services)}）")
                    continue
                port_no = (backend.get('port') or {}).get('number')
                if port_no is not None:
                    svc_ports = {int(sp.get('port', 0)) for sp in (services[svc].get('ports') or [])}
                    if int(port_no) not in svc_ports:
                        problems.append(
                            f"Ingress/{name} 后端端口 {port_no} 不在 Service/{svc} 端口 {sorted(svc_ports)} 中"
                        )

    return len(docs), problems, infos


def check_joined(paths_labels):
    """把所有文件合并为同一作用域后校验跨资源引用。

    原生 k8s 清单常把 Deployment 与 PDB/NetworkPolicy 拆在不同文件
    （k8s/deployment.yaml、k8s/pod-disruption-budget.yaml 等），
    按单文件校验会把合法的 PDB 误报为「未选中 Pod」。--join 模式下
    仅执行跨资源引用部分（B 层），A 层仍按单文件执行。
    """
    deployments = {}
    services = {}
    hpas = {}
    pdbs = {}
    netpols = {}
    ingresses = {}
    for path, _label in paths_labels:
        for d in (dd for dd in yaml.safe_load_all(open(path)) if dd):
            kind = d.get('kind')
            name = (d.get('metadata') or {}).get('name', '?')
            spec = d.get('spec') or {}
            if kind == 'Deployment':
                tmpl = spec.get('template') or {}
                pod_labels = (tmpl.get('metadata') or {}).get('labels') or {}
                ports = set()
                named = set()
                for c in (tmpl.get('spec') or {}).get('containers') or []:
                    for p in c.get('ports') or []:
                        if p.get('containerPort'):
                            ports.add(int(p['containerPort']))
                        if p.get('name'):
                            named.add(p['name'])
                deployments[name] = {'pod_labels': pod_labels, 'ports': ports, 'named': named}
            elif kind == 'Service':
                services[name] = spec
            elif kind == 'HorizontalPodAutoscaler':
                hpas[name] = spec
            elif kind == 'PodDisruptionBudget':
                pdbs[name] = spec
            elif kind == 'NetworkPolicy':
                netpols[name] = spec
            elif kind == 'Ingress':
                ingresses[name] = spec

    problems = []
    infos = []
    all_pod_labels = [v['pod_labels'] for v in deployments.values()]

    for name, spec in services.items():
        sel = spec.get('selector') or {}
        if not sel:
            problems.append(f"Service/{name} 无 selector")
            continue
        hit = [dn for dn, dv in deployments.items() if selector_matches(sel, dv['pod_labels'])]
        if not hit:
            problems.append(f"Service/{name} selector {sel} 未选中任何 Pod")
            continue
        target_ports = set()
        for dn in hit:
            target_ports |= deployments[dn]['ports']
        for p in spec.get('ports') or []:
            tp = p.get('targetPort', p.get('port'))
            if isinstance(tp, str):
                if not any(tp in deployments[dn]['named'] for dn in hit):
                    problems.append(f"Service/{name} targetPort='{tp}' 命名端口在目标 Pod 中未声明")
                continue
            if int(tp) not in target_ports:
                problems.append(f"Service/{name} targetPort={tp} 不在目标 Pod 端口 {sorted(target_ports)} 中")

    for name, spec in hpas.items():
        target = (spec.get('scaleTargetRef') or {}).get('name')
        if target not in deployments:
            problems.append(f"HPA/{name} scaleTargetRef.name={target} 不是任何 Deployment")

    for name, spec in pdbs.items():
        sel = (spec.get('selector') or {}).get('matchLabels') or {}
        if not sel:
            problems.append(f"PDB/{name} 无 selector.matchLabels")
        elif not any(selector_matches(sel, lbl) for lbl in all_pod_labels):
            problems.append(f"PDB/{name} selector {sel} 未选中任何 Pod")

    for name, spec in ingresses.items():
        for rule in spec.get('rules') or []:
            for p in (rule.get('http') or {}).get('paths') or []:
                backend = (p.get('backend') or {}).get('service') or {}
                svc = backend.get('name')
                if svc not in services:
                    problems.append(f"Ingress/{name} 后端 Service '{svc}' 不存在")
                    continue
                port_no = (backend.get('port') or {}).get('number')
                if port_no is not None:
                    svc_ports = {int(sp.get('port', 0)) for sp in (services[svc].get('ports') or [])}
                    if int(port_no) not in svc_ports:
                        problems.append(f"Ingress/{name} 后端端口 {port_no} 不在 Service/{svc} 端口 {sorted(svc_ports)} 中")

    sel = (netpols and {}) or {}
    for name, spec in netpols.items():
        s_ = (spec.get('podSelector') or {}).get('matchLabels') or {}
        if s_ and not any(selector_matches(s_, lbl) for lbl in all_pod_labels):
            infos.append(f"NetworkPolicy/{name} podSelector {s_} 未选中 pod（默认拒绝策略属正常）")

    print(f"  [join] Deployment={len(deployments)} Service={len(services)} HPA={len(hpas)} "
          f"PDB={len(pdbs)} NetworkPolicy={len(netpols)} Ingress={len(ingresses)}")
    if infos:
        print(f"  [INFO] {len(infos)} 条提示")
        for x in infos[:3]:
            print(f"    - {x}")
    if problems:
        print(f"  [FAIL] {len(problems)} 项跨文件引用问题：")
        for x in problems[:20]:
            print(f"    - {x}")
        return 1
    print("  [OK]   跨文件引用一致性通过")
    return 0


def main() -> int:
    args = sys.argv[1:]

    # --join：把全部文件合并为同一作用域（原生 k8s 清单的多文件形态）
    if '--join' in args:
        rest = [a for a in args if a != '--join']
        pairs = [(rest[i], rest[i + 1]) for i in range(0, len(rest) - 1, 2)]
        return check_joined(pairs)

    if len(args) < 2 or len(args) % 2 != 0:
        print(
            "用法：python3 helm-structure-check.py <渲染文件> <标签> [<渲染文件> <标签> ...]",
            file=sys.stderr,
        )
        return 2

    total = 0
    all_problems = []
    all_infos = []
    for i in range(0, len(args), 2):
        path, label = args[i], args[i + 1]
        n, problems, infos = check(path)
        total += n
        all_problems.extend(f"[{label}] {p}" for p in problems)
        all_infos.extend(f"[{label}] {x}" for x in infos)
        print(f"  [{label}] {n} 个资源，问题 {len(problems)}，提示 {len(infos)}")

    if all_infos:
        print(f"  [INFO] {len(all_infos)} 条提示（不阻断）：")
        for x in all_infos[:5]:
            print(f"    - {x}")
        if len(all_infos) > 5:
            print(f"    … 其余 {len(all_infos) - 5} 条略")

    if all_problems:
        print(f"  [FAIL] {len(all_problems)} 项问题：")
        for x in all_problems[:20]:
            print(f"    - {x}")
        if len(all_problems) > 20:
            print(f"    … 其余 {len(all_problems) - 20} 项略")
        return 1

    print(f"  [OK]   结构 + 跨资源引用一致性校验通过（{total} 个资源）")
    return 0


if __name__ == '__main__':
    sys.exit(main())
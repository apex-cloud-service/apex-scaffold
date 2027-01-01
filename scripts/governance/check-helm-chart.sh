#!/usr/bin/env bash
# 用途：Helm chart 静态校验（apex-scaffold / BE-073 S5）。
# 作者：Apex Team
# Helm chart 静态校验（apex-scaffold / BE-073 S5）
# 用法：bash scripts/governance/check-helm-chart.sh [--strict]
#
# 目的
#   在无 helm 二进制的环境（如受限网络的本机/CI 容器）也能守住 chart 的关键约束：
#     1. Chart.yaml 必备字段齐全（apiVersion=name=version=appVersion）
#     2. 所有 values*.yaml 可被 YAML 解析
#     3. image.tag 不得为空或 latest（回滚可追溯性）
#     4. image.registry 不得为空
#     5. templates 下引用的 .Values 键在 values.yaml 中存在（粗粒度键存在性）
#     6. k8s/ 原生清单内不得残留 :latest 镜像引用
#
# 与 helm lint / helm template 的分工
#   本脚本只做**静态**约束，不替代 `helm lint` 与 `helm template` 的语义渲染。
#   环境中存在 helm 时本脚本会额外调用它们（见第 7 项），缺失时明确提示「未验证」。
#
# 默认只告警（退出码 0）；--strict 时发现问题退出码 1。
set -uo pipefail
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "${SCRIPT_DIR}/../.." || exit 2

STRICT=0
[ "${1:-}" = "--strict" ] && STRICT=1

CHART_DIR="charts/apex-scaffold"
FAIL=0
pass() { printf '  [OK]   %s\n' "$1"; }
warn() { printf '  [WARN] %s\n' "$1"; FAIL=$((FAIL + 1)); }
info() { printf '  [INFO] %s\n' "$1"; }

if [ ! -d "${CHART_DIR}" ]; then
  warn "未找到 ${CHART_DIR}"
  [ "$STRICT" -eq 1 ] && exit 1 || exit 0
fi

echo "== 1. Chart.yaml 必备字段 =="
python3 - "$CHART_DIR/Chart.yaml" <<'PY'
import sys, yaml
p = sys.argv[1]
d = yaml.safe_load(open(p))
missing = [k for k in ('apiVersion','name','version','appVersion') if not d.get(k)]
if missing:
    print(f"  [WARN] Chart.yaml 缺少字段: {missing}")
    sys.exit(1)
if d['apiVersion'] != 'v2':
    print(f"  [WARN] apiVersion 应为 v2，实际 {d['apiVersion']}")
    sys.exit(1)
print(f"  [OK]   Chart {d['name']} v{d['version']}（appVersion {d['appVersion']}）")
PY
[ $? -ne 0 ] && FAIL=$((FAIL + 1))

echo
echo "== 2. values 文件可解析 =="
vals_ok=0; vals_bad=0
for f in "${CHART_DIR}"/values*.yaml; do
  [ -f "$f" ] || continue
  if python3 -c "import yaml,sys; yaml.safe_load(open(sys.argv[1]))" "$f" 2>/dev/null; then
    pass "$(basename "$f") 可解析"
    vals_ok=$((vals_ok + 1))
  else
    warn "$(basename "$f") YAML 解析失败"
    vals_bad=$((vals_bad + 1))
  fi
done

echo
echo "== 3-4. image.tag / registry 约束（禁 latest/空） =="
python3 - "$CHART_DIR" <<'PY'
import sys, glob, os, yaml
chart = sys.argv[1]
bad = 0
for f in sorted(glob.glob(os.path.join(chart, 'values*.yaml'))):
    d = yaml.safe_load(open(f)) or {}
    img = d.get('image') or {}
    tag = str(img.get('tag', ''))
    reg = str(img.get('registry', ''))
    name = os.path.basename(f)
    if tag in ('', 'latest'):
        print(f"  [WARN] {name}: image.tag={tag!r} 不被允许（禁空/禁 latest）")
        bad += 1
    else:
        print(f"  [OK]   {name}: image.tag={tag}")
    if reg == '':
        print(f"  [WARN] {name}: image.registry 为空")
        bad += 1
sys.exit(1 if bad else 0)
PY
[ $? -ne 0 ] && FAIL=$((FAIL + 1))

echo
echo "== 5. templates 引用的 .Values 顶层键存在性 =="
python3 - "$CHART_DIR" <<'PY'
import sys, os, re, yaml, glob
chart = sys.argv[1]
base = yaml.safe_load(open(os.path.join(chart, 'values.yaml'))) or {}
keys = set(base.keys())
missing = set()
for tpl in glob.glob(os.path.join(chart, 'templates', '*.*')):
    txt = open(tpl).read()
    for m in re.finditer(r'\.Values\.([A-Za-z0-9_]+)', txt):
        k = m.group(1)
        if k not in keys:
            missing.add((os.path.basename(tpl), k))
if missing:
    for f, k in sorted(missing):
        print(f"  [WARN] {f} 引用了不存在的顶层键 .Values.{k}")
    sys.exit(1)
print(f"  [OK]   templates 引用的顶层键均在 values.yaml 中（{len(keys)} 个顶层键）")
PY
[ $? -ne 0 ] && FAIL=$((FAIL + 1))

echo
echo "== 6. k8s/ 原生清单不得残留 :latest =="
hits=$(grep -rnE 'image: [^ ]+:latest' k8s/ 2>/dev/null | grep -v 'README' || true)
if [ -n "$hits" ]; then
  echo "$hits" | while IFS= read -r line; do warn "残留 latest: $line"; done
  FAIL=$((FAIL + $(echo "$hits" | wc -l | tr -d ' ')))
else
  pass "k8s/ 无 :latest 镜像引用"
fi

echo
echo "== 6.5 原生 k8s 清单跨文件引用一致性 =="
# 原生清单把 Deployment 与 PDB/NetworkPolicy 拆在不同文件，
# 必须合并为同一作用域才能正确判断 selector 是否选中 Pod。
native_files=()
for f in k8s/deployment.yaml k8s/pod-disruption-budget.yaml k8s/network-policy.yaml k8s/metrics-server.yaml; do
  [ -f "$f" ] && native_files+=("$f" "$(basename "$f" .yaml)")
done
if [ ${#native_files[@]} -gt 0 ] && [ -f "${SCRIPT_DIR}/helm-structure-check.py" ]; then
  if python3 "${SCRIPT_DIR}/helm-structure-check.py" --join "${native_files[@]}" >/dev/null 2>&1; then
    pass "原生清单跨文件引用一致性通过（$((${#native_files[@]} / 2)) 个文件）"
  else
    warn "原生清单跨文件引用不一致（运行 python3 ${SCRIPT_DIR}/helm-structure-check.py --join <文件> <标签> ... 查看明细）"
  fi
else
  info "未找到 k8s/ 原生清单，跳过"
fi

echo
echo "== 7. helm 语义校验（环境若已安装 helm） =="
if command -v helm >/dev/null 2>&1; then
  if helm lint "${CHART_DIR}" >/dev/null 2>&1; then
    pass "helm lint 通过"
  else
    warn "helm lint 失败"
  fi

  # 渲染三套 values，并对产物做结构校验（必需字段/安全上下文/探针/镜像 tag/label）
  render_tmp=$(mktemp -d)
  render_pairs=()
  for vf in values values-dev values-prod; do
    src="${CHART_DIR}/${vf}.yaml"
    [ -f "$src" ] || continue
    out="${render_tmp}/${vf}.yaml"
    if helm template apex "${CHART_DIR}" -f "$src" > "$out" 2>"${render_tmp}/${vf}.err"; then
      pass "helm template 渲染通过（${vf}）"
      render_pairs+=("$out" "$vf")
    else
      warn "helm template 渲染失败（${vf}）"
      sed -n '1,3p' "${render_tmp}/${vf}.err" | while IFS= read -r l; do info "$l"; done
    fi
  done

  if [ ${#render_pairs[@]} -gt 0 ] && command -v python3 >/dev/null 2>&1; then
    if python3 "${SCRIPT_DIR}/helm-structure-check.py" "${render_pairs[@]}" >/dev/null 2>&1; then
      pass "渲染产物结构校验通过"
    else
      warn "渲染产物结构校验失败（运行 python3 ${SCRIPT_DIR}/helm-structure-check.py <渲染文件> <标签> 查看明细）"
    fi
  fi

  # latest 拒绝能力必须真实生效（fail-closed 护栏）
  if helm template apex "${CHART_DIR}" --set image.tag=latest >/dev/null 2>&1; then
    warn "image.tag=latest 未被拒绝（_validate.tpl 护栏失效）"
  else
    pass "image.tag=latest 被正确拒绝"
  fi
  rm -rf "$render_tmp"
else
  info "helm 未安装，跳过 lint/template —— 本次 chart 语义渲染标记为『未验证』"
  info "安装方式（本机已验证）：GOFLAGS=-mod=mod go install helm.sh/helm/v3/cmd/helm@v3.16.4"
fi
echo
if [ "$FAIL" -eq 0 ]; then
  echo "✅ Helm chart 静态校验通过"
  exit 0
fi
echo "⚠️  发现 $FAIL 项问题"
[ "$STRICT" -eq 1 ] && exit 1 || exit 0

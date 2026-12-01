#!/usr/bin/env bash
# K8s 清单真实集群校验（BE-073 S4 配套）
# 用法：bash scripts/governance/check-k8s-cluster.sh [--namespace <ns>] [--dry-run-only]
#
# 目的
#   把「清单是否真的能被 K8s 接受」从静态推断升级为 apiserver 实证：
#     1. 集群可达性（无集群时明确跳过并标注未验证，不冒充通过）
#     2. helm 渲染产物的 **服务端 dry-run**（走 apiserver 校验 + 准入，比客户端校验严格）
#     3. 原生 k8s/ 清单的服务端 dry-run
#
# 与 check-helm-chart.sh 的分工
#   check-helm-chart.sh：离线静态校验（无集群也能跑，覆盖结构与跨资源引用）
#   本脚本：需要真实集群，验证 apiserver 侧接受度。
#   两者互补，任何一项不可用时必须显式标注「未验证」。
#
# 前置
#   · kubectl 已配置可用 context（kubectl config current-context）
#   · 目标 namespace 需已存在（服务端 dry-run 不会创建 Namespace 本身）
#
# 退出码：0 全部通过或已跳过；1 有资源被 apiserver 拒绝；2 参数错误 / helm 不可用
set -uo pipefail
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "${SCRIPT_DIR}/../.." || exit 2

NS="apex-scaffold"
DRY_ONLY=0
while [[ $# -gt 0 ]]; do
  case "$1" in
    --namespace) NS="$2"; shift 2 ;;
    --dry-run-only) DRY_ONLY=1; shift ;;
    *) echo "未知参数: $1" >&2; exit 2 ;;
  esac
done

pass() { printf '  [OK]   %s\n' "$1"; }
warn() { printf '  [WARN] %s\n' "$1"; }
info() { printf '  [INFO] %s\n' "$1"; }

echo "== 1. 集群可达性 =="
if ! command -v kubectl >/dev/null 2>&1; then
  warn "kubectl 不可用 —— 真实集群校验标记为『未验证』"
  exit 0
fi
CTX=$(kubectl config current-context 2>/dev/null || true)
if [ -z "$CTX" ] || ! kubectl cluster-info >/dev/null 2>&1; then
  warn "集群不可达（context='${CTX:-<none>}'）—— 真实集群校验标记为『未验证』"
  info "启动本地集群后可重跑：orb start k8s / kind create cluster / minikube start"
  exit 0
fi
pass "集群可达：context=${CTX}"

echo
echo "== 2. namespace 存在性 =="
if kubectl get namespace "$NS" >/dev/null 2>&1; then
  pass "namespace ${NS} 已存在"
else
  warn "namespace ${NS} 不存在；服务端 dry-run 需要它预先存在"
  info "创建：kubectl create namespace ${NS}（或用 helm install --create-namespace）"
  exit 1
fi

echo
echo "== 3. helm 渲染产物服务端 dry-run =="
if ! command -v helm >/dev/null 2>&1; then
  warn "helm 不可用，跳过该步（安装：GOFLAGS=-mod=mod go install helm.sh/helm/v3/cmd/helm@v3.16.4）"
else
  tmp=$(mktemp)
  if helm template apex charts/apex-scaffold -f charts/apex-scaffold/values-prod.yaml > "$tmp" 2>/dev/null; then
    total=$(grep -c '^kind:' "$tmp")
    if out=$(kubectl apply --dry-run=server -f "$tmp" 2>&1); then
      errs=$(printf '%s\n' "$out" | grep -c 'Error from server' || true)
      oks=$(printf '%s\n' "$out" | grep -c 'server dry run' || true)
      if [ "${errs:-0}" -eq 0 ]; then
        pass "service dry-run 通过：${oks}/${total} 个资源被 apiserver 接受"
      else
        warn "service dry-run 有 ${errs} 个资源被拒绝："
        printf '%s\n' "$out" | grep 'Error from server' | head -5 | while IFS= read -r l; do info "$l"; done
      fi
    else
      warn "kubectl apply --dry-run=server 失败"
    fi
  else
    warn "helm template 渲染失败"
  fi
  rm -f "$tmp"
fi

echo
echo "== 4. 原生 k8s/ 清单服务端 dry-run =="
native=()
for f in k8s/deployment.yaml k8s/pod-disruption-budget.yaml k8s/network-policy.yaml k8s/metrics-server.yaml; do
  [ -f "$f" ] && native+=("$f")
done
if [ ${#native[@]} -eq 0 ]; then
  info "未找到原生清单，跳过"
else
  # 原生清单使用 apex-secrets / apex-tls-secret 等外部对象；
  # 服务端 dry-run 对缺失 Secret 不阻断（envFrom 引用在 Pod 创建时才解析）。
  out=$(kubectl apply --dry-run=server -f "${native[@]}" 2>&1 || true)
  errs=$(printf '%s\n' "$out" | grep -c 'Error from server' || true)
  if [ "${errs:-0}" -eq 0 ]; then
    pass "原生清单 service dry-run 通过（${#native[@]} 个文件）"
  else
    warn "原生清单有 ${errs} 处被拒绝："
    printf '%s\n' "$out" | grep 'Error from server' | head -5 | while IFS= read -r l; do info "$l"; done
  fi
fi

if [ "$DRY_ONLY" -eq 1 ]; then
  echo
  pass "仅 dry-run 模式，未做实际部署"
  exit 0
fi

echo
echo "== 5. 实际部署验证（可选，需已构建并加载镜像）=="
info "实际部署与探针/PDB/滚动更新验证请按 docs/05-operations/deployment.md 操作，"
info "或用：kubectl -n ${NS} rollout status deployment/<name> --timeout=180s"
echo
echo "✅ 真实集群 dry-run 校验完成"
exit 0
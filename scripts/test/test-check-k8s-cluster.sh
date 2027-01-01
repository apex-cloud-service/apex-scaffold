#!/usr/bin/env bash
# 用途：离线验证集群门禁按退出码判定，不读取 kubeconfig，也不联系集群。
# 用法：bash scripts/test/test-check-k8s-cluster.sh [参数]；退出码：0 成功，非 0 失败。
# 作者：Apex Team
# 离线验证集群门禁按退出码判定，不读取 kubeconfig，也不联系集群。
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/../lib/common.sh"
ROOT=$(get_project_root)
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$WORK/bin" "$WORK/repo/scripts/governance" "$WORK/repo/k8s"
CHECK="$WORK/repo/scripts/governance/check-k8s-cluster.sh"
cp "$ROOT/scripts/governance/check-k8s-cluster.sh" "$CHECK"
FILES=(k8s/deployment.yaml k8s/pod-disruption-budget.yaml k8s/network-policy.yaml k8s/metrics-server.yaml)
for file in "${FILES[@]}"; do printf 'kind: ConfigMap\n' > "$WORK/repo/$file"; done

cat > "$WORK/bin/kubectl" <<'MOCK'
#!/usr/bin/env bash
case "$1" in
  config) printf 'isolated-test\n' ;;
  cluster-info) [[ $SCENARIO != offline ]] ;;
  get) [[ $2 == namespace ]] ;;
  apply)
    [[ $# == 6 && $2 == --dry-run=server && $3 == -f && $5 == -o && $6 == name ]] || exit 22
    printf '%s\n' "$4" >> "$CALLS"
    if [[ $SCENARIO == native-rejected && $4 == k8s/network-policy.yaml ]] ||
       [[ $SCENARIO == chart-rejected && $4 != k8s/* ]]; then
      printf 'admission denied\n' >&2; exit 19
    fi
    [[ $SCENARIO == empty && $4 == k8s/metrics-server.yaml ]] || printf 'configmap/fixture\n'
    ;;
  *) exit 22 ;;
esac
MOCK
cat > "$WORK/bin/helm" <<'MOCK'
#!/usr/bin/env bash
[[ $1 == template && $SCENARIO != render-failed ]] || exit 11
printf 'kind: ConfigMap\n'
MOCK
chmod +x "$WORK/bin/kubectl" "$WORK/bin/helm"
export CALLS="$WORK/calls"

run_case() {
  local scenario="$1" expected="$2" actual=0
  : > "$CALLS"
  SCENARIO="$scenario" PATH="$WORK/bin:$PATH" bash "$CHECK" --dry-run-only > "$WORK/output" 2>&1 || actual=$?
  if [[ $actual != "$expected" ]]; then
    log_error "$scenario: 期望退出 $expected，实际 $actual"
    return 1
  fi
  if [[ $expected != 0 ]] && grep -q '仅 dry-run 模式，未做实际部署' "$WORK/output"; then
    log_error "$scenario: 拒绝后仍打印成功"
    return 1
  fi
  printf '%s: exit %s\n' "$scenario" "$actual"
}

run_case accepted 0
grep '^k8s/' "$CALLS" > "$WORK/native"
printf '%s\n' "${FILES[@]}" | diff -u - "$WORK/native"
run_case native-rejected 1
run_case chart-rejected 1
run_case render-failed 1
run_case empty 1
run_case offline 0
grep -q '未验证' "$WORK/output" && [[ ! -s $CALLS ]] || exit 1
mv "$WORK/repo/k8s/metrics-server.yaml" "$WORK/absent.yaml"
run_case missing 1

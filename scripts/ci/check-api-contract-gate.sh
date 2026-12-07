#!/bin/bash
###############################################################################
# check-api-contract-gate.sh - API 契约敏感变更门禁（BE-079 / P1 契约门禁前置）
#
# 作用：当变更触碰"契约敏感路径"（跨服务契约模块 apex-api-contract、各域 interfaces
#       协议层、开放平台 scope 登记、网关路由配置）时，要求同一变更集附随
#       docs/specs/ 下的规格文档（事后补记改为变更前置评审），防止契约漂移无方案先行动。
#
# 契约敏感路径：
#   - apex-shared-parent/apex-api-contract/**          （跨服务内部 API 与 DTO）
#   - */src/main/java/**/interfaces/**                 （各域 Router/Handler 协议层）
#   - */src/main/java/**/openplatform/**               （开放平台实现）
#   - **/OpenAppScopes.java                            （开放 scope 登记）
#   - config/nacos/apex-gateway.yaml                   （网关路由/熔断配置）
#
# 用法：
#   bash scripts/ci/check-api-contract-gate.sh [--strict] [--base <git-ref>] [--files <清单文件>]
#     --strict   违规时退出码 1（默认仅告警，退出码 0）
#     --base     与之 diff 的基线 ref；缺省依次取环境变量 GATE_PR_BASE（PR 基点）、
#                GATE_PUSH_BEFORE（push 前一提交，全零视为新分支跳过）、本地
#                origin/dev 合并基点、HEAD~1、HEAD
#     --files    从指定文件读取变更路径清单（每行一条），跳过 git diff（供测试注入）
#   环境变量 CONTRACT_GATE_SPEC：显式指定已评审规格路径，命中时视为已附随规格
#
# 退出码：0 通过或仅告警；1 --strict 模式下违规
# 作者：Apex Team    创建：2026-12-02（BE-079）
###############################################################################
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "${SCRIPT_DIR}/../lib/common.sh"
PROJECT_ROOT="$(get_project_root)"

MODE="warn"
BASE_REF=""
FILES_LIST=""
while [ $# -gt 0 ]; do
    case "$1" in
        --strict) MODE="strict"; shift ;;
        --base) BASE_REF="${2:-}"; shift 2 ;;
        --files) FILES_LIST="${2:-}"; shift 2 ;;
        *) log_error "未知参数: ${1}（支持 --strict / --base <ref> / --files <清单文件>）"; exit 2 ;;
    esac
done

# ---- 契约敏感路径匹配规则 ------------------------------------------------------
SENSITIVE_PATTERNS=(
    '^apex-shared-parent/apex-api-contract/'
    '/src/main/java/.*/interfaces/'
    '/src/main/java/.*/openplatform/'
    '/OpenAppScopes\.java$'
    '^config/nacos/apex-gateway\.yaml$'
)

# ---- 解析 diff 基线 ----------------------------------------------------------
resolve_base_ref() {
    if [ -n "$BASE_REF" ]; then
        printf '%s' "$BASE_REF"
        return 0
    fi
    # PR 事件：github 提供的基点提交
    if [ -n "${GATE_PR_BASE:-}" ] && git -C "$PROJECT_ROOT" cat-file -e "${GATE_PR_BASE}^{commit}" 2>/dev/null; then
        printf '%s' "$GATE_PR_BASE"
        return 0
    fi
    # push 事件：前一提交；全零哈希（新分支）无前序，回退本地规则
    if [ -n "${GATE_PUSH_BEFORE:-}" ] && ! printf '%s' "${GATE_PUSH_BEFORE}" | grep -q '^0\+$'; then
        if git -C "$PROJECT_ROOT" cat-file -e "${GATE_PUSH_BEFORE}^{commit}" 2>/dev/null; then
            printf '%s' "$GATE_PUSH_BEFORE"
            return 0
        fi
    fi
    # 本地缺省：origin/dev 合并基点 → HEAD~1 → HEAD（HEAD 时无 diff，恒通过）
    if git -C "$PROJECT_ROOT" rev-parse --verify --quiet origin/dev >/dev/null 2>&1; then
        git -C "$PROJECT_ROOT" merge-base origin/dev HEAD 2>/dev/null && return 0
    fi
    if git -C "$PROJECT_ROOT" rev-parse --verify --quiet HEAD~1 >/dev/null 2>&1; then
        printf 'HEAD~1'
        return 0
    fi
    printf 'HEAD'
}

# ---- 取变更路径清单 ----------------------------------------------------------
declare -a CHANGED_FILES=()
if [ -n "$FILES_LIST" ]; then
    require_file "$FILES_LIST" || exit 1
    while IFS= read -r line; do
        [ -n "$line" ] && CHANGED_FILES+=("$line")
    done < "$FILES_LIST"
else
    BASE_REF="$(resolve_base_ref)"
    # 跨分支快进同步豁免：dev → test/master 的推送基线是目标分支上一次推送点，会把 dev 上
    # 已通过本门禁的提交重新算进 diff，造成同一变更在目标分支被重复判定（2026-12-07 实测：
    # 同一提交 c9a591ba 在 dev 上 success、在 test/master 上因重算 style 提交而 FAILURE）。
    # 判定条件：基线是 origin/dev 的祖先，且 HEAD 也在 origin/dev 的历史上——说明本次推送的
    # 提交全部已在 dev 校验过，基线改用 origin/dev（diff 为空，直接通过）。
    # 仅对 push 事件生效；PR 事件有独立的基点语义，不套用。
    DEV_REF=""
    for candidate in origin/dev dev; do
        if git -C "$PROJECT_ROOT" rev-parse --verify --quiet "$candidate" >/dev/null 2>&1; then
            DEV_REF="$candidate"
            break
        fi
    done
    if [ -z "${GATE_PR_BASE:-}" ] && [ -n "$DEV_REF" ] \
        && git -C "$PROJECT_ROOT" merge-base --is-ancestor "$BASE_REF" "$DEV_REF" 2>/dev/null \
        && git -C "$PROJECT_ROOT" merge-base --is-ancestor HEAD "$DEV_REF" 2>/dev/null; then
        log_info "跨分支同步：本次推送的提交均已在 ${DEV_REF} 通过本门禁，跳过重复判定"
        BASE_REF="$DEV_REF"
    fi
    while IFS= read -r line; do
        [ -n "$line" ] && CHANGED_FILES+=("$line")
    done < <(git -C "$PROJECT_ROOT" diff --name-only "$BASE_REF" 2>/dev/null || true)
    log_info "diff 基线: ${BASE_REF}（变更文件数 ${#CHANGED_FILES[@]}）"
fi

# ---- 分类 --------------------------------------------------------------------
declare -a SENSITIVE_HITS=()
declare -a SPEC_HITS=()
for path in ${CHANGED_FILES[@]+"${CHANGED_FILES[@]}"}; do
    for pattern in "${SENSITIVE_PATTERNS[@]}"; do
        if printf '%s' "$path" | grep -qE "$pattern"; then
            SENSITIVE_HITS+=("$path")
            break
        fi
    done
    if printf '%s' "$path" | grep -qE '^docs/specs/[^/]+\.md$'; then
        SPEC_HITS+=("$path")
    fi
done

if [ "${#CHANGED_FILES[@]}" -eq 0 ]; then
    log_success "无变更文件，契约门禁通过"
    exit 0
fi

if [ "${#SENSITIVE_HITS[@]}" -eq 0 ]; then
    log_success "未触碰契约敏感路径，契约门禁通过"
    exit 0
fi

log_info "契约敏感变更 ${#SENSITIVE_HITS[@]} 个文件:"
for path in ${SENSITIVE_HITS[@]+"${SENSITIVE_HITS[@]}"}; do
    log_info "  - $path"
done

# ---- 已附随规格判定 ----------------------------------------------------------
if [ -n "${CONTRACT_GATE_SPEC:-}" ]; then
    if [ -f "$PROJECT_ROOT/$CONTRACT_GATE_SPEC" ]; then
        log_success "已显式指定评审规格: ${CONTRACT_GATE_SPEC}，契约门禁通过"
        exit 0
    fi
    log_error "CONTRACT_GATE_SPEC 指定的规格不存在: $CONTRACT_GATE_SPEC"
    exit 1
fi

if [ "${#SPEC_HITS[@]}" -gt 0 ]; then
    log_success "变更集已附随规格文档，契约门禁通过:"
    for path in ${SPEC_HITS[@]+"${SPEC_HITS[@]}"}; do
        log_info "  - $path"
    done
    exit 0
fi

MESSAGE="契约敏感变更（apex-api-contract / interfaces 协议层 / openplatform / OpenAppScopes / 网关路由）必须先在 docs/specs/ 出规格并在同一变更集提交（参见 docs/specs/README.md 六节规范）；确属无需评审的机械改动时，可在提交说明注明豁免理由并经业主确认"
if [ "$MODE" = "strict" ]; then
    log_error "$MESSAGE"
    exit 1
fi
log_warn "[告警] $MESSAGE"
exit 0

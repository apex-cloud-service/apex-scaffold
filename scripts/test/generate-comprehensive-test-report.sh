#!/usr/bin/env bash
# 用途：综合入口复用同一 XML 汇总实现，避免两个脚本统计口径漂移。
# 用法：bash scripts/test/generate-comprehensive-test-report.sh [参数]；退出码：0 成功，非 0 失败。
# 作者：Apex Team
# 综合入口复用同一 XML 汇总实现，避免两个脚本统计口径漂移。
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "${SCRIPT_DIR}/../lib/common.sh"
log_info "综合报告使用统一 Surefire/Failsafe/JaCoCo 统计口径"
exec bash "${SCRIPT_DIR}/generate-test-report.sh" "$@"

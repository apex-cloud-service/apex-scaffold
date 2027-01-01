#!/usr/bin/env bash
# 用途：兼容旧路径，转交规范目录中的实际脚本执行。
# 用法：bash scripts/check-port-conflicts.sh [参数]；退出码：0 成功，非 0 失败。
# 作者：Apex Team
# 保留旧路径，规范目录维护实际实现。
SCRIPT_DIR="$(CDPATH= cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)" || exit
exec bash "${SCRIPT_DIR}/dev/check/check-port-conflicts.sh" "$@"

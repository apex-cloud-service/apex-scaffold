#!/usr/bin/env bash
# 用途：兼容原部署入口，统一使用微服务启动与 Agent 配置。
# 用法：bash scripts/deploy/app.sh [参数]；退出码：0 成功，非 0 失败。
# 作者：Apex Team
# 兼容原部署入口，统一使用微服务启动与 Agent 配置。
set -Eeuo pipefail
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
exec bash "${SCRIPT_DIR}/service/app.sh" "$@"

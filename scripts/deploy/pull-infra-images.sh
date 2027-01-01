#!/usr/bin/env bash
# 用途：兼容部署分类入口，实际镜像拉取逻辑集中在 podman/ 分类目录。
# 用法：bash scripts/deploy/pull-infra-images.sh [参数]；退出码：0 成功，非 0 失败。
# 作者：Apex Team
# 兼容部署分类入口，实际镜像拉取逻辑集中在 podman/ 分类目录。
set -e
exec "$(dirname "$0")/podman/pull-infra-images.sh" "$@"

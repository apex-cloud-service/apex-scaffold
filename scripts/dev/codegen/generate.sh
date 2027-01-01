#!/usr/bin/env zsh
# 作者：Apex Team
# ============================================================
# Apex Scaffold 代码生成器（DDD 五层模板开发工具）
#
# 用法:
#   ./scripts/dev/codegen/generate.sh (-i <definition.json> | --from-lowcode <lowcode-package.json>) [-o <outputDir>] [-v <migrationVersion>] [-f <frontendDir>] [--write|--dry-run]
#
# 缺省为 dry-run（只渲染校验模板，不写任何文件）；显式传 --write 才落盘。
#
# 示例（在仓库根目录执行）:
#   ./scripts/dev/codegen/generate.sh -i scripts/dev/codegen/examples/product.json
#   ./scripts/dev/codegen/generate.sh -i scripts/dev/codegen/examples/product.json -o ./generated -v 3 --write
#   ./scripts/dev/codegen/generate.sh -i scripts/dev/codegen/examples/product.json -f /path/to/apex-admin-web --write
#   ./scripts/dev/codegen/generate.sh --from-lowcode /path/to/lowcode-export.json -o ./generated -v 2 -f /path/to/apex-admin-web --write
#
# 依赖: sdkman 默认 JDK 21 + mvnd（本项目统一构建环境）
# ============================================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]:-$0}")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/../../.." && pwd)"

INPUT_FILE=""
FROM_LOWCODE=""
OUTPUT_DIR="${PROJECT_ROOT}/generated"
FRONTEND_DIR=""
MIGRATION_VERSION=2
WRITE_FLAG=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    -i) INPUT_FILE="$2"; shift 2 ;;
    --from-lowcode) FROM_LOWCODE="$2"; shift 2 ;;
    -o) OUTPUT_DIR="$2"; shift 2 ;;
    -v) MIGRATION_VERSION="$2"; shift 2 ;;
    -f) FRONTEND_DIR="$2"; shift 2 ;;
    --write) WRITE_FLAG="--write"; shift ;;
    --dry-run) WRITE_FLAG="--dry-run"; shift ;;
    *) echo "未知参数: $1"; exit 2 ;;
  esac
done

if [[ -z "${INPUT_FILE}" && -z "${FROM_LOWCODE}" ]]; then
  echo "用法: generate.sh (-i <definition.json> | --from-lowcode <lowcode-package.json>) [-o <outputDir>] [-v <migrationVersion>] [-f <frontendDir>] [--write|--dry-run]"
  exit 2
fi
if [[ -n "${INPUT_FILE}" && -n "${FROM_LOWCODE}" ]]; then
  echo "错误: -i 与 --from-lowcode 不能同时指定"
  exit 2
fi
if [[ -n "${INPUT_FILE}" && ! -f "${INPUT_FILE}" ]]; then
  echo "错误: 定义文件不存在: ${INPUT_FILE}"
  exit 1
fi
if [[ -n "${FROM_LOWCODE}" && ! -f "${FROM_LOWCODE}" ]]; then
  echo "错误: 低代码导出包不存在: ${FROM_LOWCODE}"
  exit 1
fi

# 加载 sdkman 环境（JDK + mvnd）
if [[ -f "$HOME/.sdkman/bin/sdkman-init.sh" ]]; then
  # shellcheck disable=SC1091
  source "$HOME/.sdkman/bin/sdkman-init.sh"
fi

echo "=== 构建 apex-generator 模块 ==="
(cd "${PROJECT_ROOT}" && MAVEN_OPTS="-Xmx512m" mvnd -o -q install -pl :apex-generator -DskipTests)

if [[ -n "${FROM_LOWCODE}" ]]; then
  INPUT_ARGS=(--from-lowcode "${FROM_LOWCODE}")
else
  INPUT_ARGS=(-i "${INPUT_FILE}")
fi

echo "=== 生成代码 ==="
CP_FILE="$(mktemp)"
(cd "${PROJECT_ROOT}" && mvnd -o -q dependency:build-classpath -pl :apex-generator -Dmdep.outputFile="${CP_FILE}" 2>/dev/null)
CP="apex-tools-parent/apex-generator/target/classes:$(cat "${CP_FILE}")"
rm -f "${CP_FILE}"
(cd "${PROJECT_ROOT}" && java -cp "${CP}" \
  com.apex.scaffold.generator.GeneratorCli "${INPUT_ARGS[@]}" -o "${OUTPUT_DIR}" -v "${MIGRATION_VERSION}" \
  ${FRONTEND_DIR:+ -f "${FRONTEND_DIR}"} ${WRITE_FLAG})

echo "=== 完成 ==="
echo "后端输出目录: ${OUTPUT_DIR}"
[[ -n "${FRONTEND_DIR}" ]] && echo "前端输出目录: ${FRONTEND_DIR}"

#!/usr/bin/env bash
# 服务数据所有权自检（apex-scaffold）
# 用法：bash scripts/governance/check-service-data-ownership.sh [--strict]
#
# 目的
#   BE-073 S1 的机器化守卫：确保「一个可部署服务 = 一个数据库 = 一条 Flyway 迁移链」，
#   并检出跨库同名表（同一表在多个服务的迁移链中被定义）。
#
# 检查项
#   1. 每个可部署服务能定位到 Flyway 迁移目录（壳模块或所属组件库）
#   2. 每个服务在 application*.yml 中声明了独立数据库名（jdbc URL 的 /dbname）
#   3. 跨服务同名表检测：同一表名出现在两个不同服务的迁移链中即报告
#      （白名单：Flyway 自身表、outbox 等经文档登记的共享基础设施表）
#
# 默认只告警（退出码 0）；--strict 时发现问题退出码 1。
# 只读扫描，不改文件。
#
# 已知盲区（显式声明）
#   · 仅扫描 apex-services-bom 下的可部署服务，不含 apex-boot-all 组合装配
#   · 表名提取基于 CREATE TABLE 字面量，动态拼接建表不会被识别
#   · 无法判断表是否「在使用」，只判断「是否被定义」
set -uo pipefail
cd "$(dirname "$0")/../.." || exit 2

STRICT=0
[ "${1:-}" = "--strict" ] && STRICT=1

ROOT="$PWD"
SERVICES_DIR="apex-services-bom"
COMPONENTS_DIR="apex-components-parent"

pass() { printf '  [OK]   %s\n' "$1"; }
warn() { printf '  [WARN] %s\n' "$1"; }

FAIL=0

# 经文档登记的共享基础设施表（不由单一业务域独占）
SHARED_TABLES="sys_domain_event_outbox undo_log flyway_schema_history"

is_shared() {
  local t="$1"
  for s in $SHARED_TABLES; do
    [ "$t" = "$s" ] && return 0
  done
  return 1
}

# ---- 解析服务清单 ----
services=$(find "$SERVICES_DIR" -maxdepth 1 -mindepth 1 -type d -not -name target 2>/dev/null | sort)
if [ -z "$services" ]; then
  warn "未在 $SERVICES_DIR 找到可部署服务目录"
  [ "$STRICT" -eq 1 ] && exit 1 || exit 0
fi

echo "== 1. 服务 → 迁移链定位 =="
tmp_all_tables=$(mktemp)
trap 'rm -f "$tmp_all_tables"' EXIT

owner_of() {
  # 打印包含该表的所有服务，逗号分隔
  local t="$1"
  awk -F'\t' -v tbl="$t" '$2==tbl {print $1}' "$tmp_all_tables" | sort -u | paste -sd, -
}

svc_count=0
for svc_dir in $services; do
  svc=$(basename "$svc_dir")
  svc_count=$((svc_count + 1))

  # 找迁移目录：先看壳模块，再看同名组件库
  mig_dirs=""
  if [ -d "$svc_dir/src/main/resources/db/migration" ]; then
    mig_dirs="$svc_dir/src/main/resources/db/migration"
  fi
  comp_name="${svc%-service}"
  comp_dir="$COMPONENTS_DIR/$comp_name"
  if [ -d "$comp_dir/src/main/resources/db/migration" ]; then
    mig_dirs="${mig_dirs:+$mig_dirs }$comp_dir/src/main/resources/db/migration"
  fi

  if [ -z "$mig_dirs" ]; then
    # 无数据库的服务（masking/job/aggregation 等）属合法状态，只要显式无数据源
    has_ds=$(grep -rlE 'spring:[[:space:]]*$|datasource:' "$svc_dir/src/main/resources/" 2>/dev/null | head -1)
    if [ -z "$has_ds" ]; then
      printf '  [INFO] %-28s 无数据库（无迁移目录、无数据源声明）\n' "$svc"
    else
      warn "$svc 声明了数据源但未找到 Flyway 迁移目录"
      FAIL=$((FAIL + 1))
    fi
    continue
  fi

  # 收集该服务所有表的（方言无关，去重）
  tables=""
  for d in $mig_dirs; do
    [ -d "$d" ] || continue
    # 注意：① 必须让 "IF NOT EXISTS" 分支优先匹配，否则可选组会先把 "IF" 当表名捕获；
    #       ② 必须剔除 SQL 注释行（-- / # 开头），否则注释里出现的 "CREATE TABLE IF NOT EXISTS"
    #          会被当成真实建表（实测：V56 注释第 8 行导致表名被识别为 "IF"）。
    t=$(grep -rhiE "^[^-]|^--" "$d" --include="*.sql" 2>/dev/null \
          | grep -viE '^\s*(--|#)' \
          | grep -oiE "CREATE TABLE (IF NOT EXISTS )?[\`\"]?[a-z0-9_]+" \
          | sed -E 's/CREATE TABLE IF NOT EXISTS //I; s/CREATE TABLE //I; s/[\`"]//g' \
          | tr 'A-Z' 'a-z' | sort -u)
    tables="$tables$t
"
  done
  tables=$(printf '%s' "$tables" | sed '/^$/d' | sort -u)
  n=$(printf '%s' "$tables" | sed '/^$/d' | wc -l | tr -d ' ')

  # 记录归属（用于跨服务重复检测）
  if [ -n "$tables" ]; then
    printf '%s\n' "$tables" | while IFS= read -r tbl; do
      [ -n "$tbl" ] && printf '%s\t%s\n' "$svc" "$tbl"
    done >> "$tmp_all_tables"
  fi

  printf '  [OK]   %-28s %s 张表（%s）\n' "$svc" "$n" "$(echo "$mig_dirs" | tr ' ' ',')"
done

echo
echo "== 2. 服务 → 数据库名声明 =="
for svc_dir in $services; do
  svc=$(basename "$svc_dir")
  dbnames=$(grep -rhoE 'jdbc:[a-z0-9]+://[^/]+/[a-zA-Z0-9_]+' "$svc_dir/src/main/resources/" 2>/dev/null \
              | sed -E 's|.*//[^/]+/||' | sort -u)
  if [ -z "$dbnames" ]; then
    printf '  [INFO] %-28s 未声明静态库名（可能无数据源或全由环境变量注入）\n' "$svc"
  else
    printf '  [OK]   %-28s %s\n' "$svc" "$(echo $dbnames | tr ' ' ',')"
  fi
done

echo
echo "== 3. 跨服务同名表检测 =="
dups=0
if [ -s "$tmp_all_tables" ]; then
  while IFS= read -r tbl; do
    [ -z "$tbl" ] && continue
    is_shared "$tbl" && continue
    owners=$(owner_of "$tbl")
    cnt=$(printf '%s' "$owners" | tr ',' '\n' | grep -c . )
    if [ "$cnt" -gt 1 ]; then
      warn "表 '$tbl' 被多个服务迁移链定义：$owners"
      dups=$((dups + 1))
      FAIL=$((FAIL + 1))
    fi
  done < <(awk -F'\t' '{print $2}' "$tmp_all_tables" | sort -u)
fi
[ "$dups" -eq 0 ] && pass "未发现跨服务重复定义的表"

echo
echo "  扫描服务 $svc_count 个"
if [ "$FAIL" -eq 0 ]; then
  echo "✅ 服务数据所有权自检通过（0 项问题）"
  exit 0
fi
echo "⚠️  发现 $FAIL 项问题"
[ "$STRICT" -eq 1 ] && exit 1 || exit 0
#!/usr/bin/env bash
# 用途：服务数据所有权自检（apex-scaffold）。
# 作者：Apex Team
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
#   · 表名提取基于 CREATE TABLE / DROP TABLE 字面量，动态拼接建表不会被识别
#   · 表归属按「迁移链终态」判定：同一链内先建后删的表不计为被该服务定义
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
#   sys_gateway_access_log —— BE-088：网关访问日志表。system 迁移链 V60/V87 建在
#     apex_system 库，网关自有迁移链 V1 建在 apex_gateway 库；两侧并存是刻意的——
#     删除 system 的已执行迁移会让存量 apex_system 库启动时 Flyway validate 失败。
#     两处都建表，实际数据只写网关库（R2dbcAccessLogRepository 连 apex_gateway）。
#     待所有部署库完成迁移历史清理后，再移除 system 侧并从此处删除。
SHARED_TABLES="sys_domain_event_outbox undo_log flyway_schema_history sys_gateway_access_log"

is_shared() {
  local t="$1"
  for s in $SHARED_TABLES; do
    [ "$t" = "$s" ] && return 0
  done
  return 1
}

# 已登记例外：声明了数据源但无 Flyway 迁移目录的服务。
# 每项必须附任务卡；任务关闭后移除。不得新增无任务卡的例外。
#   （当前为空。BE-088 关闭时移除了 apex-gateway —— 网关已自带迁移链
#     db/migration/{mysql,postgresql}/V1__create_gateway_access_log.sql，
#     访问日志表在 apex_gateway 库有建表来源。）
KNOWN_NO_MIGRATION=""

is_known_no_migration() {
  local s="$1"
  for k in $KNOWN_NO_MIGRATION; do
    [ "$s" = "$k" ] && return 0
  done
  return 1
}

# 剔除 SQL 注释，只保留可执行文本。
#   · 行注释：不在块注释内时，从第一个 --（或行首 #）到行尾都算注释，其中出现的 /* 不触发块注释
#   · 块注释：/* … */ 可跨行，块内即使以 -- 开头的行也只是注释内容，不影响块的闭合
# 这样注释里的建表、删表都不会被当成真实操作。system 的 mysql V48 末尾就有一段块注释形式的回滚脚本，
# 里面有多条 DROP TABLE；cron 表达式 '0 */5 * * * ?' 里的 */ 只在不处于块注释内时被忽略。
# 不识别字符串字面量中的 /* 与 --（七域迁移脚本中无此写法）。
strip_sql_comments() {
  awk '
    BEGIN { inblk = 0 }
    {
      line = $0; out = ""
      while (1) {
        if (inblk) {
          p = index(line, "*/")
          if (p == 0) { line = ""; break }
          line = substr(line, p + 2); inblk = 0
        } else {
          c = index(line, "--")
          h = (line ~ /^[ \t]*#/) ? index(line, "#") : 0
          cut = (c > 0 && (h == 0 || c < h)) ? c : h
          if (cut > 0) { out = out substr(line, 1, cut - 1); break }
          p = index(line, "/*")
          if (p == 0) { out = out line; break }
          out = out substr(line, 1, p - 1); line = substr(line, p + 2); inblk = 1
        }
      }
      print out
    }'
}

# 输出单条方言迁移链的「终态表」：按版本顺序归并 CREATE / DROP，取每张表最后一次操作。
# 这样同一链内先建后删的表（如 system V92 清理的孤儿域表）不会被计为该服务的表。
chain_tables() {
  local d="$1" f
  # 版本号按「.」分段、逐段数值排序。不能用 sort -n：它把 V1.10 当成小数 1.1，会排在 V1.2 之前
  find "$d" -maxdepth 1 -type f -name 'V*__*.sql' 2>/dev/null | sed 's#.*/##' \
    | awk -F'__' '{
        n = split(substr($1, 2), seg, "."); key = ""
        for (i = 1; i <= n; i++) key = key sprintf("%015d", seg[i])
        print key "\t" $0
      }' \
    | LC_ALL=C sort -k1,1 | cut -f2 \
    | while IFS= read -r f; do
        # 用重定向而不是把文件名当参数传给 awk：循环体若从标准输入读，会吃掉本循环的文件名列表
        strip_sql_comments < "$d/$f" \
          | grep -oiE "CREATE TABLE (IF NOT EXISTS )?[\`\"]?[a-z0-9_]+|DROP TABLE (IF EXISTS )?[\`\"]?[a-z0-9_]+" \
          | awk '{
              op = (tolower($1) == "create") ? "create" : "drop"
              for (i = 3; i <= NF; i++) {
                w = tolower($i)
                if (w == "if" || w == "not" || w == "exists") continue
                gsub(/[`"]/, "", w)
                print op "\t" w
                break
              }
            }'
      done \
    | awk -F'\t' '{ last[$2] = $1 } END { for (t in last) if (last[t] == "create") print t }'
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
    # 无数据库的服务（aggregation/job/masking 等）属合法状态，只要未声明数据源。
    # 判定依据必须是真实的 datasource/r2dbc 配置块或连接串：不能用 `spring:` 顶层键，
    # 所有 application.yml 都有该键，否则无数据库的服务会被全部误报。
    has_ds=$(grep -rlE '^[[:space:]]*(datasource|r2dbc):|(jdbc|r2dbc):[a-zA-Z0-9]+://' "$svc_dir/src/main/resources/" 2>/dev/null | head -1)
    if [ -z "$has_ds" ]; then
      printf '  [INFO] %-28s 无数据库（无迁移目录、无数据源声明）\n' "$svc"
    elif is_known_no_migration "$svc"; then
      printf '  [KNOWN] %-28s 声明了数据源但无 Flyway 迁移目录（已登记例外，见脚本头注释）\n' "$svc"
    else
      warn "$svc 声明了数据源但未找到 Flyway 迁移目录"
      FAIL=$((FAIL + 1))
    fi
    continue
  fi

  # 收集该服务所有表的终态集合。
  # mig_dirs 指向 db/migration 这一层；每个方言目录（mysql/、postgresql/）各算一条链，
  # 分别取终态后求并集。并集是偏严口径：任一方言终态仍存在的表都计入该服务；
  # 脚本不校验两种方言的建表与删表是否配对，配对由各域的双库迁移测试与交付包校验承担。
  tables=""
  for d in $mig_dirs; do
    [ -d "$d" ] || continue
    for chain in "$d"/*/; do
      [ -d "$chain" ] || continue
      tables="$tables$(chain_tables "${chain%/}")
"
    done
  done
  # 统一补上结尾换行再计数：printf '%s' 不带结尾换行，wc -l 会把非空列表少数一行
  tables=$(printf '%s\n' "$tables" | sed '/^$/d' | sort -u)
  n=$(printf '%s\n' "$tables" | sed '/^$/d' | wc -l | tr -d ' ')

  # 记录归属（用于跨服务重复检测）
  if [ -n "$tables" ]; then
    printf '%s\n' "$tables" | while IFS= read -r tbl; do
      [ -n "$tbl" ] && printf '%s\t%s\n' "$svc" "$tbl"
    done >> "$tmp_all_tables"
  fi

  # 用字符串判空而不是 n：计数口径变化时这里不能跟着失真
  if [ -z "$tables" ]; then
    warn "$svc 有迁移目录但未提取到任何表，表名提取逻辑可能失效"
    FAIL=$((FAIL + 1))
  else
    printf '  [OK]   %-28s %s 张表（%s）\n' "$svc" "$n" "$(echo "$mig_dirs" | tr ' ' ',')"
  fi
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
  [ "$dups" -eq 0 ] && pass "未发现跨服务重复定义的表（$(awk -F'\t' '{print $2}' "$tmp_all_tables" | sort -u | wc -l | tr -d ' ') 张表参与比对）"
else
  # 空集合会让重复检测「空通过」；提取不到任何表说明提取逻辑或迁移目录变了，必须报错
  warn "未从任何迁移链提取到表，表名提取逻辑可能失效（不得视为通过）"
  FAIL=$((FAIL + 1))
fi

echo
echo "  扫描服务 $svc_count 个"
if [ "$FAIL" -eq 0 ]; then
  echo "✅ 服务数据所有权自检通过（0 项问题）"
  exit 0
fi
echo "⚠️  发现 $FAIL 项问题"
[ "$STRICT" -eq 1 ] && exit 1 || exit 0

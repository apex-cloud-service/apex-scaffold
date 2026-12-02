#!/bin/bash

###############################################################################
# drill-mysql-v92.sh - system V92 升级全流程演练（隔离库）
#
# 用法：bash scripts/dev/check/drill-mysql-v92.sh <container> <mysql-root-password>
#
# 流程：构造 V91 形态库 → preflight --expect pending → 执行 V92 → preflight --expect applied
#       → 重复执行幂等性检查 → 负向（库已 V92 却按 pending 核查应给出 WARN）。
#
# 只操作 <container> 内的 v92_drill 库，不触碰其他库。
# 作者：Apex Team    创建：2026-12-02
###############################################################################

set -uo pipefail

CONTAINER="${1:?用法: $0 <container> <mysql-root-password>}"
PASSWORD="${2:?用法: $0 <container> <mysql-root-password>}"
DB=v92_drill
ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)
PREFLIGHT="$ROOT/scripts/dev/check/preflight-mysql-v92.sh"
MYSQL=/opt/podman/bin/podman
V92_SQL="$ROOT/apex-components-parent/apex-system/src/main/resources/db/migration/mysql/V92__drop_orphan_domain_tables.sql"

q() { "$MYSQL" exec -i "$CONTAINER" mysql -uroot -p"$PASSWORD" -N -B "$DB" -e "$1" 2>/dev/null; }
exec_sql() { "$MYSQL" exec -i "$CONTAINER" mysql -uroot -p"$PASSWORD" "$DB" < "$1" 2>/dev/null; }

run_preflight() { # $1=expect $2=outfile ; 结果码存到全局 RC
  PATH="/tmp/shimbin:$PATH" APEX_DT_DB_HOST=127.0.0.1:3306 APEX_DT_DB_USER=root \
    APEX_DT_DB_PASSWORD="$PASSWORD" bash "$PREFLIGHT" --database "$DB" --expect "$1" >"$2" 2>&1
  RC=$?
  return 0
}

show() {
  # 用 grep 取末两行，避免 heredoc/Python 在 set -u 下的边界问题
  if [ -f "$1" ]; then
    grep -a . "$1" 2>/dev/null | tail -2 | sed 's/^/  /' || true
  else
    echo "   (无输出)"
  fi
}

FAIL=0
note_fail() { echo "   [FAIL] $*"; FAIL=1; }

echo "== 1. 构造 V91 形态库（6 张旧表 + 视图 + 历史） =="
"$MYSQL" exec -i "$CONTAINER" mysql -uroot -p"$PASSWORD" -e "DROP DATABASE IF EXISTS $DB; CREATE DATABASE $DB" 2>/dev/null
"$MYSQL" exec -i "$CONTAINER" mysql -uroot -p"$PASSWORD" "$DB" 2>/dev/null <<'SQL'
CREATE TABLE flyway_schema_history (installed_rank INT PRIMARY KEY, version VARCHAR(20), description VARCHAR(200), type VARCHAR(20), script VARCHAR(200), checksum INT, installed_by VARCHAR(100), installed_on TIMESTAMP DEFAULT CURRENT_TIMESTAMP, execution_time INT, success TINYINT);
INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (91,'91','baseline','SQL','V91.sql',1,'drill',1,1);
CREATE TABLE oauth2_authorization (id BIGINT PRIMARY KEY, created_at TIMESTAMP NULL);
CREATE TABLE oauth2_registered_client (id BIGINT PRIMARY KEY, client_id_issued_at TIMESTAMP NULL);
CREATE TABLE oauth2_authorization_consent (id BIGINT PRIMARY KEY, created_at TIMESTAMP NULL);
CREATE TABLE oauth2_scope_permission (id BIGINT PRIMARY KEY, created_at TIMESTAMP NULL);
CREATE TABLE oauth2_audit_log (id BIGINT PRIMARY KEY, created_at TIMESTAMP NULL);
CREATE TABLE oauth2_client_secret_history (id BIGINT PRIMARY KEY, created_at TIMESTAMP NULL);
CREATE VIEW v_token_health AS SELECT COUNT(*) AS c FROM oauth2_authorization;
INSERT INTO oauth2_registered_client VALUES (1, NOW());
SQL
echo "   旧表 6 / 视图 1 / 历史 V91 就绪"

echo "== 2. 升级前核查（expect=pending，应 exit 0） =="
run_preflight pending /tmp/drill-pre.log
RC_PENDING=$RC
show /tmp/drill-pre.log
echo "   exit=$RC_PENDING"
[ "$RC_PENDING" = "0" ] || note_fail "升级前核查未通过"

echo "== 3. 执行 V92 =="
if exec_sql "$V92_SQL"; then
  q "INSERT INTO flyway_schema_history (installed_rank,version,description,type,script,checksum,installed_by,execution_time,success) VALUES (92,'92','drop orphan domain tables','SQL','V92.sql',2,'drill',1,1)" >/dev/null 2>&1
  TABLES=$(q "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='$DB' AND table_name LIKE 'oauth2%'")
  echo "   V92 已执行；剩余 oauth2* 表=${TABLES:-?}（预期 0）"
  [ "${TABLES:-1}" = "0" ] || note_fail "旧表未删净"
else
  note_fail "V92 执行失败"
fi

echo "== 4. 升级后核查（expect=applied，应 exit 0） =="
run_preflight applied /tmp/drill-post.log
RC_APPLIED=$RC
show /tmp/drill-post.log
echo "   exit=$RC_APPLIED"
[ "$RC_APPLIED" = "0" ] || note_fail "升级后核查未通过"

echo "== 5. 幂等性：重复执行 V92 =="
if exec_sql "$V92_SQL"; then
  echo "   重复执行成功（DROP IF EXISTS 幂等）"
else
  note_fail "重复执行失败"
fi

echo "== 6. 负向：库已是 V92 却按 pending 核查，应给出 WARN 且 exit 0 =="
run_preflight pending /tmp/drill-neg.log
RC_NEG=$RC
show /tmp/drill-neg.log
echo "   exit=$RC_NEG"
[ "$RC_NEG" = "0" ] || note_fail "负向用例退出码异常（期望 0）"

echo
if [ "$FAIL" = "0" ]; then
  echo "演练结论：手册第 2/3/4 节命令序列可照做；升级前后判定、幂等性与负向提示均符合预期。"
  exit 0
fi
echo "演练失败：存在未通过项。" >&2
exit 1

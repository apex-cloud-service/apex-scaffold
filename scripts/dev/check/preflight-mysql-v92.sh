#!/bin/bash

###############################################################################
# preflight-mysql-v92.sh - system V92 收敛迁移的生产前置/后置核查
#
# 用法：
#   APEX_DT_DB_HOST=host:port APEX_DT_DB_USER=root APEX_DT_DB_PASSWORD=*** \
#     bash scripts/dev/check/preflight-mysql-v92.sh --database apex_system [--expect applied|pending]
#
# 核查项：目标库身份、Flyway 历史状态、五张旧 OAuth2 表与 v_token_health 的
# 存在性、时间列类型、表规模与备份窗口估算、当前锁等待、复制延迟、以及
# 「V92 前后旧数据是否仍可读」的对照查询。默认只读；任一异常以非零码退出。
#
# 该脚本不执行迁移，也不改写数据；是否执行 V92 由持有全局集成租约的 R0 决定。
# 作者：Apex Team    创建：2026-12-01
###############################################################################

set -euo pipefail

EXPECT=applied
DATABASE=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --database) DATABASE="${2:?--database 需要库名}"; shift 2 ;;
    --expect) EXPECT="${2:?--expect 需要 applied 或 pending}"; shift 2 ;;
    -h|--help) sed -n '2,16p' "${BASH_SOURCE[0]}"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 2 ;;
  esac
done

: "${DATABASE:?必须提供 --database，例如 --database apex_system}"
case "$EXPECT" in applied|pending) ;; *) echo "--expect 只能是 applied 或 pending" >&2; exit 2 ;; esac
: "${APEX_DT_DB_HOST:?必须提供 APEX_DT_DB_HOST（host:port）}"
command -v mysql >/dev/null 2>&1 || { echo 'mysql 客户端不可用' >&2; exit 2; }

HOST="${APEX_DT_DB_HOST%%:*}"
PORT="${APEX_DT_DB_HOST##*:}"
USER_NAME="${APEX_DT_DB_USER:-root}"
PASSWORD="${APEX_DT_DB_PASSWORD:-}"

mysql_q() {
  if [[ -n "$PASSWORD" ]]; then
    MYSQL_PWD="$PASSWORD" mysql -h"$HOST" -P"$PORT" -u"$USER_NAME" -N -B "$DATABASE" -e "$1" 2>/dev/null
  else
    mysql -h"$HOST" -P"$PORT" -u"$USER_NAME" -N -B "$DATABASE" -e "$1" 2>/dev/null
  fi
}

FAIL=0
fail() { echo "[FAIL] $*" >&2; FAIL=$((FAIL + 1)); }
# 查询失败（连接/权限/SQL）必须显式报错并以独立码退出，避免 set -e 静默中止。
need() {
  local sql="$1" value
  if ! value=$(mysql_q "$sql"); then
    echo "[ERROR] 查询失败：${sql}" >&2
    echo "        检查主机/端口/账号权限，以及目标库是否存在。" >&2
    exit 3
  fi
  printf '%s' "$value"
}
warn() { echo "[WARN] $*" >&2; }
ok() { echo "[OK]   $*"; }

echo "== 1. 目标库与该会话的时区/模式 =="
SESSION_TZ=$(need "SELECT @@session.time_zone")
SERVER_TZ=$(need "SELECT @@system_time_zone")
SQL_MODE=$(need "SELECT @@sql_mode")
ok "session.time_zone=${SESSION_TZ} system_time_zone=${SERVER_TZ}"
echo "       sql_mode=${SQL_MODE}"
# 迁移连接与应用连接必须一致；不同则阻断，不猜测墙钟归属。
if [[ -n "${APEX_DT_EXPECT_SESSION_TZ:-}" && "$SESSION_TZ" != "$APEX_DT_EXPECT_SESSION_TZ" ]]; then
  fail "会话时区 ${SESSION_TZ} 与期望 ${APEX_DT_EXPECT_SESSION_TZ} 不一致，禁止执行迁移"
fi

echo "== 2. Flyway 历史 =="
if ! mysql_q "SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='flyway_schema_history'" | grep -q 1; then
  fail "目标库没有 flyway_schema_history：非本系统管理库或尚未初始化，禁止自动迁移"
else
  VERSION=$(mysql_q "SELECT version FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1")
  FAILED=$(mysql_q "SELECT COUNT(*) FROM flyway_schema_history WHERE success=0")
  ok "当前版本=${VERSION}"
  [[ "$FAILED" == "0" ]] || fail "存在 ${FAILED} 条失败迁移记录，需先人工处置"
  if [[ "$EXPECT" == "applied" && "$VERSION" != "92" ]]; then
    fail "期望 V92 已应用，实际版本=${VERSION}"
  fi
  if [[ "$EXPECT" == "pending" && "$VERSION" != "91" ]]; then
    warn "期望升级前为 V91，实际版本=${VERSION}；请确认该库是否已执行 V92"
  fi
fi

echo "== 3. V92 目标对象与时间列 =="
LEGACY_TABLES="'oauth2_authorization','oauth2_registered_client','oauth2_authorization_consent','oauth2_scope_permission','oauth2_audit_log','oauth2_client_secret_history'"
REMAIN=$(mysql_q "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name IN ($LEGACY_TABLES)")
VIEW=$(mysql_q "SELECT COUNT(*) FROM information_schema.views WHERE table_schema=DATABASE() AND table_name='v_token_health'")
TS=$(mysql_q "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND data_type='timestamp' AND table_name IN ($LEGACY_TABLES)")
echo "       旧表=${REMAIN} 视图=${VIEW} TIMESTAMP 列=${TS}"
if [[ "$EXPECT" == "applied" ]]; then
  [[ "$REMAIN" == "0" ]] || fail "V92 已应用但仍有 ${REMAIN} 张旧 OAuth2 表（历史与实物不一致）"
  [[ "$VIEW" == "0" ]] || fail "V92 已应用但 v_token_health 仍存在"
  [[ "$TS" == "0" ]] || fail "V92 已应用但仍有 ${TS} 个旧 TIMESTAMP 列"
else
  [[ "$REMAIN" == "6" ]] || warn "升级前应存在 6 张旧表，实际 ${REMAIN} 张（可能为自定义部署）"
fi

echo "== 4. 旧数据留存（V92 前） =="
if [[ "$REMAIN" != "0" && "$EXPECT" == "pending" ]]; then
  for t in oauth2_authorization oauth2_registered_client oauth2_authorization_consent oauth2_scope_permission oauth2_audit_log oauth2_client_secret_history; do
    exists=$(mysql_q "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='$t'")
    if [[ "$exists" == "1" ]]; then
      rows=$(mysql_q "SELECT COUNT(*) FROM \`$t\`")
      echo "       $t rows=$rows"
      [[ "$rows" == "0" ]] || warn "$t 仍有 $rows 行；若仍被消费，禁止执行 V92（V92 会删表）"
    fi
  done
else
  ok "无需留存核查（V92 已应用或无旧表）"
fi

echo "== 5. 表规模与 DDL 窗口估算 =="
# information_schema 的统计是估算值，只用于安排维护窗口，不作精确容量依据。
for t in oauth2_authorization oauth2_authorization_consent oauth2_scope_permission oauth2_audit_log oauth2_registered_client oauth2_client_secret_history; do
  meta=$(mysql_q "SELECT CONCAT(COALESCE(table_rows,0),' rows, ',ROUND((COALESCE(data_length,0)+COALESCE(index_length,0))/1024/1024,2),' MiB') FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='$t'")
  [[ -n "$meta" ]] && echo "       $t: $meta"
done

echo "== 6. 锁等待与长事务（执行 DDL 前必须为空/短） =="
LOCK_WAITS=$(mysql_q "SELECT COUNT(*) FROM information_schema.innodb_trx WHERE trx_state='LOCK WAIT'")
LONG_TRX=$(mysql_q "SELECT COUNT(*) FROM information_schema.innodb_trx WHERE trx_started < NOW() - INTERVAL 60 SECOND")
echo "       锁等待=${LOCK_WAITS} 超过 60s 的事务=${LONG_TRX}"
[[ "$LOCK_WAITS" == "0" ]] || fail "存在 ${LOCK_WAITS} 个锁等待事务，DDL 会排队并放大影响"
[[ "$LONG_TRX" == "0" ]] || fail "存在 ${LONG_TRX} 个长事务，会持有元数据锁"

echo "== 7. 复制延迟（从库追平前不得切换读流量） =="
# 用 \G 输出 Key: Value，避免 -N -B 无表头时无法按列名解析；REPLICA 优先，SLAVE 回退（MySQL 8/9 兼容）。
replica_status() {
  if [[ -n "$PASSWORD" ]]; then
    MYSQL_PWD="$PASSWORD" mysql -h"$HOST" -P"$PORT" -u"$USER_NAME" -E -e 'SHOW REPLICA STATUS' 2>/dev/null
  else
    mysql -h"$HOST" -P"$PORT" -u"$USER_NAME" -E -e 'SHOW REPLICA STATUS' 2>/dev/null
  fi
}
REPLICA=$(replica_status)
RC=$?
if (( RC != 0 )); then
  REPLICA=""
fi
if [[ -z "$REPLICA" ]]; then
  # 空结果可能表示「非从库」或「无权限/查询失败」，必须区分，不能一律跳过。
  PROBE=$(mysql_q "SELECT COUNT(*) FROM performance_schema.replication_connection_status" 2>/dev/null || echo 'ERR')
  if [[ "$PROBE" == "ERR" ]]; then
    fail "无法读取 replication_connection_status（缺少权限或查询失败），无法确认复制状态"
  elif [[ "$PROBE" == "0" ]]; then
    ok "该实例无复制连接，跳过复制延迟检查"
  else
    fail "存在复制连接但 SHOW REPLICA STATUS 为空，复制状态不可判定"
  fi
else
  field() { printf '%s\n' "$REPLICA" | awk -F': ' -v k="$1" '$1 ~ "^ *"k"$" {print $2}' | head -1; }
  IO=$(field 'Replica_IO_Running')
  SQLT=$(field 'Replica_SQL_Running')
  LAG=$(field 'Seconds_Behind_Source')
  [[ -n "$IO" ]] || IO=$(field 'Slave_IO_Running')
  [[ -n "$SQLT" ]] || SQLT=$(field 'Slave_SQL_Running')
  [[ -n "$LAG" ]] || LAG=$(field 'Seconds_Behind_Master')
  echo "       IO=${IO:-未知} SQL=${SQLT:-未知} lag=${LAG:-未知}s"
  [[ "${IO:-}" == "Yes" && "${SQLT:-}" == "Yes" ]] || fail "复制线程未全部运行"
  if [[ "${LAG:-}" =~ ^[0-9]+$ ]] && (( LAG > 30 )); then
    fail "复制延迟 ${LAG}s 超过 30s 阈值"
  elif [[ -z "${LAG:-}" || "${LAG}" == "NULL" ]]; then
    warn "无法读取 Seconds_Behind（可为 NULL），请人工确认延迟"
  fi
fi

echo "== 8. 备份可用性提示 =="
echo "       V92 是 DROP TABLE，不可用 git revert 回滚数据；执行前必须确认目标库"
echo "       有可还原的物理/逻辑备份，并在隔离副本演练过还原。"

echo
if (( FAIL > 0 )); then
  echo "结论：存在 ${FAIL} 项阻断，禁止执行 V92。" >&2
  exit 1
fi
echo "结论：只读核查通过（expect=${EXPECT}）。仍需人工确认备份可还原与维护窗口。"

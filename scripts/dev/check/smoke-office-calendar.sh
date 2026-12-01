#!/bin/bash

###############################################################################
# smoke-office-calendar.sh - 办公日历受保护链路冒烟（隔离/联调环境）
#
# 用法：
#   BASE_URL=http://127.0.0.1:38180 USERNAME=admin PASSWORD=*** \
#     bash scripts/dev/check/smoke-office-calendar.sh [--write]
#
# 只读部分：登录经网关 → GET /api/office/calendar/events/range，断言 HTTP 200 且 code=0。
# --write：额外尝试创建事件；需要真实飞书/钉钉/企微绑定，未绑定时按预期返回 400，
#          脚本以 SKIP 记录而不是失败（外部依赖不由本仓库补齐）。
#
# 该脚本用于回归「office-service 未启动 / 权限 fail-closed 被误判为代码缺陷」。
# 作者：Apex Team    创建：2026-12-01
###############################################################################

set -euo pipefail

WRITE=0
[[ "${1:-}" == "--write" ]] && WRITE=1
: "${BASE_URL:?必须提供 BASE_URL，例如 http://127.0.0.1:38180}"
: "${USERNAME:?必须提供 USERNAME}"
: "${PASSWORD:?必须提供 PASSWORD}"
command -v curl >/dev/null || { echo 'curl 不可用' >&2; exit 2; }
command -v python3 >/dev/null || { echo 'python3 不可用' >&2; exit 2; }

json_field() {
  # 认证失败时后端返回纯文本（非 JSON），此处必须容错，不能中断脚本。
  python3 -I -c 'import json,sys
try:
    d=json.load(sys.stdin)
    print(d.get(sys.argv[1], "") if isinstance(d, dict) else "")
except Exception:
    print("")' "$1" 2>/dev/null || true
}

try_login() {
  curl -sS --max-time 20 -X POST "$BASE_URL/auth/v1/login" \
    -H 'Content-Type: application/json' \
    -d "{\"username\":\"$USERNAME\",\"password\":\"$PASSWORD\",\"loginType\":\"PASSWORD\",\"platform\":\"WEB\",\"deviceId\":\"smoke-calendar\"}"
}

LOGIN=$(try_login)
CODE=$(printf '%s' "$LOGIN" | json_field code || true)
if printf '%s' "$LOGIN" | grep -q '"accessToken"'; then
  TOKEN=$(printf '%s' "$LOGIN" | json_field accessToken)
else
  # 并发会话上限会让登录返回 403；这不是日历缺陷，需先清理会话再重试。
  REASON=$(printf '%s' "$LOGIN" | head -c 200)
  echo "[FAIL] 登录未返回 accessToken：${REASON}" >&2
  if printf '%s' "$REASON" | grep -q '并发会话'; then
    echo "       原因：该账号并发会话已达上限（默认 5），先清理 auth_session 再重试。" >&2
  elif printf '%s' "$REASON" | grep -q '密码'; then
    echo "       原因：凭据不匹配，确认 USERNAME/PASSWORD 与目标环境种子一致。" >&2
  else
    echo "       原因：认证服务不可达/网关 5xx/租户或 MFA 配置；先看 auth 与 gateway 日志。" >&2
  fi
  exit 1
fi

RANGE=$(curl -sS --max-time 25 -o /tmp/smoke-calendar-range.json -w '%{http_code}' \
  "$BASE_URL/api/office/calendar/events/range?startTime=2026-12-01T00:00:00&endTime=2026-12-31T23:59:59" \
  -H "Authorization: Bearer $TOKEN")
BODY_CODE=$(json_field code < /tmp/smoke-calendar-range.json || true)
COUNT=$(python3 -I -c 'import json;print(len(json.load(open("/tmp/smoke-calendar-range.json")).get("data") or []))' 2>/dev/null || echo '?')

if [[ "$RANGE" == "200" && "$BODY_CODE" == "0" ]]; then
  echo "[OK]   GET /api/office/calendar/events/range → 200 code=0，事件数=${COUNT}"
else
  echo "[FAIL] GET /api/office/calendar/events/range → http=${RANGE} code=${BODY_CODE}" >&2
  echo "       常见原因：office-service 未启动（503）、office.security.authorization 前缀缺失导致权限 fail-closed（403）、" >&2
  echo "       auth 库缺少 office:calendar:* 权限码，或授权快照 reader 不可用。" >&2
  exit 1
fi

if (( WRITE )); then
  CREATE=$(curl -sS --max-time 25 -X POST "$BASE_URL/api/office/calendar/events" \
    -H 'Content-Type: application/json' -H "Authorization: Bearer $TOKEN" \
    -d '{"platform":"feishu","title":"smoke-calendar","startTime":"2026-12-05T09:30:00","endTime":"2026-12-05T10:30:00","attendeeIds":[],"allDay":false,"eventType":"MEETING","organizerId":"1001","organizerName":"admin"}')
  CCODE=$(printf '%s' "$CREATE" | json_field code || true)
  if [[ "$CCODE" == "0" ]]; then
    echo "[OK]   POST /api/office/calendar/events → code=0"
  elif printf '%s' "$CREATE" | grep -q '未绑定'; then
    echo "[SKIP] 写路径需要真实平台账号绑定：$(printf '%s' "$CREATE" | head -c 160)"
  else
    echo "[FAIL] POST /api/office/calendar/events → $(printf '%s' "$CREATE" | head -c 200)" >&2
    exit 1
  fi
fi

echo "结论：办公日历只读链路通过。"

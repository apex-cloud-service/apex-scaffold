#!/bin/bash
# 用途：检查 Flyway 迁移脚本中的时间戳用法。
# 用法：bash scripts/dev/check/check-flyway-timestamp-usage.sh [参数]；退出码：0 成功，非 0 失败。
# 作者：Apex Team

set -euo pipefail

root=$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)

python3 -I - "$root" <<'PY'
import re
import sys
from pathlib import Path

root = Path(sys.argv[1])
modules = [root / 'apex-components-parent' / f'apex-{domain}' for domain in ('system', 'integration')]
modules += [root / 'apex-services-bom' / f'apex-{domain}-service' for domain in ('auth', 'workflow', 'file', 'office', 'knowledge')]
# Applied Flyway files are immutable. Exempt only the known historical declarations.
legacy = {
    ('apex-system', 'V25__oauth2_authorization_server_schema.sql'): 17,
    ('apex-system', 'V40__fix_schema_inconsistencies_based_on_po.sql'): 2,
    ('apex-auth-service', 'V44__create_auth_center_core_tables.sql'): 19,
    ('apex-auth-service', 'V45__align_auth_domain_fields.sql'): 1,
    ('apex-auth-service', 'V48__add_config_and_audit_menu_permissions.sql'): 2,
    ('apex-auth-service', 'V49__create_auth_config_table.sql'): 2,
    ('apex-auth-service', 'V52__align_auth_token_fields.sql'): 1,
    ('apex-auth-service', 'V53__create_oauth2_authorization_tables.sql'): 5,
}
# Match column definitions, including ALTER clauses embedded in dynamic SQL.
column = r'(?:`[^`]+`|[a-z_][\w$]*)'
definition = re.compile(
    rf'(?im)(?:^[ \t]*|[(,][ \t]*|\b(?:add|modify)\s+(?:column\s+)?(?:if\s+not\s+exists\s+)?|'
    rf'\bchange\s+(?:column\s+)?{column}\s+)'
    rf'{column}\s+timestamp\b(?:\s*\(\s*\d+\s*\))?'
    r'(?=\s*(?:[,;)]|$|null\b|not\b|default\b|on\b|comment\b|unique\b|primary\b|check\b|constraint\b|first\b|after\b|visible\b|invisible\b))'
)
executable_comment = re.compile(r'/\*!\d*[ \t]*(.*?)\*/', re.S)
comments = re.compile(r'/\*.*?\*/|^[ \t]*(?:--|\#)[^\n]*', re.S | re.M)
failed = False
for module in modules:
    mysql = module / 'src/main/resources/db/migration/mysql'
    if not mysql.is_dir():
        print(f'缺少 MySQL 迁移目录：{mysql.relative_to(root)}', file=sys.stderr)
        failed = True
        continue
    for sql in sorted(mysql.glob('*.sql')):
        text = executable_comment.sub(r"\1", sql.read_text(encoding="utf-8"))
        text = comments.sub(lambda match: '\n' * match.group().count('\n'), text)
        matches = list(definition.finditer(text))
        expected = legacy.get((module.name, sql.name), 0)
        if len(matches) != expected:
            print(f'{sql.relative_to(root)}: TIMESTAMP 列定义 {len(matches)} 处（冻结历史允许 {expected} 处）', file=sys.stderr)
            for match in matches:
                line = text.count('\n', 0, match.start()) + 1
                print(f'  {line}: {match.group().strip()}', file=sys.stderr)
            failed = True
if failed:
    sys.exit(1)
print('7 个业务域 MySQL 迁移未新增 TIMESTAMP 列声明。历史 DDL 保留；最终列类型请在迁移后的数据库验证。')
PY

# 终态校验入口（真实库）：V92 收敛后 system 库不应残留该批 TIMESTAMP 列。
# 用法：APEX_DT_DB_HOST=127.0.0.1:3306 APEX_DT_DB_USER=root APEX_DT_DB_PASSWORD=*** \
#         bash scripts/dev/check/check-flyway-timestamp-usage.sh --verify-system-columns <database>
if [[ "${1:-}" == "--verify-system-columns" ]]; then
  : "${2:?用法: $0 --verify-system-columns <database>}"
  command -v mysql >/dev/null 2>&1 || { echo 'mysql 客户端不可用，终态校验需在目标库环境执行' >&2; exit 2; }
  residual=$(mysql -h"${APEX_DT_DB_HOST%%:*}" -P"${APEX_DT_DB_HOST##*:}" -u"${APEX_DT_DB_USER:-root}" \
      ${APEX_DT_DB_PASSWORD:+-p"$APEX_DT_DB_PASSWORD"} -N -B "${2}" -e \
      "SELECT CONCAT(table_name,'.',column_name) FROM information_schema.columns WHERE table_schema=DATABASE() AND data_type='timestamp' AND table_name IN ('oauth2_authorization','oauth2_registered_client','oauth2_authorization_consent','oauth2_scope_permission','oauth2_audit_log','oauth2_client_secret_history')")
  if [[ -n "$residual" ]]; then
    echo "终态校验失败：仍存在 TIMESTAMP 列：" >&2
    echo "$residual" >&2
    exit 1
  fi
  echo "终态校验通过：${2} 无该批 TIMESTAMP 列（需同时确认六表已由 V92 删除）"
  exit 0
fi

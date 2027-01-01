#!/usr/bin/env bash
# 作者：Apex Team
# 交付包完整性校验（apex-scaffold）
# 用法：bash scripts/release/verify-distribution.sh <包目录或 .zip> [basic|standard|enterprise] [--strict]
#
# 作用
#   把《交付物清单》(docs/08-project-management/delivery/deliverables.md) §5 的 10 项完整性
#   校验做成可执行脚本，在 release.sh 打包之后执行：本地交付前手工跑，发布流水线对三档各跑一次。
#
# 校验项
#    1  八个标准服务 JAR 存在且唯一
#    2  构建档位标识（apex-build.properties 的 build.profile.id）与预期档位一致
#    3  未打入 License 私钥
#    4  未打入卖方授权工具（apex-license-tools、scripts/release/license）
#    5  公钥存在（config/license/public.key）
#    6  各业务域 MySQL / PostgreSQL 迁移版本集合一致（以仓库迁移目录为准）
#    7  关键文档与门面文件存在
#    8  SHA-256 校验文件存在且与重算结果一致
#    9  无构建残渣（consumer-*.pom、resume.properties、failsafe-summary.xml）
#   10  无真实凭据文件（.env、*.env、私钥、证书、license 文件；*.example 模板与公钥除外）
#
# 参数
#   <包目录或 .zip>  release.sh 产出的 dist/apex-scaffold-<版本>-<档位> 目录，或同名 .zip
#   [档位]           basic / standard / enterprise；省略时取包名最后一段
#   --strict         有问题时退出码 1（默认只警告，退出码 0）
#
# 约定
#   · 只读扫描，不改仓库文件；以 .zip 为输入时解压到系统临时目录，退出时清理。
#   · 包内扫描直接用 find：公共库的 safe_find 会排除 dist/，不适用于发布包目录。
#     日志、命令检查与临时文件沿用 scripts/lib/common.sh。
#   · 依赖 unzip 与 shasum（或 sha256sum）。入包清单改动时同步 release.sh 头注释与交付物清单 §1.2。
#   · 兼容 macOS 自带 bash 3.2：不使用关联数组、mapfile、${var,,}。
set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/../.." && pwd)"

# 打印文件头注释（第 2 行到第一条非注释行之前）
usage() { sed -n '2,/^[^#]/p' "${BASH_SOURCE[0]}" | sed '$d'; }

TARGET=""
PROFILE_EXPECT=""
STRICT=0
for arg in "$@"; do
  case "$arg" in
    --strict) STRICT=1 ;;
    basic|standard|enterprise) PROFILE_EXPECT="$arg" ;;
    -h|--help) usage; exit 0 ;;
    *) if [ -z "$TARGET" ]; then TARGET="$arg"; else echo "未知参数或重复指定包路径: $arg" >&2; usage; exit 2; fi ;;
  esac
done
if [ -z "$TARGET" ]; then
  echo "缺少包目录或 .zip 路径" >&2
  usage
  exit 2
fi
# 在切换工作目录前把相对路径转成绝对路径
case "$TARGET" in /*) ;; *) TARGET="${PWD}/${TARGET}" ;; esac

# shellcheck source=../lib/common.sh
source "${ROOT_DIR}/scripts/lib/common.sh"
cd "${ROOT_DIR}" || exit 2

STANDARD_SERVICES="apex-system-service apex-auth-service apex-workflow-service apex-office-service apex-file-service apex-integration-service apex-aggregation-service apex-gateway"

# 各业务域迁移所在模块（相对仓库根）；版本链按域独立，不能按全仓最大值编排
MIGRATION_MODULES="apex-components-parent/apex-system
apex-services-bom/apex-auth-service
apex-services-bom/apex-workflow-service
apex-services-bom/apex-file-service
apex-services-bom/apex-office-service
apex-components-parent/apex-integration
apex-services-bom/apex-knowledge-service
apex-services-bom/apex-gateway"

# 关键文档与门面文件（相对包根）
REQUIRED_FILES="README.md CHANGELOG.md CODE_OF_CONDUCT.md CONTRIBUTING.md SECURITY.md NOTICE
LICENSE LICENSE-COMMERCIAL.md .env.example
docs/README.md docs/00-getting-started/quickstart.md docs/04-development/development-standards.md
docs/05-operations/deployment.md docs/05-operations/configuration.md docs/05-operations/oncall-runbook.md
docs/05-operations/security-protections.md docs/03-api/API_ROUTES.md
charts/apex-scaffold/README.md k8s/README.md podman-compose.yml podman-compose.infra.yml Containerfile
tools/local-deployment.jar"

FAIL=0
DONE=0
pass() { DONE=$((DONE + 1)); log_success "$*"; }
fail() { DONE=$((DONE + 1)); FAIL=$((FAIL + 1)); log_failure "$*"; }

# ---------------------------------------------------------------------------
# 定位包目录
# ---------------------------------------------------------------------------
WORK_DIR=""
cleanup() { if [ -n "$WORK_DIR" ]; then rm -rf "$WORK_DIR"; fi; }
trap cleanup EXIT

PKG_DIR=""
ZIP_PATH=""
if [ -d "$TARGET" ]; then
  PKG_DIR="$TARGET"
  ZIP_PATH="${TARGET}.zip"
elif [ -f "$TARGET" ]; then
  require_command unzip "unzip" || exit 2
  WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/apex-dist-verify.XXXXXX")"
  if ! unzip -q "$TARGET" -d "$WORK_DIR"; then
    log_error "解压失败: $TARGET"
    exit 2
  fi
  ZIP_PATH="$TARGET"
  # release.sh 先在 dist/<包名>/ 下组装再压缩，解压后只有一个顶层目录；兼容无顶层目录的包
  top="$(ls -A "$WORK_DIR" 2>/dev/null | head -1)"
  entry_count="$(ls -A "$WORK_DIR" 2>/dev/null | wc -l | tr -d ' ')"
  if [ "$entry_count" = "1" ] && [ -d "$WORK_DIR/$top" ]; then PKG_DIR="$WORK_DIR/$top"; else PKG_DIR="$WORK_DIR"; fi
else
  log_error "包目录或 .zip 不存在: $TARGET"
  exit 2
fi

if [ -z "$PROFILE_EXPECT" ]; then
  candidate="$(basename "$ZIP_PATH" .zip)"
  case "$candidate" in
    *-basic) PROFILE_EXPECT="basic" ;;
    *-standard) PROFILE_EXPECT="standard" ;;
    *-enterprise) PROFILE_EXPECT="enterprise" ;;
    *) echo "无法从包名推断档位（$candidate），请显式传入 basic|standard|enterprise" >&2; exit 2 ;;
  esac
fi

print_header "交付包完整性校验"
echo "  包目录：${PKG_DIR}"
echo "  压缩包：${ZIP_PATH}"
echo "  预期档位：${PROFILE_EXPECT}"
echo

# ---------------------------------------------------------------------------
# 1. 八个标准服务 JAR 存在且唯一
# ---------------------------------------------------------------------------
echo "== 1. 八个标准服务 JAR 存在且唯一 =="
check1_ok=1
for svc in $STANDARD_SERVICES; do
  count=0
  for candidate in "${PKG_DIR}/${svc}"-*.jar; do
    [ -f "$candidate" ] || continue
    case "$(basename "$candidate")" in
      *-sources.jar|*-javadoc.jar|*-tests.jar|*-test-support.jar) continue ;;
    esac
    count=$((count + 1))
  done
  if [ "$count" -ne 1 ]; then
    echo "  [WARN] ${svc} 应有且仅有一个发布 JAR，实际找到 ${count} 个"
    check1_ok=0
  fi
done
[ "$check1_ok" -eq 1 ] && pass "1 八个服务 JAR 存在且唯一" || fail "1 服务 JAR 数量不符（详见上方明细）"

# ---------------------------------------------------------------------------
# 2. 构建档位标识
# ---------------------------------------------------------------------------
echo
echo "== 2. 构建档位标识与预期一致 =="
# 打印指定 JAR 内的 build.profile.id；找不到则输出为空并返回 1。
# 标识由资源过滤生成在 classpath 根；Spring Boot 可执行 jar 中，
# 随依赖 apex-common 打在 BOOT-INF/lib 下，需要二次解包（BE-090 起标识由 apex-common 提供，
# 全部服务都依赖它，因此 8 个服务 JAR 都应能读到；兼容 apex-system 内的旧位置）。
read_build_profile() {
  local jar="$1" entry nested value tmp
  for entry in apex-build.properties BOOT-INF/classes/apex-build.properties; do
    value="$(unzip -p "$jar" "$entry" 2>/dev/null | tr -d '\r' | awk -F= '$1 == "build.profile.id" { print $2; exit }')"
    if [ -n "$value" ]; then printf '%s\n' "$value"; return 0; fi
  done
  for dep in apex-common apex-system; do
    nested="$(unzip -Z1 "$jar" 2>/dev/null | grep -E "^BOOT-INF/lib/${dep}-[^/]*\\.jar$" | head -1)"
    [ -z "$nested" ] && continue
    tmp="$(create_temp_file "apex-nested")" || return 1
    if ! unzip -p "$jar" "$nested" > "$tmp" 2>/dev/null; then rm -f "$tmp"; continue; fi
    value="$(unzip -p "$tmp" apex-build.properties 2>/dev/null | tr -d '\r' | awk -F= '$1 == "build.profile.id" { print $2; exit }')"
    rm -f "$tmp"
    if [ -n "$value" ]; then printf '%s\n' "$value"; return 0; fi
  done
  return 1
}

check2_ok=1
missing_profile=""
jar_total=0
for svc in $STANDARD_SERVICES; do
  for candidate in "${PKG_DIR}/${svc}"-*.jar; do
    [ -f "$candidate" ] || continue
    case "$(basename "$candidate")" in
      *-sources.jar|*-javadoc.jar|*-tests.jar|*-test-support.jar) continue ;;
    esac
    jar_total=$((jar_total + 1))
    actual="$(read_build_profile "$candidate")"
    if [ -z "$actual" ]; then
      echo "  [WARN] ${svc} 未读到 build.profile.id"
      missing_profile="${missing_profile} ${svc}"
      check2_ok=0
      continue
    fi
    if [ "$actual" != "$PROFILE_EXPECT" ]; then
      echo "  [WARN] ${svc} 的 build.profile.id=${actual}，与预期 ${PROFILE_EXPECT} 不一致"
      check2_ok=0
    fi
  done
done
if [ "$jar_total" -eq 0 ]; then
  echo "  [WARN] 包内未找到任何服务 JAR"
  check2_ok=0
elif [ -n "$missing_profile" ]; then
  echo "  [INFO] ${jar_total} 个服务 JAR 中，以下未读到档位标识:${missing_profile}"
elif [ "$check2_ok" -eq 1 ]; then
  echo "  [INFO] ${jar_total} 个服务 JAR 全部读到档位标识，且与预期一致"
fi
[ "$check2_ok" -eq 1 ] && pass "2 构建档位标识为 ${PROFILE_EXPECT}（${jar_total} 个服务 JAR 全覆盖）" || fail "2 构建档位标识缺失或不一致"

# ---------------------------------------------------------------------------
# 3-5. 许可相关：无私钥、无卖方工具、有公钥
# ---------------------------------------------------------------------------
echo
echo "== 3. 未打入 License 私钥 =="
private_keys="$(find "$PKG_DIR" -name 'private.key' 2>/dev/null)"
if [ -z "$private_keys" ]; then pass "3 包内无私钥"; else echo "$private_keys" | sed 's/^/  [WARN] /'; fail "3 包内含私钥"; fi

echo
echo "== 4. 未打入卖方授权工具 =="
license_tools="$(find "$PKG_DIR" \( -name 'apex-license-tools*' -o -path '*/scripts/license' -o -path '*/scripts/license/*' \) 2>/dev/null)"
if [ -z "$license_tools" ]; then pass "4 包内无授权签发工具"; else echo "$license_tools" | sed 's/^/  [WARN] /'; fail "4 包内含卖方授权工具"; fi

echo
echo "== 5. 公钥存在 =="
if [ -s "$PKG_DIR/config/license/public.key" ]; then pass "5 config/license/public.key 存在且非空"; else fail "5 缺少 config/license/public.key"; fi

# ---------------------------------------------------------------------------
# 6. 迁移双库版本集合一致（以仓库迁移目录为准）
# ---------------------------------------------------------------------------
echo
echo "== 6. 各业务域（含网关自有链）MySQL / PostgreSQL 迁移版本集合一致 =="
# 打印某一方言目录下的版本列表（每行一个）；只认 Flyway 命名 V<版本>__<描述>.sql
list_versions() {
  find "$1" -maxdepth 1 -type f -name 'V*__*.sql' 2>/dev/null | sed 's#.*/##' | sed -E 's/^(V[0-9.]+)__.*/\1/' | LC_ALL=C sort
}
check6_ok=1
for module in $MIGRATION_MODULES; do
  base="${ROOT_DIR}/${module}/src/main/resources/db/migration"
  name="$(basename "$module")"
  if [ ! -d "${base}/mysql" ] || [ ! -d "${base}/postgresql" ]; then
    echo "  [WARN] ${module} 缺少 mysql/ 或 postgresql/ 迁移目录"
    check6_ok=0
    continue
  fi
  mysql_list="$(list_versions "${base}/mysql")"
  pg_list="$(list_versions "${base}/postgresql")"
  if [ -z "$mysql_list" ] && [ -z "$pg_list" ]; then
    # 两侧都为空时字符串比较也相等，不能据此判通过
    echo "  [WARN] ${module} 双库迁移目录下均未找到 V<版本>__<描述>.sql 脚本，无法判定"
    check6_ok=0
    continue
  fi
  # 同一方言内版本号重复会让 Flyway 启动失败，比较集合前先暴露
  dup_mysql="$(printf '%s\n' "$mysql_list" | uniq -d | tr '\n' ' ')"
  dup_pg="$(printf '%s\n' "$pg_list" | uniq -d | tr '\n' ' ')"
  if [ -n "$dup_mysql" ] || [ -n "$dup_pg" ]; then
    echo "  [WARN] ${module} 同一方言内版本号重复：mysql=[${dup_mysql}] postgresql=[${dup_pg}]"
    check6_ok=0
    continue
  fi
  if [ "$mysql_list" != "$pg_list" ]; then
    echo "  [WARN] ${module} 双库版本集合不一致：mysql=[$(echo "$mysql_list" | tr '\n' ' ')] postgresql=[$(echo "$pg_list" | tr '\n' ' ')]"
    check6_ok=0
  else
    # 展示用：按数值逐段取最大版本号（字典序会把 V9 排在 V10 之后，也要让 V1.1 排在 V1 之后）
    latest="$(printf '%s\n' "$mysql_list" | sed 's/^V//' | LC_ALL=C sort -t . -k 1,1n -k 2,2n -k 3,3n | tail -1)"
    echo "  [OK]   ${name} $(printf '%s\n' "$mysql_list" | wc -l | tr -d ' ') 个版本配对，最新 V${latest}"
  fi
done
[ "$check6_ok" -eq 1 ] && pass "6 八个域（七个业务域 + 网关）迁移双库版本集合一致" || fail "6 迁移双库版本集合不一致、同一方言内重复或未找到脚本"

# ---------------------------------------------------------------------------
# 7. 关键文档与门面文件
# ---------------------------------------------------------------------------
echo
echo "== 7. 关键文档与门面文件 =="
missing_files=""
for rel in $REQUIRED_FILES; do
  [ -s "${PKG_DIR}/${rel}" ] || missing_files="${missing_files} ${rel}"
done
if [ -z "$missing_files" ]; then
  pass "7 $(echo "$REQUIRED_FILES" | wc -w | tr -d ' ') 个关键文档与门面文件齐全"
else
  for rel in $missing_files; do echo "  [WARN] 缺失或为空：${rel}"; done
  fail "7 关键文档缺失"
fi

# ---------------------------------------------------------------------------
# 8. SHA-256 校验文件
# ---------------------------------------------------------------------------
echo
echo "== 8. SHA-256 校验文件 =="
check8_ok=1
if [ ! -f "$ZIP_PATH" ]; then
  echo "  [WARN] 未找到压缩包 ${ZIP_PATH}（仅校验目录时无法核对校验和）"
  check8_ok=0
elif [ ! -f "${ZIP_PATH}.sha256" ]; then
  echo "  [WARN] 缺少校验文件 ${ZIP_PATH}.sha256"
  check8_ok=0
else
  if command -v shasum >/dev/null 2>&1; then
    computed="$(shasum -a 256 "$ZIP_PATH" | awk '{print $1}')"
  elif command -v sha256sum >/dev/null 2>&1; then
    computed="$(sha256sum "$ZIP_PATH" | awk '{print $1}')"
  else
    echo "  [WARN] 未找到 shasum / sha256sum，无法重算校验和"
    computed=""
    check8_ok=0
  fi
  if [ -n "$computed" ]; then
    recorded="$(awk '{print $1}' "${ZIP_PATH}.sha256")"
    if [ "$computed" = "$recorded" ]; then
      pass "8 校验文件存在且与重算结果一致"
    else
      echo "  [WARN] 校验和不一致：记录 ${recorded}，重算 ${computed}"
      check8_ok=0
    fi
  fi
fi
[ "$check8_ok" -eq 1 ] || fail "8 SHA-256 校验未通过"

# ---------------------------------------------------------------------------
# 9. 构建残渣
# ---------------------------------------------------------------------------
echo
echo "== 9. 无构建残渣 =="
residue="$(find "$PKG_DIR" \( -name 'consumer-*.pom' -o -name 'resume.properties' -o -name 'failsafe-summary.xml' \) 2>/dev/null)"
if [ -z "$residue" ]; then pass "9 包内无构建残渣"; else echo "$residue" | sed 's/^/  [WARN] /'; fail "9 包内含构建残渣"; fi

# ---------------------------------------------------------------------------
# 10. 真实凭据文件
# ---------------------------------------------------------------------------
echo
echo "== 10. 无真实凭据文件 =="
# *.example 模板与公钥是交付所需，排除；其余 .env*、*.env（如 config/office-platforms.env）、
# 密钥、SSH 私钥、证书与 license 文件一律不允许出现
secrets="$(find "$PKG_DIR" \( -name '.env' -o -name '.env.*' -o -name '*.env' -o -name '*.env.*' \
  -o -name '*.key' -o -name '*.pem' -o -name '*.p12' -o -name '*.jks' -o -name '*.keystore' -o -name '*.lic' \
  -o -name '*.crt' -o -name '*.cer' -o -name '*.der' -o -name '*.ppk' \
  -o -name 'id_rsa*' -o -name 'id_ed25519*' -o -name 'id_ecdsa*' -o -name 'id_dsa*' \) \
  -not -name '*.example' -not -name 'public.key' 2>/dev/null)"
if [ -z "$secrets" ]; then pass "10 包内无 .env、*.env、私钥、证书与 license 文件"; else echo "$secrets" | sed 's/^/  [WARN] /'; fail "10 包内含疑似凭据文件"; fi

# ---------------------------------------------------------------------------
# 汇总
# ---------------------------------------------------------------------------
echo
echo "  校验 10 项：通过 $((DONE - FAIL))，未通过 ${FAIL}"
if [ "$FAIL" -eq 0 ]; then
  echo "✅ 交付包完整性校验通过（10/10）"
  exit 0
fi
echo "⚠️  发现 ${FAIL} 项问题"
[ "$STRICT" -eq 1 ] && exit 1
exit 0

#!/usr/bin/env bash
# 用途：目录规范化自检（2026-11-16 新增；2026-12-26 升级为 AI 项目目录规范 v2）。
# 用法：bash scripts/governance/check-doc-layout.sh [参数]；退出码：0 成功，非 0 失败。
# 作者：Apex Team
# 目录规范化自检（2026-11-16 新增；2026-12-26 升级为 AI 项目目录规范 v2）
# 断言：
#   1) docs/ 下每个一级目录都有 README.md，且 README 登记同层全部 .md
#   2) docs/README.md 的「目录总览」表覆盖全部一级目录
#   3) 仓库根目录不允许散落业务 Markdown（白名单之外一律报缺）
#   4) docs/ 一级目录与白名单一致（新增目录必须同步登记本脚本与总览表）
#   5) docs/diagrams/ 根目录不得平铺 *.svg/*.mmd，子目录须在白名单内
#   6) scripts/ 一级分组在白名单内且均有 README，二级子目录有 README（工具/归档目录除外）
# 只读扫描，不改文件；默认警告，--strict 有问题 exit 1
set -uo pipefail
cd "$(dirname "$0")/../.." || exit 2

STRICT=0
[ "${1:-}" = "--strict" ] && STRICT=1
FAIL=0
warn() { echo "  [WARN] $*"; FAIL=$((FAIL + 1)); }
pass() { echo "  [OK]   $*"; }

# 允许出现在 docs/ 一级的目录（AI 项目目录规范 v2；新增必须同步这两处）
EXPECTED="00-getting-started 01-guides 02-architecture 03-api 04-development 05-operations 06-testing 07-commercial 08-project-management archive diagrams notes plans records reference reviews specs tasks"

# docs/diagrams 允许的子目录
DIAGRAM_DIRS="architecture deployment flow sequence er uml state module attachments _templates _icon_sources"

# scripts 允许的一级分组
SCRIPT_GROUPS="archive build ci data deploy dev governance lib ops performance release test utils"
# scripts 二级目录中允许无 README 的工具/归档目录
SCRIPT_SUBDIR_SKIP="archive results jmeter examples check format openapi podman service monitoring source-archive __tests__ __pycache__"

echo "== 1. docs 一级目录都有 README 且登记同层全部 .md =="
missing_readme=""
missing_index=""
for d in $(ls -d docs/*/ 2>/dev/null | xargs -n1 basename | sort); do
  if [ ! -f "docs/$d/README.md" ]; then missing_readme="$missing_readme $d"; continue; fi
  for f in docs/"$d"/*.md; do
    [ -f "$f" ] || continue
    b="$(basename "$f")"
    [ "$b" = "README.md" ] && continue
    grep -qF "$b" "docs/$d/README.md" || missing_index="$missing_index $d/$b"
  done
done
if [ -z "$missing_readme" ]; then pass "全部一级目录有 README"; else warn "缺 README：$missing_readme"; fi
if [ -z "$missing_index" ]; then pass "各一级目录 README 已登记同层全部 .md"; else warn "README 未登记同层文档：$missing_index"; fi

echo "== 2. 未登记的一级目录 =="
unexpected=""
for d in $(ls -d docs/*/ 2>/dev/null | xargs -n1 basename | sort); do
  case " $EXPECTED " in *" $d "*) : ;; *) unexpected="$unexpected $d" ;; esac
done
if [ -z "$unexpected" ]; then pass "一级目录与登记表一致（$(echo $EXPECTED | wc -w | tr -d ' ') 个）"; else warn "未登记目录：$unexpected（请同步 docs/README.md 总览与本文 EXPECTED）"; fi

echo "== 3. 目录总览表覆盖 =="
noindex=""
for d in $(ls -d docs/*/ 2>/dev/null | xargs -n1 basename | sort); do
  pat=$(printf '`%s/`' "$d")
  grep -qF "$pat" docs/README.md || noindex="$noindex $d"
done
if [ -z "$noindex" ]; then pass "docs/README.md 总览已覆盖全部一级目录"; else warn "总览未覆盖：$noindex"; fi

echo "== 4. 根目录无散落业务 Markdown =="
# 白名单：仓库门面与许可类文档
ROOT_ALLOW="AGENTS.md CHANGELOG.md CODE_OF_CONDUCT.md CONTRIBUTING.md LICENSE.md LICENSE-COMMERCIAL.md MEMORY-CARD.md README.md SECURITY.md aggregation-optimization-plan.md architecture-review-report.md"
stray=""
for f in *.md; do
  [ -f "$f" ] || continue
  case " $ROOT_ALLOW " in *" $f "*) : ;; *) stray="$stray $f" ;; esac
done
if [ -z "$stray" ]; then pass "根目录仅保留门面文档与既有指针文件"; else warn "根目录散落业务文档：$stray（请迁入 docs/ 对应目录）"; fi

echo "== 5. docs/diagrams 类型子目录规范 =="
flat=""
for f in docs/diagrams/*.svg docs/diagrams/*.mmd; do
  [ -f "$f" ] && flat="$flat $(basename "$f")"
done
if [ -z "$flat" ]; then pass "docs/diagrams 根目录无平铺图表"; else warn "docs/diagrams 根目录存在平铺图表：$flat（请迁入类型子目录）"; fi
bad_diag=""
for d in $(ls -d docs/diagrams/*/ 2>/dev/null | xargs -n1 basename | sort); do
  case " $DIAGRAM_DIRS " in *" $d "*) : ;; *) bad_diag="$bad_diag $d" ;; esac
done
if [ -z "$bad_diag" ]; then pass "docs/diagrams 子目录与白名单一致"; else warn "docs/diagrams 未登记子目录：$bad_diag"; fi

echo "== 6. scripts 分组与 README 规范 =="
bad_group=""
no_readme=""
for d in $(ls -d scripts/*/ 2>/dev/null | xargs -n1 basename | sort); do
  case " $SCRIPT_GROUPS " in *" $d "*) : ;; *) bad_group="$bad_group $d" ;; esac
  [ -f "scripts/$d/README.md" ] || no_readme="$no_readme $d"
done
if [ -z "$bad_group" ]; then pass "scripts 一级分组与白名单一致（$(echo $SCRIPT_GROUPS | wc -w | tr -d ' ') 组）"; else warn "scripts 未登记分组：$bad_group"; fi
if [ -z "$no_readme" ]; then pass "scripts 各一级分组均有 README"; else warn "scripts 分组缺 README：$no_readme"; fi
sub_no_readme=""
for d in $(find scripts -mindepth 2 -maxdepth 2 -type d 2>/dev/null | sort); do
  case "$d" in scripts/archive/*) continue ;; esac
  b="$(basename "$d")"
  case " $SCRIPT_SUBDIR_SKIP " in *" $b "*) continue ;; esac

  [ -f "$d/README.md" ] || sub_no_readme="$sub_no_readme ${d#scripts/}"
done
if [ -z "$sub_no_readme" ]; then pass "scripts 二级分组均有 README"; else warn "scripts 二级分组缺 README：$sub_no_readme"; fi

echo
if [ "$FAIL" -eq 0 ]; then echo "  目录结构自检通过（0 项）"; exit 0; fi
echo "  发现 ${FAIL} 项"
[ "$STRICT" -eq 1 ] && exit 1
exit 0

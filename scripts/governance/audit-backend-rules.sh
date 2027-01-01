#!/usr/bin/env bash
# 用途：后端编码红线扫描（apex-scaffold）。
# 作者：Apex Team
# 后端编码红线扫描（apex-scaffold）
# 用法：bash scripts/governance/audit-backend-rules.sh [--strict]
# 仅报告，不改代码。--strict 时有命中则退出码 1。
set -u

STRICT=0
[ "${1:-}" = "--strict" ] && STRICT=1
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT"

# 只统计"真正生效的注解"，排除 Javadoc/注释中的同名字样
ANNO() { grep -rlE --include="*.java" "$1" . 2>/dev/null | grep -v "/target/" | sort -u; }

HITS=0
hit() { HITS=$((HITS + 1)); printf '  [HIT]  %s\n' "$1"; }
ok() { printf '  [OK]   %s\n' "$1"; }

echo "== 1. @Autowired（红线：必须构造器注入） =="
R=$(ANNO "^[[:space:]]*@(org\.springframework\.beans\.factory\.annotation\.)?Autowired")
if [ -n "$R" ]; then hit "@Autowired 命中文件：$(echo "$R" | tr '\n' ' ')"; else ok "无 @Autowired"; fi

echo "== 1b. 字段级 @Value（红线：配置注入亦须走构造器/参数，含全限定注解） =="
R=$(find . -name '*.java' -not -path '*/target/*' -not -path '*/src/test/*' -print0 | xargs -0 awk '
/^[[:space:]]*@(org\.springframework\.beans\.factory\.annotation\.)?Value\(/ {
  if ($0 ~ /\)[[:space:]]*(private|protected|public)[[:space:]]/) { print FILENAME ":" FNR ":" $0; pending=""; next }
  pending = FILENAME ":" FNR ":" $0
  next
}
pending != "" {
  if ($0 ~ /^[[:space:]]*$/) next
  if ($0 ~ /^[[:space:]]*@/) next
  if ($0 ~ /^[[:space:]]*(private|protected|public)[[:space:]]/ && $0 !~ /\(/) { print pending; print FILENAME ":" FNR ":" $0 }
  pending = ""
}
' 2>/dev/null)
if [ -n "$R" ]; then hit "@Value 字段注入：$(echo "$R" | tr '\n' ' ')"; else ok "无字段级 @Value"; fi

echo "== 1c. 生产代码 .block()（红线：仅允许白名单登记的后台/启动/消费/同步边界） =="
BLOCK_ALLOW="scripts/governance/block-allowlist.txt"
if [ ! -f "$BLOCK_ALLOW" ]; then
  hit "缺少白名单文件 $BLOCK_ALLOW"
else
  BLOCK_CUR=$(find . -name '*.java' -not -path '*/target/*' -not -path '*/src/test/*' -print0 \
    | xargs -0 grep -nE '\.block\(' 2>/dev/null \
    | grep -vE ':[0-9]+:[[:space:]]*(\*|//)' \
    | sed -E 's|^\./||' | awk -F: '{print $1}' | sort | uniq -c \
    | awk '{print $1 "|" $2}')
  BLOCK_BAD=""
  while IFS='|' read -r cnt file; do
    [ -z "$file" ] && continue
    allowed=$(awk -F'|' -v f="$file" '!/^[[:space:]]*#/ && NF>=2 && $1==f {print $2}' "$BLOCK_ALLOW" | head -1)
    if [ -z "$allowed" ]; then
      BLOCK_BAD="${BLOCK_BAD}${file}(${cnt}处未登记) "
    elif [ "$cnt" -gt "$allowed" ]; then
      BLOCK_BAD="${BLOCK_BAD}${file}(${cnt}处，白名单上限 ${allowed}) "
    fi
  done <<< "$BLOCK_CUR"
  if [ -n "$BLOCK_BAD" ]; then
    hit "未登记/超量的 .block()：${BLOCK_BAD}"
  else
    ok "生产代码 .block() 均已在 block-allowlist.txt 登记或为 0（未放宽请求链）"
  fi
fi

echo "== 1d. 生产代码 Schedulers.boundedElastic()（红线：必须使用 BlockingIoSchedulers 专用池） =="
BE=$(find . -name '*.java' -not -path '*/target/*' -not -path '*/src/test/*' -print0 \
  | xargs -0 grep -nE 'Schedulers[[:space:]]*\.[[:space:]]*boundedElastic[[:space:]]*\(' 2>/dev/null \
  | grep -vE ':[0-9]+:[[:space:]]*(\*|//|/\*)' \
  | sed -E 's|^\./||' | cut -d: -f1 | sort -u)
if [ -n "$BE" ]; then
  hit "生产代码直接调用 Schedulers.boundedElastic()：$(echo "$BE" | tr '\n' ' ')"
else
  ok "生产代码无 Schedulers.boundedElastic() 直接调用（统一走 BlockingIoSchedulers 专用池）"
fi

echo "== 2. @Controller / @RestController（红线：只允许 Handler + RouterFunction） =="
R=$(ANNO "^[[:space:]]*@RestController\(|^[[:space:]]*@Controller\(")
if [ -n "$R" ]; then
  hit "注解式控制器命中：$(echo "$R" | tr '\n' ' ')"
else
  ok "无注解式控制器（注：Javadoc/注释中的同名字样不计）"
fi

echo "== 3. @RestControllerAdvice（例外清单：BE-004 评估后再决定是否下沉 ErrorWebExceptionHandler） =="
R=$(grep -rlE --include="*.java" "^[[:space:]]*@RestControllerAdvice" . 2>/dev/null | grep -v "/target/")
echo "  命中：$(echo "${R:-无}" | tr '\n' ' ')"
echo "  说明：异常处理器不改变接口契约，属已登记例外，不阻断。"

echo "== 4. 对象转换（红线：MapStruct，禁 BeanUtils / 手写逐行拷贝） =="
R=$(ANNO "BeanUtils\.copyProperties")
if [ -n "$R" ]; then hit "BeanUtils 拷贝：$(echo "$R" | tr '\n' ' ')"; else ok "无 BeanUtils.copyProperties"; fi

echo "== 5. 日志（红线：@Slf4j，禁手动 LoggerFactory） =="
R_MAIN=$(grep -rlE --include="*.java" "^[[:space:]]*private[[:space:]]+static[[:space:]]+final[[:space:]]+Logger" . 2>/dev/null | grep -v "/target/" | grep -v "/test/")
R_TEST=$(grep -rl "LoggerFactory.getLogger" --include="*.java" . 2>/dev/null | grep -v "/target/" | grep "/test/")
R="$R_MAIN"
if [ -n "$R" ]; then hit "生产代码手动 Logger：$(echo "$R" | tr '\n' ' ')"; else ok "生产代码无手动 Logger"; fi
echo "  测试代码手动 Logger：$(echo "${R_TEST:-无}" | tr '\n' ' ')（测试可保留，不计入阻断）"

echo "== 6. Lombok 覆盖抽查（POJO 手写 getter/setter） =="
# 仅抽查 POJO 典型包（dto/vo/bo/entity/po）及 *DTO/*VO/*BO/*Entity/*PO/*Query 文件；
# 服务/处理器/仓储/工具等非 POJO 类不纳入，避免把正常 getter 误报为 POJO 违规。
# 豁免：@Data/@Getter/@Setter/@Builder/@Value、@ConfigurationProperties、record、enum、interface。
HAND=$(find . -path '*/src/main/java/*' -name '*.java' -not -path '*/target/*' -print0 \
  | xargs -0 grep -lE '^[[:space:]]*public[[:space:]]+[A-Za-z0-9_<>, ]+[[:space:]]+(get|set|is)[A-Z][A-Za-z0-9_]*[[:space:]]*\(' 2>/dev/null \
  | grep -E '/(dto|vo|bo|entity|po)/|(DTO|VO|BO|Entity|PO|Query)\.java$' \
  | grep -vE '/(Service|Handler|Controller|Repository|Mapper|Assembler|Converter|Config|Configuration|Exception|Filter|Aspect|Job|Task|Command|Event|Listener|Client|Adapter|Strategy|Provider|Context|Holder|Manager|Util|Parser|Validator|Builder|Factory|Resolver)\.java$' \
  | xargs grep -LE '@(Data|Getter|Setter|Builder|Value|ConfigurationProperties)|record |enum |interface ' 2>/dev/null | head -10)
if [ -n "$HAND" ]; then
  echo "  疑似 POJO 手写存取方法（抽样前 10）："
  echo "$HAND" | sed 's/^/    /'
  echo "  说明：不可变载体（record）、@ConfigurationProperties 与 Lombok 类已豁免，其余需人工确认，不阻断。"
else
  ok "未发现 POJO 手写 getter/setter 抽样命中（record/@ConfigurationProperties/Lombok 已豁免）"
fi

echo "== 7. 构建环境 =="
if [ -f .sdkmanrc ]; then ok ".sdkmanrc 存在（sdk env 固定 JDK/mvnd）"; else hit "缺少 .sdkmanrc"; fi
if grep -q "spring-boot-starter-webflux" pom.xml 2>/dev/null; then ok "根 POM 声明 WebFlux"; else hit "根 POM 未见 WebFlux 依赖"; fi
if grep -q "spring-boot-starter-web<" pom.xml 2>/dev/null; then hit "根 POM 存在 MVC starter，需评估与 WebFlux 冲突"; else ok "根 POM 无 MVC starter"; fi

echo
if [ "$HITS" -eq 0 ]; then
  echo "✅ 后端红线扫描无阻断项"
  exit 0
else
  echo "⚠️ 命中 ${HITS} 类阻断项（默认仅警告）"
  [ "$STRICT" -eq 1 ] && exit 1
  exit 0
fi

#!/bin/bash
# 用途：验证 audit-code-comments.py 对合规样例零误报并能识别主要注释违规。
# 用法：bash scripts/test/test-audit-code-comments.sh；退出码：0 通过，非 0 失败。
# 作者：Apex Team
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/../.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

mkdir -p "$TMP_DIR/src/main/java/demo" "$TMP_DIR/src/test/java/demo" "$TMP_DIR/scripts/demo"
cat > "$TMP_DIR/src/main/java/demo/GoodService.java" <<'JAVA'
package demo;

/**
 * 合规服务示例。
 *
 * @author Apex Team
 * @since 1.0.0
 */
public class GoodService {

    /**
     * 查询名称。
     *
     * @param id 业务主键
     * @return 名称
     */
    public String findName(String id) {
        return id;
    }

    /**
     * 删除记录，完成后发出完成信号。
     *
     * @param id 业务主键
     */
    public reactor.core.publisher.Mono<Void> delete(String id) {
        return reactor.core.publisher.Mono.empty();
    }

    /**
     * 模板示例，不应被识别为占位符。
     * <pre>{@code
     * ${author}
     * ${date}
     * }</pre>
     */
    public void templateExample() {
    }
}
JAVA

cat > "$TMP_DIR/src/main/java/demo/BadService.java" <<'JAVA'
package demo;

/**
 * Bad service without Chinese.
 *
 * @author Apex Team
 * @since 1.TOKEN_PARTS_COUNT.0
 */
public class BadService {

    /**
     * 删除记录。
     *
     * @param id 业务主键
     * @return 完成信号
     */
    public reactor.core.publisher.Mono<Void> delete(String id) {
        return reactor.core.publisher.Mono.empty();
    }

    /**
     * 查询名称。
     */
    public String findName(String id) {
        return id;
    }
}
JAVA

cat > "$TMP_DIR/src/test/java/demo/BadTest.java" <<'JAVA'
package demo;

class BadTest {
    // TODO(Apex Team): 实际实现
    // English comment without Chinese
    void test() {
    }
}
JAVA

cat > "$TMP_DIR/scripts/demo/good.sh" <<'SH'
#!/bin/bash
# 用途：验证脚本。
# 用法：bash scripts/demo/good.sh；退出码：0 成功，非 0 失败。
# 作者：Apex Team
set -euo pipefail
SH

cat > "$TMP_DIR/scripts/demo/bad.sh" <<'SH'
#!/bin/bash
set -euo pipefail
SH

set +e
python3 -B "$ROOT_DIR/scripts/dev/check/audit-code-comments.py" --scope all --root "$TMP_DIR" --no-report > "$TMP_DIR/out.txt" 2>&1
status=$?
set -e

if [[ $status -eq 0 ]]; then
    printf 'Expected audit to fail on bad fixtures\n' >&2
    cat "$TMP_DIR/out.txt" >&2
    exit 1
fi

for rule in invalid-since return-forbidden return-missing todo-format english-line-comment shell-header; do
    if ! grep -q "$rule" "$TMP_DIR/out.txt"; then
        printf 'Expected rule %s to be reported; output was:\n' "$rule" >&2
        cat "$TMP_DIR/out.txt" >&2
        exit 1
    fi
done

if grep -q 'GoodService.java' "$TMP_DIR/out.txt"; then
    printf 'GoodService.java should not be reported\n' >&2
    cat "$TMP_DIR/out.txt" >&2
    exit 1
fi

if grep -q 'good.sh' "$TMP_DIR/out.txt"; then
    printf 'good.sh should not be reported\n' >&2
    cat "$TMP_DIR/out.txt" >&2
    exit 1
fi

printf 'PASS: audit-code-comments identifies violations and keeps compliant samples clean\n'

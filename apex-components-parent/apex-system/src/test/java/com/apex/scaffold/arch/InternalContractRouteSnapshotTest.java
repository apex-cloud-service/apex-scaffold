package com.apex.scaffold.arch;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 跨域内部路由清单快照测试（BE-124 W1）。
 *
 * <p>扫描各业务组件库与只读聚合服务协议层的 {@code *Router.java} 源文件，提取
 * {@code /internal/v1/**} 路径字面量并与固定清单比对。任何新增、删除或改名的内部端点
 * 都必须显式更新本快照并同步跨域契约矩阵，防止内部契约无记录漂移。
 *
 * @author Apex Team
 * @since 1.3.1
 */
@DisplayName("跨域内部路由清单快照测试")
class InternalContractRouteSnapshotTest {

    /** 内部路径字面量提取正则。 */
    private static final Pattern INTERNAL_PATH = Pattern.compile("\"(/internal/v1/[^\"\\s]*)\"");

    /** 现行内部路由路径基线（2026-12-30 盘点，25 条）。 */
    private static final Set<String> EXPECTED = Set.of(
            "/internal/v1/file/stats",
            "/internal/v1/iot/devices/stats",
            "/internal/v1/iot/devices/{key}/commands",
            "/internal/v1/iot/mqtt/acl",
            "/internal/v1/iot/mqtt/auth",
            "/internal/v1/notify",
            "/internal/v1/office/messages/stats",
            "/internal/v1/office/todo",
            "/internal/v1/open-apps",
            "/internal/v1/open-apps/import",
            "/internal/v1/open-apps/{clientId}",
            "/internal/v1/open-apps/{clientId}/rate-limit-tier",
            "/internal/v1/open-apps/{clientId}/reset-secret",
            "/internal/v1/open-apps/{clientId}/status",
            "/internal/v1/org",
            "/internal/v1/org/users/resolve",
            "/internal/v1/overview",
            "/internal/v1/permissions/check",
            "/internal/v1/tenants/{code}/capabilities",
            "/internal/v1/tenants/{code}/status",
            "/internal/v1/tokens/revocations",
            "/internal/v1/tokens/validate",
            "/internal/v1/users/{accountId}/permissions",
            "/internal/v1/workflow/stats",
            "/internal/v1/workflow/todo/tasks");

    /**
     * 校验所有协议层 Router 中的内部路径与快照完全一致。
     *
     * @throws IOException 源码遍历失败
     */
    @Test
    @DisplayName("Router 中的 /internal/v1 路径集合与基线一致")
    void internalRouteLiteralsMatchSnapshot() throws IOException {
        Path repoRoot = repoRoot();
        Set<String> actual = new TreeSet<>();
        List<Path> sourceRoots = new ArrayList<>();
        for (Path groupRoot : new Path[] {
            repoRoot.resolve("apex-components-parent"),
            repoRoot.resolve("apex-services-bom"),
            repoRoot.resolve("apex-business-parent")
        }) {
            try (Stream<Path> dirs = Files.walk(groupRoot)) {
                sourceRoots.addAll(dirs.filter(p -> p.endsWith(Path.of("src", "main", "java"))
                                && !p.toString().contains("target"))
                        .toList());
            }
        }
        assertThat(sourceRoots).as("应至少发现业务组件库与聚合服务的 main 源码目录").isNotEmpty();
        for (Path sourceRoot : sourceRoots) {
            try (Stream<Path> files = Files.walk(sourceRoot)) {
                for (Path file : files.filter(p -> p.getFileName().toString().endsWith("Router.java"))
                        .toList()) {
                    Matcher matcher = INTERNAL_PATH.matcher(Files.readString(file, StandardCharsets.UTF_8));
                    while (matcher.find()) {
                        actual.add(matcher.group(1));
                    }
                }
            }
        }
        assertThat(actual)
                .as("内部路由变更须同步跨域契约矩阵 docs/specs/2026-12-30-cross-domain-contract-matrix.md")
                .containsExactlyInAnyOrderElementsOf(EXPECTED);
    }

    /**
     * 定位仓库根目录。
     *
     * @return 仓库根
     */
    private static Path repoRoot() {
        Path current = Paths.get("").toAbsolutePath();
        while (current != null && !Files.exists(current.resolve("AGENTS.md"))) {
            current = current.getParent();
        }
        assertThat(current).as("未找到仓库根（AGENTS.md）").isNotNull();
        return current;
    }
}

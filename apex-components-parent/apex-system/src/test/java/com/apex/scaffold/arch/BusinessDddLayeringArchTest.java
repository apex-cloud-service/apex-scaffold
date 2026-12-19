package com.apex.scaffold.arch;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 七个业务库的 DDD 四层依赖守卫。
 *
 * <p>ArchUnit 的 {@code LayeringArchTest} 只能扫描当前模块类路径，因此本测试沿用
 * {@link ContextBoundaryArchTest} 的源码扫描方式覆盖 system/auth/workflow/file/office/integration/knowledge，
 * 约束：Domain 不依赖 Application/Interfaces/Infrastructure 与持久化框架；Application 不依赖
 * Interfaces/Infrastructure（只读查询服务例外）；Infrastructure 不依赖 Interfaces。</p>
 *
 * <p>层归属按相对路径中的 {@code domain}/{@code application}/{@code infrastructure} 路径段判定，
 * 因此 integration 的子域结构（{@code connector/domain}、{@code device/infrastructure}）同样受约束，
 * 不会因顶层前缀不是 {@code domain/} 而被静默跳过。</p>
 *
 * <p>已登记例外：integration 连接器子域的出站适配（{@code connector/domain} 下四个 Connector）
 * 由 Domain 直接持有 {@code WebClient}，属既有架构；其余层仍禁止引用服务端 Web 栈。</p>
 *
 * @author Apex Team
 * @version 1.1.0
 * @since 1.0.0
 */
@DisplayName("业务库 DDD 分层守卫")
class BusinessDddLayeringArchTest {

    /** 业务上下文 → 源码根路径与基础包名。 */
    private static final String[][] CONTEXTS = {
        {"system", "apex-components-parent/apex-system/src/main/java", "com.apex.scaffold"},
        {"auth", "apex-components-parent/apex-auth/src/main/java", "com.apex.scaffold.auth"},
        {"workflow", "apex-components-parent/apex-workflow/src/main/java", "com.apex.scaffold.workflow"},
        {"file", "apex-components-parent/apex-file/src/main/java", "com.apex.scaffold.file"},
        {"office", "apex-components-parent/apex-office/src/main/java", "com.apex.scaffold.office"},
        {"integration", "apex-components-parent/apex-integration/src/main/java", "com.apex.scaffold.integration"},
        {"knowledge", "apex-business-parent/apex-knowledge/src/main/java", "com.apex.scaffold.knowledge"}
    };

    /** DDD 四层中的三个内层目录名。 */
    private static final String[] LAYER_SEGMENTS = {"domain", "application", "infrastructure"};

    /** 仅读查询/统计服务的受控例外后缀。 */
    private static final String[] READ_MODEL_SUFFIXES = {
        "QueryService", "StatisticsService", "StatsService", "LogService"
    };

    /** integration 连接器子域的出站 Connector 例外前缀（仅四个 Connector 所在目录）。 */
    private static final String CONNECTOR_DOMAIN_PREFIX = "connector/domain/connector/";

    /** 服务端 Web 栈禁止前缀（Domain 层）。 */
    private static final String[] SERVER_WEB_PREFIXES = {
        "org.springframework.web.bind.",
        "org.springframework.web.server.",
        "org.springframework.web.servlet.",
        "org.springframework.web.reactive.function.server."
    };

    /** 同步/响应式 HTTP 客户端前缀（Domain 层默认禁止，连接器子域例外）。 */
    private static final String WEB_CLIENT_PREFIX = "org.springframework.web.reactive.function.client.";

    /**
     * 七个业务库必须遵守四层依赖方向。
     *
     * @throws IOException 源码读取失败
     */
    @Test
    @DisplayName("Domain/Application/Infrastructure 依赖方向无越层")
    void businessLibrariesRespectDddLayering() throws IOException {
        Path repoRoot = repoRoot();
        List<String> violations = new ArrayList<>();
        Map<String, Set<String>> layersByContext = new HashMap<>();
        for (String[] context : CONTEXTS) {
            String name = context[0];
            String basePackage = context[2];
            Path sourceRoot = repoRoot.resolve(context[1]).resolve(basePackage.replace('.', '/'));
            assertThat(sourceRoot).as("业务库 %s 源码目录必须存在", name).isDirectory();
            int scanned = 0;
            try (Stream<Path> files = Files.walk(sourceRoot)) {
                for (Path file :
                        files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    String relative = sourceRoot.relativize(file).toString().replace('\\', '/');
                    scanned++;
                    String simpleName = file.getFileName().toString();
                    List<String> content = Files.readAllLines(file, StandardCharsets.UTF_8);
                    String layer = layerOf(relative);
                    if (!layer.isEmpty()) {
                        layersByContext
                                .computeIfAbsent(name, key -> new HashSet<>())
                                .add(layer);
                    }
                    if ("domain".equals(layer)) {
                        List<String> forbidden = new ArrayList<>(List.of(
                                basePackage + ".application.",
                                basePackage + ".interfaces.",
                                basePackage + ".infrastructure.",
                                "com.baomidou.",
                                "org.apache.ibatis.",
                                "org.springframework.jdbc."));
                        forbidden.addAll(List.of(SERVER_WEB_PREFIXES));
                        if (!relative.startsWith(CONNECTOR_DOMAIN_PREFIX)) {
                            forbidden.add(WEB_CLIENT_PREFIX);
                        }
                        checkImports(name, relative, content, violations, forbidden.toArray(String[]::new));
                    } else if ("application".equals(layer)) {
                        if (isReadModelException(simpleName)) {
                            continue;
                        }
                        checkImports(
                                name,
                                relative,
                                content,
                                violations,
                                basePackage + ".interfaces.",
                                basePackage + ".infrastructure.");
                    } else if ("infrastructure".equals(layer)) {
                        checkImports(name, relative, content, violations, basePackage + ".interfaces.");
                    }
                }
            }
            assertThat(scanned).as("业务库 %s 必须扫描到分层源码（防止路径前缀失配导致空断言）", name).isPositive();
        }
        assertThat(layersByContext.getOrDefault("integration", Set.of()))
                .as("integration 子域必须实际命中 domain/application/infrastructure 三层")
                .containsExactlyInAnyOrder("domain", "application", "infrastructure");
        assertThat(violations)
                .as("业务库依赖方向必须符合 DDD 四层约束；只读查询例外仅限 %s", String.join("/", READ_MODEL_SUFFIXES))
                .isEmpty();
    }

    /**
     * 从相对路径解析 DDD 层名（支持 integration 子域结构）。
     *
     * @param relative 相对源码根的路径
     * @return domain/application/infrastructure；未命中返回空串
     */
    private static String layerOf(String relative) {
        for (String segment : relative.split("/")) {
            for (String layer : LAYER_SEGMENTS) {
                if (layer.equals(segment)) {
                    return layer;
                }
            }
        }
        return "";
    }

    /**
     * 判断类名是否属于受控只读查询例外。
     *
     * @param simpleName 源文件名
     * @return 命中例外后缀时为 true
     */
    private static boolean isReadModelException(String simpleName) {
        String className = simpleName.endsWith(".java") ? simpleName.substring(0, simpleName.length() - 5) : simpleName;
        for (String suffix : READ_MODEL_SUFFIXES) {
            if (className.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 校验一组文件是否出现禁止的 import 前缀。
     *
     * @param context 上下文名称
     * @param relative 文件相对源码根路径
     * @param lines 文件内容行
     * @param violations 违规收集器
     * @param forbiddenPrefixes 禁止的导入前缀
     */
    private static void checkImports(
            String context, String relative, List<String> lines, List<String> violations, String... forbiddenPrefixes) {
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("import ")) {
                continue;
            }
            for (String prefix : forbiddenPrefixes) {
                if (trimmed.startsWith("import " + prefix)) {
                    violations.add(context + " : " + relative + " -> " + trimmed);
                    break;
                }
            }
        }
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

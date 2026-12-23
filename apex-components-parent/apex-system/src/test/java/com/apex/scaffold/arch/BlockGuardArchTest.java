package com.apex.scaffold.arch;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 架构守护测试：生产源码 {@code .block()} 仅允许登记在治理白名单内。
 *
 * <p>请求处理链（Router/Handler/WebFilter/事件循环）禁止 {@code .block()}；既有后台任务、
 * 启动钩子、消息消费线程、同步 API 边界与阻塞调度器内的 {@code .block()} 以
 * {@code scripts/governance/block-allowlist.txt} 为唯一登记处（AGENTS.md 第 0.5 节 B1）。
 * 未登记文件或单文件超出登记次数的 {@code .block()} 会快速失败，防止红线扩散。
 *
 * <h2>判据</h2>
 * <ul>
 *   <li>扫描两级嵌套布局下全部模块的 {@code src/main/java} Java 源文件。</li>
 *   <li>剥离注释与字符串字面量后匹配 {@code .block(}（允许带参数）。</li>
 *   <li>白名单行格式：{@code 相对路径|允许次数|类别|理由}，{@code #} 开头为注释。</li>
 *   <li>未登记文件、或单文件实际次数大于登记上限，均判为违规。</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.3.2
 * @since 1.3.2
 */
class BlockGuardArchTest {

    /** 生产源码相对路径。 */
    private static final String SRC_MAIN_JAVA = "src/main/java";

    /** 治理白名单相对仓库根路径。 */
    private static final String ALLOW_LIST = "scripts/governance/block-allowlist.txt";

    /** 单文件生产源码中 {@code .block(} 出现次数统计。 */
    private static final String BLOCK_CALL = ".block(";

    /**
     * 断言生产代码中的 {@code .block()} 均在白名单登记范围内。
     *
     * @throws IOException 读取源码或白名单失败时直接失败，避免守护静默跳过
     */
    @Test
    @DisplayName("生产代码 .block() 仅允许登记在 block-allowlist.txt 的后台/启动/消费/同步边界")
    void blockCallsMustBeAllowlisted() throws IOException {
        Path repoRoot = locateRepoRoot();
        Map<String, Integer> allowlist = loadAllowlist(repoRoot.resolve(ALLOW_LIST));
        assertTrue(allowlist.size() >= 15, "白名单条目数量异常，重新检查扫描范围");

        List<String> moduleDirs = listModuleDirs(repoRoot);
        assertTrue(moduleDirs.size() > 20, "模块目录数量异常，重新检查扫描范围");

        List<String> violations = new ArrayList<>();
        int scannedMainModules = 0;
        for (String module : moduleDirs) {
            Path mainSrc = repoRoot.resolve(module).resolve(SRC_MAIN_JAVA);
            if (Files.isDirectory(mainSrc)) {
                scannedMainModules++;
                scanDirectory(mainSrc, repoRoot, allowlist, violations);
            }
        }
        assertTrue(scannedMainModules > 15, "生产源码实际扫描模块数少于预期，守护范围可能失效");
        assertTrue(violations.isEmpty(), () -> buildViolationMessage(violations));
    }

    /**
     * 递归扫描单个源码目录并校验每个文件的 {@code .block()} 次数。
     *
     * @param srcDir     源码根目录
     * @param repoRoot   仓库根目录
     * @param allowlist  白名单（相对路径 -> 允许次数）
     * @param violations 违规收集器
     * @throws IOException 遍历失败时抛出
     */
    private static void scanDirectory(
            Path srcDir, Path repoRoot, Map<String, Integer> allowlist, List<String> violations) throws IOException {
        Files.walkFileTree(srcDir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (file.toString().endsWith(".java")) {
                    scanJavaFile(file, repoRoot, allowlist, violations);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /**
     * 扫描单个 Java 源文件，统计剥离注释与字符串后的 {@code .block()} 次数。
     *
     * @param file       源文件
     * @param repoRoot   仓库根目录
     * @param allowlist  白名单（相对路径 -> 允许次数）
     * @param violations 违规收集器
     */
    private static void scanJavaFile(
            Path file, Path repoRoot, Map<String, Integer> allowlist, List<String> violations) {
        try {
            String content = Files.readString(file);
            String stripped = NoAutowiredArchTest.stripCommentsAndStrings(content);
            int count = 0;
            for (String line : stripped.split("\\R", -1)) {
                int from = 0;
                while (true) {
                    int idx = line.indexOf(BLOCK_CALL, from);
                    if (idx < 0) {
                        break;
                    }
                    count++;
                    from = idx + BLOCK_CALL.length();
                }
            }
            if (count == 0) {
                return;
            }
            String relativePath = repoRoot.relativize(file).toString().replace('\\', '/');
            Integer allowed = allowlist.get(relativePath);
            if (allowed == null) {
                violations.add(relativePath + " 未登记 " + count + " 处 .block()");
            } else if (count > allowed) {
                violations.add(relativePath + " 实际 " + count + " 处，白名单上限 " + allowed + " 处");
            }
        } catch (IOException ignored) {
            // 单个文件读取失败不中断整体扫描
        }
    }

    /**
     * 加载 {@code block-allowlist.txt}，返回相对路径到允许次数的映射。
     *
     * @param allowListFile 白名单文件
     * @return 白名单映射
     * @throws IOException 读取失败时抛出
     */
    private static Map<String, Integer> loadAllowlist(Path allowListFile) throws IOException {
        Map<String, Integer> allowlist = new HashMap<>();
        for (String raw : Files.readAllLines(allowListFile)) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\\|");
            assertTrue(parts.length >= 4, "白名单行应为 路径|次数|类别|理由：" + line);
            allowlist.put(parts[0].trim(), Integer.parseInt(parts[1].trim()));
        }
        return allowlist;
    }

    /** 定位仓库根目录（以仓库根独有的 AGENTS.md 为标记）。 */
    private static Path locateRepoRoot() {
        Path repoRoot =
                Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize();
        while (repoRoot != null && !Files.exists(repoRoot.resolve("AGENTS.md"))) {
            repoRoot = repoRoot.getParent();
        }
        assertTrue(repoRoot != null, "必须定位到仓库根目录（AGENTS.md 标记），防止源码守护静默跳过");
        return repoRoot;
    }

    /** 列出两级嵌套布局下的模块目录（<分组父>/apex-*）。 */
    private static List<String> listModuleDirs(Path repoRoot) throws IOException {
        List<String> moduleDirs = new ArrayList<>();
        try (Stream<Path> groups = Files.list(repoRoot)) {
            List<Path> groupDirs = groups.filter(Files::isDirectory)
                    .filter(path -> path.getFileName().toString().startsWith("apex-"))
                    .sorted()
                    .toList();
            for (Path group : groupDirs) {
                try (Stream<Path> modules = Files.list(group)) {
                    modules.filter(Files::isDirectory)
                            .filter(path -> path.getFileName().toString().startsWith("apex-"))
                            .sorted()
                            .forEach(module -> moduleDirs.add(group.getFileName()
                                    .resolve(module.getFileName())
                                    .toString()));
                }
            }
        }
        return moduleDirs;
    }

    /**
     * 构造断言失败信息。
     *
     * @param violations 违规列表
     * @return 多行文本
     */
    private static String buildViolationMessage(List<String> violations) {
        StringBuilder sb = new StringBuilder();
        sb.append("发现 ")
                .append(violations.size())
                .append(" 个文件存在未登记或超量的 .block()，请改为响应式组合或显式调度到 BlockingIoSchedulers；")
                .append("确属后台/启动/消费/同步边界的，在 scripts/governance/block-allowlist.txt 登记理由：")
                .append(System.lineSeparator());
        for (String violation : violations) {
            sb.append("  - ").append(violation).append(System.lineSeparator());
        }
        return sb.toString();
    }
}

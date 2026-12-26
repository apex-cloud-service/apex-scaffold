package com.apex.scaffold.generator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;

/**
 * 代码生成器命令行入口。
 *
 * <p>支持两种输入模式：</p>
 * <ul>
 *   <li>表结构定义模式（{@code -i}）：读取 JSON 表结构定义文件，按指定迁移版本号
 *       生成 DDD 五层代码到输出目录，供 {@code scripts/dev/codegen/generate.sh} 调用；</li>
 *   <li>低代码导出包模式（{@code --from-lowcode}）：读取低代码导出包 JSON，为每个数据模型
 *       在 {@code <outputDir>/<modelCode>/} 下生成双库迁移与 DDD 分层骨架，可选生成前端页面。
 *       当 {@code -i} 文件顶层包含 {@code models} 数组时也会自动识别为低代码导出包。</li>
 * </ul>
 *
 * <h2>使用示例</h2>
 * <pre>{@code
 * java com.apex.scaffold.generator.GeneratorCli -i definition.json -o ./generated -v 3
 * java com.apex.scaffold.generator.GeneratorCli -i definition.json -o ./generated -f /path/to/apex-admin-web
 * java com.apex.scaffold.generator.GeneratorCli --from-lowcode package.json -o ./generated -v 2 --write
 * }</pre>
 *
 * <ul>
 *   <li>{@code -i} 表结构定义 JSON 文件路径（与 {@code --from-lowcode} 互斥且二选一必填）</li>
 *   <li>{@code --from-lowcode} 低代码导出包 JSON 文件路径（与 {@code -i} 互斥且二选一必填）</li>
 *   <li>{@code -o} 后端输出根目录（缺省 {@code ./generated}）</li>
 *   <li>{@code -v} 迁移脚本基础版本号（缺省 2；低代码多模型依次递增）</li>
 *   <li>{@code -f} 前端工程根目录（指定后同时生成 Vue3 管理页面，缺省不生成）</li>
 *   <li>{@code --write} 落盘；{@code --dry-run} 仅输出文件清单（缺省 dry-run）</li>
 * </ul>
 *
 * @author Apex Team
 * @version 1.2.0
 * @since 1.0.0
 * @see CodeGenerator
 * @see LowCodePackageGenerator
 * @see TableDefinition
 */
@Slf4j
@lombok.NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class GeneratorCli {

    /**
     * 命令行参数容器，供参数分派 Lambda 变更。
     */
    static final class Args {

        /**
         * 表结构定义 JSON 文件路径（{@code -i}）。
         */
        String inputFile;

        /**
         * 低代码导出包 JSON 文件路径（{@code --from-lowcode}）。
         */
        String lowCodeFile;

        /**
         * 后端输出根目录（{@code -o}）。
         */
        String outputDir = "./generated";

        /**
         * 前端工程根目录（{@code -f}）。
         */
        String frontendDir;

        /**
         * 迁移脚本基础版本号（{@code -v}）。
         */
        int migrationVersion = 2;

        /**
         * 是否落盘（{@code --write} 为 true，缺省 dry-run）。
         */
        boolean write;
    }

    /**
     * 命令行入口。
     *
     * <p>参数通过 {@link Map} 分发表按选项名定位，{@link #parseArgs(String[])} 完成收集
     * 后交给 {@link #run(Args)} 执行生成。默认 dry-run（只渲染不写文件），
     * 显式传 {@code --write} 才落盘。</p>
     *
     * @param args 命令行参数（{@code -i} / {@code --from-lowcode} / {@code -o} / {@code -v} / {@code -f} /
     *     {@code --write} / {@code --dry-run}）
     */
    public static void main(String[] args) {
        Args parsed;
        try {
            parsed = parseArgs(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            printUsage();
            System.exit(2);
            return;
        }
        if (parsed.inputFile == null && parsed.lowCodeFile == null) {
            printUsage();
            System.exit(2);
            return;
        }
        try {
            run(parsed);
        } catch (Exception e) {
            System.err.println("代码生成失败: " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * 解析命令行参数为 {@link Args} 容器。
     *
     * <p>{@code -i/--from-lowcode/-o/-v/-f} 按名称分派到对应的赋值 Lambda，
     * {@code --write} 开启落盘、{@code --dry-run} 显式声明不落盘（缺省即不落盘）。
     * 未知参数、缺少选项值或同时指定 {@code -i} 与 {@code --from-lowcode} 时抛出
     * {@link IllegalArgumentException}，由 {@link #main(String[])} 打印用法并以退出码 2 结束。</p>
     *
     * @param args 命令行参数
     * @return 解析后的参数容器；未提供 {@code -i} / {@code --from-lowcode} 时对应字段为 {@code null}
     * @throws IllegalArgumentException 当参数非法时抛出
     */
    static Args parseArgs(String[] args) {
        Args parsed = new Args();
        Map<String, Consumer<String>> dispatcher = new LinkedHashMap<>();
        dispatcher.put("-i", value -> parsed.inputFile = value);
        dispatcher.put("--from-lowcode", value -> parsed.lowCodeFile = value);
        dispatcher.put("-o", value -> parsed.outputDir = value);
        dispatcher.put("-f", value -> parsed.frontendDir = value);
        dispatcher.put("-v", value -> parsed.migrationVersion = Integer.parseInt(value));
        dispatcher.put("--write", value -> parsed.write = true);
        dispatcher.put("--dry-run", value -> parsed.write = false);

        for (int i = 0; i < args.length; i++) {
            String argument = args[i];
            if ("--write".equals(argument) || "--dry-run".equals(argument)) {
                dispatcher.get(argument).accept(null);
                continue;
            }
            Consumer<String> setter = dispatcher.get(argument);
            if (setter != null) {
                if (i + 1 >= args.length) {
                    throw new IllegalArgumentException("缺少参数值: " + argument);
                }
                setter.accept(args[++i]);
            } else {
                throw new IllegalArgumentException("未知参数: " + argument);
            }
        }
        if (parsed.inputFile != null && parsed.lowCodeFile != null) {
            throw new IllegalArgumentException("参数 -i 与 --from-lowcode 不能同时指定");
        }
        return parsed;
    }

    /**
     * 依据解析后的参数执行代码生成。
     *
     * @param parsed 已解析的命令行参数
     * @throws Exception 读取定义、生成代码或校验失败
     */
    static void run(Args parsed) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        if (parsed.lowCodeFile != null) {
            LowCodePackage lowCodePackage =
                    mapper.readValue(Files.readAllBytes(Paths.get(parsed.lowCodeFile)), LowCodePackage.class);
            runLowCode(lowCodePackage, parsed);
            return;
        }
        byte[] content = Files.readAllBytes(Paths.get(parsed.inputFile));
        JsonNode root = mapper.readTree(content);
        if (isLowCodePackage(root)) {
            runLowCode(mapper.treeToValue(root, LowCodePackage.class), parsed);
            return;
        }
        TableDefinition definition = mapper.readValue(content, TableDefinition.class);
        if (definition.getEntityName() == null || definition.getEntityName().isBlank()) {
            throw new IllegalArgumentException("entityName 不能为空");
        }
        validateFields(definition);

        CodeGenerator generator = new CodeGenerator();
        Path outputRoot = Paths.get(parsed.outputDir).toAbsolutePath().normalize();
        var files = generator.generate(definition, outputRoot, parsed.migrationVersion, parsed.write);

        String mode = parsed.write ? "" : "（dry-run：未写文件）";
        System.out.println("=== 后端代码生成" + mode + "，共 " + files.size() + " 个文件 ===");
        files.forEach(file -> System.out.println("  " + file));
        System.out.println("输出目录: " + outputRoot);

        // 可选：同时生成 Vue3 管理前端页面
        if (parsed.frontendDir != null && !parsed.frontendDir.isBlank()) {
            Path frontendRoot = Paths.get(parsed.frontendDir).toAbsolutePath().normalize();
            var frontendFiles = generator.generateFrontend(definition, frontendRoot, parsed.write);
            System.out.println("=== 前端代码生成" + mode + "，共 " + frontendFiles.size() + " 个文件 ===");
            frontendFiles.forEach(file -> System.out.println("  " + file));
            System.out.println("前端输出目录: " + frontendRoot);
        }
    }

    private static boolean isLowCodePackage(JsonNode root) {
        return root != null
                && root.isObject()
                && root.has("models")
                && root.get("models").isArray();
    }

    private static void runLowCode(LowCodePackage lowCodePackage, Args parsed) throws Exception {
        LowCodePackageGenerator generator = new LowCodePackageGenerator();
        Path outputRoot = Paths.get(parsed.outputDir).toAbsolutePath().normalize();
        Path frontendRoot = parsed.frontendDir != null && !parsed.frontendDir.isBlank()
                ? Paths.get(parsed.frontendDir).toAbsolutePath().normalize()
                : null;
        LowCodeGenerationResult result =
                generator.generate(lowCodePackage, outputRoot, parsed.migrationVersion, frontendRoot, parsed.write);

        String mode = parsed.write ? "" : "（dry-run：未写文件）";
        System.out.println(
                "=== 低代码后端代码生成" + mode + "，共 " + result.getBackendFiles().size() + " 个文件 ===");
        result.getBackendFiles().forEach(file -> System.out.println("  " + file));
        System.out.println("输出目录: " + outputRoot);
        if (frontendRoot != null) {
            System.out.println(
                    "=== 低代码前端代码生成" + mode + "，共 " + result.getFrontendFiles().size() + " 个文件 ===");
            result.getFrontendFiles().forEach(file -> System.out.println("  " + file));
            System.out.println("前端输出目录: " + frontendRoot);
        }
        if (parsed.write) {
            System.out.println("已写入: " + result.getWrittenFiles().size() + " 个文件，跳过冲突: "
                    + result.getConflicts().size() + " 个文件");
        }
        if (!result.getConflicts().isEmpty()) {
            System.out.println("=== 冲突文件（已存在，未覆盖），共 " + result.getConflicts().size() + " 个 ===");
            result.getConflicts().forEach(file -> System.out.println("  " + file));
        }
    }

    /**
     * 校验字段定义合法性。
     *
     * @param definition 表结构定义
     * @throws IllegalArgumentException 当字段非法时抛出
     */
    private static void validateFields(TableDefinition definition) {
        if (definition.getFields() == null || definition.getFields().isEmpty()) {
            throw new IllegalArgumentException("fields 不能为空，至少需要一个业务字段");
        }
        for (FieldDefinition field : definition.getFields()) {
            if (field.getName() == null || field.getName().isBlank()) {
                throw new IllegalArgumentException("字段名不能为空");
            }
            if (field.getType() == null || field.getType().isBlank()) {
                throw new IllegalArgumentException("字段 " + field.getName() + " 的 type 不能为空");
            }
        }
    }

    /**
     * 打印用法说明。
     */
    private static void printUsage() {
        System.out.println(
                "用法: GeneratorCli -i <definition.json> [-o <outputDir>] [-v <migrationVersion>] [-f <frontendDir>] [--write|--dry-run]");
        System.out.println(
                "      GeneratorCli --from-lowcode <lowcode-package.json> [-o <outputDir>] [-v <migrationVersion>] [-f <frontendDir>] [--write|--dry-run]");
    }
}

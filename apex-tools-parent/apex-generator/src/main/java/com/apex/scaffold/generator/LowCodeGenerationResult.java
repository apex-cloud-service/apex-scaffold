package com.apex.scaffold.generator;

import java.util.List;
import lombok.Getter;

/**
 * 低代码代码生成结果。
 *
 * <p>汇总计划生成的后端/前端文件清单、实际写入文件清单与冲突跳过清单。
 * 冲突文件指目标路径已存在、按「不覆盖已存在文件」策略跳过的文件。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Getter
public class LowCodeGenerationResult {

    /**
     * 后端计划文件相对路径列表（相对后端输出根目录，含模型编码子目录前缀）。
     */
    private final List<String> backendFiles;

    /**
     * 前端计划文件相对路径列表（相对前端工程根目录）。
     */
    private final List<String> frontendFiles;

    /**
     * 实际写入的文件相对路径列表（dry-run 时为空）。
     */
    private final List<String> writtenFiles;

    /**
     * 因目标文件已存在而跳过的冲突文件相对路径列表。
     */
    private final List<String> conflicts;

    /**
     * 构造生成结果。
     *
     * @param backendFiles 后端计划文件列表
     * @param frontendFiles 前端计划文件列表
     * @param writtenFiles 实际写入文件列表
     * @param conflicts 冲突跳过文件列表
     */
    public LowCodeGenerationResult(
            List<String> backendFiles, List<String> frontendFiles, List<String> writtenFiles, List<String> conflicts) {
        this.backendFiles = List.copyOf(backendFiles);
        this.frontendFiles = List.copyOf(frontendFiles);
        this.writtenFiles = List.copyOf(writtenFiles);
        this.conflicts = List.copyOf(conflicts);
    }
}

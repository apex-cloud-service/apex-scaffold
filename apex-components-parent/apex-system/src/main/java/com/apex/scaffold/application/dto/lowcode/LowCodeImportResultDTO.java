package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码 Schema 导入结果 DTO。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码 Schema 导入结果")
public class LowCodeImportResultDTO {

    @Schema(description = "新建表单数量", example = "1")
    private Integer formsCreated;

    @Schema(description = "覆盖更新表单数量", example = "0")
    private Integer formsUpdated;

    @Schema(description = "新建页面数量", example = "1")
    private Integer pagesCreated;

    @Schema(description = "覆盖更新页面数量", example = "0")
    private Integer pagesUpdated;

    @Schema(description = "冲突项说明（编码已存在且模式为 NEW 等）")
    private List<String> conflicts;

    @Schema(description = "告警信息")
    private List<String> warnings;
}

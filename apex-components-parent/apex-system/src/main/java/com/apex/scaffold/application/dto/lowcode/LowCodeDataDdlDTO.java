package com.apex.scaffold.application.dto.lowcode;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码数据模型 DDL 预览传输对象。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "低代码数据模型 DDL 预览")
public class LowCodeDataDdlDTO {

    /** MySQL DDL。 */
    @Schema(description = "MySQL 建表 DDL")
    private String mysql;

    /** PostgreSQL DDL。 */
    @Schema(description = "PostgreSQL 建表 DDL")
    private String postgresql;
}

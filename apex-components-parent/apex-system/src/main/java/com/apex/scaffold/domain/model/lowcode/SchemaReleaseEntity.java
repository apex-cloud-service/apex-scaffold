package com.apex.scaffold.domain.model.lowcode;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码发布快照领域实体。
 *
 * <p>对应 {@code lowcode_schema_release} 表：每次发布写入一条不可变快照，
 * 历史版本只读保留；回滚以历史快照生成新版本，不覆盖既有快照。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SchemaReleaseEntity {

    /** 主键 ID。 */
    private Long id;

    /** 租户标识。 */
    private String tenantId;

    /** Schema 类型：FORM / PAGE。 */
    private String schemaType;

    /** 表单或页面编码。 */
    private String schemaCode;

    /** 发布版本号（租户 + 类型 + 编码内递增）。 */
    private Integer releaseVersion;

    /** 发布时的 Schema JSON 快照。 */
    private String schemaJson;

    /** 发布时的元数据快照 JSON。 */
    private String metaJson;

    /** 快照状态：ACTIVE / INACTIVE / ROLLED_BACK。 */
    private String status;

    /** 发布人。 */
    private String publishedBy;

    /** 发布时间。 */
    private LocalDateTime publishedTime;

    /** 创建时间。 */
    private LocalDateTime createTime;
}

package com.apex.scaffold.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码发布快照持久化对象。
 *
 * <p>对应数据库表 {@code lowcode_schema_release}。快照记录只追加不修改业务字段，
 * 仅允许更新 {@code status} 完成 ACTIVE/INACTIVE 流转。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("lowcode_schema_release")
public class SchemaReleasePO {

    /** 主键 ID（雪花算法生成）。 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 租户标识。 */
    private String tenantId;

    /** Schema 类型：FORM / PAGE。 */
    private String schemaType;

    /** 表单或页面编码。 */
    private String schemaCode;

    /** 发布版本号。 */
    private Integer releaseVersion;

    /** Schema 快照。 */
    private String schemaJson;

    /** 元数据快照 JSON。 */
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

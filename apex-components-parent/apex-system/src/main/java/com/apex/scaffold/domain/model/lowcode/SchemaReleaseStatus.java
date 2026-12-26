package com.apex.scaffold.domain.model.lowcode;

/**
 * 低代码发布快照状态。
 *
 * <p>同一 {@code (tenantId, schemaType, schemaCode)} 至多存在一条 {@link #ACTIVE} 快照，
 * 运行期只读端点只消费 ACTIVE 快照。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
public enum SchemaReleaseStatus {

    /** 当前线上生效快照。 */
    ACTIVE,

    /** 历史快照（已下线或被新版本替换）。 */
    INACTIVE,

    /** 已回滚快照。 */
    ROLLED_BACK
}

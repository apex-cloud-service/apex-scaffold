package com.apex.scaffold.domain.model.lowcode;

/**
 * 低代码表单/页面元数据发布状态。
 *
 * <p>状态流转：{@link #DRAFT}（0 草稿）→ {@link #PUBLISHED}（1 已发布）→
 * {@link #DRAFT}（下线）。已发布元数据可被运行期只读接口与前端动态路由消费，
 * 且不可直接删除，只能先下线回到草稿态。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
public enum SchemaStatus {

    /** 草稿态：仅设计器与管理列表可见，不参与运行期渲染。 */
    DRAFT(0, "草稿"),

    /** 已发布态：可被运行期只读接口与前端动态路由消费。 */
    PUBLISHED(1, "已发布");

    /** 持久化状态码。 */
    private final int code;

    /** 状态中文描述。 */
    private final String description;

    /**
     * 构造发布状态枚举。
     *
     * @param code 持久化状态码
     * @param description 状态中文描述
     */
    SchemaStatus(int code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 获取持久化状态码。
     *
     * @return 状态码（0 草稿 / 1 已发布）
     */
    public int getCode() {
        return code;
    }

    /**
     * 获取状态中文描述。
     *
     * @return 状态中文描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 按持久化状态码解析状态。
     *
     * @param code 状态码，可为 {@code null}
     * @return 对应状态；无法识别时返回 {@code null}，由调用方决定降级口径
     */
    public static SchemaStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (SchemaStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        return null;
    }
}

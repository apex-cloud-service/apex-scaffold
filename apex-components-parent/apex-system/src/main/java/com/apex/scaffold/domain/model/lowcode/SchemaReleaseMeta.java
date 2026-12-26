package com.apex.scaffold.domain.model.lowcode;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 低代码发布快照的元数据部分（与 {@code schemaJson} 分开存储）。
 *
 * <p>保存发布时工作副本的名称、路由、图标、权限码、描述与关联表单编码，
 * 运行期按快照重建只读 DTO 时无需回查工作副本。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SchemaReleaseMeta {

    /** 名称。 */
    private String name;

    /** 前端路由路径（页面）。 */
    private String routePath;

    /** 菜单图标（页面）。 */
    private String icon;

    /** 访问权限码（页面）。 */
    private String perms;

    /** 描述说明。 */
    private String description;

    /** 关联表单编码（页面 schema 顶层 formCode）。 */
    private String formCode;
}

package com.apex.scaffold.domain.repository;

import reactor.core.publisher.Mono;

/**
 * 低代码平台权限治理仓储接口。
 *
 * <p>负责发布前权限码存在性校验、页面专属权限自动登记与管理员角色绑定。
 * 所有操作幂等，重复调用不会产生重复权限或重复授权。</p>
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
public interface LowCodeGovernanceRepository {

    /**
     * 判断权限码是否存在于 {@code sys_permission}。
     *
     * @param code 权限码
     * @return true 表示存在
     */
    Mono<Boolean> permissionExists(String code);

    /**
     * 幂等登记权限码，并在管理员角色（id=1 且 code=ADMIN）存在时自动授权。
     *
     * @param code 权限码
     * @param name 权限名称
     * @param description 权限描述
     * @return 权限主键 ID
     */
    Mono<Long> ensurePermission(String code, String name, String description);

    /**
     * 校验菜单父级是否可用于挂载低代码页面菜单。
     *
     * <p>父级为 {@code null} 或 {@code 0} 表示顶级菜单，直接允许；
     * 非顶级父级必须存在且不能是按钮类型。</p>
     *
     * @param parentId 父菜单 ID
     * @return true 表示可用
     */
    Mono<Boolean> menuParentValid(Long parentId);

    /**
     * 幂等登记或更新低代码页面菜单。
     *
     * <p>当 {@code menuId} 非空且菜单仍存在时更新该菜单并重新启用；
     * 否则在 {@code sys_menu} 新增菜单。组件固定为 {@code lowcode/render}。</p>
     *
     * @param menuId 已有菜单 ID（可为空）
     * @param parentId 父菜单 ID（空或 0 表示顶级）
     * @param menuName 菜单名称
     * @param path 路由路径
     * @param perms 权限标识（可为空）
     * @param icon 图标名（可为空）
     * @param sort 显示顺序
     * @param visible 是否显示（0-隐藏，1-显示）
     * @return 菜单主键 ID
     */
    Mono<Long> ensureMenu(
            Long menuId,
            Long parentId,
            String menuName,
            String path,
            String perms,
            String icon,
            Integer sort,
            Integer visible);

    /**
     * 停用并隐藏低代码页面关联菜单。
     *
     * @param menuId 菜单主键 ID
     * @return 完成信号。
     */
    Mono<Void> disableMenu(Long menuId);

    /**
     * 逻辑删除低代码页面关联菜单。
     *
     * @param menuId 菜单主键 ID
     * @return 完成信号。
     */
    Mono<Void> deleteMenu(Long menuId);
}

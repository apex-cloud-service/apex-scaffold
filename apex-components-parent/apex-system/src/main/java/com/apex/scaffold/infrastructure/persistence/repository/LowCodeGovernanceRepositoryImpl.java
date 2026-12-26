package com.apex.scaffold.infrastructure.persistence.repository;

import com.apex.scaffold.common.persistence.util.ConditionUtil;
import com.apex.scaffold.common.scheduler.BlockingIoSchedulers;
import com.apex.scaffold.domain.repository.LowCodeGovernanceRepository;
import com.apex.scaffold.infrastructure.persistence.mapper.MenuMapper;
import com.apex.scaffold.infrastructure.persistence.mapper.PermissionMapper;
import com.apex.scaffold.infrastructure.persistence.mapper.RoleMapper;
import com.apex.scaffold.infrastructure.persistence.mapper.RolePermissionMapper;
import com.apex.scaffold.infrastructure.persistence.po.MenuPO;
import com.apex.scaffold.infrastructure.persistence.po.PermissionPO;
import com.apex.scaffold.infrastructure.persistence.po.RolePO;
import com.apex.scaffold.infrastructure.persistence.po.RolePermissionPO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

/**
 * {@link LowCodeGovernanceRepository} 的 MyBatis-Plus 实现。
 *
 * @author Apex Team
 * @version 1.0.0
 * @since 1.0.0
 */
@Repository
@RequiredArgsConstructor
public class LowCodeGovernanceRepositoryImpl implements LowCodeGovernanceRepository {

    /** 管理员角色固定 ID（与 V10/V94 种子数据一致）。 */
    private static final long ADMIN_ROLE_ID = 1L;

    /** 低代码页面菜单组件路径（与前端 VIEW_REGISTRY 键一致）。 */
    private static final String MENU_COMPONENT = "lowcode/render";

    /** 菜单类型：菜单。 */
    private static final int MENU_TYPE_MENU = 1;

    /** 菜单类型：按钮。 */
    private static final int MENU_TYPE_BUTTON = 2;

    /** 菜单启用状态。 */
    private static final int MENU_STATUS_ENABLED = 1;

    /** 菜单停用状态。 */
    private static final int MENU_STATUS_DISABLED = 0;

    /** 菜单隐藏可见性。 */
    private static final int MENU_VISIBLE_HIDDEN = 0;

    /** 权限 Mapper。 */
    private final PermissionMapper permissionMapper;

    /** 角色 Mapper。 */
    private final RoleMapper roleMapper;

    /** 角色权限关联 Mapper。 */
    private final RolePermissionMapper rolePermissionMapper;

    /** 菜单 Mapper。 */
    private final MenuMapper menuMapper;

    @Override
    public Mono<Boolean> permissionExists(String code) {
        return Mono.fromCallable(() -> {
                    Long count = permissionMapper.selectCount(
                            ConditionUtil.lambda(PermissionPO.class).eq(PermissionPO::getCode, code));
                    return count != null && count > 0;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Long> ensurePermission(String code, String name, String description) {
        return Mono.fromCallable(() -> {
                    PermissionPO existing = permissionMapper.selectOne(
                            ConditionUtil.lambda(PermissionPO.class).eq(PermissionPO::getCode, code));
                    Long permissionId;
                    if (existing != null) {
                        permissionId = existing.getId();
                    } else {
                        PermissionPO po = PermissionPO.builder()
                                .name(name)
                                .code(code)
                                .description(description)
                                .type(3)
                                .status(1)
                                .build();
                        try {
                            permissionMapper.insert(po);
                            permissionId = po.getId();
                        } catch (DuplicateKeyException e) {
                            PermissionPO concurrent = permissionMapper.selectOne(
                                    ConditionUtil.lambda(PermissionPO.class).eq(PermissionPO::getCode, code));
                            if (concurrent == null) {
                                throw e;
                            }
                            permissionId = concurrent.getId();
                        }
                    }
                    bindAdminIfPresent(permissionId);
                    return permissionId;
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Boolean> menuParentValid(Long parentId) {
        return Mono.fromCallable(() -> {
                    if (parentId == null || parentId == 0L) {
                        return true;
                    }
                    MenuPO parent = menuMapper.selectById(parentId);
                    return parent != null && !Integer.valueOf(MENU_TYPE_BUTTON).equals(parent.getMenuType());
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Long> ensureMenu(
            Long menuId,
            Long parentId,
            String menuName,
            String path,
            String perms,
            String icon,
            Integer sort,
            Integer visible) {
        return Mono.fromCallable(() -> {
                    Long effectiveParentId = parentId == null ? 0L : parentId;
                    Integer effectiveSort = sort == null ? 0 : sort;
                    Integer effectiveVisible = visible == null ? 1 : visible;
                    MenuPO existing = menuId == null ? null : menuMapper.selectById(menuId);
                    if (existing != null) {
                        existing.setParentId(effectiveParentId);
                        existing.setMenuName(menuName);
                        existing.setMenuType(MENU_TYPE_MENU);
                        existing.setPath(path);
                        existing.setComponent(MENU_COMPONENT);
                        existing.setPerms(perms);
                        existing.setIcon(icon);
                        existing.setSort(effectiveSort);
                        existing.setVisible(effectiveVisible);
                        existing.setStatus(MENU_STATUS_ENABLED);
                        menuMapper.updateById(existing);
                        return existing.getId();
                    }
                    MenuPO created = MenuPO.builder()
                            .parentId(effectiveParentId)
                            .menuName(menuName)
                            .menuType(MENU_TYPE_MENU)
                            .path(path)
                            .component(MENU_COMPONENT)
                            .perms(perms)
                            .icon(icon)
                            .sort(effectiveSort)
                            .visible(effectiveVisible)
                            .status(MENU_STATUS_ENABLED)
                            .build();
                    menuMapper.insert(created);
                    return created.getId();
                })
                .subscribeOn(BlockingIoSchedulers.jdbc());
    }

    @Override
    public Mono<Void> disableMenu(Long menuId) {
        return Mono.fromRunnable(() -> {
                    if (menuId == null) {
                        return;
                    }
                    MenuPO existing = menuMapper.selectById(menuId);
                    if (existing == null) {
                        return;
                    }
                    existing.setStatus(MENU_STATUS_DISABLED);
                    existing.setVisible(MENU_VISIBLE_HIDDEN);
                    menuMapper.updateById(existing);
                })
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .then();
    }

    @Override
    public Mono<Void> deleteMenu(Long menuId) {
        return Mono.fromRunnable(() -> {
                    if (menuId != null) {
                        menuMapper.deleteById(menuId);
                    }
                })
                .subscribeOn(BlockingIoSchedulers.jdbc())
                .then();
    }

    /**
     * 管理员角色存在时幂等绑定权限。
     *
     * @param permissionId 权限 ID
     */
    private void bindAdminIfPresent(Long permissionId) {
        Long adminCount = roleMapper.selectCount(ConditionUtil.lambda(RolePO.class)
                .eq(RolePO::getId, ADMIN_ROLE_ID)
                .eq(RolePO::getCode, "ADMIN"));
        if (adminCount == null || adminCount == 0) {
            return;
        }
        Long bound = rolePermissionMapper.selectCount(ConditionUtil.lambda(RolePermissionPO.class)
                .eq(RolePermissionPO::getRoleId, ADMIN_ROLE_ID)
                .eq(RolePermissionPO::getPermissionId, permissionId));
        if (bound != null && bound > 0) {
            return;
        }
        try {
            rolePermissionMapper.insert(RolePermissionPO.builder()
                    .roleId(ADMIN_ROLE_ID)
                    .permissionId(permissionId)
                    .build());
        } catch (DuplicateKeyException ignored) {
            // 并发下唯一键兜底，视为已绑定
        }
    }
}

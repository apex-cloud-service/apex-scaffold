-- ============================================================
-- V98: 登记低代码导入导出菜单（PostgreSQL）
-- ============================================================
-- 脚本用途：为低代码平台增加「导入导出」管理菜单，对应前端 lowcode/package/index。
-- 前置依赖：V94 已登记低代码目录（id=7225）与 lowcode:form:* 权限。
-- 影响范围：新增 1 条菜单（id=7230），重算 platform-full 套餐 menu_ids。
-- 幂等性：按 id ON CONFLICT DO UPDATE；套餐重算为 UPDATE。
-- 迁移元信息：版本 V98；执行阶段为低代码平台评审整改批次 B5 收口。
-- ============================================================

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort, visible, status, create_time, update_time, version, deleted)
VALUES (7230, 7225, '导入导出', 1, 'package', 'lowcode/package/index', 'lowcode:form:read', 'Download', 5, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON CONFLICT (id) DO UPDATE SET menu_name = EXCLUDED.menu_name, parent_id = EXCLUDED.parent_id,
    menu_type = EXCLUDED.menu_type, path = EXCLUDED.path, component = EXCLUDED.component,
    perms = EXCLUDED.perms, icon = EXCLUDED.icon, sort = EXCLUDED.sort,
    visible = EXCLUDED.visible, status = EXCLUDED.status, deleted = 0;

UPDATE sys_tenant_package
SET menu_ids = (SELECT COALESCE(json_agg(id), '[]'::json) FROM sys_menu WHERE deleted = 0),
    update_time = NOW()
WHERE package_code = 'platform-full' AND deleted = 0;

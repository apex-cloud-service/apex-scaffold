-- ============================================================
-- V94: 登记低代码平台菜单与权限（PostgreSQL）
-- ============================================================
-- 脚本用途：为低代码平台管理后台页面补充 sys_permission 与 sys_menu 记录。
--          前端路由由后端菜单驱动，缺菜单则页面不可达；接口鉴权以
--          Handler 上 @RequirePermission 为准。本次登记 1 个目录 + 4 条菜单
--          + 10 个权限码（与 MySQL 版本语义一致）。
-- 组件路径：必须逐字匹配前端 VIEW_REGISTRY 键（lowcode/* / index）。
-- 前置依赖：V1-V93 已完成；sys_menu/sys_permission/sys_role_permission/sys_tenant_package 存在。
-- 影响范围：新增 1 目录、4 菜单、10 权限码 + 超管授权 + platform-full 套餐重算。
-- 幂等性：权限按 code 防重（INSERT ... WHERE NOT EXISTS）、菜单按 id
--          ON CONFLICT (id) DO UPDATE、授权 ON CONFLICT DO NOTHING、套餐重算为 UPDATE。
-- 菜单路径约定：目录用绝对路径 /lowcode，子菜单用相对段（form/page/form-designer/page-designer）。
-- 数据风险：新增行不覆盖既有数据；权限 ID 使用 3020-3029 空闲段；菜单 ID 使用
--          7225-7229 空闲段；授权主键沿用 500000 + p.id 公式。
-- 迁移元信息：版本 V94；执行阶段为低代码平台功能落地。
-- Checksum 提示：修改已执行迁移的注释会改变 Flyway checksum；存量环境需评估后 repair。
-- ============================================================

-- ============================================================
-- 1. 权限码登记（按 code 防重）
-- ============================================================
INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3020, '表单定义查询', 'lowcode:form:read', '低代码表单元数据查询', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:form:read');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3021, '表单定义创建', 'lowcode:form:create', '低代码表单元数据创建', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:form:create');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3022, '表单定义更新', 'lowcode:form:update', '低代码表单元数据更新', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:form:update');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3023, '表单定义删除', 'lowcode:form:delete', '低代码表单元数据删除', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:form:delete');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3024, '表单定义发布', 'lowcode:form:publish', '低代码表单元数据发布与下线', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:form:publish');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3025, '页面定义查询', 'lowcode:page:read', '低代码页面元数据查询', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:page:read');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3026, '页面定义创建', 'lowcode:page:create', '低代码页面元数据创建', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:page:create');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3027, '页面定义更新', 'lowcode:page:update', '低代码页面元数据更新', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:page:update');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3028, '页面定义删除', 'lowcode:page:delete', '低代码页面元数据删除', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:page:delete');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3029, '页面定义发布', 'lowcode:page:publish', '低代码页面元数据发布与下线', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:page:publish');

-- ============================================================
-- 2. 菜单登记（低代码平台目录 + 4 个页面）
-- ============================================================
INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort, visible, status, create_time, update_time, version, deleted)
VALUES (7225, 0, '低代码平台', 0, '/lowcode', NULL, NULL, 'SetUp', 24, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON CONFLICT (id) DO UPDATE SET menu_name = EXCLUDED.menu_name, parent_id = EXCLUDED.parent_id,
    menu_type = EXCLUDED.menu_type, path = EXCLUDED.path, component = EXCLUDED.component,
    perms = EXCLUDED.perms, icon = EXCLUDED.icon, sort = EXCLUDED.sort,
    visible = EXCLUDED.visible, status = EXCLUDED.status, deleted = 0;

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort, visible, status, create_time, update_time, version, deleted)
VALUES (7226, 7225, '表单管理', 1, 'form', 'lowcode/form/index', 'lowcode:form:read', 'Document', 1, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON CONFLICT (id) DO UPDATE SET menu_name = EXCLUDED.menu_name, parent_id = EXCLUDED.parent_id,
    menu_type = EXCLUDED.menu_type, path = EXCLUDED.path, component = EXCLUDED.component,
    perms = EXCLUDED.perms, icon = EXCLUDED.icon, sort = EXCLUDED.sort,
    visible = EXCLUDED.visible, status = EXCLUDED.status, deleted = 0;

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort, visible, status, create_time, update_time, version, deleted)
VALUES (7227, 7225, '页面管理', 1, 'page', 'lowcode/page/index', 'lowcode:page:read', 'Grid', 2, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON CONFLICT (id) DO UPDATE SET menu_name = EXCLUDED.menu_name, parent_id = EXCLUDED.parent_id,
    menu_type = EXCLUDED.menu_type, path = EXCLUDED.path, component = EXCLUDED.component,
    perms = EXCLUDED.perms, icon = EXCLUDED.icon, sort = EXCLUDED.sort,
    visible = EXCLUDED.visible, status = EXCLUDED.status, deleted = 0;

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort, visible, status, create_time, update_time, version, deleted)
VALUES (7228, 7225, '表单设计器', 1, 'form-designer', 'lowcode/form-designer/index', 'lowcode:form:update', 'Edit', 3, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON CONFLICT (id) DO UPDATE SET menu_name = EXCLUDED.menu_name, parent_id = EXCLUDED.parent_id,
    menu_type = EXCLUDED.menu_type, path = EXCLUDED.path, component = EXCLUDED.component,
    perms = EXCLUDED.perms, icon = EXCLUDED.icon, sort = EXCLUDED.sort,
    visible = EXCLUDED.visible, status = EXCLUDED.status, deleted = 0;

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort, visible, status, create_time, update_time, version, deleted)
VALUES (7229, 7225, '页面设计器', 1, 'page-designer', 'lowcode/page-designer/index', 'lowcode:page:update', 'Operation', 4, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON CONFLICT (id) DO UPDATE SET menu_name = EXCLUDED.menu_name, parent_id = EXCLUDED.parent_id,
    menu_type = EXCLUDED.menu_type, path = EXCLUDED.path, component = EXCLUDED.component,
    perms = EXCLUDED.perms, icon = EXCLUDED.icon, sort = EXCLUDED.sort,
    visible = EXCLUDED.visible, status = EXCLUDED.status, deleted = 0;

-- ============================================================
-- 3. 超管授权（ON CONFLICT DO NOTHING 防重）
-- ============================================================
INSERT INTO sys_role_permission (id, role_id, permission_id)
SELECT 500000 + p.id, r.id, p.id
FROM sys_role r
CROSS JOIN sys_permission p
WHERE r.code = 'ADMIN' AND r.deleted = 0
  AND p.code IN (
    'lowcode:form:read', 'lowcode:form:create', 'lowcode:form:update', 'lowcode:form:delete', 'lowcode:form:publish',
    'lowcode:page:read', 'lowcode:page:create', 'lowcode:page:update', 'lowcode:page:delete', 'lowcode:page:publish'
  )
ON CONFLICT DO NOTHING;

-- ============================================================
-- 4. 重算 platform-full 套餐（保持「全量套餐」语义不漂移）
-- ============================================================
UPDATE sys_tenant_package
SET menu_ids = (SELECT COALESCE(json_agg(id), '[]'::json) FROM sys_menu WHERE deleted = 0),
    permission_codes = (SELECT COALESCE(json_agg(code), '[]'::json) FROM sys_permission WHERE deleted = 0),
    update_time = NOW()
WHERE package_code = 'platform-full' AND deleted = 0;

-- ============================================================
-- 执行结果验证建议：
-- 1. 查询新增菜单：
--    SELECT id, parent_id, menu_name, path, component FROM sys_menu
--    WHERE id BETWEEN 7225 AND 7229 ORDER BY id;
-- 2. 验证权限登记：
--    SELECT id, code FROM sys_permission WHERE code LIKE 'lowcode:%' ORDER BY id;
-- 3. 验证超管授权：
--    SELECT p.code FROM sys_role_permission rp
--    JOIN sys_role r ON r.id = rp.role_id AND r.code = 'ADMIN'
--    JOIN sys_permission p ON p.id = rp.permission_id
--    WHERE p.code LIKE 'lowcode:%';
-- ============================================================

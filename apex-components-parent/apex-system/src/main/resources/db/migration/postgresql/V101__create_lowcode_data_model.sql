-- ============================================================
-- V101: 低代码数据模型元数据、权限与菜单（PostgreSQL）
-- ============================================================
-- 脚本用途：
--   1. 新增 lowcode_data_model / lowcode_data_field / lowcode_data_relation；
--   2. 登记 5 个权限码（3050-3054）；
--   3. 授予管理员角色新增权限，登记「数据模型」菜单（id=7231）；
--   4. 重算 platform-full 套餐菜单与权限。
-- 前置依赖：V1-V100 已完成；无新增外键约束。
-- 幂等性：建表 IF NOT EXISTS、权限按 code 防重、授权 ON CONFLICT DO NOTHING、
--         菜单按 id 覆盖更新、套餐 UPDATE。
-- 迁移元信息：版本 V101；执行阶段为低代码平台评审整改批次 D。
-- ============================================================

CREATE TABLE IF NOT EXISTS lowcode_data_model (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    code VARCHAR(100) NOT NULL,
    name VARCHAR(200) NOT NULL,
    physical_table VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    status INT NOT NULL DEFAULT 0,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    deleted BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_lowcode_data_model_tenant_code
    ON lowcode_data_model (tenant_id, code, deleted);

CREATE INDEX IF NOT EXISTS idx_lowcode_data_model_tenant_status
    ON lowcode_data_model (tenant_id, status);

CREATE TABLE IF NOT EXISTS lowcode_data_field (
    id BIGINT NOT NULL PRIMARY KEY,
    model_id BIGINT NOT NULL,
    tenant_id VARCHAR(64) NOT NULL DEFAULT '',
    field_code VARCHAR(100) NOT NULL,
    label VARCHAR(200) NOT NULL,
    field_type VARCHAR(30) NOT NULL,
    field_length INT,
    field_precision INT,
    is_nullable BOOLEAN NOT NULL DEFAULT FALSE,
    default_value VARCHAR(500),
    enum_options VARCHAR(1000),
    is_indexed BOOLEAN NOT NULL DEFAULT FALSE,
    sort INT NOT NULL DEFAULT 0,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    deleted BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_lowcode_data_field_model
    ON lowcode_data_field (model_id, deleted);

CREATE TABLE IF NOT EXISTS lowcode_data_relation (
    id BIGINT NOT NULL PRIMARY KEY,
    model_id BIGINT NOT NULL,
    tenant_id VARCHAR(64) NOT NULL DEFAULT '',
    field_code VARCHAR(100) NOT NULL,
    target_model_code VARCHAR(100) NOT NULL,
    relation_type VARCHAR(30) NOT NULL,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    deleted BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_lowcode_data_relation_model
    ON lowcode_data_relation (model_id, deleted);

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3050, '数据模型查询', 'lowcode:model:read', '低代码数据模型查询', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:read');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3051, '数据模型创建', 'lowcode:model:create', '低代码数据模型创建', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:create');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3052, '数据模型更新', 'lowcode:model:update', '低代码数据模型更新', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:update');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3053, '数据模型删除', 'lowcode:model:delete', '低代码数据模型删除', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:delete');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3054, '数据模型发布', 'lowcode:model:publish', '低代码数据模型发布', 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:publish');

INSERT INTO sys_role_permission (id, role_id, permission_id)
SELECT 500000 + p.id, 1, p.id
FROM sys_permission p
WHERE p.code IN (
    'lowcode:model:read', 'lowcode:model:create', 'lowcode:model:update',
    'lowcode:model:delete', 'lowcode:model:publish'
  )
  AND EXISTS (SELECT 1 FROM sys_role WHERE id = 1 AND code = 'ADMIN')
ON CONFLICT (id) DO NOTHING;

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort, visible, status, create_time, update_time, version, deleted)
VALUES (7231, 7225, '数据模型', 1, 'data-model', 'lowcode/data-model/index', 'lowcode:model:read', 'Coin', 6, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON CONFLICT (id) DO UPDATE SET menu_name = EXCLUDED.menu_name, parent_id = EXCLUDED.parent_id,
    menu_type = EXCLUDED.menu_type, path = EXCLUDED.path, component = EXCLUDED.component,
    perms = EXCLUDED.perms, icon = EXCLUDED.icon, sort = EXCLUDED.sort,
    visible = EXCLUDED.visible, status = EXCLUDED.status, deleted = 0;

UPDATE sys_tenant_package
SET menu_ids = (SELECT COALESCE(json_agg(id), '[]'::json) FROM sys_menu WHERE deleted = 0),
    permission_codes = (SELECT COALESCE(json_agg(code), '[]'::json) FROM sys_permission WHERE deleted = 0),
    update_time = NOW()
WHERE package_code = 'platform-full' AND deleted = 0;

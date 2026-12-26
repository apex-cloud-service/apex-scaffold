-- ============================================================
-- V100: 低代码物料注册表与运行期/数据源/物料权限（MySQL）
-- ============================================================
-- 脚本用途：
--   1. 新增租户级物料注册表 lowcode_material，供设计器物料面板与
--      customRender 发布前校验使用（内置物料由服务层提供，不落库）；
--   2. 登记 7 个权限码（3030-3036）：运行期只读、数据源管理 5 项、物料查询；
--   3. 超管授予全部新增权限；lowcode:runtime:read 默认授予所有未删除角色，
--      保证登录用户可读取已发布表单/页面/数据源；
--   4. 重算 platform-full 套餐。
-- 前置依赖：V1-V99 已完成。
-- 影响范围：新增表、权限码、角色授权与套餐重算；不修改既有业务数据语义。
-- 幂等性：建表 IF NOT EXISTS、权限按 code 防重、授权 INSERT IGNORE、套餐 UPDATE。
-- 数据风险：新增权限 ID 使用 3030-3036 空闲段；角色授权主键使用 700000 段。
-- 迁移元信息：版本 V100；执行阶段为低代码平台评审整改批次 C（C2/C3/C4）。
-- ============================================================

CREATE TABLE IF NOT EXISTS `lowcode_material` (
    `id` BIGINT NOT NULL COMMENT '主键ID',
    `tenant_id` VARCHAR(64) NOT NULL COMMENT '租户标识',
    `code` VARCHAR(100) NOT NULL COMMENT '物料键（租户内唯一）',
    `name` VARCHAR(200) NOT NULL COMMENT '物料名称',
    `category` VARCHAR(50) NOT NULL COMMENT '物料分类',
    `control` VARCHAR(50) NOT NULL COMMENT '对应字段控件类型',
    `props_schema` LONGTEXT DEFAULT NULL COMMENT '属性定义 JSON',
    `version` INT NOT NULL DEFAULT 1 COMMENT '物料版本号',
    `status` INT NOT NULL DEFAULT 1 COMMENT '状态：1 已发布 / 0 停用',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    `deleted` BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记（0 未删除，非 0 已删除）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_lowcode_material_tenant_code` (`tenant_id`, `code`, `deleted`),
    KEY `idx_lowcode_material_tenant_status` (`tenant_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='低代码物料注册表';

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3030, '运行期元数据读取', 'lowcode:runtime:read', '读取已发布表单/页面/数据源', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:runtime:read');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3031, '数据源查询', 'lowcode:datasource:read', '低代码数据源查询', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:datasource:read');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3032, '数据源创建', 'lowcode:datasource:create', '低代码数据源创建', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:datasource:create');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3033, '数据源更新', 'lowcode:datasource:update', '低代码数据源更新', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:datasource:update');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3034, '数据源删除', 'lowcode:datasource:delete', '低代码数据源删除', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:datasource:delete');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3035, '数据源发布', 'lowcode:datasource:publish', '低代码数据源发布与下线', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:datasource:publish');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3036, '物料查询', 'lowcode:material:read', '低代码物料注册查询', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:material:read');

INSERT IGNORE INTO sys_role_permission (id, role_id, permission_id)
SELECT 500000 + p.id, 1, p.id
FROM sys_permission p
WHERE p.code IN (
    'lowcode:runtime:read',
    'lowcode:datasource:read', 'lowcode:datasource:create', 'lowcode:datasource:update',
    'lowcode:datasource:delete', 'lowcode:datasource:publish',
    'lowcode:material:read'
  )
  AND EXISTS (SELECT 1 FROM sys_role WHERE id = 1 AND code = 'ADMIN');

INSERT IGNORE INTO sys_role_permission (id, role_id, permission_id)
SELECT 700000 + r.id * 100 + 10, r.id, p.id
FROM sys_role r
CROSS JOIN sys_permission p
WHERE r.deleted = 0 AND p.code = 'lowcode:runtime:read';

UPDATE `sys_tenant_package`
SET `menu_ids` = (SELECT COALESCE(CAST(JSON_ARRAYAGG(`id`) AS JSON), JSON_ARRAY()) FROM `sys_menu` WHERE `deleted` = 0),
    `permission_codes` = (SELECT COALESCE(CAST(JSON_ARRAYAGG(`code`) AS JSON), JSON_ARRAY()) FROM `sys_permission` WHERE `deleted` = 0),
    `update_time` = NOW()
WHERE `package_code` = 'platform-full' AND `deleted` = 0;

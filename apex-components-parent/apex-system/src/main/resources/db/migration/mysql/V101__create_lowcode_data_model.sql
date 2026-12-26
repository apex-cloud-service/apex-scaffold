-- ============================================================
-- V101: 低代码数据模型元数据、权限与菜单（MySQL）
-- ============================================================
-- 脚本用途：
--   1. 新增 lowcode_data_model / lowcode_data_field / lowcode_data_relation
--      三张表，承载低代码数据模型元数据（批次 D1，B 代码生成优先路线）；
--   2. 登记 5 个权限码（3050-3054）：lowcode:model:read/create/update/delete/publish；
--   3. 授予管理员角色新增权限，登记「数据模型」菜单（id=7231）；
--   4. 重算 platform-full 套餐菜单与权限。
-- 前置依赖：V1-V100 已完成；无新增外键约束。
-- 影响范围：新增表、权限、菜单与管理员授权；不修改既有业务表语义。
-- 幂等性：CREATE TABLE IF NOT EXISTS、权限按 code 防重、授权 INSERT IGNORE、
--         菜单按 id 覆盖更新、套餐 UPDATE。
-- 数据风险：权限 ID 使用 3050-3054 空闲段；角色授权主键使用 500000 段。
-- 迁移元信息：版本 V101；执行阶段为低代码平台评审整改批次 D。
-- ============================================================

CREATE TABLE IF NOT EXISTS `lowcode_data_model` (
    `id` BIGINT NOT NULL COMMENT '主键ID',
    `tenant_id` VARCHAR(64) NOT NULL COMMENT '租户标识',
    `code` VARCHAR(100) NOT NULL COMMENT '模型编码（租户内唯一）',
    `name` VARCHAR(200) NOT NULL COMMENT '模型名称',
    `physical_table` VARCHAR(100) NOT NULL COMMENT '物理表名',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '描述说明',
    `status` INT NOT NULL DEFAULT 0 COMMENT '状态：0 草稿 / 1 已发布',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    `deleted` BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记（0 未删除，非 0 已删除）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_lowcode_data_model_tenant_code` (`tenant_id`, `code`, `deleted`),
    KEY `idx_lowcode_data_model_tenant_status` (`tenant_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='低代码数据模型元数据表';

CREATE TABLE IF NOT EXISTS `lowcode_data_field` (
    `id` BIGINT NOT NULL COMMENT '主键ID',
    `model_id` BIGINT NOT NULL COMMENT '所属数据模型ID',
    `tenant_id` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '租户标识',
    `field_code` VARCHAR(100) NOT NULL COMMENT '字段编码',
    `label` VARCHAR(200) NOT NULL COMMENT '字段标签',
    `field_type` VARCHAR(30) NOT NULL COMMENT '字段类型：string/text/number/decimal/boolean/date/datetime/json/enum',
    `field_length` INT DEFAULT NULL COMMENT '字符串/枚举长度',
    `field_precision` INT DEFAULT NULL COMMENT '小数位数',
    `is_nullable` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否可空：1 是 / 0 否',
    `default_value` VARCHAR(500) DEFAULT NULL COMMENT '默认值',
    `enum_options` VARCHAR(1000) DEFAULT NULL COMMENT '枚举选项（逗号分隔）',
    `is_indexed` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否建普通索引：1 是 / 0 否',
    `sort` INT NOT NULL DEFAULT 0 COMMENT '排序号',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    `deleted` BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (`id`),
    KEY `idx_lowcode_data_field_model` (`model_id`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='低代码数据模型字段表';

CREATE TABLE IF NOT EXISTS `lowcode_data_relation` (
    `id` BIGINT NOT NULL COMMENT '主键ID',
    `model_id` BIGINT NOT NULL COMMENT '所属数据模型ID',
    `tenant_id` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '租户标识',
    `field_code` VARCHAR(100) NOT NULL COMMENT '关联字段编码',
    `target_model_code` VARCHAR(100) NOT NULL COMMENT '目标模型编码',
    `relation_type` VARCHAR(30) NOT NULL COMMENT '关系类型：many-to-one/one-to-many',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    `deleted` BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
    PRIMARY KEY (`id`),
    KEY `idx_lowcode_data_relation_model` (`model_id`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='低代码数据模型关系表';

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3050, '数据模型查询', 'lowcode:model:read', '低代码数据模型查询', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:read');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3051, '数据模型创建', 'lowcode:model:create', '低代码数据模型创建', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:create');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3052, '数据模型更新', 'lowcode:model:update', '低代码数据模型更新', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:update');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3053, '数据模型删除', 'lowcode:model:delete', '低代码数据模型删除', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:delete');

INSERT INTO sys_permission (id, name, code, description, type, status)
SELECT 3054, '数据模型发布', 'lowcode:model:publish', '低代码数据模型发布', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE code = 'lowcode:model:publish');

INSERT IGNORE INTO sys_role_permission (id, role_id, permission_id)
SELECT 500000 + p.id, 1, p.id
FROM sys_permission p
WHERE p.code IN (
    'lowcode:model:read', 'lowcode:model:create', 'lowcode:model:update',
    'lowcode:model:delete', 'lowcode:model:publish'
  )
  AND EXISTS (SELECT 1 FROM sys_role WHERE id = 1 AND code = 'ADMIN');

INSERT INTO sys_menu (id, parent_id, menu_name, menu_type, path, component, perms, icon, sort, visible, status, create_time, update_time, version, deleted)
VALUES (7231, 7225, '数据模型', 1, 'data-model', 'lowcode/data-model/index', 'lowcode:model:read', 'Coin', 6, 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON DUPLICATE KEY UPDATE menu_name = VALUES(menu_name), parent_id = VALUES(parent_id), menu_type = VALUES(menu_type),
    path = VALUES(path), component = VALUES(component), perms = VALUES(perms), icon = VALUES(icon),
    sort = VALUES(sort), visible = VALUES(visible), status = VALUES(status), deleted = 0;

UPDATE `sys_tenant_package`
SET `menu_ids` = (SELECT COALESCE(CAST(JSON_ARRAYAGG(`id`) AS JSON), JSON_ARRAY()) FROM `sys_menu` WHERE `deleted` = 0),
    `permission_codes` = (SELECT COALESCE(CAST(JSON_ARRAYAGG(`code`) AS JSON), JSON_ARRAY()) FROM `sys_permission` WHERE `deleted` = 0),
    `update_time` = NOW()
WHERE `package_code` = 'platform-full' AND `deleted` = 0;

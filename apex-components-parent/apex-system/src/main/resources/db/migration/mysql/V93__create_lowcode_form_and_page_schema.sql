-- ============================================================
-- V93: 创建低代码表单/页面元数据表（MySQL）
-- ============================================================
-- 脚本用途：为低代码平台运行期元数据创建 lowcode_form_schema 与
--          lowcode_page_schema 两张表，承载表单/页面 JSON Schema、
--          发布状态与租户隔离（tenant_id 由 MyBatis-Plus 租户拦截器维护）。
-- 前置依赖：V1-V92 已完成；多租户拦截器（tenant_id）机制生效。
-- 影响范围：仅新增两张表，不修改既有表结构与数据。
-- 幂等性：CREATE TABLE IF NOT EXISTS，可安全重复执行。
-- 字段约定：version 为乐观锁版本列（对应领域 lockVersion）；
--          schema_version 为表单业务版本号（发布时递增，仅表单表使用）；
--          deleted 为逻辑删除标记（0 未删除 / 1 已删除）。
-- 索引约定：唯一索引 (tenant_id, code, deleted) 保证租户内编码唯一。
-- 数据风险：无存量数据变更；时间字段统一使用 DATETIME。
-- 迁移元信息：版本 V93；执行阶段为低代码平台运行期元数据落地。
-- Checksum 提示：修改已执行迁移的注释会改变 Flyway checksum；存量环境需评估后 repair。
-- ============================================================

CREATE TABLE IF NOT EXISTS `lowcode_form_schema` (
    `id` BIGINT NOT NULL COMMENT '主键ID',
    `tenant_id` VARCHAR(64) NOT NULL COMMENT '租户标识',
    `code` VARCHAR(100) NOT NULL COMMENT '表单编码（租户内唯一）',
    `name` VARCHAR(200) NOT NULL COMMENT '表单名称',
    `schema_json` LONGTEXT NOT NULL COMMENT '表单 JSON Schema',
    `schema_version` INT NOT NULL DEFAULT 0 COMMENT '表单业务版本号（发布时递增）',
    `status` INT NOT NULL DEFAULT 0 COMMENT '状态：0 草稿 / 1 已发布',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '描述',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除 / 1 已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_lowcode_form_schema_tenant_code` (`tenant_id`, `code`, `deleted`),
    KEY `idx_lowcode_form_schema_tenant_status` (`tenant_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='低代码表单元数据表';

CREATE TABLE IF NOT EXISTS `lowcode_page_schema` (
    `id` BIGINT NOT NULL COMMENT '主键ID',
    `tenant_id` VARCHAR(64) NOT NULL COMMENT '租户标识',
    `code` VARCHAR(100) NOT NULL COMMENT '页面编码（租户内唯一）',
    `name` VARCHAR(200) NOT NULL COMMENT '页面名称',
    `route_path` VARCHAR(200) NOT NULL COMMENT '前端路由路径',
    `icon` VARCHAR(100) DEFAULT NULL COMMENT '菜单图标',
    `perms` VARCHAR(100) DEFAULT NULL COMMENT '访问权限码（可空）',
    `schema_json` LONGTEXT NOT NULL COMMENT '页面 JSON Schema（含 formCode/columns/search/rowActions/toolbar）',
    `status` INT NOT NULL DEFAULT 0 COMMENT '状态：0 草稿 / 1 已发布',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '描述',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    `deleted` INT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记：0 未删除 / 1 已删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_lowcode_page_schema_tenant_code` (`tenant_id`, `code`, `deleted`),
    KEY `idx_lowcode_page_schema_tenant_status` (`tenant_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='低代码页面元数据表';

-- ============================================================
-- 执行结果验证建议：
-- 1. 查询新增表：
--    SHOW TABLES LIKE 'lowcode_%';
-- 2. 验证唯一索引：
--    SHOW INDEX FROM lowcode_form_schema;
--    SHOW INDEX FROM lowcode_page_schema;
-- ============================================================

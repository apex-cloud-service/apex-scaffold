-- ============================================================
-- V99: 低代码数据源注册表（MySQL）
-- ============================================================
-- 脚本用途：新增租户级低代码数据源注册表 lowcode_data_source，承载可复用
--          数据源编码、同源基础地址与操作定义（list/create/update/remove 等），
--          供页面 Schema 通过 dataSource.code 引用。
-- 前置依赖：V1-V98 已完成；无新增外键约束。
-- 影响范围：仅新增表，不修改既有表结构与数据。
-- 幂等性：CREATE TABLE IF NOT EXISTS 可重复执行。
-- 数据风险：无存量数据变更。
-- 迁移元信息：版本 V99；执行阶段为低代码平台评审整改批次 C（C2）。
-- ============================================================

CREATE TABLE IF NOT EXISTS `lowcode_data_source` (
    `id` BIGINT NOT NULL COMMENT '主键ID',
    `tenant_id` VARCHAR(64) NOT NULL COMMENT '租户标识',
    `code` VARCHAR(100) NOT NULL COMMENT '数据源编码（租户内唯一）',
    `name` VARCHAR(200) NOT NULL COMMENT '数据源名称',
    `base_url` VARCHAR(500) NOT NULL COMMENT '同源基础地址',
    `operations_json` LONGTEXT NOT NULL COMMENT '操作定义 JSON',
    `status` INT NOT NULL DEFAULT 0 COMMENT '状态：0 草稿 / 1 已发布',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '描述说明',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    `version` INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    `deleted` BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记（0 未删除，非 0 已删除）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_lowcode_data_source_tenant_code` (`tenant_id`, `code`, `deleted`),
    KEY `idx_lowcode_data_source_tenant_status` (`tenant_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='低代码数据源注册表';

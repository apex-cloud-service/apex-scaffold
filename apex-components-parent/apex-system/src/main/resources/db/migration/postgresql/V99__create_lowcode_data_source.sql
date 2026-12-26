-- ============================================================
-- V99: 低代码数据源注册表（PostgreSQL）
-- ============================================================
-- 脚本用途：新增租户级低代码数据源注册表 lowcode_data_source，承载可复用
--          数据源编码、同源基础地址与操作定义（list/create/update/remove 等），
--          供页面 Schema 通过 dataSource.code 引用。
-- 前置依赖：V1-V98 已完成；无新增外键约束。
-- 影响范围：仅新增表，不修改既有表结构与数据。
-- 幂等性：CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS 可重复执行。
-- 数据风险：无存量数据变更。
-- 迁移元信息：版本 V99；执行阶段为低代码平台评审整改批次 C（C2）。
-- ============================================================

CREATE TABLE IF NOT EXISTS lowcode_data_source (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    code VARCHAR(100) NOT NULL,
    name VARCHAR(200) NOT NULL,
    base_url VARCHAR(500) NOT NULL,
    operations_json TEXT NOT NULL,
    status INT NOT NULL DEFAULT 0,
    description VARCHAR(500),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    deleted BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_lowcode_data_source_tenant_code
    ON lowcode_data_source (tenant_id, code, deleted);

CREATE INDEX IF NOT EXISTS idx_lowcode_data_source_tenant_status
    ON lowcode_data_source (tenant_id, status);

-- ============================================================
-- V93: 创建低代码表单/页面元数据表（PostgreSQL）
-- ============================================================
-- 脚本用途：为低代码平台运行期元数据创建 lowcode_form_schema 与
--          lowcode_page_schema 两张表，承载表单/页面 JSON Schema、
--          发布状态与租户隔离（tenant_id 由 MyBatis-Plus 租户拦截器维护）。
-- 前置依赖：V1-V92 已完成；多租户拦截器（tenant_id）机制生效。
-- 影响范围：仅新增两张表，不修改既有表结构与数据。
-- 幂等性：CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，可安全重复执行。
-- 字段约定：version 为乐观锁版本列（对应领域 lockVersion）；
--          schema_version 为表单业务版本号（发布时递增，仅表单表使用）；
--          deleted 为逻辑删除标记（0 未删除 / 1 已删除）。
-- 索引约定：唯一索引 (tenant_id, code, deleted) 保证租户内编码唯一。
-- 数据风险：无存量数据变更；时间字段统一使用 TIMESTAMP。
-- 迁移元信息：版本 V93；执行阶段为低代码平台运行期元数据落地。
-- Checksum 提示：修改已执行迁移的注释会改变 Flyway checksum；存量环境需评估后 repair。
-- ============================================================

CREATE TABLE IF NOT EXISTS lowcode_form_schema (
    id BIGINT NOT NULL,
    tenant_id VARCHAR(64) NOT NULL,
    code VARCHAR(100) NOT NULL,
    name VARCHAR(200) NOT NULL,
    schema_json TEXT NOT NULL,
    schema_version INTEGER NOT NULL DEFAULT 0,
    status INTEGER NOT NULL DEFAULT 0,
    description VARCHAR(500),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    deleted INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_lowcode_form_schema_tenant_code
    ON lowcode_form_schema (tenant_id, code, deleted);
CREATE INDEX IF NOT EXISTS idx_lowcode_form_schema_tenant_status
    ON lowcode_form_schema (tenant_id, status);

COMMENT ON TABLE lowcode_form_schema IS '低代码表单元数据表';
COMMENT ON COLUMN lowcode_form_schema.id IS '主键ID';
COMMENT ON COLUMN lowcode_form_schema.tenant_id IS '租户标识';
COMMENT ON COLUMN lowcode_form_schema.code IS '表单编码（租户内唯一）';
COMMENT ON COLUMN lowcode_form_schema.name IS '表单名称';
COMMENT ON COLUMN lowcode_form_schema.schema_json IS '表单 JSON Schema';
COMMENT ON COLUMN lowcode_form_schema.schema_version IS '表单业务版本号（发布时递增）';
COMMENT ON COLUMN lowcode_form_schema.status IS '状态：0 草稿 / 1 已发布';
COMMENT ON COLUMN lowcode_form_schema.description IS '描述';
COMMENT ON COLUMN lowcode_form_schema.create_time IS '创建时间';
COMMENT ON COLUMN lowcode_form_schema.update_time IS '更新时间';
COMMENT ON COLUMN lowcode_form_schema.version IS '乐观锁版本号';
COMMENT ON COLUMN lowcode_form_schema.deleted IS '逻辑删除标记：0 未删除 / 1 已删除';

CREATE TABLE IF NOT EXISTS lowcode_page_schema (
    id BIGINT NOT NULL,
    tenant_id VARCHAR(64) NOT NULL,
    code VARCHAR(100) NOT NULL,
    name VARCHAR(200) NOT NULL,
    route_path VARCHAR(200) NOT NULL,
    icon VARCHAR(100),
    perms VARCHAR(100),
    schema_json TEXT NOT NULL,
    status INTEGER NOT NULL DEFAULT 0,
    description VARCHAR(500),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 0,
    deleted INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_lowcode_page_schema_tenant_code
    ON lowcode_page_schema (tenant_id, code, deleted);
CREATE INDEX IF NOT EXISTS idx_lowcode_page_schema_tenant_status
    ON lowcode_page_schema (tenant_id, status);

COMMENT ON TABLE lowcode_page_schema IS '低代码页面元数据表';
COMMENT ON COLUMN lowcode_page_schema.id IS '主键ID';
COMMENT ON COLUMN lowcode_page_schema.tenant_id IS '租户标识';
COMMENT ON COLUMN lowcode_page_schema.code IS '页面编码（租户内唯一）';
COMMENT ON COLUMN lowcode_page_schema.name IS '页面名称';
COMMENT ON COLUMN lowcode_page_schema.route_path IS '前端路由路径';
COMMENT ON COLUMN lowcode_page_schema.icon IS '菜单图标';
COMMENT ON COLUMN lowcode_page_schema.perms IS '访问权限码（可空）';
COMMENT ON COLUMN lowcode_page_schema.schema_json IS '页面 JSON Schema（含 formCode/columns/search/rowActions/toolbar）';
COMMENT ON COLUMN lowcode_page_schema.status IS '状态：0 草稿 / 1 已发布';
COMMENT ON COLUMN lowcode_page_schema.description IS '描述';
COMMENT ON COLUMN lowcode_page_schema.create_time IS '创建时间';
COMMENT ON COLUMN lowcode_page_schema.update_time IS '更新时间';
COMMENT ON COLUMN lowcode_page_schema.version IS '乐观锁版本号';
COMMENT ON COLUMN lowcode_page_schema.deleted IS '逻辑删除标记：0 未删除 / 1 已删除';

-- ============================================================
-- 执行结果验证建议：
-- 1. 查询新增表：
--    SELECT table_name FROM information_schema.tables WHERE table_name LIKE 'lowcode_%';
-- 2. 验证唯一索引：
--    SELECT indexname FROM pg_indexes WHERE tablename IN ('lowcode_form_schema', 'lowcode_page_schema');
-- ============================================================

-- ============================================================
-- V${migrationVersion}: 创建 ${tableComment}表（PostgreSQL）
-- ============================================================
-- 由 apex-generator 直接生成的正式 Flyway 迁移文件；
-- 与 mysql 同名版本配对维护（FlywayMigrationVersionTest 校验两套版本一致）。
-- 幂等性：CREATE TABLE IF NOT EXISTS，可重复执行。
-- @author ${author}
-- ============================================================

CREATE TABLE IF NOT EXISTS ${tableName} (
  id          BIGINT       NOT NULL,
<#if tenantAware>
  tenant_id   VARCHAR(64)  NOT NULL,
</#if>
<#list fields as field>
  ${field.columnName} ${field.pgType}<#if field.required> NOT NULL</#if>,
</#list>
  create_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  version     INT          NOT NULL DEFAULT 0,
  deleted     SMALLINT     NOT NULL DEFAULT 0,
  PRIMARY KEY (id)
);
<#if tenantAware>
CREATE INDEX IF NOT EXISTS idx_${tableName}_tenant_id ON ${tableName} (tenant_id);
</#if>

COMMENT ON TABLE ${tableName} IS '${tableComment}';
COMMENT ON COLUMN ${tableName}.id IS '主键ID(雪花算法)';
<#if tenantAware>
COMMENT ON COLUMN ${tableName}.tenant_id IS '租户ID';
</#if>
<#list fields as field>
COMMENT ON COLUMN ${tableName}.${field.columnName} IS '${field.comment}';
</#list>
COMMENT ON COLUMN ${tableName}.create_time IS '创建时间';
COMMENT ON COLUMN ${tableName}.update_time IS '更新时间';
COMMENT ON COLUMN ${tableName}.version IS '版本号（乐观锁）';
COMMENT ON COLUMN ${tableName}.deleted IS '逻辑删除(0-未删,1-已删)';

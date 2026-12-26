-- ============================================================
-- V${migrationVersion}: 创建 ${sqlName}表（PostgreSQL）
-- ============================================================
-- 由 apex-generator --from-lowcode 根据低代码数据模型 ${modelCode} 生成；
-- 与 mysql 同名版本配对维护（两套迁移版本号必须一致）。
-- @author ${author}
-- ============================================================

CREATE TABLE IF NOT EXISTS ${tableName} (
  id          BIGINT       NOT NULL,
  tenant_id   VARCHAR(64)  NOT NULL,
<#list fields as field>
  ${field.columnName} ${field.pgType}<#if field.notNull> NOT NULL</#if><#if field.defaultClausePg?has_content> ${field.defaultClausePg}</#if>,
</#list>
  version     INT          NOT NULL DEFAULT 0,
  deleted     SMALLINT     NOT NULL DEFAULT 0,
  create_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_${tableName}_tenant_id ON ${tableName} (tenant_id);
<#list indexedFields as field>
CREATE INDEX IF NOT EXISTS idx_${tableName}_${field.columnName} ON ${tableName} (${field.columnName});
</#list>

COMMENT ON TABLE ${tableName} IS '${sqlName}';
COMMENT ON COLUMN ${tableName}.id IS '主键ID(雪花算法)';
COMMENT ON COLUMN ${tableName}.tenant_id IS '租户ID';
<#list fields as field>
COMMENT ON COLUMN ${tableName}.${field.columnName} IS '${field.sqlLabel}';
</#list>
COMMENT ON COLUMN ${tableName}.version IS '版本号（乐观锁）';
COMMENT ON COLUMN ${tableName}.deleted IS '逻辑删除(0-未删,1-已删)';
COMMENT ON COLUMN ${tableName}.create_time IS '创建时间';
COMMENT ON COLUMN ${tableName}.update_time IS '更新时间';

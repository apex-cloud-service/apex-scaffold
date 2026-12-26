-- ============================================================
-- V${migrationVersion}: 创建 ${sqlName}表（MySQL）
-- ============================================================
-- 由 apex-generator --from-lowcode 根据低代码数据模型 ${modelCode} 生成；
-- 与 postgresql 同名版本配对维护（两套迁移版本号必须一致）。
-- @author ${author}
-- ============================================================

CREATE TABLE IF NOT EXISTS `${tableName}` (
  `id`          BIGINT       NOT NULL COMMENT '主键ID(雪花算法)',
  `tenant_id`   VARCHAR(64)  NOT NULL COMMENT '租户ID',
<#list fields as field>
  `${field.columnName}` ${field.mysqlType} <#if field.notNull>NOT NULL<#else>NULL</#if><#if field.defaultClauseMysql?has_content> ${field.defaultClauseMysql}</#if> COMMENT '${field.sqlLabel}',
</#list>
  `version`     INT          NOT NULL DEFAULT 0 COMMENT '版本号（乐观锁）',
  `deleted`     TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '逻辑删除(0-未删,1-已删)',
  `create_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_${tableName}_tenant_id` (`tenant_id`)<#list indexedFields as field>,
  KEY `idx_${tableName}_${field.columnName}` (`${field.columnName}`)</#list>
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='${sqlName}';

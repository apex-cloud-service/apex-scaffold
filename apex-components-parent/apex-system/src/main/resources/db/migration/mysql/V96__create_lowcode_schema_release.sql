-- ============================================================
-- V96: 低代码发布快照表与页面版本号（MySQL）
-- ============================================================
-- 脚本用途：
--   1. 为页面元数据补充 schema_version 业务版本号列（与表单表对齐）；
--   2. 新增 lowcode_schema_release 发布快照表，承载不可变版本快照、
--      发布状态（ACTIVE/INACTIVE/ROLLED_BACK）与发布审计信息；
--   3. 回填存量已发布表单/页面为 ACTIVE 快照（幂等）。
-- 前置依赖：V1-V95 已完成；V95 已完成逻辑删除归一与页面路由唯一索引。
-- 影响范围：新增列、新增表、回填快照数据；不修改既有业务数据语义。
-- 幂等性：ADD COLUMN 仅执行一次（Flyway 单次迁移）；回填按唯一键 NOT EXISTS 防重。
-- 数据风险：回填快照 id 使用 900000000/910000000 + 原记录 id，避免与雪花主键冲突。
-- 迁移元信息：版本 V96；执行阶段为低代码平台评审整改批次 B。
-- ============================================================

ALTER TABLE `lowcode_page_schema`
    ADD COLUMN `schema_version` INT NOT NULL DEFAULT 0 COMMENT '页面业务版本号（发布时递增）' AFTER `status`;

CREATE TABLE IF NOT EXISTS `lowcode_schema_release` (
    `id` BIGINT NOT NULL COMMENT '主键ID',
    `tenant_id` VARCHAR(64) NOT NULL COMMENT '租户标识',
    `schema_type` VARCHAR(10) NOT NULL COMMENT 'Schema 类型：FORM / PAGE',
    `schema_code` VARCHAR(100) NOT NULL COMMENT '表单或页面编码',
    `release_version` INT NOT NULL COMMENT '发布版本号（租户+类型+编码内递增）',
    `schema_json` LONGTEXT NOT NULL COMMENT '发布时的 Schema 快照',
    `meta_json` LONGTEXT DEFAULT NULL COMMENT '发布时元数据快照（name/routePath/icon/perms/description）',
    `status` VARCHAR(20) NOT NULL COMMENT '快照状态：ACTIVE / INACTIVE / ROLLED_BACK',
    `published_by` VARCHAR(100) DEFAULT NULL COMMENT '发布人',
    `published_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发布时间',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_lowcode_schema_release_version` (`tenant_id`, `schema_type`, `schema_code`, `release_version`),
    KEY `idx_lowcode_schema_release_status` (`tenant_id`, `schema_type`, `schema_code`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='低代码 Schema 发布快照表';

UPDATE `lowcode_form_schema`
SET `schema_version` = 1
WHERE `status` = 1 AND `schema_version` = 0 AND `deleted` = 0;

UPDATE `lowcode_page_schema`
SET `schema_version` = 1
WHERE `status` = 1 AND `schema_version` = 0 AND `deleted` = 0;

INSERT INTO `lowcode_schema_release`
    (`id`, `tenant_id`, `schema_type`, `schema_code`, `release_version`, `schema_json`, `meta_json`,
     `status`, `published_by`, `published_time`, `create_time`)
SELECT 900000000 + f.`id`, f.`tenant_id`, 'FORM', f.`code`, GREATEST(f.`schema_version`, 1), f.`schema_json`,
       JSON_OBJECT('name', f.`name`, 'description', f.`description`),
       'ACTIVE', 'system', COALESCE(f.`update_time`, CURRENT_TIMESTAMP), CURRENT_TIMESTAMP
FROM `lowcode_form_schema` f
WHERE f.`status` = 1
  AND f.`deleted` = 0
  AND NOT EXISTS (
      SELECT 1 FROM `lowcode_schema_release` r
      WHERE r.`tenant_id` = f.`tenant_id`
        AND r.`schema_type` = 'FORM'
        AND r.`schema_code` = f.`code`
        AND r.`release_version` = GREATEST(f.`schema_version`, 1)
  );

INSERT INTO `lowcode_schema_release`
    (`id`, `tenant_id`, `schema_type`, `schema_code`, `release_version`, `schema_json`, `meta_json`,
     `status`, `published_by`, `published_time`, `create_time`)
SELECT 910000000 + p.`id`, p.`tenant_id`, 'PAGE', p.`code`, GREATEST(p.`schema_version`, 1), p.`schema_json`,
       JSON_OBJECT('name', p.`name`, 'routePath', p.`route_path`, 'icon', p.`icon`,
                   'perms', p.`perms`, 'description', p.`description`),
       'ACTIVE', 'system', COALESCE(p.`update_time`, CURRENT_TIMESTAMP), CURRENT_TIMESTAMP
FROM `lowcode_page_schema` p
WHERE p.`status` = 1
  AND p.`deleted` = 0
  AND NOT EXISTS (
      SELECT 1 FROM `lowcode_schema_release` r
      WHERE r.`tenant_id` = p.`tenant_id`
        AND r.`schema_type` = 'PAGE'
        AND r.`schema_code` = p.`code`
        AND r.`release_version` = GREATEST(p.`schema_version`, 1)
  );

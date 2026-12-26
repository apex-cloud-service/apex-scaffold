-- ============================================================
-- V96: 低代码发布快照表与页面版本号（PostgreSQL）
-- ============================================================
-- 脚本用途：
--   1. 为页面元数据补充 schema_version 业务版本号列（与表单表对齐）；
--   2. 新增 lowcode_schema_release 发布快照表，承载不可变版本快照、
--      发布状态（ACTIVE/INACTIVE/ROLLED_BACK）与发布审计信息；
--   3. 回填存量已发布表单/页面为 ACTIVE 快照（幂等）。
-- 前置依赖：V1-V95 已完成；V95 已完成逻辑删除归一与页面路由唯一索引。
-- 影响范围：新增列、新增表、回填快照数据；不修改既有业务数据语义。
-- 幂等性：ADD COLUMN IF NOT EXISTS / CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS；
--         回填按唯一键 NOT EXISTS 防重。
-- 数据风险：回填快照 id 使用 900000000/910000000 + 原记录 id，避免与雪花主键冲突。
-- 迁移元信息：版本 V96；执行阶段为低代码平台评审整改批次 B。
-- ============================================================

ALTER TABLE lowcode_page_schema
    ADD COLUMN IF NOT EXISTS schema_version INTEGER NOT NULL DEFAULT 0;
COMMENT ON COLUMN lowcode_page_schema.schema_version IS '页面业务版本号（发布时递增）';

CREATE TABLE IF NOT EXISTS lowcode_schema_release (
    id BIGINT NOT NULL,
    tenant_id VARCHAR(64) NOT NULL,
    schema_type VARCHAR(10) NOT NULL,
    schema_code VARCHAR(100) NOT NULL,
    release_version INTEGER NOT NULL,
    schema_json TEXT NOT NULL,
    meta_json TEXT,
    status VARCHAR(20) NOT NULL,
    published_by VARCHAR(100),
    published_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_lowcode_schema_release_version
    ON lowcode_schema_release (tenant_id, schema_type, schema_code, release_version);
CREATE INDEX IF NOT EXISTS idx_lowcode_schema_release_status
    ON lowcode_schema_release (tenant_id, schema_type, schema_code, status);

COMMENT ON TABLE lowcode_schema_release IS '低代码 Schema 发布快照表';
COMMENT ON COLUMN lowcode_schema_release.schema_type IS 'Schema 类型：FORM / PAGE';
COMMENT ON COLUMN lowcode_schema_release.release_version IS '发布版本号（租户+类型+编码内递增）';
COMMENT ON COLUMN lowcode_schema_release.schema_json IS '发布时的 Schema 快照';
COMMENT ON COLUMN lowcode_schema_release.meta_json IS '发布时元数据快照（name/routePath/icon/perms/description）';
COMMENT ON COLUMN lowcode_schema_release.status IS '快照状态：ACTIVE / INACTIVE / ROLLED_BACK';

UPDATE lowcode_form_schema
SET schema_version = 1
WHERE status = 1 AND schema_version = 0 AND deleted = 0;

UPDATE lowcode_page_schema
SET schema_version = 1
WHERE status = 1 AND schema_version = 0 AND deleted = 0;

INSERT INTO lowcode_schema_release
    (id, tenant_id, schema_type, schema_code, release_version, schema_json, meta_json,
     status, published_by, published_time, create_time)
SELECT 900000000 + f.id, f.tenant_id, 'FORM', f.code, GREATEST(f.schema_version, 1), f.schema_json,
       json_build_object('name', f.name, 'description', f.description)::text,
       'ACTIVE', 'system', COALESCE(f.update_time, CURRENT_TIMESTAMP), CURRENT_TIMESTAMP
FROM lowcode_form_schema f
WHERE f.status = 1
  AND f.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM lowcode_schema_release r
      WHERE r.tenant_id = f.tenant_id
        AND r.schema_type = 'FORM'
        AND r.schema_code = f.code
        AND r.release_version = GREATEST(f.schema_version, 1)
  );

INSERT INTO lowcode_schema_release
    (id, tenant_id, schema_type, schema_code, release_version, schema_json, meta_json,
     status, published_by, published_time, create_time)
SELECT 910000000 + p.id, p.tenant_id, 'PAGE', p.code, GREATEST(p.schema_version, 1), p.schema_json,
       json_build_object('name', p.name, 'routePath', p.route_path, 'icon', p.icon,
                         'perms', p.perms, 'description', p.description)::text,
       'ACTIVE', 'system', COALESCE(p.update_time, CURRENT_TIMESTAMP), CURRENT_TIMESTAMP
FROM lowcode_page_schema p
WHERE p.status = 1
  AND p.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM lowcode_schema_release r
      WHERE r.tenant_id = p.tenant_id
        AND r.schema_type = 'PAGE'
        AND r.schema_code = p.code
        AND r.release_version = GREATEST(p.schema_version, 1)
  );

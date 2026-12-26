-- ============================================================
-- V95: 低代码逻辑删除归一与页面路由唯一索引（PostgreSQL）
-- ============================================================
-- 脚本用途：
--   1. 修复低代码逻辑删除唯一键缺陷（LC-01）：将存量已删除记录
--      deleted 从 1 归一为记录主键 id，使同一编码可重复「删除→重建→再删除」；
--      id=1 的已删行保留 deleted=1（非 0 即已删，不与其他行冲突）。
--   2. 为页面路由增加租户内唯一索引（LC-06/LC-07），与 A1 的 deleted=id 方案配套。
-- 前置依赖：V1-V94 已完成；lowcode_form_schema / lowcode_page_schema 存在。
-- 影响范围：仅更新已逻辑删除行的 deleted 值并新增唯一索引。
-- 幂等性：UPDATE 条件限定 deleted = 1 AND id <> 1，重复执行无副作用；
--         CREATE UNIQUE INDEX IF NOT EXISTS 可重复执行；若存在重复 route_path
--         会直接失败中止迁移，避免静默覆盖。
-- 数据风险：存量已删记录 deleted 值变化，仍满足 @TableLogic（非 0 即已删）。
-- 迁移元信息：版本 V95；执行阶段为低代码平台评审整改批次 A。
-- ============================================================

UPDATE lowcode_form_schema
SET deleted = id
WHERE deleted = 1 AND id <> 1;

UPDATE lowcode_page_schema
SET deleted = id
WHERE deleted = 1 AND id <> 1;

CREATE UNIQUE INDEX IF NOT EXISTS uk_lowcode_page_schema_tenant_route
    ON lowcode_page_schema (tenant_id, route_path, deleted);

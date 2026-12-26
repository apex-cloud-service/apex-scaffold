-- ============================================================
-- V103: 低代码数据模型关系补充目标表与目标展示字段（PostgreSQL）
-- ============================================================
-- 脚本用途：
--   支持 many-to-one 跨包目标表联表展示字段，以及 one-to-many 子表查询目标表；
--   target_table / target_display_field 均为可选，缺省时由生成器按同包目标模型或命名约定推导。
-- 前置依赖：V1-V102 已完成。
-- 影响范围：仅新增 lowcode_data_relation 两列，不修改既有数据。
-- 幂等性：ADD COLUMN IF NOT EXISTS 可重复执行。
-- 数据风险：新增列允许 NULL，存量关系元数据保持为空。
-- 迁移元信息：版本 V103；执行阶段为低代码平台评审整改边界收口。
-- ============================================================

ALTER TABLE lowcode_data_relation
    ADD COLUMN IF NOT EXISTS target_table VARCHAR(100),
    ADD COLUMN IF NOT EXISTS target_display_field VARCHAR(100);

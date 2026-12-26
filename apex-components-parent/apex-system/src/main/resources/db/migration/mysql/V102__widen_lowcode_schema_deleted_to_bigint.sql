-- ============================================================
-- V102: 低代码表单/页面逻辑删除标记扩宽为 BIGINT（MySQL）
-- ============================================================
-- 脚本用途：
--   低代码表单/页面采用 @TableLogic 逻辑删除，删除时将 deleted 置为记录主键 id。
--   V93 建表时 deleted 为 INT，雪花主键超过 INT 上限会导致删除失败；
--   本迁移将 deleted 扩宽为 BIGINT，与 V99-V101 新增低代码表保持一致。
-- 前置依赖：V1-V101 已完成。
-- 影响范围：仅修改 lowcode_form_schema / lowcode_page_schema 的 deleted 列类型。
-- 幂等性：MODIFY COLUMN 重复执行结果一致。
-- 数据风险：仅扩宽整数范围，存量 0/1/id 值不丢失。
-- 迁移元信息：版本 V102；执行阶段为低代码平台评审整改边界修复。
-- ============================================================

ALTER TABLE `lowcode_form_schema`
    MODIFY COLUMN `deleted` BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记（0 未删除，非 0 已删除，值为记录主键）';

ALTER TABLE `lowcode_page_schema`
    MODIFY COLUMN `deleted` BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除标记（0 未删除，非 0 已删除，值为记录主键）';

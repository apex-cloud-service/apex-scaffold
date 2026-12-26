-- ============================================================
-- V97: 低代码页面菜单绑定（PostgreSQL）
-- ============================================================
-- 脚本用途：为 lowcode_page_schema 增加菜单登记配置与 sys_menu 关联列，
--          支持发布页面时按配置幂等写入/更新 sys_menu 并在下线/删除时停用。
-- 前置依赖：V1-V96 已完成；sys_menu 存在。
-- 影响范围：lowcode_page_schema 新增 5 列（menu_id/menu_enabled/menu_parent_id/menu_sort/menu_visible）。
-- 幂等性：ADD COLUMN IF NOT EXISTS；新增列均有默认值，不修改存量数据语义。
-- 迁移元信息：版本 V97；执行阶段为低代码平台评审整改批次 B3。
-- ============================================================

ALTER TABLE lowcode_page_schema
    ADD COLUMN IF NOT EXISTS menu_id BIGINT,
    ADD COLUMN IF NOT EXISTS menu_enabled INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS menu_parent_id BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS menu_sort INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS menu_visible INTEGER NOT NULL DEFAULT 1;

COMMENT ON COLUMN lowcode_page_schema.menu_id IS '关联 sys_menu 主键（发布登记菜单后写入）';
COMMENT ON COLUMN lowcode_page_schema.menu_enabled IS '发布时是否登记为菜单（0-否，1-是）';
COMMENT ON COLUMN lowcode_page_schema.menu_parent_id IS '菜单父级 ID（0 表示顶级菜单）';
COMMENT ON COLUMN lowcode_page_schema.menu_sort IS '菜单显示顺序';
COMMENT ON COLUMN lowcode_page_schema.menu_visible IS '菜单是否显示（0-隐藏，1-显示）';

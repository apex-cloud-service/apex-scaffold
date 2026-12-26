-- ============================================================
-- V97: 低代码页面菜单绑定（MySQL）
-- ============================================================
-- 脚本用途：为 lowcode_page_schema 增加菜单登记配置与 sys_menu 关联列，
--          支持发布页面时按配置幂等写入/更新 sys_menu 并在下线/删除时停用。
-- 前置依赖：V1-V96 已完成；sys_menu 存在。
-- 影响范围：lowcode_page_schema 新增 5 列（menu_id/menu_enabled/menu_parent_id/menu_sort/menu_visible）。
-- 幂等性：Flyway 单次迁移；新增列均有默认值，不修改存量数据语义。
-- 迁移元信息：版本 V97；执行阶段为低代码平台评审整改批次 B3。
-- ============================================================

ALTER TABLE `lowcode_page_schema`
    ADD COLUMN `menu_id` BIGINT DEFAULT NULL COMMENT '关联 sys_menu 主键（发布登记菜单后写入）' AFTER `description`,
    ADD COLUMN `menu_enabled` INT NOT NULL DEFAULT 0 COMMENT '发布时是否登记为菜单（0-否，1-是）' AFTER `menu_id`,
    ADD COLUMN `menu_parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '菜单父级 ID（0 表示顶级菜单）' AFTER `menu_enabled`,
    ADD COLUMN `menu_sort` INT NOT NULL DEFAULT 0 COMMENT '菜单显示顺序' AFTER `menu_parent_id`,
    ADD COLUMN `menu_visible` INT NOT NULL DEFAULT 1 COMMENT '菜单是否显示（0-隐藏，1-显示）' AFTER `menu_sort`;

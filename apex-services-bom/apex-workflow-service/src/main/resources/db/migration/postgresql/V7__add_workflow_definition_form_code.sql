-- ============================================================
-- Apex Scaffold - 工作流服务 V7：流程定义关联表单编码（PostgreSQL）
-- ============================================================
-- 【背景】
--   低代码平台需要把已发布的低代码表单（lowcode_form_schema.code）与工作流定义
--   做弱关联，供前端流程发起页按 formCode 渲染表单。
--
-- 【变更】
--   1. wf_workflow_definition 增加可空列 form_code VARCHAR(100)。
--      为空表示该流程不绑定表单，保持既有流程行为不变。
--      该列仅存表单编码，不建立跨库外键，存在性由调用方弱校验。
--   2. 增加 form_code 普通索引，供按表单编码反查流程定义使用。
--
-- 【说明】
--   历史迁移 V1–V6 不修改；本脚本仅做增量 ALTER。
--   表单元数据归属 system 域独立库，与 workflow 库无物理关联。
--
-- @author Apex Team
-- @version 1.0.0
-- @since 1.0.0
-- ============================================================

ALTER TABLE wf_workflow_definition
    ADD COLUMN IF NOT EXISTS form_code VARCHAR(100) DEFAULT NULL;

COMMENT ON COLUMN wf_workflow_definition.form_code IS '关联低代码表单编码（可空，弱关联）';

CREATE INDEX IF NOT EXISTS idx_wf_def_form_code ON wf_workflow_definition (form_code);

-- ============================================================
-- 收敛迁移：删除 apex_system 库中的历史孤儿业务表
-- ============================================================
-- 背景
--   下列表在单体时代由 apex_system 库创建。进入微服务拓扑后，
--   各域已拥有独立的数据库与迁移链：
--     · workflow 域 → apex_workflow 库，由
--       apex-services-bom/apex-workflow-service/src/main/resources/db/migration/**/V1__init_workflow_schema.sql 维护
--     · office 域   → apex_office 库，由
--       apex-services-bom/apex-office-service/src/main/resources/db/migration/**/V1__init_office_schema.sql
--       与 V2__create_off_msg_org.sql 维护
--   经 2026-11-29 全仓核对：apex-system 模块内 workflow/office 的 Java 文件数为 0，
--   即这些表在 apex_system 库内无任何代码消费；表结构亦与各域自有定义不一致
--   （例如 wf_task：本库用 node_key/node_name/due_date，workflow-service 用
--   node_code/task_name/due_time 且带 tenant_id），若两处同时权威将产生歧义。
--
-- 业主决策
--   2026-11-29 业主确认：孤儿表无存量业务数据，可直接删除。
--
-- 为什么用本迁移 DROP，而不删除历史迁移文件
--   Flyway 以「文件名 + 校验和」登记已执行迁移。直接删除历史 V20/V21/V29/V31/V32/V34/V35/V57
--   会使已升级的库在 validate 阶段因 checksum 失配而启动失败。故历史文件保持原样，
--   以新增迁移方式收敛表结构，升级路径对存量库同样安全。
--
-- 幂等性
--   统一使用 DROP TABLE IF EXISTS，对未创建过这些表的库（如全新部署）亦无副作用。
--
-- @author Apex Team
-- @since 1.3.1
-- ============================================================

-- ---------- workflow 域（权威迁移见 apex-workflow-service V1） ----------
DROP TABLE IF EXISTS wf_task;
DROP TABLE IF EXISTS wf_task_history;
DROP TABLE IF EXISTS wf_rollback_history;
DROP TABLE IF EXISTS wf_process_instance;
DROP TABLE IF EXISTS wf_workflow_definition;
DROP TABLE IF EXISTS wf_approval_record;

-- ---------- office 域（权威迁移见 apex-office-service V1/V2） ----------
DROP TABLE IF EXISTS office_platform_app;
DROP TABLE IF EXISTS office_identity_binding;
DROP TABLE IF EXISTS office_organization_mapping;
DROP TABLE IF EXISTS office_sync_task;
DROP TABLE IF EXISTS office_message;
DROP TABLE IF EXISTS office_approval_process;
DROP TABLE IF EXISTS office_calendar_event;
DROP TABLE IF EXISTS office_document_info;

-- ---------- office 域（off_* 前缀历史命名） ----------
DROP TABLE IF EXISTS off_message_template;
DROP TABLE IF EXISTS off_message_recipient;
DROP TABLE IF EXISTS off_message;
DROP TABLE IF EXISTS off_department;
DROP TABLE IF EXISTS off_employee;
DROP TABLE IF EXISTS off_sync_history;

-- ---------- 认证域历史表（权威迁移见 apex-auth-service V44-V65） ----------
-- 说明：以下表在单体时代由本库创建；进入认证中心架构后，认证侧数据统一由
--   apex_auth 库承载（auth_user/auth_session/auth_mfa_config/auth_totp/
--   auth_permission/ip_access_control 等）。经 2026-11-29 核对：
--   · biometric_auth / device_trust / ip_access_control / mfa_config 在 apex-system 内
--     @TableName 映射为 0，属纯 DDL 残留；
--   · oauth2_authorization 在 apex-system 内无 @TableName 映射；
--   · oauth2_registered_client / oauth2_authorization_consent 各仅有 1 处 @TableName，
--     但对应端点已由 apex.features.system-oauth2-endpoints 默认关闭（业主 2026-11-29
--     确认 auth-service 的 oauth2_authorization 体系为唯一权威），故随本收敛迁移一并删除。
DROP TABLE IF EXISTS biometric_auth;
DROP TABLE IF EXISTS device_trust;
DROP TABLE IF EXISTS ip_access_control;
DROP TABLE IF EXISTS mfa_config;
-- ---------- 依赖 oauth2_authorization 的运维视图 ----------
-- v_token_health 于 mysql/V42__add_token_encryption.sql 创建，仅统计 oauth2_authorization
-- 的令牌健康度。该表已随 OAuth2 收口废弃，视图须先于表删除（MySQL 对视图依赖不报错，
-- 但保留悬空视图会误导运维查询）。
DROP VIEW IF EXISTS v_token_health;

DROP TABLE IF EXISTS oauth2_registered_client;
DROP TABLE IF EXISTS oauth2_authorization;
DROP TABLE IF EXISTS oauth2_authorization_consent;
DROP TABLE IF EXISTS oauth2_scope_permission;
DROP TABLE IF EXISTS oauth2_audit_log;
DROP TABLE IF EXISTS oauth2_client_secret_history;
DROP TABLE IF EXISTS oauth2_authorization_backup_v;

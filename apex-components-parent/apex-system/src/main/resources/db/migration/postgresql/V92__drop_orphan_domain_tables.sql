-- ============================================================
-- 收敛迁移：删除 apex_system 库（PostgreSQL）中的历史孤儿业务表
-- ============================================================
-- 与 mysql/V92__drop_orphan_domain_tables.sql 同一意图与同一提交。
-- 差异说明：PostgreSQL 侧 off_* 六表由 postgresql/V42__add_office_platform_tables.sql
--   创建（MySQL 侧同名六表由 mysql/V57__add_office_platform_tables.sql 创建），
--   故本方言同样需要显式删除。
-- 使用 DROP TABLE IF EXISTS 保证对未建表的库幂等。
--
-- 背景与决策依据见 mysql 侧同名迁移的头部说明；
-- 权威迁移位置：apex-workflow-service V1、apex-office-service V1/V2。
--
-- @author Apex Team
-- @since 1.3.1
-- ============================================================

-- ---------- workflow 域 ----------
DROP TABLE IF EXISTS wf_task;
DROP TABLE IF EXISTS wf_task_history;
DROP TABLE IF EXISTS wf_rollback_history;
DROP TABLE IF EXISTS wf_process_instance;
DROP TABLE IF EXISTS wf_workflow_definition;
DROP TABLE IF EXISTS wf_approval_record;

-- ---------- office 域 ----------
DROP TABLE IF EXISTS office_platform_app;
DROP TABLE IF EXISTS office_identity_binding;
DROP TABLE IF EXISTS office_organization_mapping;
DROP TABLE IF EXISTS office_sync_task;
DROP TABLE IF EXISTS office_message;
DROP TABLE IF EXISTS office_approval_process;
DROP TABLE IF EXISTS office_calendar_event;
DROP TABLE IF EXISTS office_document_info;

-- ---------- office 域（off_* 前缀历史命名，PG 侧由 V42 创建） ----------
DROP TABLE IF EXISTS off_message_recipient;
DROP TABLE IF EXISTS off_message_template;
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
-- v_token_health 于 postgresql/V62__align_system_database_schema.sql:305 创建，
-- 直接 SELECT FROM oauth2_authorization。PostgreSQL 对视图依赖严格（2BP01），
-- 必须先删视图再删表，否则 V92 迁移失败（2026-11-29 Testcontainers 实跑发现）。
DROP VIEW IF EXISTS v_token_health;

DROP TABLE IF EXISTS oauth2_registered_client;
DROP TABLE IF EXISTS oauth2_authorization;
DROP TABLE IF EXISTS oauth2_authorization_consent;
DROP TABLE IF EXISTS oauth2_scope_permission;
DROP TABLE IF EXISTS oauth2_audit_log;
DROP TABLE IF EXISTS oauth2_client_secret_history;
DROP TABLE IF EXISTS oauth2_authorization_backup_v;

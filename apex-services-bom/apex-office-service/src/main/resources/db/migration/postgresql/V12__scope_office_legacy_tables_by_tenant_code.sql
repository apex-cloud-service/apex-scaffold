-- BE-104：为仍以 BIGINT 保存租户的四张办公表补充字符串租户列。
-- 保留历史数值，不推断归属，不自动回填；tenant_code 为空的历史行不进入正常业务查询。
-- 新旧 Office 版本不能在同一张表上并行读写。
--
-- 约束口径：
--   1. tenant_code 取已核验的原始租户编码，按 "C" 排序规则逐字节精确比较（区分大小写、不忽略尾部空格），
--      与 office_document_info.tenant_code（V11）一致；
--   2. tenant_id 放宽为可空只为让新写入不再伪造数值；每行至少保留一种租户标识（CHECK），
--      不允许出现两种租户标识都为空的行。

ALTER TABLE office_calendar_event
    ADD COLUMN tenant_code VARCHAR(64) COLLATE "C",
    ALTER COLUMN tenant_id DROP NOT NULL;
COMMENT ON COLUMN office_calendar_event.tenant_code IS '已核验的租户编码；历史行未绑定时为空';
COMMENT ON COLUMN office_calendar_event.tenant_id IS '租户ID（历史数值，仅兼容读取，不参与隔离）';
ALTER TABLE office_calendar_event
    ADD CONSTRAINT chk_office_calendar_event_tenant CHECK (tenant_id IS NOT NULL OR tenant_code IS NOT NULL);
CREATE INDEX idx_office_calendar_tenant_code ON office_calendar_event (tenant_code);

ALTER TABLE office_approval_process
    ADD COLUMN tenant_code VARCHAR(64) COLLATE "C",
    ALTER COLUMN tenant_id DROP NOT NULL;
COMMENT ON COLUMN office_approval_process.tenant_code IS '已核验的租户编码；历史行未绑定时为空';
COMMENT ON COLUMN office_approval_process.tenant_id IS '租户ID（历史数值，仅兼容读取，不参与隔离）';
ALTER TABLE office_approval_process
    ADD CONSTRAINT chk_office_approval_process_tenant CHECK (tenant_id IS NOT NULL OR tenant_code IS NOT NULL);
CREATE INDEX idx_office_approval_tenant_code ON office_approval_process (tenant_code);

-- 幂等键的租户内唯一性改以 tenant_code 为准；旧唯一索引因 tenant_id 可空而不再约束新写入。
ALTER TABLE off_approval_cancel_operation
    ADD COLUMN tenant_code VARCHAR(64) COLLATE "C",
    ALTER COLUMN tenant_id DROP NOT NULL;
COMMENT ON COLUMN off_approval_cancel_operation.tenant_code IS '已核验的租户编码；历史行未绑定时为空';
COMMENT ON COLUMN off_approval_cancel_operation.tenant_id IS '租户ID（历史数值，仅兼容读取，不参与隔离）';
ALTER TABLE off_approval_cancel_operation
    ADD CONSTRAINT chk_off_approval_cancel_operation_tenant
        CHECK (tenant_id IS NOT NULL OR tenant_code IS NOT NULL);
CREATE UNIQUE INDEX uk_off_approval_cancel_operation_code
    ON off_approval_cancel_operation (tenant_code, idempotency_key, deleted);
CREATE INDEX idx_off_approval_cancel_operation_process_code
    ON off_approval_cancel_operation (tenant_code, process_instance_id, deleted);
CREATE INDEX idx_off_approval_cancel_operation_status_code
    ON off_approval_cancel_operation (tenant_code, status, update_time);

ALTER TABLE office_message
    ADD COLUMN tenant_code VARCHAR(64) COLLATE "C",
    ALTER COLUMN tenant_id DROP NOT NULL;
COMMENT ON COLUMN office_message.tenant_code IS '已核验的租户编码；历史行未绑定时为空';
COMMENT ON COLUMN office_message.tenant_id IS '租户ID（历史数值，仅兼容读取，不参与隔离）';
ALTER TABLE office_message
    ADD CONSTRAINT chk_office_message_tenant CHECK (tenant_id IS NOT NULL OR tenant_code IS NOT NULL);
CREATE INDEX idx_office_message_tenant_code_status ON office_message (tenant_code, send_status);
CREATE INDEX idx_office_message_tenant_code_platform ON office_message (tenant_code, platform);

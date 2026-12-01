-- Preserve legacy numeric IDs without inferring document ownership.
ALTER TABLE office_document_info
    ADD COLUMN tenant_code VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NULL,
    MODIFY COLUMN tenant_id BIGINT NULL;

CREATE INDEX idx_office_document_tenant_code ON office_document_info (tenant_code);

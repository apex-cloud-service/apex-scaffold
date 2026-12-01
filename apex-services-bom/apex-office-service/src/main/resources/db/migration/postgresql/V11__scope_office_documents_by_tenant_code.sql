-- Preserve legacy numeric IDs without inferring document ownership.
ALTER TABLE office_document_info
    ADD COLUMN tenant_code VARCHAR(64) COLLATE "C",
    ALTER COLUMN tenant_id DROP NOT NULL;

CREATE INDEX idx_office_document_tenant_code ON office_document_info (tenant_code);

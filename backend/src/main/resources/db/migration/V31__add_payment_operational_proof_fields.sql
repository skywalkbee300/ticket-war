ALTER TABLE payments
    ADD COLUMN provider_code VARCHAR(50) NOT NULL DEFAULT 'TICKET_WAR_SANDBOX',
    ADD COLUMN provider_transaction_id VARCHAR(120),
    ADD COLUMN payment_method_type VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
    ADD COLUMN payment_method_label VARCHAR(80),
    ADD COLUMN receipt_number VARCHAR(80),
    ADD COLUMN supply_amount INTEGER,
    ADD COLUMN vat_amount INTEGER,
    ADD COLUMN cash_receipt_requested BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN tax_invoice_requested BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_payments_provider_transaction_id
    ON payments (provider_transaction_id);

CREATE INDEX idx_payments_receipt_number
    ON payments (receipt_number);

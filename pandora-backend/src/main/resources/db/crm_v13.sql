ALTER TABLE crm_contracts ADD COLUMN compensation_amount DECIMAL(16,2);
ALTER TABLE crm_contracts ADD COLUMN compensation_currency VARCHAR(3);
ALTER TABLE crm_contracts ADD COLUMN compensation_period VARCHAR(16);
ALTER TABLE crm_contracts ADD COLUMN compensation_tax_basis VARCHAR(16);

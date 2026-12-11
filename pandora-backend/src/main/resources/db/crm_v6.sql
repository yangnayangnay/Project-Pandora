ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS party_a_name VARCHAR(160);
ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS party_a_representative VARCHAR(120);
ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS party_b_name VARCHAR(120);
ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS party_b_gender VARCHAR(32);
ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS party_b_id_number VARCHAR(32);
ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS party_b_contact VARCHAR(80);
ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS party_b_address VARCHAR(300);
ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS compensation VARCHAR(1000);

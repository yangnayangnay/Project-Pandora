CREATE TABLE IF NOT EXISTS crm_customer_collaborators (
    customer_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (customer_id, user_id),
    FOREIGN KEY (customer_id) REFERENCES crm_customers(id)
);

ALTER TABLE crm_employee_profiles ADD COLUMN IF NOT EXISTS hired_on DATE;
ALTER TABLE crm_employee_profiles ADD COLUMN IF NOT EXISTS left_on DATE;
ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS signed_on DATE;
ALTER TABLE crm_contracts ADD COLUMN IF NOT EXISTS duties VARCHAR(2000);

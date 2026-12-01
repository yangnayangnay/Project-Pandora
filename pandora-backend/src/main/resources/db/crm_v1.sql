-- Additive only. Never seed, update or reset existing personnel/work records.
CREATE TABLE IF NOT EXISTS crm_customers (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(120) NOT NULL, kind VARCHAR(16) NOT NULL,
 phone VARCHAR(32), email VARCHAR(128), address VARCHAR(300), notes VARCHAR(2000), owner_id BIGINT NOT NULL,
 source VARCHAR(64), external_id VARCHAR(128), revision BIGINT NOT NULL DEFAULT 0, archived INT NOT NULL DEFAULT 0,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 CONSTRAINT crm_customer_owner FOREIGN KEY(owner_id) REFERENCES users(id),
 CONSTRAINT crm_customer_source UNIQUE(source,external_id)
);
CREATE TABLE IF NOT EXISTS crm_contacts (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, customer_id BIGINT NOT NULL, name VARCHAR(120) NOT NULL,
 phone VARCHAR(32), email VARCHAR(128), title VARCHAR(120), FOREIGN KEY(customer_id) REFERENCES crm_customers(id)
);
CREATE TABLE IF NOT EXISTS crm_businesses (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(160) NOT NULL, kind VARCHAR(40) NOT NULL,
 owner_id BIGINT NOT NULL, status VARCHAR(16) NOT NULL, starts_on DATE, ends_on DATE, notes VARCHAR(2000),
 revision BIGINT NOT NULL DEFAULT 0, archived INT NOT NULL DEFAULT 0,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY(owner_id) REFERENCES users(id)
);
CREATE TABLE IF NOT EXISTS crm_business_customers (
 business_id BIGINT NOT NULL, customer_id BIGINT NOT NULL, PRIMARY KEY(business_id,customer_id),
 FOREIGN KEY(business_id) REFERENCES crm_businesses(id), FOREIGN KEY(customer_id) REFERENCES crm_customers(id)
);
CREATE TABLE IF NOT EXISTS crm_participants (
 business_id BIGINT NOT NULL, user_id BIGINT NOT NULL, PRIMARY KEY(business_id,user_id),
 FOREIGN KEY(business_id) REFERENCES crm_businesses(id), FOREIGN KEY(user_id) REFERENCES users(id)
);
CREATE TABLE IF NOT EXISTS crm_business_tasks (
 business_id BIGINT NOT NULL, task_id BIGINT NOT NULL, PRIMARY KEY(business_id,task_id),
 FOREIGN KEY(business_id) REFERENCES crm_businesses(id), FOREIGN KEY(task_id) REFERENCES tasks(id)
);
CREATE TABLE IF NOT EXISTS crm_memberships (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, customer_id BIGINT NOT NULL, system_name VARCHAR(80) NOT NULL,
 name VARCHAR(120) NOT NULL, starts_on DATE, ends_on DATE, notes VARCHAR(1000),
 FOREIGN KEY(customer_id) REFERENCES crm_customers(id)
);
CREATE TABLE IF NOT EXISTS crm_entitlements (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, customer_id BIGINT NOT NULL, membership_id BIGINT NOT NULL,
 name VARCHAR(120) NOT NULL, description VARCHAR(1000), FOREIGN KEY(customer_id) REFERENCES crm_customers(id),
 FOREIGN KEY(membership_id) REFERENCES crm_memberships(id)
);
CREATE TABLE IF NOT EXISTS crm_services (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, customer_id BIGINT NOT NULL, business_id BIGINT,
 membership_id BIGINT, entitlement_id BIGINT, name VARCHAR(160) NOT NULL, occurred_on DATE NOT NULL,
 status VARCHAR(16) NOT NULL, quantity DECIMAL(12,2) NOT NULL, notes VARCHAR(1000), created_by BIGINT NOT NULL,
 FOREIGN KEY(customer_id) REFERENCES crm_customers(id), FOREIGN KEY(business_id) REFERENCES crm_businesses(id),
 FOREIGN KEY(membership_id) REFERENCES crm_memberships(id), FOREIGN KEY(entitlement_id) REFERENCES crm_entitlements(id),
 FOREIGN KEY(created_by) REFERENCES users(id)
);
CREATE TABLE IF NOT EXISTS crm_orders (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, customer_id BIGINT NOT NULL, source VARCHAR(64) NOT NULL,
 external_id VARCHAR(128) NOT NULL, status VARCHAR(40), order_amount DECIMAL(16,2),
 paid_amount DECIMAL(16,2), refund_amount DECIMAL(16,2), synced_at TIMESTAMP,
 FOREIGN KEY(customer_id) REFERENCES crm_customers(id), UNIQUE(source,external_id)
);
CREATE TABLE IF NOT EXISTS crm_employee_profiles (
 user_id BIGINT PRIMARY KEY, duties VARCHAR(2000), business_identity VARCHAR(200),
 revision BIGINT NOT NULL DEFAULT 0, FOREIGN KEY(user_id) REFERENCES users(id)
);
CREATE TABLE IF NOT EXISTS crm_contracts (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, employee_id BIGINT NOT NULL, name VARCHAR(160) NOT NULL,
 starts_on DATE NOT NULL, ends_on DATE NOT NULL, notes VARCHAR(2000), revision BIGINT NOT NULL DEFAULT 0,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(employee_id) REFERENCES users(id)
);
CREATE TABLE IF NOT EXISTS crm_attachments (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, contract_id BIGINT NOT NULL, storage_key VARCHAR(80) NOT NULL UNIQUE,
 name VARCHAR(180) NOT NULL, media_type VARCHAR(80) NOT NULL, byte_size BIGINT NOT NULL,
 created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(contract_id) REFERENCES crm_contracts(id)
);
CREATE TABLE IF NOT EXISTS crm_grants (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, resource_type VARCHAR(16) NOT NULL, resource_id BIGINT NOT NULL,
 user_id BIGINT NOT NULL, permission VARCHAR(24) NOT NULL, configured_by BIGINT NOT NULL,
 configured_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
 UNIQUE(resource_type,resource_id,user_id,permission), FOREIGN KEY(user_id) REFERENCES users(id)
);
CREATE INDEX IF NOT EXISTS crm_owner_idx ON crm_customers(owner_id);
CREATE INDEX IF NOT EXISTS crm_business_owner_idx ON crm_businesses(owner_id);
CREATE INDEX IF NOT EXISTS crm_participant_user_idx ON crm_participants(user_id);
CREATE INDEX IF NOT EXISTS crm_scope_idx ON crm_grants(user_id,resource_type,resource_id);

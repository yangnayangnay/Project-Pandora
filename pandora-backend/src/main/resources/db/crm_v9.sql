ALTER TABLE crm_customers ADD COLUMN IF NOT EXISTS wechat VARCHAR(120);
ALTER TABLE crm_customers ADD COLUMN IF NOT EXISTS city VARCHAR(120);
ALTER TABLE crm_customers ADD COLUMN IF NOT EXISTS birthday DATE;
ALTER TABLE crm_customers ADD COLUMN IF NOT EXISTS referrer VARCHAR(120);
ALTER TABLE crm_customers ADD COLUMN IF NOT EXISTS company VARCHAR(120);
ALTER TABLE crm_customers ADD COLUMN IF NOT EXISTS preferences VARCHAR(500);
ALTER TABLE crm_customers ADD COLUMN IF NOT EXISTS created_by BIGINT REFERENCES users(id);

CREATE TABLE IF NOT EXISTS crm_customer_tags (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(32) NOT NULL UNIQUE, enabled INT NOT NULL DEFAULT 1
);
CREATE TABLE IF NOT EXISTS crm_customer_tag_links (
 customer_id BIGINT NOT NULL REFERENCES crm_customers(id),
 tag_id BIGINT NOT NULL REFERENCES crm_customer_tags(id), PRIMARY KEY(customer_id,tag_id)
);

CREATE TABLE IF NOT EXISTS crm_followups (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 customer_id BIGINT NOT NULL REFERENCES crm_customers(id),
 author_id BIGINT NOT NULL REFERENCES users(id),
 occurred_at TIMESTAMP NOT NULL,
 channel VARCHAR(32) NOT NULL, content VARCHAR(2000) NOT NULL, outcome VARCHAR(64),
 contact_id BIGINT REFERENCES crm_contacts(id),
 next_at TIMESTAMP, next_action VARCHAR(300), done_at TIMESTAMP,
 task_id BIGINT REFERENCES tasks(id), request_id BIGINT REFERENCES task_change_requests(id),
 revision BIGINT NOT NULL DEFAULT 0, updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS crm_followup_time_idx ON crm_followups(customer_id,occurred_at);
CREATE TABLE IF NOT EXISTS crm_followup_history (
 followup_id BIGINT NOT NULL REFERENCES crm_followups(id), revision BIGINT NOT NULL,
 occurred_at TIMESTAMP NOT NULL, channel VARCHAR(32) NOT NULL, content VARCHAR(2000) NOT NULL,
 outcome VARCHAR(64), contact_id BIGINT, next_at TIMESTAMP, next_action VARCHAR(300), done_at TIMESTAMP,
 updated_at TIMESTAMP NOT NULL, PRIMARY KEY(followup_id,revision)
);
CREATE TABLE IF NOT EXISTS crm_followup_files (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, followup_id BIGINT NOT NULL REFERENCES crm_followups(id),
 storage_key VARCHAR(80) NOT NULL UNIQUE, name VARCHAR(180) NOT NULL,
 media_type VARCHAR(64) NOT NULL, byte_size BIGINT NOT NULL
);
ALTER TABLE crm_mall_members ADD COLUMN IF NOT EXISTS banquet_service_id BIGINT REFERENCES crm_services(id);
ALTER TABLE crm_services ADD COLUMN IF NOT EXISTS venue VARCHAR(120);
ALTER TABLE crm_services ADD COLUMN IF NOT EXISTS guests INT;

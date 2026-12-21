CREATE TABLE IF NOT EXISTS crm_callback_links (
 plan_id BIGINT PRIMARY KEY,
 record_id BIGINT NOT NULL UNIQUE,
 FOREIGN KEY (plan_id) REFERENCES crm_followups(id),
 FOREIGN KEY (record_id) REFERENCES crm_followups(id)
);

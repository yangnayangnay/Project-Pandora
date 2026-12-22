ALTER TABLE notifications ADD COLUMN contract_id BIGINT DEFAULT NULL;
ALTER TABLE notifications ADD COLUMN contract_due_on DATE DEFAULT NULL;
ALTER TABLE notifications ADD COLUMN event_key VARCHAR(180) DEFAULT NULL;
ALTER TABLE notifications ADD COLUMN is_active TINYINT NOT NULL DEFAULT 1;
CREATE UNIQUE INDEX idx_notification_event_key ON notifications(event_key);
CREATE TABLE crm_contract_reminder_lock (id INT PRIMARY KEY);
INSERT INTO crm_contract_reminder_lock(id) VALUES(1);

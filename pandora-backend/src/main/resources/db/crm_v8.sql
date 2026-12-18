CREATE TABLE IF NOT EXISTS crm_mall_members (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source VARCHAR(64) NOT NULL,
    member_no VARCHAR(128) NOT NULL,
    nickname VARCHAR(120),
    real_name VARCHAR(120),
    notes VARCHAR(2000),
    ends_on DATE,
    saved_amount DECIMAL(16,2),
    activity_count INT,
    missed_count INT,
    banquet_used BOOLEAN,
    owner_id BIGINT NOT NULL REFERENCES users(id),
    customer_id BIGINT UNIQUE REFERENCES crm_customers(id),
    revision BIGINT NOT NULL DEFAULT 0,
    UNIQUE(source,member_no)
);
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS mall_member_id BIGINT REFERENCES crm_mall_members(id);
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS recipient VARCHAR(120);
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS recipient_phone VARCHAR(32);
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS recipient_address VARCHAR(300);
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS transaction_no VARCHAR(128);
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS carrier VARCHAR(120);
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS tracking_no VARCHAR(128);
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS product_info VARCHAR(2000);
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS ordered_at TIMESTAMP;
ALTER TABLE crm_orders ADD COLUMN IF NOT EXISTS payment_status VARCHAR(40);
CREATE INDEX IF NOT EXISTS crm_orders_member_idx ON crm_orders(mall_member_id);
CREATE INDEX IF NOT EXISTS crm_orders_customer_idx ON crm_orders(customer_id);

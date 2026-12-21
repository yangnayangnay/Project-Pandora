CREATE TABLE crm_mall_import_batches (
 id VARCHAR(36) PRIMARY KEY, source_name VARCHAR(255) NOT NULL, actor_id BIGINT NOT NULL,
 imported_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL, total_rows INT NOT NULL DEFAULT 0,
 linked_rows INT NOT NULL DEFAULT 0, review_rows INT NOT NULL DEFAULT 0
);
CREATE TABLE crm_mall_import_rows (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, batch_id VARCHAR(36) NOT NULL, row_number INT NOT NULL,
 nickname VARCHAR(120), real_name VARCHAR(120), external_order_id VARCHAR(128), customer_id BIGINT,
 outcome VARCHAR(32) NOT NULL, reason VARCHAR(500), returned_amount DECIMAL(16,2),
 UNIQUE(batch_id,row_number), FOREIGN KEY(batch_id) REFERENCES crm_mall_import_batches(id)
);

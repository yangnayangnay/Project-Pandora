CREATE TABLE IF NOT EXISTS crm_customer_tasks (
    customer_id BIGINT NOT NULL,
    task_id BIGINT NOT NULL,
    PRIMARY KEY (customer_id, task_id),
    FOREIGN KEY (customer_id) REFERENCES crm_customers(id),
    FOREIGN KEY (task_id) REFERENCES tasks(id)
);

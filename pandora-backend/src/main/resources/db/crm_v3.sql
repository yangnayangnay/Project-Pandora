CREATE TABLE IF NOT EXISTS crm_membership_options (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, system_name VARCHAR(80) NOT NULL, name VARCHAR(120) NOT NULL,
 notes VARCHAR(1000), enabled INT NOT NULL DEFAULT 1, sort_order INT NOT NULL DEFAULT 0,
 revision BIGINT NOT NULL DEFAULT 0, UNIQUE(system_name,name)
);
CREATE TABLE IF NOT EXISTS crm_entitlement_options (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, membership_option_id BIGINT NOT NULL, name VARCHAR(120) NOT NULL,
 description VARCHAR(1000), enabled INT NOT NULL DEFAULT 1, sort_order INT NOT NULL DEFAULT 0,
 revision BIGINT NOT NULL DEFAULT 0, FOREIGN KEY(membership_option_id) REFERENCES crm_membership_options(id),
 UNIQUE(membership_option_id,name)
);
ALTER TABLE crm_memberships ADD COLUMN IF NOT EXISTS option_id BIGINT REFERENCES crm_membership_options(id);
ALTER TABLE crm_memberships ADD COLUMN IF NOT EXISTS revision BIGINT NOT NULL DEFAULT 0;
ALTER TABLE crm_entitlements ADD COLUMN IF NOT EXISTS option_id BIGINT REFERENCES crm_entitlement_options(id);
ALTER TABLE crm_entitlements ADD COLUMN IF NOT EXISTS revision BIGINT NOT NULL DEFAULT 0;
-- Only the previously requested fictional demonstration definitions become initial catalog choices.
-- Never derive shared options from private, real customer records.
INSERT INTO crm_membership_options(system_name,name)
 SELECT DISTINCT m.system_name,m.name FROM crm_memberships m JOIN crm_customers c ON c.id=m.customer_id
 WHERE c.source='CODEX_CRM_DEMO_20261201' AND NOT EXISTS(
 SELECT 1 FROM crm_membership_options o WHERE o.system_name=m.system_name AND o.name=m.name);
INSERT INTO crm_entitlement_options(membership_option_id,name)
 SELECT DISTINCT o.id,e.name FROM crm_entitlements e JOIN crm_memberships m ON m.id=e.membership_id
 JOIN crm_customers c ON c.id=m.customer_id JOIN crm_membership_options o ON o.system_name=m.system_name AND o.name=m.name
 WHERE c.source='CODEX_CRM_DEMO_20261201' AND NOT EXISTS(
 SELECT 1 FROM crm_entitlement_options p WHERE p.membership_option_id=o.id AND p.name=e.name);

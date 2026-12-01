CREATE TABLE IF NOT EXISTS crm_business_types (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(40) NOT NULL UNIQUE,
 color_index INT NOT NULL DEFAULT 0, sort_order INT NOT NULL DEFAULT 0,
 enabled INT NOT NULL DEFAULT 1, revision BIGINT NOT NULL DEFAULT 0
);
INSERT INTO crm_business_types(name,color_index,sort_order) SELECT '商城会员',0,0 WHERE NOT EXISTS(SELECT 1 FROM crm_business_types WHERE name='商城会员');
INSERT INTO crm_business_types(name,color_index,sort_order) SELECT '演出票务',1,1 WHERE NOT EXISTS(SELECT 1 FROM crm_business_types WHERE name='演出票务');
INSERT INTO crm_business_types(name,color_index,sort_order) SELECT '会员服务',2,2 WHERE NOT EXISTS(SELECT 1 FROM crm_business_types WHERE name='会员服务');
INSERT INTO crm_business_types(name,color_index,sort_order) SELECT '高端私宴',3,3 WHERE NOT EXISTS(SELECT 1 FROM crm_business_types WHERE name='高端私宴');
INSERT INTO crm_business_types(name,color_index,sort_order) SELECT '商业参访',4,4 WHERE NOT EXISTS(SELECT 1 FROM crm_business_types WHERE name='商业参访');
INSERT INTO crm_business_types(name,color_index,sort_order) SELECT '线下沙龙',5,5 WHERE NOT EXISTS(SELECT 1 FROM crm_business_types WHERE name='线下沙龙');
INSERT INTO crm_business_types(name,color_index,sort_order) SELECT '其他服务',6,6 WHERE NOT EXISTS(SELECT 1 FROM crm_business_types WHERE name='其他服务');
ALTER TABLE crm_businesses ADD COLUMN IF NOT EXISTS kind_id BIGINT;
UPDATE crm_businesses SET kind_id=(SELECT id FROM crm_business_types t WHERE t.name=crm_businesses.kind) WHERE kind_id IS NULL;

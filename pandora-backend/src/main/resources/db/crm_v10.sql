-- Keep the nullable column for older database snapshots. Fulfillment now belongs to the customer alone.
UPDATE crm_services SET business_id = NULL WHERE business_id IS NOT NULL;

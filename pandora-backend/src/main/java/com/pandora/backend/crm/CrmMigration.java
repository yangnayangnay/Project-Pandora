package com.pandora.backend.crm;

import org.springframework.stereotype.Component;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;

/** Runs additive CRM DDL even when the existing production schema initializer is disabled. */
@Component
public class CrmMigration implements InitializingBean {
    private final JdbcTemplate db;
    public CrmMigration(JdbcTemplate db) { this.db=db; }
    @Override public void afterPropertiesSet() {
        db.execute("CREATE TABLE IF NOT EXISTS crm_migrations(version INT PRIMARY KEY,applied_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        if(db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=1",Integer.class)==0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v1.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 1 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=1)");
        }
        if(db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=2",Integer.class)==0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v2.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 2 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=2)");
        }
        if(db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=3",Integer.class)==0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v3.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 3 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=3)");
        }
        if(db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=4",Integer.class)==0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v4.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 4 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=4)");
        }
    }
}

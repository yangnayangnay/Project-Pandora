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
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=5", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v5.sql")).execute(db.getDataSource());
            String database = db.execute((org.springframework.jdbc.core.ConnectionCallback<String>)
                    connection -> connection.getMetaData().getDatabaseProductName());
            for (String column : new String[]{"starts_on", "ends_on"}) {
                if ("MySQL".equals(database) || "MariaDB".equals(database))
                    db.execute("ALTER TABLE crm_contracts MODIFY COLUMN " + column + " DATE NULL");
                else
                    db.execute("ALTER TABLE crm_contracts ALTER COLUMN " + column + " DROP NOT NULL");
            }
            db.update("INSERT INTO crm_migrations(version) SELECT 5 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=5)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=6", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v6.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 6 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=6)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=7", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v7.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 7 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=7)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=8", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v8.sql")).execute(db.getDataSource());
            String database = db.execute((org.springframework.jdbc.core.ConnectionCallback<String>)
                    connection -> connection.getMetaData().getDatabaseProductName());
            if ("MySQL".equals(database) || "MariaDB".equals(database)) {
                db.execute("ALTER TABLE crm_orders MODIFY COLUMN customer_id BIGINT NULL");
            } else {
                db.execute("ALTER TABLE crm_orders ALTER COLUMN customer_id DROP NOT NULL");
            }
            db.update("INSERT INTO crm_migrations(version) SELECT 8 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=8)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=9", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v9.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 9 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=9)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=10", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v10.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 10 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=10)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=11", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v11.sql")).execute(db.getDataSource());
            String database = db.execute((org.springframework.jdbc.core.ConnectionCallback<String>)
                    connection -> connection.getMetaData().getDatabaseProductName());
            if ("MySQL".equals(database) || "MariaDB".equals(database))
                db.execute("ALTER TABLE crm_customers MODIFY COLUMN owner_id BIGINT NULL");
            else db.execute("ALTER TABLE crm_customers ALTER COLUMN owner_id DROP NOT NULL");
            db.update("INSERT INTO crm_migrations(version) SELECT 11 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=11)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=12", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v12.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 12 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=12)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=13", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v13.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 13 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=13)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=14", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v14.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 14 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=14)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=15", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v15.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 15 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=15)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=16", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v16.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 16 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=16)");
        }
        if (db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=17", Integer.class) == 0) {
            new ResourceDatabasePopulator(new ClassPathResource("db/crm_v17.sql")).execute(db.getDataSource());
            db.update("INSERT INTO crm_migrations(version) SELECT 17 WHERE NOT EXISTS(SELECT 1 FROM crm_migrations WHERE version=17)");
        }
    }
}

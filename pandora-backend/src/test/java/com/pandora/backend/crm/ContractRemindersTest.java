package com.pandora.backend.crm;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.support.TransactionTemplate;
import com.pandora.backend.notification.NotificationInbox;
import static org.junit.jupiter.api.Assertions.*;

class ContractRemindersTest {
    JdbcTemplate db;
    ContractReminders reminders;
    @BeforeEach void setup(){
        var ds=new DriverManagerDataSource("jdbc:h2:mem:reminder-"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000","sa","");
        new ResourceDatabasePopulator(new FileSystemResource("src/main/resources/db/h2_schema.sql")).execute(ds);
        db=new JdbcTemplate(ds);db.update("DELETE FROM users");
        db.update("INSERT INTO users(id,username,real_name,password_hash,role,approval_status,deleted) VALUES(1,'admin','管理员','p','ADMIN','APPROVED',0),(2,'employee','员工','p','EMPLOYEE','APPROVED',0),(3,'founder','创始人','p','FOUNDER','APPROVED',0),(4,'reader','授权读者','p','EMPLOYEE','APPROVED',0),(5,'former','离职创始人','p','FOUNDER','APPROVED',1),(6,'pending','待审创始人','p','FOUNDER','PENDING',0)");
        new CrmMigration(db).afterPropertiesSet();
        reminders=at("2026-12-18");
    }
    ContractReminders at(String day){return new ContractReminders(db,Clock.fixed(LocalDate.parse(day).atStartOfDay(ContractExpiry.ZONE).toInstant(),ContractExpiry.ZONE));}
    void contract(long id,String end){db.update("INSERT INTO crm_contracts(id,employee_id,name,ends_on) VALUES(?,2,'劳动合同',?)",id,end==null?null:LocalDate.parse(end));}
    int count(String condition){return db.queryForObject("SELECT COUNT(*) FROM notifications WHERE "+condition,Integer.class);}
    @Test void calendarMonthBoundariesIncludingLeapYearsAndShanghaiMidnight(){
        assertFalse(ContractExpiry.due(LocalDate.parse("2027-01-18"),LocalDate.parse("2026-12-17")));
        assertTrue(ContractExpiry.due(LocalDate.parse("2027-01-18"),LocalDate.parse("2026-12-18")));
        assertTrue(ContractExpiry.due(LocalDate.parse("2027-01-18"),LocalDate.parse("2027-01-18")));
        assertFalse(ContractExpiry.due(LocalDate.parse("2027-01-18"),LocalDate.parse("2027-01-19")));
        assertTrue(ContractExpiry.due(LocalDate.parse("2028-03-31"),LocalDate.parse("2028-02-29")));
        assertFalse(ContractExpiry.due(LocalDate.parse("2028-03-31"),LocalDate.parse("2028-02-28")));
        assertTrue(ContractExpiry.due(LocalDate.parse("2027-03-31"),LocalDate.parse("2027-02-28")));
        assertFalse(ContractExpiry.due(null,LocalDate.now()));
        contract(1,"2027-01-18");
        new ContractReminders(db,Clock.fixed(Instant.parse("2026-12-17T16:00:00Z"),ZoneOffset.UTC)).reconcile();
        assertEquals(3,count("is_active=1"));
    }
    @Test void onlyConfirmedRecipientsReceiveOnceAndReadersGainNoPrivateAccess(){
        contract(1,"2027-01-18");
        db.update("INSERT INTO crm_grants(resource_type,resource_id,user_id,permission,configured_by) VALUES('CONTRACT',1,4,'READ',1)");
        reminders.reconcile();reminders.reconcile();
        assertEquals(Set.of(1L,2L,3L),new HashSet<>(db.queryForList("SELECT target_user_id FROM notifications",Long.class)));
        assertEquals(3,count("1=1"));
        var access=new CrmAccess(db);assertFalse(access.contract(2,1,false));assertTrue(access.contract(4,1,false));
        db.update("UPDATE notifications SET is_read=1 WHERE target_user_id=2");
        var created=db.queryForObject("SELECT created_at FROM notifications WHERE target_user_id=2",java.sql.Timestamp.class);
        reminders.reconcile();assertEquals(1,count("target_user_id=2 AND is_read=1"));
        assertEquals(created,db.queryForObject("SELECT created_at FROM notifications WHERE target_user_id=2",java.sql.Timestamp.class));
    }
    @Test void dateEditsClearOldRemindersAndUnreadCountsWithoutDeletingHistory(){
        contract(1,"2027-01-18");reminders.reconcile();
        db.update("UPDATE crm_contracts SET ends_on='2027-01-17' WHERE id=1");reminders.reconcile();
        assertEquals(3,count("is_active=1"));assertEquals(6,count("1=1"));
        var snapshot=new NotificationInbox(db).snapshot(2,0);assertEquals(1,snapshot.getUnreadCount());assertEquals(1,snapshot.getData().size());
        db.update("UPDATE crm_contracts SET ends_on=NULL WHERE id=1");reminders.reconcile();
        assertEquals(0,new NotificationInbox(db).snapshot(2,0).getUnreadCount());assertEquals(6,count("1=1"));
        long cursor=db.queryForObject("SELECT MAX(id) FROM notifications WHERE target_user_id=2",Long.class);
        assertEquals(cursor,new NotificationInbox(db).snapshot(2,cursor).getMaxNotificationId());
        assertTrue(new NotificationInbox(db).snapshot(2,cursor).getData().isEmpty());
        db.update("UPDATE crm_contracts SET ends_on='2027-03-01' WHERE id=1");reminders.reconcile();assertEquals(0,count("is_active=1"));
        db.update("UPDATE crm_contracts SET ends_on='2027-01-18' WHERE id=1");reminders.reconcile();assertEquals(6,count("1=1"));
    }
    @Test void expiryAndLeavingWithdrawActiveNoticesAndOrdinaryNotificationsRemain(){
        contract(1,"2026-12-18");reminders.reconcile();assertEquals(3,count("is_active=1"));
        db.update("INSERT INTO notifications(target_user_id,type,content) VALUES(2,'NEW_TASK','原通知')");
        at("2026-12-19").reconcile();assertEquals(1,count("is_active=1"));
        contract(2,"2027-01-18");reminders.reconcile();
        db.update("UPDATE users SET role='EMPLOYEE' WHERE id=3");reminders.reconcile();assertEquals(0,count("is_active=1 AND target_user_id=3"));
        db.update("UPDATE users SET deleted=1 WHERE id=2");reminders.reconcile();assertEquals(1,count("is_active=1"));
    }
    @Test void concurrentScansAreIdempotent() throws Exception {
        contract(1,"2027-01-18");var pool=Executors.newFixedThreadPool(3);
        try{var jobs=new ArrayList<Future<?>>();for(int i=0;i<6;i++)jobs.add(pool.submit(reminders::reconcile));for(var job:jobs)job.get(15,TimeUnit.SECONDS);}
        finally{pool.shutdownNow();}
        assertEquals(3,count("1=1"));
    }
    @Test void rollbackDoesNotCreateNoticeAndCommitScansFreshData(){
        var tx=new TransactionTemplate(new DataSourceTransactionManager(db.getDataSource()));
        tx.executeWithoutResult(t->{contract(1,"2027-01-18");reminders.afterContractSaved();t.setRollbackOnly();});
        assertEquals(0,count("1=1"));
        tx.executeWithoutResult(t->{contract(2,"2027-01-18");reminders.afterContractSaved();});
        assertEquals(3,count("is_active=1"));
    }
    @Test void enrichmentCoversNoDeadlineFutureTodayAndExpired(){
        Map<String,Object> row=new HashMap<>();ContractExpiry.enrich(row,LocalDate.parse("2026-12-18"));assertEquals("UNSPECIFIED",row.get("expiry_state"));assertNull(row.get("days_remaining"));
        row.put("ends_on","2027-03-31");ContractExpiry.enrich(row,LocalDate.parse("2027-02-28"));assertEquals("EXPIRING",row.get("expiry_state"));assertEquals(31L,row.get("days_remaining"));
        ContractExpiry.enrich(row,LocalDate.parse("2027-02-27"));assertEquals("ACTIVE",row.get("expiry_state"));
        ContractExpiry.enrich(row,LocalDate.parse("2027-03-31"));assertEquals(0L,row.get("days_remaining"));
        ContractExpiry.enrich(row,LocalDate.parse("2027-04-01"));assertEquals("EXPIRED",row.get("expiry_state"));
    }
}

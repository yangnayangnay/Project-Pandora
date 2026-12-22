package com.pandora.backend.crm;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.DependsOn;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.TransactionDefinition;

/** Serializes scans in the database; retained event keys protect read history and deduplication. */
@Service
@DependsOn("crmMigration")
public class ContractReminders {
    private final JdbcTemplate db;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired
    public ContractReminders(JdbcTemplate db){this(db,Clock.system(ContractExpiry.ZONE));}
    ContractReminders(JdbcTemplate db,Clock clock){this.db=db;this.clock=clock;}
    public void afterContractSaved(){
        if(TransactionSynchronizationManager.isActualTransactionActive())
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
                @Override public void afterCommit(){
                    try{reconcile();}catch(RuntimeException error){
                        org.slf4j.LoggerFactory.getLogger(ContractReminders.class).error("Contract reminders will retry on the next scheduled scan",error);
                    }
                }
            });
        else reconcile();
    }
    @Scheduled(initialDelay=10000,fixedDelay=60000)
    public void reconcile(){
        var transaction=new TransactionTemplate(new DataSourceTransactionManager(db.getDataSource()));
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.executeWithoutResult(tx->{
            db.queryForObject("SELECT id FROM crm_contract_reminder_lock WHERE id=1 FOR UPDATE",Integer.class);
            LocalDate today=LocalDate.now(clock.withZone(ContractExpiry.ZONE));
            var valid=new LinkedHashSet<String>();
            var people=db.queryForList("SELECT id,role FROM users WHERE deleted=0 AND approval_status='APPROVED'");
            for(var contract:db.queryForList("""
                    SELECT c.id,c.employee_id,c.name,c.ends_on,COALESCE(NULLIF(TRIM(u.real_name),''),u.username) AS employee_name
                    FROM crm_contracts c JOIN users u ON u.id=c.employee_id
                    WHERE u.deleted=0 AND u.approval_status='APPROVED' AND c.ends_on IS NOT NULL
                    """)){
                LocalDate end=ContractExpiry.date(contract.get("ends_on"));
                if(!ContractExpiry.due(end,today))continue;
                long id=((Number)contract.get("id")).longValue(),employee=((Number)contract.get("employee_id")).longValue();
                String title=Objects.toString(contract.get("name"),"");
                if(title.length()>100)title=title.substring(0,100)+"…";
                String content="合同即将到期："+contract.get("employee_name")+"的《"+title+"》将于"+end+"到期，请及时处理。";
                if(content.length()>255)content=content.substring(0,254)+"…";
                for(var person:people){
                    long user=((Number)person.get("id")).longValue();
                    if(user!=employee&&!Set.of("ADMIN","FOUNDER").contains(person.get("role")))continue;
                    String key="CONTRACT_EXPIRING:"+id+":"+end+":"+user;valid.add(key);
                    var existing=db.queryForList("SELECT id FROM notifications WHERE event_key=?",Long.class,key);
                    if(existing.isEmpty())db.update("""
                            INSERT INTO notifications(target_user_id,type,contract_id,contract_due_on,event_key,content,is_active)
                            VALUES(?,'CONTRACT_EXPIRING',?,?,?,?,1)
                            """,user,id,end,key,content);
                    else db.update("UPDATE notifications SET content=?,is_active=1 WHERE id=?",content,existing.get(0));
                }
            }
            for(var old:db.queryForList("SELECT id,event_key FROM notifications WHERE type='CONTRACT_EXPIRING' AND is_active=1"))
                if(!valid.contains(old.get("event_key")))db.update("UPDATE notifications SET is_active=0 WHERE id=?",old.get("id"));
        });
    }
}

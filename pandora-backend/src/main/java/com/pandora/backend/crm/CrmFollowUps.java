package com.pandora.backend.crm;

import com.pandora.backend.audit.AuditService;
import com.pandora.backend.common.BusinessException;
import com.pandora.backend.common.ErrorCode;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import static com.pandora.backend.crm.CrmService.*;

final class CrmFollowUps {
    static final List<String> CHANNELS=List.of("微信沟通","电话沟通","上门拜访","到店接待","活动接待","私宴接待","会议沟通","其他");
    static final List<String> OUTCOMES=List.of("已联系","暂未接通","等待客户回复","有参与意向","有续费意向","已确认安排","已续费","已参加活动","暂无需求","其他");
    static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    private final JdbcTemplate db;
    private final CrmAccess access;

    CrmFollowUps(JdbcTemplate db,CrmAccess access) {
        this.db=db;
        this.access=access;
    }

    boolean canWrite(long actor,long customer) {
        return access.customer(actor,customer,true) ||
                (!"ADMIN".equals(access.role(actor)) && db.queryForObject(
                    "SELECT COUNT(*) FROM crm_customer_collaborators WHERE customer_id=? AND user_id=?",
                    Integer.class,customer,actor)>0);
    }

    long requireAuthor(long actor,long id) {
        var ids=db.queryForList("""
                SELECT f.customer_id FROM crm_followups f JOIN crm_customers c ON c.id=f.customer_id
                WHERE f.id=? AND f.author_id=? AND c.archived=0 AND f.deleted_at IS NULL
                """,Long.class,id,actor);
        access.require(!ids.isEmpty() && canWrite(actor,ids.get(0)));
        return ids.get(0);
    }

    private LocalDateTime time(Map<String,Object> data,String field,boolean required) {
        String raw=text(data,field,32,required);
        if(raw.isEmpty())return null;
        try {return LocalDateTime.parse(raw).withSecond(0).withNano(0);}
        catch(DateTimeParseException ex){throw invalid("请核对跟进日期和时间");}
    }

    private void snapshot(long id,Object version) {
        int copied=db.update("""
                INSERT INTO crm_followup_history(followup_id,revision,occurred_at,channel,content,outcome,
                    contact_id,next_at,next_action,done_at,updated_at)
                SELECT id,revision,occurred_at,channel,content,outcome,contact_id,next_at,next_action,done_at,updated_at
                FROM crm_followups WHERE id=? AND revision=? AND deleted_at IS NULL
                """,id,revision(version));
        if(copied!=1)throw conflict();
    }

    private static BusinessException conflict(){
        return new BusinessException(ErrorCode.CONFLICT,"记录已经更新，请刷新后核对");
    }

    private void lock(long customer) {
        access.require(!db.queryForList("SELECT id FROM crm_customers WHERE id=? AND archived=0 FOR UPDATE",
                Long.class,customer).isEmpty());
    }

    void delete(long actor,long customer,long id,long revision) {
        lock(customer);
        access.require(requireAuthor(actor,id)==customer);
        snapshot(id,revision);
        if(db.update("""
                UPDATE crm_followups SET deleted_at=CURRENT_TIMESTAMP,updated_at=CURRENT_TIMESTAMP,revision=revision+1
                WHERE id=? AND customer_id=? AND revision=? AND deleted_at IS NULL
                """,id,customer,revision)!=1)throw conflict();
        db.update("UPDATE crm_customers SET updated_at=CURRENT_TIMESTAMP WHERE id=?",customer);
        new AuditService(db).record(actor,"crmFollowDelete","CUSTOMER",customer,"删除跟进","CRM_CHANGE","跟进 #"+id);
    }

    Map<String,Object> save(long actor,long customer,Long id,Map<String,Object> data) {
        fields(data,"channel","content","outcome","occurred_at","contact_id","next_at","next_action","revision");
        lock(customer);
        access.require(canWrite(actor,customer));
        String channel=text(data,"channel",32,true),content=text(data,"content",2000,true);
        String result=text(data,"outcome",64,false),action=text(data,"next_action",300,false);
        if(!CHANNELS.contains(channel)||!result.isBlank()&&!OUTCOMES.contains(result))throw invalid("跟进方式或结果无效");
        var actual=time(data,"occurred_at",true);
        var next=time(data,"next_at",false);
        if(actual.isAfter(LocalDateTime.now(ZONE)))throw invalid("跟进时间不能晚于当前时间");
        if(next!=null&&!next.isAfter(actual))throw invalid("下次联系时间应晚于本次沟通");
        Long contact=data.get("contact_id")==null||"".equals(data.get("contact_id"))?null:number(data.get("contact_id"));
        if(contact!=null) {
            access.require(access.contact(actor,customer));
            if(db.queryForObject("""
                    SELECT COUNT(*) FROM crm_contacts t JOIN crm_customers c ON c.id=t.customer_id
                    WHERE c.kind='ENTERPRISE' AND t.customer_id=? AND t.id=?
                    """,Integer.class,customer,contact)!=1)throw invalid("联系人不属于该企业");
        }
        var response=new LinkedHashMap<String,Object>();
        if(id==null) {
            var keys=new GeneratedKeyHolder();
            Object[] values={customer,actor,actual,channel,content,result,contact,next,action};
            db.update(conn->{
                var stmt=conn.prepareStatement("""
                        INSERT INTO crm_followups(customer_id,author_id,occurred_at,channel,content,outcome,
                            contact_id,next_at,next_action) VALUES(?,?,?,?,?,?,?,?,?)
                        """,new String[]{"id"});
                for(int i=0;i<values.length;i++)stmt.setObject(i+1,values[i]);
                return stmt;
            },keys);
            id=keys.getKey().longValue();
        } else {
            access.require(requireAuthor(actor,id)==customer);
            if(db.queryForObject("""
                    SELECT COUNT(*) FROM crm_callback_links l
                    JOIN crm_followups p ON p.id=l.plan_id JOIN crm_followups r ON r.id=l.record_id
                    WHERE p.deleted_at IS NULL AND r.deleted_at IS NULL AND
                        ((l.plan_id=? AND r.occurred_at<?) OR (l.record_id=? AND p.occurred_at>?))
                    """,Integer.class,id,actual,id,actual)>0)throw invalid("回访时间不能早于原跟进时间");
            snapshot(id,data.get("revision"));
            boolean changeContact=data.containsKey("contact_id") && access.contact(actor,customer);
            int changed=db.update("""
                    UPDATE crm_followups SET occurred_at=?,channel=?,content=?,outcome=?,
                        contact_id=CASE WHEN ? THEN ? ELSE contact_id END,
                        next_at=CASE WHEN done_at IS NULL THEN ? ELSE next_at END,
                        next_action=CASE WHEN done_at IS NULL THEN ? ELSE next_action END,
                        revision=revision+1,updated_at=CURRENT_TIMESTAMP
                    WHERE id=? AND revision=? AND deleted_at IS NULL
                    """,actual,channel,content,result,changeContact,contact,next,action,id,revision(data.get("revision")));
            if(changed!=1)throw conflict();
        }
        db.update("UPDATE crm_customers SET updated_at=CURRENT_TIMESTAMP WHERE id=?",customer);
        new AuditService(db).record(actor,"crmFollow","CUSTOMER",customer,"记录跟进","CRM_CHANGE","跟进 #"+id);
        response.put("id",id);
        return response;
    }

    Map<String,Object> finish(long actor,long customer,long id,Map<String,Object> data) {
        fields(data,"revision","occurred_at","channel","content","outcome","contact_id",
                "next_at","next_action");
        lock(customer);
        access.require(requireAuthor(actor,id)==customer);
        if (text(data,"content",2000,false).isBlank())
            throw invalid("请填写本次回访内容后再完成回访");
        var actual=time(data,"occurred_at",true);
        var plan=db.queryForList("""
                SELECT occurred_at FROM crm_followups
                WHERE id=? AND customer_id=? AND revision=? AND deleted_at IS NULL AND done_at IS NULL AND next_at IS NOT NULL
                """,LocalDateTime.class,id,customer,revision(data.get("revision")));
        if(plan.isEmpty())throw conflict();
        if(actual.isBefore(plan.get(0)))throw invalid("回访时间不能早于原跟进时间");
        snapshot(id,data.get("revision"));
        if(db.update("""
                UPDATE crm_followups SET done_at=?,updated_at=CURRENT_TIMESTAMP,revision=revision+1
                WHERE id=? AND revision=? AND deleted_at IS NULL AND next_at IS NOT NULL AND done_at IS NULL
                """,LocalDateTime.now(ZONE),id,revision(data.get("revision")))!=1)throw conflict();
        // The service transaction covers the snapshot, closing the plan and writing the actual visit.
        var record=save(actor,customer,null,data);
        db.update("INSERT INTO crm_callback_links(plan_id,record_id) VALUES(?,?)",id,record.get("id"));
        new AuditService(db).record(actor,"crmFollowDone","CUSTOMER",customer,"完成回访计划","CRM_CHANGE",
                "跟进 #"+id+"，回访 #"+record.get("id"));
        return record;
    }

    static void localTimes(Map<String,Object> row,String... keys) {
        for(String key:keys)if(row.get(key) instanceof java.sql.Timestamp stamp)
            row.put(key,stamp.toLocalDateTime().toString());
    }

    void populate(long actor,long customer,Map<String,Object> detail) {
        boolean contact=Boolean.TRUE.equals(detail.get("can_contact"));
        boolean write=canWrite(actor,customer) && ((Number)detail.get("archived")).intValue()==0;
        detail.put("can_follow",write);
        var records=db.queryForList("""
                SELECT f.id,f.customer_id,f.author_id,f.occurred_at,f.channel,f.content,f.outcome,f.contact_id,
                    f.next_at,f.next_action,f.done_at,f.revision,f.updated_at,
                    COALESCE(NULLIF(TRIM(u.real_name),''),u.username) AS author_name,
                    visit.id AS callback_id,source_plan.id AS plan_id,origin.plan_id IS NOT NULL AS is_callback,
                    t.name AS contact_name
                FROM crm_followups f JOIN users u ON u.id=f.author_id
                LEFT JOIN crm_callback_links completed ON completed.plan_id=f.id
                LEFT JOIN crm_callback_links origin ON origin.record_id=f.id
                LEFT JOIN crm_followups visit ON visit.id=completed.record_id AND visit.deleted_at IS NULL
                LEFT JOIN crm_followups source_plan ON source_plan.id=origin.plan_id AND source_plan.deleted_at IS NULL
                LEFT JOIN crm_contacts t ON t.id=f.contact_id AND t.customer_id=f.customer_id
                WHERE f.customer_id=? AND f.deleted_at IS NULL ORDER BY f.occurred_at DESC,f.id DESC
                """,customer);
        Map<Long,List<Map<String,Object>>> files=new HashMap<>();
        if(!records.isEmpty()) for(var file:db.queryForList("""
                SELECT a.id,a.name,a.followup_id FROM crm_followup_files a JOIN crm_followups f ON f.id=a.followup_id
                WHERE f.customer_id=? AND f.deleted_at IS NULL ORDER BY a.id
                """,customer)) files.computeIfAbsent(number(file.get("followup_id")),k->new ArrayList<>()).add(file);
        for(var row:records) {
            boolean mine=number(row.get("author_id"))==actor;
            row.put("can_edit",write&&mine);
            row.put("can_delete",write&&mine);
            row.put("can_upload",write&&mine);
            row.put("attachments",files.getOrDefault(number(row.get("id")),List.of()));
            localTimes(row,"occurred_at","next_at","done_at","updated_at");
            if(!contact){row.remove("contact_id");row.remove("contact_name");}
        }
        detail.put("followups",records);
    }
}

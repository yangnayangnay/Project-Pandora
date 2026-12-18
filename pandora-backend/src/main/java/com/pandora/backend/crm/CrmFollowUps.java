package com.pandora.backend.crm;

import com.pandora.backend.audit.AuditService;
import com.pandora.backend.common.BusinessException;
import com.pandora.backend.common.ErrorCode;
import com.pandora.backend.task.TaskChangeService;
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
                WHERE f.id=? AND f.author_id=? AND c.archived=0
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
                FROM crm_followups WHERE id=? AND revision=?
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

    Map<String,Object> save(long actor,long customer,Long id,Map<String,Object> data,TaskChangeService tasks) {
        fields(data,"channel","content","outcome","occurred_at","contact_id","next_at","next_action",
                "task_id","new_task","revision");
        lock(customer);
        access.require(canWrite(actor,customer));
        String channel=text(data,"channel",32,true),content=text(data,"content",2000,true);
        String result=text(data,"outcome",64,false),action=text(data,"next_action",300,false);
        if(!CHANNELS.contains(channel)||!result.isBlank()&&!OUTCOMES.contains(result))throw invalid("跟进方式或结果无效");
        var actual=time(data,"occurred_at",true);
        var next=time(data,"next_at",false);
        if(actual.isAfter(LocalDateTime.now(ZONE)))throw invalid("跟进时间不能晚于当前时间");
        if((next==null)!=action.isBlank() || next!=null&&!next.isAfter(actual))
            throw invalid("下次跟进需填写事项，且计划时间应晚于本次沟通");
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
            Long task=null,request=null;
            if(data.containsKey("task_id")||data.containsKey("new_task")) {
                access.require(access.customer(actor,customer,true));
                if(data.containsKey("task_id")) {
                    if(data.containsKey("new_task")) throw invalid("每次跟进可选择一项任务");
                    task=number(data.get("task_id"));
                    access.require(new CrmTaskLinks(db,access).taskEditable(actor,task));
                    if(db.update("""
                            INSERT INTO crm_customer_tasks(customer_id,task_id) SELECT ?,?
                            WHERE NOT EXISTS(SELECT 1 FROM crm_customer_tasks WHERE customer_id=? AND task_id=?)
                            """,customer,task,customer,task)>0)
                        db.update("UPDATE crm_customers SET revision=revision+1 WHERE id=?",customer);
                } else {
                    if(!(data.get("new_task") instanceof Map<?,?> raw)||tasks==null)throw invalid("任务内容无效");
                    var draft=new LinkedHashMap<String,Object>();
                    raw.forEach((k,v)->draft.put(k.toString(),v));
                    draft.put("customerId",customer);
                    var submission=tasks.submit(actor,"CREATE",null,draft);
                    if(submission.get("id")!=null)task=number(submission.get("id"));
                    if(submission.get("requestId")!=null)request=number(submission.get("requestId"));
                    response.put("task_submissions",List.of(submission));
                }
            }
            var keys=new GeneratedKeyHolder();
            Object[] values={customer,actor,actual,channel,content,result,contact,next,action,task,request};
            db.update(conn->{
                var stmt=conn.prepareStatement("""
                        INSERT INTO crm_followups(customer_id,author_id,occurred_at,channel,content,outcome,
                            contact_id,next_at,next_action,task_id,request_id) VALUES(?,?,?,?,?,?,?,?,?,?,?)
                        """,new String[]{"id"});
                for(int i=0;i<values.length;i++)stmt.setObject(i+1,values[i]);
                return stmt;
            },keys);
            id=keys.getKey().longValue();
        } else {
            access.require(requireAuthor(actor,id)==customer);
            if(data.containsKey("new_task")||data.containsKey("task_id"))throw invalid("不能改写原始任务来源");
            snapshot(id,data.get("revision"));
            boolean changeContact=data.containsKey("contact_id") && access.contact(actor,customer);
            int changed=db.update("""
                    UPDATE crm_followups SET occurred_at=?,channel=?,content=?,outcome=?,
                        contact_id=CASE WHEN ? THEN ? ELSE contact_id END,next_at=?,next_action=?,
                        revision=revision+1,updated_at=CURRENT_TIMESTAMP
                    WHERE id=? AND revision=? AND done_at IS NULL
                    """,actual,channel,content,result,changeContact,contact,next,action,id,revision(data.get("revision")));
            if(changed!=1)throw conflict();
        }
        db.update("UPDATE crm_customers SET updated_at=CURRENT_TIMESTAMP WHERE id=?",customer);
        new AuditService(db).record(actor,"crmFollow","CUSTOMER",customer,"记录跟进","CRM_CHANGE","跟进 #"+id);
        response.put("id",id);
        return response;
    }

    void finish(long actor,long customer,long id,Map<String,Object> data) {
        fields(data,"revision");
        lock(customer);
        access.require(requireAuthor(actor,id)==customer);
        snapshot(id,data.get("revision"));
        if(db.update("""
                UPDATE crm_followups SET done_at=?,updated_at=CURRENT_TIMESTAMP,revision=revision+1
                WHERE id=? AND revision=? AND next_at IS NOT NULL AND done_at IS NULL
                """,LocalDateTime.now(ZONE),id,revision(data.get("revision")))!=1)throw conflict();
        new AuditService(db).record(actor,"crmFollowDone","CUSTOMER",customer,"完成回访计划","CRM_CHANGE","跟进 #"+id);
    }

    static void localTimes(Map<String,Object> row,String... keys) {
        for(String key:keys)if(row.get(key) instanceof java.sql.Timestamp stamp)
            row.put(key,stamp.toLocalDateTime().toString());
    }

    void populate(long actor,long customer,Map<String,Object> detail) {
        boolean contact=Boolean.TRUE.equals(detail.get("can_contact"));
        boolean write=canWrite(actor,customer) && ((Number)detail.get("archived")).intValue()==0;
        detail.put("can_follow",write);
        var visible=new HashMap<Long,Map<String,Object>>();
        for(Object t:(List<?>)detail.get("direct_tasks")) {
            @SuppressWarnings("unchecked") var task=(Map<String,Object>)t;
            visible.put(number(task.get("id")),task);
        }
        var records=db.queryForList("""
                SELECT f.*,COALESCE(NULLIF(TRIM(u.real_name),''),u.username) AS author_name,
                    t.name AS contact_name,r.status AS approval_status,COALESCE(f.task_id,r.task_id) AS linked_id
                FROM crm_followups f JOIN users u ON u.id=f.author_id
                LEFT JOIN crm_contacts t ON t.id=f.contact_id AND t.customer_id=f.customer_id
                LEFT JOIN task_change_requests r ON r.id=f.request_id
                WHERE f.customer_id=? ORDER BY f.occurred_at DESC,f.id DESC
                """,customer);
        Map<Long,List<Map<String,Object>>> files=new HashMap<>();
        if(!records.isEmpty()) for(var file:db.queryForList("""
                SELECT a.id,a.name,a.followup_id FROM crm_followup_files a JOIN crm_followups f ON f.id=a.followup_id
                WHERE f.customer_id=? ORDER BY a.id
                """,customer)) files.computeIfAbsent(number(file.get("followup_id")),k->new ArrayList<>()).add(file);
        for(var row:records) {
            boolean mine=number(row.get("author_id"))==actor;
            row.put("can_edit",write&&mine&&row.get("done_at")==null);
            row.put("can_upload",write&&mine);
            row.put("attachments",files.getOrDefault(number(row.get("id")),List.of()));
            localTimes(row,"occurred_at","next_at","done_at","updated_at");
            if(!contact){row.remove("contact_id");row.remove("contact_name");}
            row.remove("task_id");row.remove("request_id");
            Object linked=row.remove("linked_id");
            if(!mine)row.remove("approval_status");
            if(linked!=null && visible.containsKey(number(linked))){
                var task=visible.get(number(linked));
                task.put("from_followup",true);
                row.put("task_id",linked);row.put("task_name",task.get("name"));
            }
        }
        detail.put("followups",records);
    }
}

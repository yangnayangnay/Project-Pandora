package com.pandora.backend.crm;

import com.pandora.backend.common.*;
import com.pandora.backend.audit.AuditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.sql.Statement;
import java.util.*;

@Service
public class CrmService {
    private final JdbcTemplate db;
    private final CrmAccess access;
    private com.pandora.backend.task.TaskChangeService taskChanges;
    @org.springframework.beans.factory.annotation.Autowired
    public void setTaskChanges(com.pandora.backend.task.TaskChangeService service){taskChanges=service;}
    public static final List<String> BUSINESS_TYPES=List.of("商城会员","演出票务","会员服务","高端私宴","商业参访","线下沙龙","其他服务");
    private static final String CUSTOMER_WITH_OWNER = """
            SELECT c.*,COALESCE(NULLIF(TRIM(u.real_name),''),u.username) AS owner_name
            FROM crm_customers c LEFT JOIN users u ON u.id=c.owner_id
            """;
    public CrmService(JdbcTemplate db,CrmAccess access) { this.db=db; this.access=access; }
    public static BusinessException invalid(String message) { return new BusinessException(ErrorCode.BAD_REQUEST,message); }
    public static long number(Object value) {
        try { long id=new BigDecimal(value.toString()).longValueExact(); if(id<=0) throw invalid("编号格式错误"); return id; }
        catch(Exception e) { throw invalid("编号格式错误"); }
    }
    public static String text(Map<String,Object> data,String key,int max,boolean required) {
        Object raw=data.get(key); if(raw!=null && !(raw instanceof String)) throw invalid(key+"格式错误");
        String value=raw==null?"":raw.toString().trim();
        if((required && value.isEmpty()) || value.length()>max) throw invalid(key+"格式错误");
        return value;
    }
    private static LocalDate date(Map<String,Object> data,String key,boolean required) {
        String raw=text(data,key,10,required); if(raw.isEmpty()) return null;
        try { return LocalDate.parse(raw); } catch(Exception e) { throw invalid("日期格式错误"); }
    }
    private static void dates(LocalDate start,LocalDate end) { if(start!=null && end!=null && start.isAfter(end)) throw invalid("结束日期不能早于开始日期"); }
    static long revision(Object raw) {try{long revision=new BigDecimal(Objects.toString(raw,"-1")).longValueExact();if(revision<0)throw invalid("修订号格式错误");return revision;}catch(NumberFormatException|ArithmeticException error){throw invalid("修订号格式错误");}}
    static void fields(Map<String,Object> data,String... keys) {
        Set<String> allowed=Set.of(keys); for(String key:data.keySet()) if(!allowed.contains(key)) throw invalid("不支持的字段："+key);
    }
    private Map<String,Object> row(String table,long id) {
        var rows=db.queryForList("SELECT * FROM "+table+" WHERE id=?",id);
        if(rows.isEmpty()) throw new BusinessException(ErrorCode.NOT_FOUND); return rows.get(0);
    }
    private long insert(String table,LinkedHashMap<String,Object> values) {
        var key=new GeneratedKeyHolder(); String sql="INSERT INTO "+table+"("+String.join(",",values.keySet())+") VALUES("+String.join(",",Collections.nCopies(values.size(),"?"))+")";
        db.update(connection -> { var s=connection.prepareStatement(sql,new String[]{"id"}); int i=1; for(Object v:values.values()) s.setObject(i++,v); return s; },key);
        return key.getKey().longValue();
    }
    private void update(String table,long id,Map<String,Object> data,LinkedHashMap<String,Object> values) {
        if(!data.containsKey("revision")) throw invalid("缺少资料修订号，请刷新");
        long revision;
        try { revision=new BigDecimal(data.get("revision").toString()).longValueExact(); } catch(Exception e) { throw invalid("修订号格式错误"); }
        List<Object> params=new ArrayList<>(values.values());params.add(id);params.add(revision);
        String set=String.join(",",values.keySet().stream().map(k->k+"=?").toList());
        if(db.update("UPDATE "+table+" SET "+set+",updated_at=CURRENT_TIMESTAMP,revision=revision+1 WHERE id=? AND revision=?",params.toArray())!=1)
            throw new BusinessException(ErrorCode.CONFLICT,"资料已变更，请刷新后重新编辑");
    }
    private void audit(long actor,String type,long id) {
        new AuditService(db).record(actor,"crmWrite",type,id,"业务资料变更（不记录私密正文）","CRM_CHANGE","更新"+type+" #"+id);
    }
    private static LinkedHashMap<String,Object> values(Object... pairs) {
        var map=new LinkedHashMap<String,Object>();for(int i=0;i<pairs.length;i+=2) map.put(pairs[i].toString(),pairs[i+1]);return map;
    }
    private List<Long> ids(Map<String,Object> data,String field) {
        Object raw=data.getOrDefault(field,List.of()); if(!(raw instanceof List<?> list) || list.size()>200) throw invalid("关联列表格式错误");
        return list.stream().map(CrmService::number).distinct().toList();
    }
    private void employee(long user) {
        if("ADMIN".equals(access.role(user))) throw invalid("负责人或参与人不能是管理员");
    }
    public List<Map<String,Object>> customers(long actor,String q,String kind) {
        access.role(actor); var output=new ArrayList<Map<String,Object>>(); String term=Objects.toString(q,"").trim().toLowerCase(Locale.ROOT);
        for(var r:db.queryForList(CUSTOMER_WITH_OWNER+" WHERE c.archived=0 ORDER BY c.updated_at DESC,c.id DESC")) {
            long id=((Number)r.get("id")).longValue(); if(!access.customer(actor,id,false)) continue;
            if(kind!=null && !kind.isBlank() && !kind.equals(r.get("kind"))) continue;
            sanitizeCustomer(actor,r); output.add(r);
        }
        new CrmCustomerOverview(db).enrich(output);
        if(!term.isEmpty())output.removeIf(r->List.of("name","phone","email","mall_nickname").stream()
                .noneMatch(key->Objects.toString(r.get(key),"").toLowerCase(Locale.ROOT).contains(term)));
        return output;
    }
    private void sanitizeCustomer(long actor,Map<String,Object> r) {
        long id=((Number)r.get("id")).longValue(); boolean contact=access.contact(actor,id);
        if(r.get("created_by") instanceof Number creator)r.put("creator_name",db.queryForObject(
                "SELECT COALESCE(NULLIF(TRIM(real_name),''),username) FROM users WHERE id=?",String.class,creator));
        if(!contact) for(String key:List.of("phone","email","address","notes","external_id",
                "wechat","city","birthday","birthday_calendar","birthday_basis","company","referrer","preferences")) r.remove(key);
        r.put("can_edit",access.customer(actor,id,true) && contact);r.put("can_contact",contact);
        r.put("can_manage",access.customer(actor,id,true));
        boolean manager=CrmAccess.customerManager(access.role(actor));
        r.put("can_delete",manager);
        r.put("can_view_all_orders",manager);
        r.put("can_order",manager||access.grant(actor,"CUSTOMER",id,"ORDER"));
        r.put("responsible_people", db.queryForList("""
                SELECT u.id, COALESCE(NULLIF(TRIM(u.real_name),''),u.username) AS name
                FROM users u WHERE u.id=? OR EXISTS (
                    SELECT 1 FROM crm_customer_collaborators c WHERE c.customer_id=? AND c.user_id=u.id)
                ORDER BY CASE WHEN u.id=? THEN 0 ELSE 1 END,u.id
                """, r.get("owner_id"), id, r.get("owner_id")));
        r.put("collaborator_ids", db.queryForList(
                "SELECT user_id FROM crm_customer_collaborators WHERE customer_id=? ORDER BY user_id", Long.class, id));
    }
    public Map<String,Object> customer(long actor,long id) {
        access.require(access.customer(actor,id,false));
        var r=db.queryForMap(CUSTOMER_WITH_OWNER+" WHERE c.id=?",id);
        sanitizeCustomer(actor,r);
        r.put("contacts",access.contact(actor,id)?db.queryForList("SELECT * FROM crm_contacts WHERE customer_id=? ORDER BY id",id):List.of());
        r.put("memberships",db.queryForList("SELECT * FROM crm_memberships WHERE customer_id=? ORDER BY id DESC",id));
        r.put("entitlements",db.queryForList("SELECT * FROM crm_entitlements WHERE customer_id=? AND archived=0 ORDER BY id DESC",id));
        r.put("services",services(id));
        r.put("businesses",businesses(actor,"",null).stream().filter(b->db.queryForObject("SELECT COUNT(*) FROM crm_business_customers WHERE business_id=? AND customer_id=?",Integer.class,b.get("id"),id)>0).toList());
        r.put("direct_tasks",new CrmCustomerTasks(db,access).visibleTasks(actor,id));
        new CrmMallMembers(db,access).populate(id,r);
        new CrmCustomerOverview(db).enrich(List.of(r));
        new CrmFollowUps(db,access).populate(actor,id,r);
        if(r.get("created_by") instanceof Number creator)r.put("creator_name",db.queryForObject(
                "SELECT COALESCE(NULLIF(TRIM(real_name),''),username) FROM users WHERE id=?",String.class,creator));
        r.put("order_connection","NOT_CONNECTED");return r;
    }
    @Transactional public void archiveCustomer(long actor,long id,long revision){
        access.require(CrmAccess.customerManager(access.role(actor)));
        if(db.update("""
                UPDATE crm_customers SET archived=1,revision=revision+1,updated_at=CURRENT_TIMESTAMP
                WHERE id=? AND archived=0 AND revision=?
                """,id,revision)!=1)
            throw new BusinessException(ErrorCode.CONFLICT,"客户已删除或档案已更新，请刷新后核对");
        new AuditService(db).record(actor,"crmArchiveCustomer","CUSTOMER",id,"删除客户档案",
                "CRM_CHANGE","归档客户 #"+id);
    }

    @Transactional public Map<String,Object> saveCustomer(long actor,Long id,Map<String,Object> data) {
        fields(data,"name","kind","phone","email","address","notes","owner_id","source","external_id","revision",
                "acknowledge_duplicate","membership_selections","collaborator_ids","wechat","city","birthday","birthday_calendar","birthday_basis",
                "referrer","company","preferences","contacts");
        if(id!=null && data.containsKey("contacts")) throw invalid("请在企业联系人中单独修改联系人");
        if(id==null)access.role(actor);
        else {access.require(access.customer(actor,id,true));access.require(access.contact(actor,id));}
        String name=text(data,"name",120,true),kind=text(data,"kind",16,true),phone=text(data,"phone",32,false),email=text(data,"email",128,false);
        if(!Set.of("PERSON","ENTERPRISE").contains(kind)) throw invalid("客户类型错误");
        if(!phone.isEmpty() && !phone.matches("[+0-9() -]{5,32}")) throw invalid("联系方式格式错误");
        if(!email.isEmpty() && !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw invalid("邮箱格式错误");
        Long previousOwner=id==null?null:(Long)row("crm_customers",id).get("owner_id");
        Long owner=previousOwner;
        if(data.containsKey("owner_id")) {
            owner=data.get("owner_id")==null||data.get("owner_id").toString().isBlank()?null:number(data.get("owner_id"));
            if(owner!=null) employee(owner);
            if(!CrmAccess.customerManager(access.role(actor))&&!Objects.equals(previousOwner,owner))
                throw new BusinessException(ErrorCode.FORBIDDEN,"仅管理员或创始人可分配或变更客户负责人");
        }
        List<Long> collaborators = data.containsKey("collaborator_ids") ? customerCollaborators(data, owner==null?0:owner) : null;
        if(id!=null&&data.containsKey("owner_id")&&!Objects.equals(previousOwner,owner)&&collaborators==null){
            Long assignedOwner=owner;
            collaborators=db.queryForList("SELECT user_id FROM crm_customer_collaborators WHERE customer_id=? ORDER BY user_id",Long.class,id)
                    .stream().filter(person->!Objects.equals(assignedOwner,person)).toList();
        }
        if(!Boolean.TRUE.equals(data.get("acknowledge_duplicate")) && ((!phone.isEmpty() && db.queryForObject("SELECT COUNT(*) FROM crm_customers WHERE archived=0 AND phone=? AND id<>?",Integer.class,phone,id==null?-1:id)>0)
                || (!email.isEmpty() && db.queryForObject("SELECT COUNT(*) FROM crm_customers WHERE archived=0 AND LOWER(email)=LOWER(?) AND id<>?",Integer.class,email,id==null?-1:id)>0)))
            throw new BusinessException(ErrorCode.CONFLICT,"联系方式可能重复，请核对后确认独立建档；不会自动合并");
        String source=text(data,"source",64,false),external=text(data,"external_id",128,false);
        if(source.isEmpty()!=external.isEmpty()) throw invalid("数据来源与外部编号需要同时填写");
        if(!external.isEmpty() && db.queryForObject("SELECT COUNT(*) FROM crm_customers WHERE source=? AND external_id=? AND id<>?",Integer.class,source,external,id==null?-1:id)>0)
            throw new BusinessException(ErrorCode.CONFLICT,"该来源编号已关联客户，不能重复建档");
        var v=values("name",name,"kind",kind,"phone",phone,"email",email,"address",text(data,"address",300,false),"notes",text(data,"notes",2000,false),"owner_id",owner,"source",source.isEmpty()?null:source,"external_id",external.isEmpty()?null:external);
        if(id==null)v.put("created_by",actor);
        for(String key:List.of("wechat","city","company","referrer","preferences"))
            if(data.containsKey(key))v.put(key,text(data,key,key.equals("preferences")?500:120,false));
        if(data.containsKey("birthday")) {
            LocalDate birthday=date(data,"birthday",false);
            if(birthday!=null&&(!"LUNAR".equals(data.get("birthday_calendar"))||"SOLAR".equals(data.get("birthday_basis")))&&birthday.isAfter(LocalDate.now(CrmFollowUps.ZONE)))throw invalid("生日不能晚于今天");
            v.put("birthday",birthday);
        }
        if(data.containsKey("birthday_basis")){
            String basis=text(data,"birthday_basis",16,true);
            if(!Set.of("CALENDAR","SOLAR").contains(basis))throw invalid("生日日期基准无效");
            v.put("birthday_basis",basis);
        }
        if(data.containsKey("birthday_calendar")) {
            String calendar=text(data,"birthday_calendar",16,false);
            if(calendar.isEmpty())calendar="GREGORIAN";
            if(!Set.of("GREGORIAN","LUNAR").contains(calendar))throw invalid("生日历法无效");
            v.put("birthday_calendar",calendar);
        }
        try {if(id==null) id=insert("crm_customers",v);else update("crm_customers",id,data,v);}
        catch(org.springframework.dao.DuplicateKeyException error) {throw new BusinessException(ErrorCode.CONFLICT,"来源编号已存在，请核对客户关联");}
        if (collaborators != null) replaceCustomerCollaborators(id, collaborators);
        if(data.containsKey("contacts")) {
            if(!(data.get("contacts") instanceof List<?> contacts)) throw invalid("联系人列表格式错误");
            if(!contacts.isEmpty()) requireContactEditor(actor,id);
            int index=0;
            for(Object entry:contacts) {
                index++;
                if(!(entry instanceof Map<?,?> raw))throw invalid("联系人格式错误");
                var contact=new LinkedHashMap<String,Object>();
                raw.forEach((k,vv)->contact.put(k.toString(),vv));
                fields(contact,"name","title","phone","email");
                if(contact.values().stream().allMatch(value->value==null || value.toString().isBlank()))continue;
                var values=contactValues(contact,"第"+index+"位联系人");
                values.put("customer_id",id);
                insert("crm_contacts",values);
            }
        }
        if(data.containsKey("membership_selections"))new CrmMembershipOptions(db,access).apply(actor,id,data.get("membership_selections"));
        audit(actor,"CUSTOMER",id);return customer(actor,id);
    }
    @Transactional public Map<String,Object> saveCustomerCollaborators(long actor, long id, Map<String,Object> data) {
        access.require(access.customer(actor, id, true));
        fields(data, "collaborator_ids", "revision");
        Object rawOwner = row("crm_customers", id).get("owner_id");
        long owner = rawOwner instanceof Number n ? n.longValue() : 0;
        var collaborators = customerCollaborators(data, owner);
        // An unassigned customer can still have collaborators who review the follow-up history.
        update("crm_customers", id, data, values("owner_id", rawOwner));
        replaceCustomerCollaborators(id, collaborators);
        audit(actor, "CUSTOMER", id);
        return customer(actor, id);
    }

    private List<Long> customerCollaborators(Map<String,Object> data, long owner) {
        if (!data.containsKey("collaborator_ids")) throw invalid("请选择协同负责人");
        var collaborators = ids(data, "collaborator_ids");
        if (collaborators.size() != ((List<?>) data.get("collaborator_ids")).size() || collaborators.contains(owner))
            throw invalid("客户负责人不可重复");
        for (long collaborator : collaborators) employee(collaborator);
        return collaborators;
    }

    private void replaceCustomerCollaborators(long id, List<Long> collaborators) {
        db.update("DELETE FROM crm_customer_collaborators WHERE customer_id=?", id);
        for (long collaborator : collaborators)
            db.update("INSERT INTO crm_customer_collaborators(customer_id,user_id) VALUES(?,?)", id, collaborator);
    }
    public Map<String,Object> membershipOptions(long actor){return new CrmMembershipOptions(db,access).catalog(actor);}
    @Transactional public Map<String,Object> saveMembershipOption(long actor,String kind,Long id,Map<String,Object> data){return Map.of("id",new CrmMembershipOptions(db,access).saveOption(actor,kind,id,data));}
    @Transactional public Map<String,Object> saveMembershipSelections(long actor,long customer,Map<String,Object> data){CrmMembershipOptions.fields(data,"membership_selections");new CrmMembershipOptions(db,access).apply(actor,customer,data.get("membership_selections"));audit(actor,"CUSTOMER",customer);return customer(actor,customer);}
    public List<Map<String,Object>> businesses(long actor,String q,Long employee) {
        access.role(actor);var out=new ArrayList<Map<String,Object>>();String term=Objects.toString(q,"").trim().toLowerCase(Locale.ROOT);
        for(var r:db.queryForList("SELECT b.*,COALESCE(NULLIF(u.real_name,''),u.username) AS owner_name FROM crm_businesses b LEFT JOIN users u ON u.id=b.owner_id WHERE b.archived=0 ORDER BY b.id DESC")) {
            long id=((Number)r.get("id")).longValue(); if(!access.business(actor,id,false)||!r.get("name").toString().toLowerCase(Locale.ROOT).contains(term)) continue;
            if(employee!=null && ((Number)r.get("owner_id")).longValue()!=employee && db.queryForObject("SELECT COUNT(*) FROM crm_participants WHERE business_id=? AND user_id=?",Integer.class,id,employee)==0) continue;
            r.put("can_edit",access.business(actor,id,true));
            r.put("participant_ids",db.queryForList("SELECT user_id FROM crm_participants WHERE business_id=?",Long.class,id));
            r.put("customer_ids", visibleBusinessCustomers(actor, id).stream().map(c -> c.get("id")).toList());
            r.put("task_ids",db.queryForList("SELECT l.task_id FROM crm_business_tasks l JOIN tasks t ON t.id=l.task_id WHERE l.business_id=? AND t.deleted=0 AND (t.dispatcher_id=? OR t.assignee_id=? OR EXISTS(SELECT 1 FROM task_assignees a WHERE a.task_id=t.id AND a.user_id=?))",Long.class,id,actor,actor,actor));out.add(r);
        }return out;
    }
    public Map<String,Object> business(long actor,long id) {
        access.require(access.business(actor,id,false));var r=row("crm_businesses",id);
        r.put("owner_name",db.queryForObject("SELECT COALESCE(NULLIF(real_name,''),username) FROM users WHERE id=?",String.class,r.get("owner_id")));
        r.put("can_edit",access.business(actor,id,true));
        var customers = visibleBusinessCustomers(actor, id);
        r.put("customers", customers);
        r.put("participants",db.queryForList("SELECT u.id,u.real_name,u.username FROM users u JOIN crm_participants p ON p.user_id=u.id WHERE p.business_id=?",id));
        r.put("customer_ids", customers.stream().map(c -> c.get("id")).toList());
        r.put("participant_ids",db.queryForList("SELECT user_id FROM crm_participants WHERE business_id=?",Long.class,id));
        r.put("tasks",db.queryForList("SELECT t.id,t.name FROM tasks t JOIN crm_business_tasks l ON l.task_id=t.id WHERE l.business_id=? AND t.deleted=0 AND (t.dispatcher_id=? OR t.assignee_id=? OR EXISTS(SELECT 1 FROM task_assignees a WHERE a.task_id=t.id AND a.user_id=?))",id,actor,actor,actor));
        r.put("task_ids",((List<Map<String,Object>>)r.get("tasks")).stream().map(t->t.get("id")).toList());
        return r;
    }
    List<Map<String,Object>> visibleBusinessCustomers(long actor, long business) {
        return db.queryForList("""
                SELECT c.id,c.name,c.kind FROM crm_customers c
                JOIN crm_business_customers l ON c.id=l.customer_id WHERE l.business_id=? ORDER BY c.id
                """, business).stream()
                .filter(customer -> access.customer(actor, ((Number) customer.get("id")).longValue(), false))
                .toList();
    }
    @Transactional public Map<String,Object> saveBusiness(long actor,Long id,Map<String,Object> data) {
        fields(data,"name","kind","owner_id","status","starts_on","ends_on","notes","customer_ids","participant_ids","task_ids","new_tasks","revision","customer_context","context_task_id");
        if(id==null) access.creator(actor);else access.require(access.business(actor,id,true));
        String name=text(data,"name",160,true),kind=text(data,"kind",40,true),status=text(data,"status",16,true);
        long kindId=new CrmBusinessTypes(db,access).resolve(kind,id);
        if(!Set.of("PLANNED","IN_PROGRESS","COMPLETED","CANCELLED").contains(status)) throw invalid("业务类型或状态错误");
        long owner=data.containsKey("owner_id")?number(data.get("owner_id")):actor;employee(owner);
        LocalDate starts=date(data,"starts_on",false),ends=date(data,"ends_on",false);dates(starts,ends);
        List<Long> customers=ids(data,"customer_ids"),participants=ids(data,"participant_ids"),tasks=ids(data,"task_ids");
        Long contextTask = data.containsKey("context_task_id") ? number(data.get("context_task_id")) : null;
        if (contextTask != null && (id != null || !tasks.isEmpty()))
            throw invalid("请从任务提交当前业务关联");
        if (id == null && (Boolean.TRUE.equals(data.get("customer_context")) || contextTask != null) && customers.isEmpty())
            throw invalid("请选择至少一个可查看的关联客户");
        for(long customer:customers) access.require(access.customer(actor,customer,false));
        for(long participant:participants) employee(participant);
        for(long task:tasks) access.require(db.queryForObject("SELECT COUNT(*) FROM tasks t WHERE t.id=? AND t.deleted=0 AND (t.dispatcher_id=? OR t.assignee_id=? OR EXISTS(SELECT 1 FROM task_assignees a WHERE a.task_id=t.id AND a.user_id=?))",Integer.class,task,actor,actor,actor)>0);
        CrmTaskLinks links=new CrmTaskLinks(db,access);links.validateBusinessTasks(actor,tasks,owner,participants);
        var v=values("name",name,"kind",kind,"kind_id",kindId,"status",status,"owner_id",owner,"starts_on",starts,"ends_on",ends,"notes",text(data,"notes",2000,false));
        if(id==null) id=insert("crm_businesses",v);else update("crm_businesses",id,data,v);
        var previousCustomers = db.queryForList("SELECT customer_id FROM crm_business_customers WHERE business_id=?", Long.class, id);
        for (long previous : previousCustomers) {
            if (data.containsKey("customer_ids") && !customers.contains(previous) && access.customer(actor, previous, false))
                db.update("DELETE FROM crm_business_customers WHERE business_id=? AND customer_id=?", id, previous);
        }
        for (long customer : customers) {
            if (!previousCustomers.contains(customer))
                db.update("INSERT INTO crm_business_customers(business_id,customer_id) VALUES(?,?)", id, customer);
        }
        db.update("DELETE FROM crm_participants WHERE business_id=?",id);for(long user:participants) db.update("INSERT INTO crm_participants(business_id,user_id) VALUES(?,?)",id,user);
        var allTasks=new LinkedHashSet<>(tasks);
        var visibleTaskIds=visibleTasks(actor).stream().map(t->((Number)t.get("id")).longValue()).toList();
        for(Long previous:db.queryForList("SELECT task_id FROM crm_business_tasks WHERE business_id=?",Long.class,id))
            if(!visibleTaskIds.contains(previous)) allTasks.add(previous);
        for(long retained:allTasks)links.requireOverlap(links.assignees(retained),owner,participants);
        db.update("DELETE FROM crm_business_tasks WHERE business_id=?",id);for(long task:allTasks) db.update("INSERT INTO crm_business_tasks(business_id,task_id) VALUES(?,?)",id,task);
        var submissions=new ArrayList<Map<String,Object>>();Object prepared=data.getOrDefault("new_tasks",List.of());
        if (contextTask != null) {
            if (taskChanges == null) throw invalid("任务服务暂不可用");
            submissions.add(taskChanges.submit(actor, "UPDATE", contextTask, Map.of("addBusinessId", id)));
        }
        if(!(prepared instanceof List<?> drafts)||drafts.size()>20)throw invalid("新增任务列表格式错误");
        for(Object draft:drafts){if(!(draft instanceof Map<?,?>))throw invalid("新增任务格式错误");if(taskChanges==null)throw invalid("任务服务暂不可用");
            var task=new LinkedHashMap<String,Object>((Map<String,Object>)draft);var related=new LinkedHashSet<Long>();
            if(task.containsKey("businessIds"))related.addAll(links.ids(task.get("businessIds")));related.add(id);task.put("businessIds",new ArrayList<>(related));
            submissions.add(taskChanges.submit(actor,"CREATE",null,task));
        }
        audit(actor,"BUSINESS",id);return Map.of("id",id,"task_submissions",submissions);
    }
    public List<Map<String,Object>> visibleTasks(long actor) {
        access.role(actor);
        return db.queryForList("SELECT t.id,t.name FROM tasks t WHERE t.deleted=0 AND (t.dispatcher_id=? OR t.assignee_id=? OR EXISTS(SELECT 1 FROM task_assignees a WHERE a.task_id=t.id AND a.user_id=?)) ORDER BY t.id DESC",actor,actor,actor);
    }
    @Transactional public Map<String,Object> follow(long actor,long customer,Long id,Map<String,Object> data){
        return new CrmFollowUps(db,access).save(actor,customer,id,data);
    }

    @Transactional public void deleteFollow(long actor,long customer,long id,long revision){
        new CrmFollowUps(db,access).delete(actor,customer,id,revision);
    }

    @Transactional public Map<String,Object> completeFollow(long actor,long customer,long id,Map<String,Object> data){
        return new CrmFollowUps(db,access).finish(actor,customer,id,data);
    }

    @org.springframework.beans.factory.annotation.Autowired private CrmAttachments attachments;

    @Transactional(rollbackFor=java.io.IOException.class)
    public Map<String,Object> followWithFiles(long actor,long customer,Long editId,Long planId,
            Map<String,Object> data,List<org.springframework.web.multipart.MultipartFile> files) throws java.io.IOException {
        if(editId!=null&&planId!=null)throw invalid("不能同时修改跟进和完成计划");
        if(files.isEmpty()||files.stream().mapToLong(file->file.getSize()).sum()>5L*1024*1024)
            throw invalid("请选择合计不超过5MB的跟进附件");
        var result=planId!=null?completeFollow(actor,customer,planId,data):follow(actor,customer,editId,data);
        for(var file:files)attachments.uploadFollow(actor,number(result.get("id")),file);
        return result;
    }

    public List<Map<String,Object>> followHistory(long actor,long customer,long id){
        access.require(access.customer(actor,customer,false));
        var rows=db.queryForList("""
                SELECT h.occurred_at,h.channel,h.content,h.outcome,h.next_at,h.next_action,h.updated_at,h.revision
                FROM crm_followup_history h JOIN crm_followups f ON h.followup_id=f.id
                WHERE f.customer_id=? AND f.id=? AND f.deleted_at IS NULL ORDER BY h.revision DESC
                """,customer,id);
        for(var item:rows)CrmFollowUps.localTimes(item,"occurred_at","next_at","updated_at");
        return rows;
    }

    @Transactional public void banquet(long actor,long customer,Map<String,Object> data) {
        fields(data,"member_id","revision","used","occurred_on","venue","guests","notes");
        access.require(access.customer(actor,customer,true));
        if(!(data.get("used") instanceof Boolean used))throw invalid("请选择宴请使用状态");
        long member=number(data.get("member_id"));
        var members=db.queryForList("""
                SELECT m.banquet_service_id,m.banquet_used FROM crm_mall_members m
                JOIN crm_customers c ON c.id=m.customer_id
                WHERE m.id=? AND c.id=? AND c.archived=0 AND m.revision=? FOR UPDATE
                """,member,customer,revision(data.get("revision")));
        if(members.isEmpty()||used.equals(members.get(0).get("banquet_used")))
            throw new BusinessException(ErrorCode.CONFLICT,"宴请状态已变更，请刷新核对");
        LocalDate occurred=date(data,"occurred_on",false);
        String venue=text(data,"venue",120,false),notes=text(data,"notes",1000,false);
        Long guests=optional(data,"guests");
        if(guests!=null&&guests>10)throw invalid("一次宴请最多邀请 10 人");
        Long service=null;
        if(used && occurred!=null) {
            if(occurred.isAfter(LocalDate.now(CrmFollowUps.ZONE)))throw invalid("请在宴请结束后登记");
            service=insert("crm_services",values("customer_id",customer,"name","宴请","occurred_on",occurred,
                    "status","COMPLETED","quantity",1,"venue",venue,"guests",guests,"notes",notes,"created_by",actor));
        } else if(occurred!=null || guests!=null || !venue.isBlank() || !notes.isBlank())throw invalid("请核对宴请日期与使用状态");
        if(!used && members.get(0).get("banquet_service_id")!=null)
            db.update("UPDATE crm_services SET status='CANCELLED' WHERE id=? AND customer_id=?",
                    members.get(0).get("banquet_service_id"),customer);
        if(db.update("""
                UPDATE crm_mall_members SET banquet_used=?,banquet_service_id=?,revision=revision+1
                WHERE id=? AND customer_id=? AND revision=?
                """,used,service,member,customer,revision(data.get("revision")))!=1)
            throw new BusinessException(ErrorCode.CONFLICT,"宴请状态已变更，请刷新核对");
        new AuditService(db).record(actor,"crmBanquet","CUSTOMER",customer,"宴请状态核实",
                "CRM_CHANGE","会员 #"+member+" 宴请"+(used?"已使用":"未使用"));
    }

    public List<Map<String,Object>> businessTypes(long actor){return new CrmBusinessTypes(db,access).list(actor);}
    @Transactional public void saveBusinessType(long actor,Long id,Map<String,Object> data){new CrmBusinessTypes(db,access).save(actor,id,data);}
    public List<Map<String,Object>> taskBusinesses(long actor,long task){return new CrmTaskLinks(db,access).visibleBusinesses(actor,task);}
    @Transactional public Map<String,Object> saveCustomerTasks(long actor,long customer,Map<String,Object> data) {
        fields(data,"task_ids","revision");
        access.require(access.customer(actor,customer,true));
        if (!data.containsKey("task_ids")) throw invalid("缺少关联任务列表");
        var owners = db.queryForList("SELECT owner_id FROM crm_customers WHERE id=? AND archived=0",Long.class,customer);
        if (owners.isEmpty()) throw invalid("客户档案已归档或不存在");
        var tasks = ids(data,"task_ids");
        update("crm_customers",customer,data,values("owner_id",owners.get(0)));
        new CrmCustomerTasks(db,access).replaceVisible(actor,customer,tasks);
        audit(actor,"CUSTOMER_TASKS",customer);
        return customer(actor,customer);
    }
    public List<Map<String,Object>> taskCustomers(long actor,long task) {
        var customers = new LinkedHashMap<Long, Map<String,Object>>();
        for (var business : taskBusinesses(actor, task)) {
            for (var customer : visibleBusinessCustomers(actor, ((Number) business.get("id")).longValue()))
                customers.putIfAbsent(((Number) customer.get("id")).longValue(), customer);
        }
        for (var customer : new CrmCustomerTasks(db,access).visibleCustomers(actor,task))
            customers.putIfAbsent(((Number) customer.get("id")).longValue(),customer);
        return new ArrayList<>(customers.values());
    }
    public List<Map<String,Object>> filteredCustomers(long actor,String query,String kind,Long owner) {
        return customers(actor,query,kind).stream().filter(r -> owner == null || Objects.equals(owner, r.get("owner_id"))
                || ((List<?>) r.get("collaborator_ids")).contains(owner)).toList();
    }
    @Transactional
    public Map<String,Long> registerMallMember(long actor, CrmMallMembers.Member member) {
        return new CrmMallMembers(db,access).register(actor,member);
    }

    public List<Map<String,Object>> mallCandidates(long actor,long customer,String query) {
        return new CrmMallMembers(db,access).candidates(actor,customer,query);
    }

    @Transactional
    public void linkMallMember(long actor,long customer,Map<String,Object> data) {
        fields(data,"member_id","revision","member_revision");
        new CrmMallMembers(db,access).link(actor,customer,number(data.get("member_id")),
                revision(data.get("revision")),revision(data.get("member_revision")));
    }

    @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public CrmOrderWorkbook.Export exportableOrders(long actor,String query,String kind,Long owner) {
        String role=access.role(actor);
        if("ADMIN".equals(role)) throw new BusinessException(ErrorCode.FORBIDDEN,"网页端不提供 Excel 导出");
        return new CrmMallExport(db).collect(actor,"FOUNDER".equals(role),query,kind,owner);
    }

    public List<Map<String,Object>> filteredBusinesses(long actor,String query,String kind,Long employee,Long owner,Long participant,Long customer,Long task) {
        access.role(actor);
        if(customer!=null&&!access.customer(actor,customer,false))return List.of();
        if(task!=null&&visibleTasks(actor).stream().noneMatch(t->((Number)t.get("id")).longValue()==task))return List.of();
        return businesses(actor,query,employee).stream()
            .filter(r->kind==null||kind.isBlank()||kind.equals(r.get("kind")))
            .filter(r->owner==null||((Number)r.get("owner_id")).longValue()==owner)
            .filter(r->participant==null||db.queryForObject("SELECT COUNT(*) FROM crm_participants WHERE business_id=? AND user_id=?",Integer.class,r.get("id"),participant)>0)
            .filter(r->customer==null||db.queryForObject("SELECT COUNT(*) FROM crm_business_customers WHERE business_id=? AND customer_id=?",Integer.class,r.get("id"),customer)>0)
            .filter(r->task==null||db.queryForObject("SELECT COUNT(*) FROM crm_business_tasks WHERE business_id=? AND task_id=?",Integer.class,r.get("id"),task)>0).toList();
    }
    private List<Map<String,Object>> services(long customer) {
        return db.queryForList("""
                SELECT s.id,s.customer_id,s.membership_id,s.entitlement_id,s.name,s.occurred_on,
                    s.status,s.quantity,s.notes,s.created_by,s.venue,s.guests,m.name AS membership_name, e.name AS entitlement_name,
                    COALESCE(NULLIF(TRIM(u.real_name),''),u.username) AS recorded_by FROM crm_services s
                JOIN users u ON u.id=s.created_by
                LEFT JOIN crm_memberships m ON m.id=s.membership_id AND m.customer_id=s.customer_id
                LEFT JOIN crm_entitlements e ON e.id=s.entitlement_id AND e.customer_id=s.customer_id
                WHERE s.customer_id=? ORDER BY s.occurred_on DESC,s.id DESC
                """,customer);
    }
    public Map<String,Object> serviceDetail(long actor,long id){
        var record=row("crm_services",id);long customer=((Number)record.get("customer_id")).longValue();access.require(access.customer(actor,customer,false));
        record.put("customer_name",row("crm_customers",customer).get("name"));
        record.remove("business_id");
        if(record.get("membership_id")!=null)record.put("membership_name",row("crm_memberships",((Number)record.get("membership_id")).longValue()).get("name"));
        if(record.get("entitlement_id")!=null)record.put("entitlement_name",row("crm_entitlements",((Number)record.get("entitlement_id")).longValue()).get("name"));
        record.put("can_edit",false);return record;
    }
    private void requireContactEditor(long actor,long customer) {
        access.require(access.customer(actor,customer,true) && access.contact(actor,customer));
        var kinds=db.queryForList("SELECT kind FROM crm_customers WHERE id=? AND archived=0 FOR UPDATE",String.class,customer);
        access.require(!kinds.isEmpty());
        if(!"ENTERPRISE".equals(kinds.get(0)))throw invalid("仅企业客户可维护企业联系人");
    }

    private LinkedHashMap<String,Object> contactValues(Map<String,Object> data,String label) {
        String name=text(data,"name",120,false),phone=text(data,"phone",32,false),email=text(data,"email",128,false);
        if(name.isBlank()) throw invalid("请填写"+label+"姓名");
        if(!phone.isEmpty()&&!phone.matches("[+0-9() -]{5,32}")) throw invalid(label+"联系方式格式错误");
        if(!email.isEmpty()&&!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw invalid(label+"邮箱格式错误");
        return values("name",name,"phone",phone,"email",email,"title",text(data,"title",120,false));
    }

    @Transactional public Map<String,Object> updateContact(long actor,long customer,long contact,Map<String,Object> data) {
        fields(data,"name","phone","email","title","revision");
        requireContactEditor(actor,customer);
        var values=contactValues(data,"联系人");
        requireRelated("crm_contacts",contact,customer);
        if(db.update("""
                UPDATE crm_customers SET revision=revision+1,updated_at=CURRENT_TIMESTAMP
                WHERE id=? AND archived=0 AND revision=?
                """,customer,revision(data.get("revision")))!=1)
            throw new BusinessException(ErrorCode.CONFLICT,"资料已变更，请刷新后重新编辑");
        db.update("UPDATE crm_contacts SET name=?,phone=?,email=?,title=? WHERE id=? AND customer_id=?",
                values.get("name"),values.get("phone"),values.get("email"),values.get("title"),contact,customer);
        audit(actor,"CUSTOMER",customer);
        return Map.of("id",contact);
    }

    @Transactional public Map<String,Object> addCustomerRecord(long actor,long customer,String kind,Map<String,Object> data) {
        access.require(access.customer(actor,customer,true));long id;
        switch(kind) {
            case "contacts" -> {
                fields(data,"name","phone","email","title");
                requireContactEditor(actor,customer);
                var values=contactValues(data,"联系人");
                values.put("customer_id",customer);
                id=insert("crm_contacts",values);
            }
            case "memberships" -> {
                if(data.containsKey("option_id")){CrmMembershipOptions.fields(data,"option_id","starts_on","ends_on");id=new CrmMembershipOptions(db,access).apply(actor,customer,List.of(data)).get(0);break;}
                fields(data,"system_name","name","starts_on","ends_on","notes");LocalDate start=date(data,"starts_on",false),end=date(data,"ends_on",false);dates(start,end);
                id=insert("crm_memberships",values("customer_id",customer,"system_name",text(data,"system_name",80,true),"name",text(data,"name",120,true),"starts_on",start,"ends_on",end,"notes",text(data,"notes",1000,false)));new CrmMembershipOptions(db,access).complete(id);
            }
            case "entitlements" -> {
                fields(data,"membership_id","name","description");long membership=number(data.get("membership_id"));requireRelated("crm_memberships",membership,customer);
                if(row("crm_memberships",membership).get("option_id")!=null){new CrmMembershipOptions(db,access).complete(membership);String name=text(data,"name",120,true);var assigned=db.queryForList("SELECT id FROM crm_entitlements WHERE membership_id=? AND archived=0 AND name=?",Long.class,membership,name);if(assigned.size()!=1)throw invalid("权益由会员资格统一配置，请在管理员端维护会员权益");id=assigned.get(0);break;}
                id=insert("crm_entitlements",values("customer_id",customer,"membership_id",membership,"name",text(data,"name",120,true),"description",text(data,"description",1000,false)));
            }
            case "services" -> {
                fields(data,"name","membership_id","entitlement_id","occurred_on","status","quantity","notes");
                Long membership=optional(data,"membership_id"),entitlement=optional(data,"entitlement_id");
                if(membership!=null) requireRelated("crm_memberships",membership,customer);
                if(entitlement!=null) {requireRelated("crm_entitlements",entitlement,customer);if(((Number)row("crm_entitlements",entitlement).get("archived")).intValue()!=0)throw invalid("该权益已不属于当前会员资格");if(membership==null||!Objects.equals(((Number)row("crm_entitlements",entitlement).get("membership_id")).longValue(),membership)) throw invalid("权益与会员资格不匹配");}
                BigDecimal quantity;try {quantity=new BigDecimal(Objects.toString(data.get("quantity"),"1"));if(quantity.signum()<=0||quantity.scale()>2||quantity.compareTo(new BigDecimal("9999999999"))>0) throw invalid("数量格式错误");}catch(NumberFormatException e){throw invalid("数量格式错误");}
                String status=text(data,"status",16,true);if(!Set.of("PLANNED","COMPLETED","CANCELLED").contains(status)) throw invalid("服务状态错误");
                id=insert("crm_services",values("customer_id",customer,"membership_id",membership,"entitlement_id",entitlement,"name",text(data,"name",160,true),"occurred_on",date(data,"occurred_on",true),"status",status,"quantity",quantity,"notes",text(data,"notes",1000,false),"created_by",actor));
            }
            default -> throw invalid("不支持的客户资料类型");
        }
        audit(actor,"CUSTOMER",customer);return Map.of("id",id);
    }
    private Long optional(Map<String,Object> data,String key) {return data.get(key)==null||data.get(key).toString().isBlank()?null:number(data.get(key));}
    private void requireRelated(String table,long id,long customer) {access.require(db.queryForObject("SELECT COUNT(*) FROM "+table+" WHERE id=? AND customer_id=?",Integer.class,id,customer)>0);}
    private static final Map<String,Integer> CONTRACT_PARTY_FIELDS = Map.of(
            "party_a_name",160, "party_a_representative",120, "party_b_name",120,
            "party_b_gender",32, "party_b_id_number",32, "party_b_contact",80,
            "party_b_address",300, "compensation",1000);
    private static final Set<String> CONTRACT_COMPENSATION_PERIODS=Set.of("MONTHLY","YEARLY","ONE_TIME","OTHER");
    private static final Set<String> CONTRACT_TAX_BASES=Set.of("PRE_TAX","POST_TAX","UNSPECIFIED");

    @Transactional public Map<String,Object> contract(long actor,Long id,Map<String,Object> data) {
        long employee=number(data.get("employee_id"));
        if(id==null) access.require(access.canCreateContract(actor,employee));else {access.require(access.contract(actor,id,true));if(((Number)row("crm_contracts",id).get("employee_id")).longValue()!=employee) throw invalid("不能变更合同人员");}
        if (id == null) employee(employee); else access.person(actor, employee);
        return contractDetail(actor, saveContract(actor, id, employee, data));
    }

    // Only called within the account creation transaction, using the new ID returned by the account service.
    long archiveOnboardingContract(long actor, long employee, Map<String,Object> data) {
        return saveContract(actor, null, employee, data);
    }

    private long saveContract(long actor, Long id, long employee, Map<String,Object> data) {
        var allowed = new HashSet<>(CONTRACT_PARTY_FIELDS.keySet());
        allowed.addAll(List.of("employee_id","name","starts_on","ends_on","notes","revision","signed_on","duties",
                "compensation_amount","compensation_currency","compensation_period","compensation_tax_basis"));
        fields(data,allowed.toArray(String[]::new));
        LocalDate start=date(data,"starts_on",false),end=date(data,"ends_on",false);dates(start,end);
        var v=values("employee_id",employee,"name",text(data,"name",160,true),"starts_on",start,"ends_on",end,"notes",text(data,"notes",2000,false));
        if (data.containsKey("signed_on")) v.put("signed_on", date(data,"signed_on",false));
        if (data.containsKey("duties")) v.put("duties", text(data,"duties",2000,false));
        CONTRACT_PARTY_FIELDS.forEach((field,limit)->{
            if(data.containsKey(field)) v.put(field,text(data,field,limit,false));
        });
        if(data.containsKey("compensation_amount")){
            String raw=Objects.toString(data.get("compensation_amount"),"").trim();
            BigDecimal amount=null;
            if(!raw.isEmpty())try{amount=new BigDecimal(raw);if(amount.signum()<0||amount.scale()>2||amount.compareTo(new BigDecimal("9999999999999999"))>0)throw invalid("劳务报酬金额格式错误");}
            catch(NumberFormatException error){throw invalid("劳务报酬金额格式错误");}
            v.put("compensation_amount",amount);
        }
        if(data.containsKey("compensation_currency")){
            String currency=text(data,"compensation_currency",3,false).toUpperCase(Locale.ROOT);
            if(!currency.isEmpty()&&!currency.matches("[A-Z]{3}"))throw invalid("币种须使用三位字母代码");
            v.put("compensation_currency",currency.isEmpty()?null:currency);
        }
        if(data.containsKey("compensation_period")){
            String period=text(data,"compensation_period",16,false);
            if(!period.isEmpty()&&!CONTRACT_COMPENSATION_PERIODS.contains(period))throw invalid("发放周期无效");
            v.put("compensation_period",period.isEmpty()?null:period);
        }
        if(data.containsKey("compensation_tax_basis")){
            String tax=text(data,"compensation_tax_basis",16,false);
            if(!tax.isEmpty()&&!CONTRACT_TAX_BASES.contains(tax))throw invalid("税务口径无效");
            v.put("compensation_tax_basis",tax.isEmpty()?null:tax);
        }
        if(v.get("compensation_amount")!=null&&v.get("compensation_currency")==null)
            throw invalid("填写劳务报酬金额时请同时填写币种");
        if(id==null) id=insert("crm_contracts",v);else update("crm_contracts",id,data,v);
        new ContractReminders(db).afterContractSaved();audit(actor,"CONTRACT",id);return id;
    }
    public List<Map<String,Object>> contracts(long actor) {
        String role=access.role(actor);
        var result=db.queryForList("""
                SELECT c.id,c.employee_id,c.name,c.signed_on,c.starts_on,c.ends_on,c.revision,c.updated_at,
                       u.real_name AS employee_name
                FROM crm_contracts c JOIN users u ON u.id=c.employee_id ORDER BY c.id DESC
                """).stream().filter(r->access.contract(actor,((Number)r.get("id")).longValue(),false))
                .peek(r->ContractExpiry.enrich(r,LocalDate.now(ContractExpiry.ZONE))).toList();
        return "FOUNDER".equals(role)?ContractExpiry.prioritize(result):result;
    }
    public Map<String,Object> contractDetail(long actor,long id) {
        access.require(access.contract(actor,id,false));var r=row("crm_contracts",id);r.put("can_edit",access.contract(actor,id,true));
        r.put("attachments",db.queryForList("SELECT id,name,media_type,byte_size,created_at FROM crm_attachments WHERE contract_id=?",id));
        ContractExpiry.enrich(r,LocalDate.now(ContractExpiry.ZONE));r.put("reminder_status",r.get("expiry_state"));return r;
    }
    public Map<String,Object> employeeDetail(long actor,long employee) {
        var people=access.person(actor,employee);var visibleBusiness=businesses(actor,"",employee);
        var visibleContracts=contracts(actor).stream().filter(c->((Number)c.get("employee_id")).longValue()==employee).toList();
        boolean archived=((Number)people.get("deleted")).intValue()!=0;
        boolean archivedAdmin=archived && "ADMIN".equals(access.role(actor));
        if(archived && !archivedAdmin) access.require(!visibleBusiness.isEmpty()||!visibleContracts.isEmpty()||access.employee(actor,employee,"READ")||access.employee(actor,employee,"EDIT"));
        var result=new LinkedHashMap<String,Object>();result.put("person",people);result.put("businesses",visibleBusiness);
        boolean canEdit=access.employee(actor,employee,"EDIT");result.put("can_edit",canEdit);
        result.put("can_contract_create",!archived && access.canCreateContract(actor,employee));
        boolean canReadProfile = actor==employee || canEdit || access.employee(actor,employee,"READ");
        result.put("can_read_profile", canReadProfile);
        result.put("profile",canReadProfile ? db.queryForList("SELECT * FROM crm_employee_profiles WHERE user_id=?",employee) : List.of());
        if (archivedAdmin) {
            var employment=db.queryForList("SELECT hired_on,left_on FROM crm_employee_profiles WHERE user_id=?",employee);
            result.put("archived_employment",employment.isEmpty()?Map.of():employment.get(0));
        }
        result.put("contracts",visibleContracts);
        result.put("services",db.queryForList("""
                SELECT id,name,customer_id,occurred_on,status,quantity FROM crm_services
                WHERE created_by=? ORDER BY occurred_on DESC,id DESC
                """,employee).stream()
                .filter(s->access.customer(actor,((Number)s.get("customer_id")).longValue(),false)).toList());
        return result;
    }
    public Map<String,Object> employees(long actor,String query,String role,Long department,Long team) {
        var all=access.people(actor);
        String term=Objects.toString(query,"").trim().toLowerCase(Locale.ROOT);
        var matches=all.stream().filter(p->term.isEmpty()||Objects.toString(p.get("real_name"),"").toLowerCase(Locale.ROOT).contains(term)||Objects.toString(p.get("employee_no"),"").toLowerCase(Locale.ROOT).contains(term))
            .filter(p->role==null||role.isBlank()||role.equals(p.get("role")))
            .filter(p->department==null||p.get("department_id") instanceof Number n&&n.longValue()==department)
            .filter(p->team==null||p.get("team_id") instanceof Number n&&n.longValue()==team).toList();
        return Map.of("people",matches,"total",all.size(),"matched",matches.size());
    }
    @Transactional public void saveEmployee(long actor,long employee,Map<String,Object> data) {
        access.require(access.employee(actor,employee,"EDIT"));fields(data,"duties","business_identity","revision","hired_on","left_on");access.person(actor,employee);
        String duties=text(data,"duties",2000,false),identity=text(data,"business_identity",200,false);
        db.queryForList("SELECT id FROM users WHERE id=? FOR UPDATE",Long.class,employee);
        var previous=db.queryForList("SELECT revision,hired_on,left_on FROM crm_employee_profiles WHERE user_id=?",employee);
        if(!previous.isEmpty() && (!data.containsKey("revision") || revision(data.get("revision"))!=((Number) previous.get(0).get("revision")).longValue()))
            throw new BusinessException(ErrorCode.CONFLICT,"员工职责已变更，请刷新后编辑");
        LocalDate hired = profileDate(data, previous, "hired_on");
        LocalDate left = profileDate(data, previous, "left_on");
        dates(hired, left);
        if(db.update("UPDATE crm_employee_profiles SET duties=?,business_identity=?,hired_on=?,left_on=?,revision=revision+1 WHERE user_id=?",
                duties,identity,hired,left,employee)==0)
            db.update("INSERT INTO crm_employee_profiles(user_id,duties,business_identity,hired_on,left_on) VALUES(?,?,?,?,?)",
                    employee,duties,identity,hired,left);
        audit(actor,"EMPLOYEE",employee);
    }
    private static LocalDate profileDate(Map<String,Object> data, List<Map<String,Object>> previous, String field) {
        if (data.containsKey(field)) return date(data, field, false);
        Object existing = previous.isEmpty() ? null : previous.get(0).get(field);
        return existing == null ? null : LocalDate.parse(existing.toString());
    }
    public List<Map<String,Object>> grants(long actor) {access.admin(actor);return db.queryForList("SELECT g.*,u.real_name,u.username FROM crm_grants g JOIN users u ON u.id=g.user_id ORDER BY g.id DESC");}
    public List<Map<String,Object>> grants(long actor,String q,String type,String permission,Long recipient) {
        String term=Objects.toString(q,"").trim().toLowerCase(Locale.ROOT);
        return grants(actor).stream().filter(g->type==null||type.isBlank()||type.equals(g.get("resource_type")))
            .filter(g->permission==null||permission.isBlank()||permission.equals(g.get("permission")))
            .filter(g->recipient==null||((Number)g.get("user_id")).longValue()==recipient)
            .filter(g->term.isEmpty()||List.of("real_name","username","resource_id").stream().anyMatch(key->Objects.toString(g.get(key),"").toLowerCase(Locale.ROOT).contains(term))).toList();
    }
    /** Minimal identifiers for administrators configuring grants, never private business fields. */
    public List<Map<String,Object>> grantTargets(long actor,String type,String q) {
        access.admin(actor);String table=Map.of("CUSTOMER","crm_customers","BUSINESS","crm_businesses","CONTRACT","crm_contracts").get(type);
        List<Map<String,Object>> targets;
        if("EMPLOYEE".equals(type))targets=access.people(actor).stream().map(p->{var item=new LinkedHashMap<String,Object>();item.put("id",p.get("id"));item.put("name",p.get("real_name"));item.put("employee_no",p.get("employee_no"));return (Map<String,Object>)item;}).toList();
        else if ("MALL_MEMBER".equals(type)) targets=db.queryForList(
                "SELECT id,CONCAT(source,' / ',member_no) AS name FROM crm_mall_members WHERE customer_id IS NULL ORDER BY id DESC");
        else {if(table==null)throw invalid("对象类型错误");targets=db.queryForList("SELECT id,name FROM "+table+("CUSTOMER".equals(type)?" WHERE archived=0":"")+" ORDER BY id DESC");}
        String term=Objects.toString(q,"").trim().toLowerCase(Locale.ROOT);
        return targets.stream().filter(p->term.isEmpty()||p.values().stream().anyMatch(v->Objects.toString(v,"").toLowerCase(Locale.ROOT).contains(term))).limit(100).toList();
    }
    @Transactional public void grant(long actor,Map<String,Object> data) {
        access.admin(actor);fields(data,"resource_type","resource_id","user_id","permission");String type=text(data,"resource_type",16,true),permission=text(data,"permission",24,true);
        long id=number(data.get("resource_id")),user=number(data.get("user_id"));
        Map<String,String> tables=Map.of("CUSTOMER","crm_customers","BUSINESS","crm_businesses","CONTRACT","crm_contracts","EMPLOYEE","users");
        boolean privateField=Set.of("CONTACT","ORDER").contains(permission);
        if ("MALL_MEMBER".equals(type)) {
            if (!privateField || db.queryForList("SELECT id FROM crm_mall_members WHERE id=? AND customer_id IS NULL FOR UPDATE",
                    Long.class,id).isEmpty()) throw invalid("请为未关联商城会员单独授权联系方式或订单，关联后按客户授权");
        } else {
            if(!tables.containsKey(type)||!Set.of("READ","EDIT","CONTACT","ORDER","CONTRACT_READ","CONTRACT_EDIT").contains(permission)) throw invalid("授权格式错误");
            if((privateField&&!type.equals("CUSTOMER"))||(permission.startsWith("CONTRACT_")&&!type.equals("EMPLOYEE"))) throw invalid("权限与对象不匹配");
            row(tables.get(type),id);
        }
        db.queryForList("SELECT id FROM users WHERE id=? FOR UPDATE",Long.class,user);
        String recipientRole=access.role(user);
        if ("CONTRACT".equals(type) && "EDIT".equals(permission))
            throw invalid("合同编辑权限由管理员和创始人角色决定，请选择查看合同");
        if ("CONTRACT_EDIT".equals(permission) && !CrmAccess.isContractEditor(recipientRole))
            throw invalid("仅管理员和创始人可获得新增合同权限");
        if(db.queryForObject("SELECT COUNT(*) FROM crm_grants WHERE resource_type=? AND resource_id=? AND user_id=? AND permission=?",Integer.class,type,id,user,permission)==0)
            db.update("INSERT INTO crm_grants(resource_type,resource_id,user_id,permission,configured_by) VALUES(?,?,?,?,?)",type,id,user,permission,actor);
        new AuditService(db).record(actor,"crmGrant","CRM_GRANT",id,"业务授权变更","CRM_CHANGE","授予人员 #"+user+" 对 "+type+" #"+id+" 的 "+permission+" 权限");
    }
    @Transactional public void revoke(long actor,long id) {access.admin(actor);var grant=row("crm_grants",id);db.update("DELETE FROM crm_grants WHERE id=?",id);new AuditService(db).record(actor,"crmRevoke","CRM_GRANT",id,"业务授权撤销","CRM_CHANGE","撤销人员 #"+grant.get("user_id")+" 对 "+grant.get("resource_type")+" #"+grant.get("resource_id")+" 的 "+grant.get("permission")+" 权限");}
}

import java.sql.*;
import java.util.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Explicit operator tool; never invoked by application startup. No account credentials are changed. */
public class CrmDemoData {
    private static final String SOURCE="CODEX_CRM_DEMO_20261201";
    private static final String PREFIX="【测试CRM】";
    private static final String[] TYPES={"商城会员","演出票务","会员服务","高端私宴","商业参访","线下沙龙","其他服务"};
    private static List<Map<String,Object>> rows(Connection db,String sql,Object...values)throws Exception{
        try(var statement=db.prepareStatement(sql)){for(int i=0;i<values.length;i++)statement.setObject(i+1,values[i]);try(var result=statement.executeQuery()){var list=new ArrayList<Map<String,Object>>();while(result.next()){var row=new LinkedHashMap<String,Object>();for(int i=1;i<=result.getMetaData().getColumnCount();i++)row.put(result.getMetaData().getColumnLabel(i).toLowerCase(Locale.ROOT),result.getObject(i));list.add(row);}return list;}}
    }
    private static int execute(Connection db,String sql,Object...values)throws Exception{try(var statement=db.prepareStatement(sql)){for(int i=0;i<values.length;i++)statement.setObject(i+1,values[i]);return statement.executeUpdate();}}
    private static long id(Map<String,Object> row){return ((Number)row.get("id")).longValue();}
    private static long insert(Connection db,String table,Map<String,Object> data)throws Exception{
        String sql="INSERT INTO "+table+"("+String.join(",",data.keySet())+") VALUES("+String.join(",",Collections.nCopies(data.size(),"?"))+")";
        try(var statement=db.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){int i=1;for(Object value:data.values())statement.setObject(i++,value);statement.executeUpdate();try(var keys=statement.getGeneratedKeys()){return keys.next()?keys.getLong(1):0;}}
    }
    private static Map<String,Object> values(Object...pairs){var result=new LinkedHashMap<String,Object>();for(int i=0;i<pairs.length;i+=2)result.put(pairs[i].toString(),pairs[i+1]);return result;}
    private static long once(Connection db,String table,String predicate,Object[] args,Map<String,Object> data)throws Exception{
        var existing=rows(db,"SELECT id FROM "+table+" WHERE "+predicate,args);if(existing.size()>1)throw new IllegalStateException("Ambiguous demo key in "+table);return existing.isEmpty()?insert(db,table,data):id(existing.get(0));
    }
    private static void grant(Connection db,long admin,String type,long object,long person,String permission)throws Exception{
        if(rows(db,"SELECT id FROM crm_grants WHERE resource_type=? AND resource_id=? AND user_id=? AND permission=?",type,object,person,permission).isEmpty())insert(db,"crm_grants",values("resource_type",type,"resource_id",object,"user_id",person,"permission",permission,"configured_by",admin));
    }
    /** Hash complete existing rows. Subsequent validation permits inserts but rejects updates/deletes. */
    private static Map<String,Map<String,Integer>> snapshot(Connection db)throws Exception{
        var output=new TreeMap<String,Map<String,Integer>>();
        for(var table:rows(db,"SELECT table_name FROM information_schema.tables WHERE table_schema='PUBLIC' AND table_type='BASE TABLE'")){
            String name=table.get("table_name").toString();var hashes=new TreeMap<String,Integer>();
            for(var row:rows(db,"SELECT * FROM \""+name+"\"")){var text=new StringBuilder();for(var entry:row.entrySet()){Object value=entry.getValue();String string=value instanceof Clob?((Clob)value).getSubString(1,(int)((Clob)value).length()):String.valueOf(value);text.append(entry.getKey()).append(':').append(value==null?-1:string.length()).append(':').append(string).append(';');}String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.toString().getBytes(StandardCharsets.UTF_8)));hashes.merge(hash,1,Integer::sum);}
            output.put(name,hashes);
        }return output;
    }
    private static void retained(Map<String,Map<String,Integer>> before,Map<String,Map<String,Integer>> after){
        for(var table:before.entrySet()){var current=after.get(table.getKey());for(var row:table.getValue().entrySet())if(current.getOrDefault(row.getKey(),0)<row.getValue())throw new IllegalStateException("Existing row changed: "+table.getKey());if(!table.getKey().startsWith("CRM_")&&!table.getKey().equals("AUDIT_LOGS")&&!table.getValue().equals(current))throw new IllegalStateException("Unexpected original table insert: "+table.getKey());}
    }
    private static void fill(Connection db)throws Exception{
        if(!rows(db,"SELECT id FROM crm_customers WHERE source=?",SOURCE).isEmpty()&&rows(db,"SELECT id FROM crm_customers WHERE source=? AND name LIKE ?",SOURCE,PREFIX+"%").isEmpty())throw new IllegalStateException("Scenario data already curated; use curate rather than filling duplicate records");
        var people=rows(db,"SELECT id,username,real_name,role FROM users WHERE deleted=0 AND approval_status='APPROVED' AND role<>'ADMIN' ORDER BY username");
        var main=new ArrayList<Map<String,Object>>();for(String number:List.of("000001","000020","000006")){
            var match=people.stream().filter(p->number.equals(p.get("username"))).toList();if(match.size()!=1)throw new IllegalStateException("Required active demo employee missing: "+number);main.add(match.get(0));}
        if(!"豪友钱".equals(main.get(0).get("real_name"))||!"陈十".equals(main.get(1).get("real_name"))||!"周五".equals(main.get(2).get("real_name")))throw new IllegalStateException("Demo identity mismatch");
        var admins=rows(db,"SELECT id FROM users WHERE role='ADMIN' AND deleted=0 AND approval_status='APPROVED' AND username<>'runtime-smoke-admin'");if(admins.size()!=1)throw new IllegalStateException("Expected one active administrator");long admin=id(admins.get(0));
        var customers=new LinkedHashMap<Long,Long>();int serial=0;
        for(var person:people){long employee=id(person);String number=person.get("username").toString(),name=person.get("real_name").toString();boolean enterprise=serial%3==0;
            long customer=once(db,"crm_customers","source=? AND external_id=?",new Object[]{SOURCE,number},values("name",PREFIX+(enterprise?"演示企业":"演示客户")+"-"+name,"kind",enterprise?"ENTERPRISE":"PERSON","phone","010-0000-"+String.format("%04d",serial+1),"email","crm-demo-"+number+"@example.invalid","address","测试地址（非真实客户）","notes","仅用于CRM功能测试；不是真实客户，不产生营收或权益扣减。","owner_id",employee,"source",SOURCE,"external_id",number));customers.put(employee,customer);
            if(enterprise)once(db,"crm_contacts","customer_id=? AND name=?",new Object[]{customer,PREFIX+"演示联系人"},values("customer_id",customer,"name",PREFIX+"演示联系人","phone","010-0000-0000","email","contact@example.invalid","title","样例接待联系人"));
            long membership=once(db,"crm_memberships","customer_id=? AND name=?",new Object[]{customer,PREFIX+"年度资格"},values("customer_id",customer,"system_name",serial%2==0?"演出年卡样例":"会员服务样例","name",PREFIX+"年度资格","starts_on","2026-01-01","ends_on",serial%4==0?"2026-11-30":"2027-01-31","notes","仅记录有效期；无自动扣减、退款或续期规则。"));
            once(db,"crm_entitlements","customer_id=? AND name=?",new Object[]{customer,PREFIX+"接待权益定义"},values("customer_id",customer,"membership_id",membership,"name",PREFIX+"接待权益定义","description","样例服务定义；不设置余额或自动扣减。"));
            if(rows(db,"SELECT user_id FROM crm_employee_profiles WHERE user_id=?",employee).isEmpty())insert(db,"crm_employee_profiles",values("user_id",employee,"duties",PREFIX+"负责样例客户跟进、服务准备及协作记录；仅用于演示。","business_identity",PREFIX+"业务协作人员（不改变组织岗位）"));
            serial++;
        }
        serial=0;
        for(var person:people){long employee=id(person),customer=customers.get(employee);String name=person.get("real_name").toString();boolean focus=main.stream().anyMatch(p->id(p)==employee);int count=focus?3:1;
            for(int n=0;n<count;n++){
                String businessName=PREFIX+name+"-"+TYPES[(serial+n)%TYPES.length]+"-"+(n+1);String status=n==2?"PLANNED":n==1?"IN_PROGRESS":"COMPLETED";
                long business=once(db,"crm_businesses","owner_id=? AND name=?",new Object[]{employee,businessName},values("name",businessName,"kind",TYPES[(serial+n)%TYPES.length],"owner_id",employee,"status",status,"starts_on",n==2?"2026-12-02":"2026-11-"+String.format("%02d",1+serial%15),"ends_on",n==2?"2026-12-05":"2026-11-23","notes","测试协作、多个客户关联及状态展示；未接入商城。"));
                if(rows(db,"SELECT business_id FROM crm_business_customers WHERE business_id=? AND customer_id=?",business,customer).isEmpty())execute(db,"INSERT INTO crm_business_customers(business_id,customer_id) VALUES(?,?)",business,customer);
                if(focus){long other=customers.get(id(main.get((main.indexOf(person)+1)%main.size())));if(rows(db,"SELECT business_id FROM crm_business_customers WHERE business_id=? AND customer_id=?",business,other).isEmpty())execute(db,"INSERT INTO crm_business_customers(business_id,customer_id) VALUES(?,?)",business,other);}
                var participants=new LinkedHashSet<Long>();participants.add(id(main.get(serial%main.size())));if(focus)for(var p:main)participants.add(id(p));participants.add(id(people.get((serial+1)%people.size())));participants.remove(employee);
                for(long participant:participants)if(rows(db,"SELECT business_id FROM crm_participants WHERE business_id=? AND user_id=?",business,participant).isEmpty())execute(db,"INSERT INTO crm_participants(business_id,user_id) VALUES(?,?)",business,participant);
                if(n==0)for(var task:rows(db,"SELECT t.id FROM tasks t WHERE t.deleted=0 AND (t.dispatcher_id=? OR t.assignee_id=? OR EXISTS(SELECT 1 FROM task_assignees a WHERE a.task_id=t.id AND a.user_id=?)) ORDER BY t.id DESC LIMIT 2",employee,employee,employee)){long taskId=id(task);if(rows(db,"SELECT task_id FROM crm_business_tasks WHERE business_id=? AND task_id=?",business,taskId).isEmpty())execute(db,"INSERT INTO crm_business_tasks(business_id,task_id) VALUES(?,?)",business,taskId);}
                long membership=id(rows(db,"SELECT id FROM crm_memberships WHERE customer_id=? AND name=?",customer,PREFIX+"年度资格").get(0));long entitlement=id(rows(db,"SELECT id FROM crm_entitlements WHERE customer_id=? AND name=?",customer,PREFIX+"接待权益定义").get(0));
                String serviceName=PREFIX+name+"-服务记录-"+(n+1);
                once(db,"crm_services","customer_id=? AND name=?",new Object[]{customer,serviceName},values("customer_id",customer,"business_id",business,"membership_id",membership,"entitlement_id",entitlement,"name",serviceName,"occurred_on",n==2?"2026-12-02":"2026-11-"+String.format("%02d",5+serial%19),"status",n==2?"PLANNED":"COMPLETED","quantity",1,"notes","模拟履约事实，仅供测试；数量不表示权益已扣减。","created_by",employee));
            }
            if(focus||serial<3){long contract=once(db,"crm_contracts","employee_id=? AND name=?",new Object[]{employee,PREFIX+name+"样例合同（非真实合同）"},values("employee_id",employee,"name",PREFIX+name+"样例合同（非真实合同）","starts_on","2026-01-01","ends_on",serial%2==0?"2026-12-15":"2027-06-30","notes","无真实法律效力，仅测试期限、附件上传及独立授权；不触发自动提醒。"));grant(db,admin,"CONTRACT",contract,employee,"EDIT");grant(db,admin,"CONTRACT",contract,id(main.get(0)),"READ");if(employee==id(main.get(2)))grant(db,admin,"CONTRACT",contract,id(main.get(1)),"READ");}
            serial++;
        }
    }
    private static void curate(Connection db)throws Exception{
        var customers=rows(db,"SELECT c.id,c.owner_id,c.kind,u.real_name FROM crm_customers c JOIN users u ON u.id=c.owner_id WHERE c.source=? ORDER BY c.id",SOURCE);
        if(customers.size()!=16)throw new IllegalStateException("Expected exactly the original 16 scenario customers");
        long admin=id(rows(db,"SELECT id FROM users WHERE role='ADMIN' AND deleted=0 AND username<>'runtime-smoke-admin'").get(0));
        String[] names={"方景文","沈知远","许清禾","陆景行","程书宁","顾言秋","唐知夏","陈予安","江望舒","孟星河","叶清和","宋晚晴","林泊舟","苏念之","谢书白","周慕白"};
        String[] themes={"冬日音乐会","年度会员接待","城市文化沙龙","企业交流参访","年终答谢私宴","周末剧场活动","新品体验分享"};
        String[] companies={"启辰文化发展有限公司","华庭企业服务有限公司","青禾设计工作室","澄川科技有限公司","知行研学咨询有限公司","星瀚传媒有限公司"};int companyIndex=0;
        int index=0;
        for(var customer:customers){long cid=id(customer),owner=((Number)customer.get("owner_id")).longValue();String ownerName=customer.get("real_name").toString(),name="ENTERPRISE".equals(customer.get("kind"))?companies[companyIndex++]:names[index];index++;
            execute(db,"UPDATE crm_customers SET name=?,notes=?,address=?,revision=revision+1 WHERE id=? AND name LIKE ?",name,"关注活动体验与接待安排，由"+ownerName+"负责日常沟通与服务跟进。","北京市朝阳区",cid,PREFIX+"%");
            grant(db,admin,"CUSTOMER",cid,admin,"READ");
            execute(db,"UPDATE crm_contacts SET name=?,title=? WHERE customer_id=? AND name LIKE ?","杨若宁","活动对接人",cid,PREFIX+"%");
            execute(db,"UPDATE crm_memberships SET name=?,system_name=?,notes=? WHERE customer_id=? AND name LIKE ?",index%2==0?"悦享服务会员":"艺享年度会员",index%2==0?"悦享会员服务":"艺享演出年卡","保留资格有效期，具体服务按预约确认。",cid,PREFIX+"%");
            execute(db,"UPDATE crm_entitlements SET name=?,description=? WHERE customer_id=? AND name LIKE ?","专属活动接待","提供活动咨询、预约确认和现场接待服务。",cid,PREFIX+"%");
            execute(db,"UPDATE crm_employee_profiles SET duties=?,business_identity=?,revision=revision+1 WHERE user_id=? AND duties LIKE ?","负责客户需求沟通、活动筹备与协作进度跟进，记录服务安排和交付情况。","客户服务与活动协作",owner,PREFIX+"%");
            var businesses=rows(db,"SELECT DISTINCT b.id,b.name,b.kind FROM crm_businesses b JOIN crm_business_customers l ON l.business_id=b.id WHERE b.owner_id=? AND l.customer_id=? ORDER BY b.id",owner,cid);
            int number=0;
            for(var business:businesses){long bid=id(business);String theme=themes[(index+number)%themes.length];number++;
                execute(db,"UPDATE crm_businesses SET name=?,notes=?,revision=revision+1 WHERE id=? AND name LIKE ?",name+" · "+theme,"由"+ownerName+"统筹需求确认、现场安排及后续服务回访。",bid,PREFIX+"%");
                grant(db,admin,"BUSINESS",bid,admin,"READ");
                execute(db,"UPDATE crm_services SET name=?,notes=? WHERE customer_id=? AND business_id=? AND name LIKE ?",theme+"接待与服务跟进","已记录预约沟通和接待准备，交付状态以本条记录为准。",cid,bid,PREFIX+"%");
                // Keep original tasks and their authorization unchanged; ensure business has discoverable task links.
                for(var task:rows(db,"SELECT t.id FROM tasks t WHERE t.deleted=0 AND (t.assignee_id=? OR t.dispatcher_id=? OR EXISTS(SELECT 1 FROM task_assignees a WHERE a.task_id=t.id AND a.user_id=?)) ORDER BY t.id DESC LIMIT 2",owner,owner,owner)){
                    long tid=id(task);if(rows(db,"SELECT task_id FROM crm_business_tasks WHERE business_id=? AND task_id=?",bid,tid).isEmpty())execute(db,"INSERT INTO crm_business_tasks(business_id,task_id) VALUES(?,?)",bid,tid);
                }
            }
            for(var contract:rows(db,"SELECT id FROM crm_contracts WHERE employee_id=? AND (name LIKE ? OR name=?)",owner,PREFIX+"%",ownerName+"劳动合同档案")){
                execute(db,"UPDATE crm_contracts SET name=?,notes=?,revision=revision+1 WHERE id=? AND name LIKE ?",ownerName+"劳动合同档案","归档合同期限及后续签署材料，附件由获授权人员维护。",id(contract),PREFIX+"%");grant(db,admin,"CONTRACT",id(contract),admin,"READ");
            }
        }
    }
    public static void main(String[] args) throws Exception {
        try (Connection db=DriverManager.getConnection(args[0],args[1],args[2])) {
            if(args[3].equals("complete-contracts")){
                db.setAutoCommit(false);
                try{var before=snapshot(db);completeContracts(db);var after=snapshot(db);retained(before,after);completeContracts(db);if(!after.equals(snapshot(db)))throw new IllegalStateException("Contract completion is not idempotent");if(!before.equals(after))insert(db,"audit_logs",values("operator_id",id(rows(db,"SELECT id FROM users WHERE role='ADMIN' AND deleted=0 AND username<>'runtime-smoke-admin'").get(0)),"action","crmContractExamples","target_type","CONTRACT","operation_type","CRM_CHANGE","detail","按用户要求补齐在职员工演示合同；保留已有合同，不生成签署附件。","operation_content","补齐当前CRM演示人员的合同档案与独立授权"));db.commit();System.out.println("CONTRACT_EXAMPLES_COMPLETE repeat_safe=true original_rows_retained=true");}
                catch(Exception error){db.rollback();throw error;}
                System.out.println("contracts="+rows(db,"SELECT COUNT(*) count FROM crm_contracts").get(0).get("count"));return;
            }
            if(args[3].equals("curate")){
                db.setAutoCommit(false);
                try{var before=snapshot(db);curate(db);var after=snapshot(db);curate(db);if(!after.equals(snapshot(db)))throw new IllegalStateException("Scenario curation is not idempotent");
                    var allowed=Set.of("CRM_CUSTOMERS","CRM_CONTACTS","CRM_MEMBERSHIPS","CRM_ENTITLEMENTS","CRM_EMPLOYEE_PROFILES","CRM_BUSINESSES","CRM_SERVICES","CRM_CONTRACTS","CRM_GRANTS","CRM_BUSINESS_TASKS");
                    for(String table:before.keySet())if(!allowed.contains(table)&&!before.get(table).equals(after.get(table)))throw new IllegalStateException("Unrelated table changed: "+table);
                    if(!before.equals(after))insert(db,"audit_logs",values("operator_id",id(rows(db,"SELECT id FROM users WHERE role='ADMIN' AND deleted=0 AND username<>'runtime-smoke-admin'").get(0)),"action","crmScenarioUpdate","target_type","CRM_DEMO","operation_type","CRM_CHANGE","detail","按用户要求更新既有演示情境并显式授权管理员查看；账号、组织及工作记录不变。","operation_content","更新当前16个客户的情境资料与关联，限定现有对象READ授权。"));
                    db.commit();System.out.println("SCENARIOS_CURATED repeat_safe=true unrelated_tables_unchanged=true");
                }catch(Exception error){db.rollback();throw error;}
                for(String table:List.of("crm_customers","crm_businesses","crm_services","crm_contracts","crm_grants","crm_business_tasks"))System.out.println(table+"="+rows(db,"SELECT COUNT(*) count FROM "+table).get(0).get("count"));return;
            }
            if(args[3].equals("seed")||args[3].equals("verify-repeat")){
                db.setAutoCommit(false);
                try{var before=snapshot(db);fill(db);var after=snapshot(db);retained(before,after);
                    if(args[3].equals("verify-repeat")){fill(db);if(!after.equals(snapshot(db)))throw new IllegalStateException("Repeated fill changed records");}
                    if(!before.equals(after)){long admin=id(rows(db,"SELECT id FROM users WHERE deleted=0 AND role='ADMIN'").get(0));insert(db,"audit_logs",values("operator_id",admin,"action","crmDemoFill","target_type","CRM_DEMO","detail","Codex按用户明确要求填充标注测试资料；未使用员工登录会话。","operation_type","CRM_CHANGE","operation_content","填充CRM演示资料；保留全部原记录，独立合同授权；来源 "+SOURCE));}
                    db.commit();System.out.println("DEMO_FILL_COMMITTED existing_rows_retained=true repeat_safe="+args[3].equals("verify-repeat"));
                }catch(Exception error){db.rollback();throw error;}
                for(String table:List.of("crm_customers","crm_businesses","crm_memberships","crm_entitlements","crm_services","crm_employee_profiles","crm_contracts","crm_grants"))System.out.println(table+"="+rows(db,"SELECT COUNT(*) count FROM "+table).get(0).get("count"));
                return;
            }
            if(!args[3].equals("inspect")) throw new IllegalArgumentException("Unsupported action");
            for(String sql:List.of(
                "SELECT u.id,u.username,u.real_name,u.role,u.deleted,u.approval_status,d.name department,t.name team FROM users u LEFT JOIN departments d ON d.id=u.department_id LEFT JOIN teams t ON t.id=u.team_id ORDER BY u.id",
                "SELECT COUNT(*) active_employees FROM users WHERE deleted=0 AND approval_status='APPROVED' AND role<>'ADMIN'",
                "SELECT COUNT(*) customers FROM crm_customers",
                "SELECT COUNT(*) businesses FROM crm_businesses",
                "SELECT COUNT(*) profiles FROM crm_employee_profiles")) {
                try(var statement=db.createStatement();var rows=statement.executeQuery(sql)) {
                    while(rows.next()) {
                        var values=new ArrayList<String>();
                        for(int i=1;i<=rows.getMetaData().getColumnCount();i++) values.add(rows.getMetaData().getColumnLabel(i)+"="+rows.getString(i));
                        System.out.println(String.join(" | ",values));
                    }
                }
            }
        }
    }
    private static void completeContracts(Connection db)throws Exception{
        long admin=id(rows(db,"SELECT id FROM users WHERE role='ADMIN' AND deleted=0 AND username<>'runtime-smoke-admin'").get(0));
        var people=rows(db,"SELECT u.id,u.real_name FROM users u WHERE u.deleted=0 AND u.approval_status='APPROVED' AND u.role<>'ADMIN' AND EXISTS(SELECT 1 FROM crm_customers c WHERE c.owner_id=u.id AND c.source=?) ORDER BY u.id",SOURCE);
        for(var person:people){long employee=id(person);if(!rows(db,"SELECT id FROM crm_contracts WHERE employee_id=?",employee).isEmpty())continue;long contract=insert(db,"crm_contracts",values("employee_id",employee,"name",person.get("real_name")+"劳动合同档案","starts_on","2026-11-01","ends_on","2027-10-31","notes","归档合同期限，签署材料由获授权人员补充。"));grant(db,admin,"CONTRACT",contract,employee,"EDIT");grant(db,admin,"CONTRACT",contract,admin,"READ");}
    }
}

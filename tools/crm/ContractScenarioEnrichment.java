import java.sql.*;
import java.time.*;
import java.util.*;

/** Explicit operator action for the existing demonstration scope; never runs on application startup. */
public class ContractScenarioEnrichment {
    private static final String SOURCE="CODEX_CRM_DEMO_20261201";
    private static List<Map<String,Object>> rows(Connection db,String sql,Object...values)throws Exception {
        try(var s=db.prepareStatement(sql)){for(int i=0;i<values.length;i++)s.setObject(i+1,values[i]);try(var r=s.executeQuery()){
            var out=new ArrayList<Map<String,Object>>();while(r.next()){var row=new LinkedHashMap<String,Object>();for(int i=1;i<=r.getMetaData().getColumnCount();i++)row.put(r.getMetaData().getColumnLabel(i).toLowerCase(Locale.ROOT),r.getObject(i));out.add(row);}return out;
        }}
    }
    private static String text(Object value){return Objects.toString(value,"").trim();}
    private static long id(Object value){return ((Number)value).longValue();}
    private static void missing(Map<String,Object> row,Map<String,Object> patch,String key,Object value){
        if(text(row.get(key)).isEmpty()&&!text(value).isEmpty())patch.put(key,value);
    }
    private static String duties(String role,String department){
        String area=department.isEmpty()?"公司":department;
        return switch(role){
            case "FOUNDER" -> "负责公司经营规划、重点客户合作与跨部门资源协调；审核年度业务计划，跟进重点项目交付和合规管理。";
            case "DEPT_HEAD" -> "统筹"+area+"工作计划与人员安排，负责项目排期、客户需求评审、交付验收及跨团队协作，每月复盘服务质量。";
            case "TEAM_LEADER" -> "负责团队任务分配、进度检查与质量复核，协调客户对接、活动准备及现场交付，整理阶段复盘和人员培训记录。";
            default -> "负责客户需求登记、业务资料整理和日常跟进；按计划完成活动筹备、服务交付及任务日志，及时反馈异常并做好交接。";
        };
    }
    public static Map<String,Integer> fill(Connection db)throws Exception {
        var candidates=rows(db,"""
                SELECT c.id FROM crm_contracts c JOIN users u ON u.id=c.employee_id
                WHERE u.deleted=0 AND u.approval_status='APPROVED' AND u.role<>'ADMIN'
                AND EXISTS(SELECT 1 FROM crm_customers customer WHERE customer.owner_id=u.id AND customer.source=?)
                ORDER BY c.id
                """,SOURCE);
        int changed=0,fields=0;
        for(var candidate:candidates){
            long contract=id(candidate.get("id"));
            var record=rows(db,"SELECT * FROM crm_contracts WHERE id=? FOR UPDATE",contract).get(0);
            var person=rows(db,"SELECT u.real_name,u.role,u.phone,u.email,u.id_card,d.name AS department_name FROM users u LEFT JOIN departments d ON d.id=u.department_id WHERE u.id=?",record.get("employee_id")).get(0);
            String role=text(person.get("role")),identity=text(person.get("id_card"));
            var patch=new LinkedHashMap<String,Object>();
            missing(record,patch,"party_a_name","京澜文化发展有限公司");
            missing(record,patch,"party_a_representative","豪友钱");
            missing(record,patch,"party_b_name",person.get("real_name"));
            missing(record,patch,"party_b_id_number",identity);
            if(identity.matches("[0-9]{17}[0-9Xx]"))missing(record,patch,"party_b_gender",(identity.charAt(16)-'0')%2==0?"女":"男");
            missing(record,patch,"party_b_contact",text(person.get("phone")).isEmpty()?person.get("email"):person.get("phone"));
            missing(record,patch,"party_b_address","北京市朝阳区望京东园"+(120+contract)+"号楼"+(301+contract)+"室");
            missing(record,patch,"duties",duties(role,text(person.get("department_name"))));
            if(record.get("starts_on")!=null)missing(record,patch,"signed_on",java.sql.Date.valueOf(LocalDate.parse(record.get("starts_on").toString().substring(0,10)).minusDays(7)));
            int salary=switch(role){case "FOUNDER" -> 26000;case "DEPT_HEAD" -> 18500;case "TEAM_LEADER" -> 13800;default -> 8200+(int)(contract%5)*600;};
            // Do not infer amounts from pre-existing free-text compensation.
            if(text(record.get("compensation")).isEmpty()){
                missing(record,patch,"compensation_amount",salary);
                missing(record,patch,"compensation","按月发放税前固定报酬，次月10日前支付至乙方指定账户；社会保险按规定办理，加班及差旅费用依公司制度另行核实。绩效与奖金以另行书面约定为准。");
            }
            if(record.get("compensation_amount")!=null || patch.containsKey("compensation_amount")){
                missing(record,patch,"compensation_currency","CNY");missing(record,patch,"compensation_period","MONTHLY");missing(record,patch,"compensation_tax_basis","PRE_TAX");
            }
            missing(record,patch,"notes","双方按约定履行岗位职责与保密义务，工作成果及客户资料由公司统一归档；合同变更、续签和离职交接均采用书面记录，争议依法协商处理。");
            if(patch.isEmpty())continue;
            var args=new ArrayList<Object>(patch.values());args.add(contract);args.add(record.get("revision"));
            String setters=String.join(",",patch.keySet().stream().map(key->key+"=?").toList());
            try(var s=db.prepareStatement("UPDATE crm_contracts SET "+setters+",revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND revision=?")){
                for(int i=0;i<args.size();i++)s.setObject(i+1,args.get(i));if(s.executeUpdate()!=1)throw new IllegalStateException("Contract changed concurrently: "+contract);
            }
            var after=rows(db,"SELECT * FROM crm_contracts WHERE id=?",contract).get(0);
            for(var field:record.entrySet())if(!patch.containsKey(field.getKey())&&!Set.of("revision","updated_at").contains(field.getKey())&&!Objects.equals(field.getValue(),after.get(field.getKey())))throw new IllegalStateException("Existing field changed: "+field.getKey());
            fields+=patch.size();changed++;
        }
        return Map.of("scope",candidates.size(),"contracts",changed,"fields",fields);
    }
    public static void main(String[] args)throws Exception {
        if(args.length!=4||!Set.of("plan","apply").contains(args[3]))throw new IllegalArgumentException("Expected database, user, password, plan/apply");
        try(var db=DriverManager.getConnection(args[0],args[1],args[2])){
            db.setAutoCommit(false);
            try{
                var result=fill(db);var repeat=fill(db);if(repeat.get("contracts")!=0)throw new IllegalStateException("Enrichment was not idempotent");
                if(args[3].equals("apply")){
                    if(result.get("contracts")>0)try(var s=db.prepareStatement("""
                            INSERT INTO audit_logs(operator_id,action,target_type,operation_type,detail,operation_content)
                            SELECT id,'contractArchiveEnrichment','CONTRACT','CRM_CHANGE','按用户要求补全现有合同空白条款，保留已登记期限及原始资料，不生成签署附件。',?
                            FROM users WHERE role='ADMIN' AND deleted=0 ORDER BY id LIMIT 1
                            """)){s.setString(1,"补全合同资料："+result.get("contracts")+"份，"+result.get("fields")+"个空白字段");s.executeUpdate();}
                    db.commit();
                }else db.rollback();
                System.out.println("CONTRACT_ENRICHMENT mode="+args[3]+" scope="+result.get("scope")+" contracts="+result.get("contracts")+" fields="+result.get("fields")+" repeat_safe=true existing_fields_preserved=true");
            }catch(Exception error){db.rollback();throw error;}
        }
    }
}

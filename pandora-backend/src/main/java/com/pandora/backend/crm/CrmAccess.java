package com.pandora.backend.crm;

import com.pandora.backend.common.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.*;
import com.pandora.backend.user.OrganizationRules;

@Service
@org.springframework.context.annotation.DependsOn("crmMigration")
public class CrmAccess {
    private final JdbcTemplate db;
    public CrmAccess(JdbcTemplate db) { this.db=db; }
    public String role(long actor) {
        var rows=db.queryForList("SELECT role FROM users WHERE id=? AND deleted=0 AND approval_status='APPROVED'",actor);
        if(rows.isEmpty()) throw new BusinessException(ErrorCode.FORBIDDEN);
        return rows.get(0).get("role").toString();
    }
    public void admin(long actor) { if(!"ADMIN".equals(role(actor))) throw new BusinessException(ErrorCode.FORBIDDEN); }
    public void creator(long actor) { if("ADMIN".equals(role(actor))) throw new BusinessException(ErrorCode.FORBIDDEN,"管理员只管理授权，不能默认创建或读取业务档案"); }
    public boolean grant(long actor,String type,long id,String permission) {
        return db.queryForObject("SELECT COUNT(*) FROM crm_grants WHERE user_id=? AND resource_type=? AND resource_id=? AND permission=?",Integer.class,actor,type,id,permission)>0;
    }
    public boolean business(long actor,long id,boolean edit) {
        role(actor);
        if(db.queryForObject("SELECT COUNT(*) FROM crm_businesses WHERE id=?",Integer.class,id)==0) return false;
        if(grant(actor,"BUSINESS",id,"EDIT") || grant(actor,"BUSINESS",id,edit?"EDIT":"READ")) return true;
        return db.queryForObject("SELECT COUNT(*) FROM crm_businesses b WHERE b.id=? AND (b.owner_id=?"+
                (edit?"":" OR EXISTS(SELECT 1 FROM crm_participants p WHERE p.business_id=b.id AND p.user_id=?)")+")",Integer.class,edit?new Object[]{id,actor}:new Object[]{id,actor,actor})>0;
    }
    static boolean customerManager(String role){
        return "FOUNDER".equals(role)||"ADMIN".equals(role);
    }
    public boolean customer(long actor,long id,boolean edit) {
        String actorRole = role(actor);
        var owners = db.queryForList("SELECT owner_id FROM crm_customers WHERE id=? AND archived=0", Long.class, id);
        if (owners.isEmpty()) return false;
        if (grant(actor, "CUSTOMER", id, "EDIT") || (!edit && grant(actor, "CUSTOMER", id, "READ"))) return true;
        if (customerManager(actorRole)) return true;
        Long owner = owners.get(0);
        if (owner != null && owner == actor) return true;
        if (owner == null && db.queryForObject("SELECT COUNT(*) FROM crm_customers WHERE id=? AND created_by=?",Integer.class,id,actor)>0) return true;
        if (edit) return false;
        var collaborators = db.queryForList("SELECT user_id FROM crm_customer_collaborators WHERE customer_id=?", Long.class, id);
        return collaborators.contains(actor);
    }
    public boolean contact(long actor,long id) {
        return customerManager(role(actor)) || db.queryForObject("SELECT COUNT(*) FROM crm_customers WHERE id=? AND (owner_id=? OR (owner_id IS NULL AND created_by=?))",Integer.class,id,actor,actor)>0 || grant(actor,"CUSTOMER",id,"CONTACT");
    }
    public boolean employee(long actor,long id,String permission) { role(actor); return grant(actor,"EMPLOYEE",id,permission); }
    static boolean isContractEditor(String role) {
        return "ADMIN".equals(role) || "FOUNDER".equals(role);
    }
    public boolean canCreateContract(long actor,long employee) {
        return isContractEditor(role(actor)) && grant(actor,"EMPLOYEE",employee,"CONTRACT_EDIT");
    }
    public boolean contract(long actor,long id,boolean edit) {
        String role=role(actor);
        var rows=db.queryForList("SELECT employee_id FROM crm_contracts WHERE id=?",Long.class,id);
        if (rows.isEmpty()) return false;
        if (isContractEditor(role)) return true;
        if (edit) return false;
        long employee=rows.get(0);
        return grant(actor,"CONTRACT",id,"READ") || grant(actor,"CONTRACT",id,"EDIT")
                || grant(actor,"EMPLOYEE",employee,"CONTRACT_READ")
                || grant(actor,"EMPLOYEE",employee,"CONTRACT_EDIT");
    }
    public void require(boolean value) { if(!value) throw new BusinessException(ErrorCode.FORBIDDEN,"无权访问此业务资料"); }
    public List<Map<String,Object>> people(long actor) {
        role(actor);
        return OrganizationRules.normalize(db.queryForList(personSql()+" WHERE u.deleted=0 AND u.approval_status='APPROVED' AND u.role<>'ADMIN' ORDER BY u.username,u.id"));
    }
    private String personSql() {
        return "SELECT u.id,u.username,u.username AS employee_no,u.real_name,u.role,u.department_id,d.name AS department_name,u.team_id,t.name AS team_name,u.deleted,u.approval_status FROM users u LEFT JOIN departments d ON d.id=u.department_id AND d.deleted=0 LEFT JOIN teams t ON t.id=u.team_id AND t.deleted=0";
    }
    public Map<String,Object> person(long actor,long id) {
        role(actor);
        var rows=db.queryForList(personSql()+" WHERE u.id=? AND u.role<>'ADMIN'",id);
        if(rows.isEmpty()) throw new BusinessException(ErrorCode.NOT_FOUND);
        return OrganizationRules.normalize(rows.get(0));
    }
}

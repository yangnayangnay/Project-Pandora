package com.pandora.backend.crm;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;

/** Shared by CRM editing and the original task approval transaction. Never grants task visibility. */
@Service
public class CrmTaskLinks {
    private final JdbcTemplate db;private final CrmAccess access;
    public CrmTaskLinks(JdbcTemplate db,CrmAccess access){this.db=db;this.access=access;}
    public List<Long> ids(Object raw){if(!(raw instanceof List<?> list)||list.size()>100)throw CrmService.invalid("关联业务格式错误");return list.stream().map(CrmService::number).distinct().toList();}
    public boolean taskEditable(long actor,long task){String role=access.role(actor);return db.queryForObject("SELECT COUNT(*) FROM tasks t WHERE t.id=? AND t.deleted=0 AND (t.dispatcher_id=? OR t.assignee_id=? OR EXISTS(SELECT 1 FROM task_assignees a WHERE a.task_id=t.id AND a.user_id=?))",Integer.class,task,actor,actor,actor)>0;}
    public List<Long> assignees(long task){var people=new LinkedHashSet<>(db.queryForList("SELECT user_id FROM task_assignees WHERE task_id=?",Long.class,task));people.addAll(db.queryForList("SELECT assignee_id FROM tasks WHERE id=? AND deleted=0",Long.class,task));return new ArrayList<>(people);}
    public void requireOverlap(List<Long> assignees,long owner,List<Long> participants){var members=new HashSet<Long>(participants);members.add(owner);if(assignees.stream().noneMatch(members::contains))throw CrmService.invalid("任务至少一名负责人须为业务主要负责人或参与员工");}
    public void validateTaskSelection(long actor,List<Long> businesses,List<Long> assignees){for(long business:businesses){access.require(access.business(actor,business,true));var owner=db.queryForList("SELECT owner_id FROM crm_businesses WHERE id=? AND archived=0 FOR UPDATE",Long.class,business);if(owner.isEmpty())throw CrmService.invalid("关联业务已归档或不存在");requireOverlap(assignees,owner.get(0),db.queryForList("SELECT user_id FROM crm_participants WHERE business_id=?",Long.class,business));}}
    public void validateBusinessTasks(long actor,List<Long> tasks,long owner,List<Long> participants){for(long task:tasks){access.require(taskEditable(actor,task));requireOverlap(assignees(task),owner,participants);}}
    public void validateCustomerSelection(long actor,Object rawCustomer) {
        long customer=CrmService.number(rawCustomer);
        access.require(access.customer(actor,customer,true));
        if (db.queryForList("SELECT id FROM crm_customers WHERE id=? AND archived=0 FOR UPDATE",
                Long.class,customer).isEmpty()) {
            throw CrmService.invalid("客户档案已归档或不存在");
        }
    }
    public boolean canReadCustomer(long actor,Object rawCustomer) {
        return access.customer(actor,CrmService.number(rawCustomer),false);
    }
    public void linkNewTaskToCustomer(long task,Object rawCustomer) {
        long customer=CrmService.number(rawCustomer);
        db.update("INSERT INTO crm_customer_tasks(customer_id,task_id) VALUES(?,?)",customer,task);
        db.update("UPDATE crm_customers SET revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE id=?",customer);
    }
    public List<Map<String,Object>> visibleBusinesses(long actor,long task) {
        access.require(taskEditable(actor,task));
        var businesses = db.queryForList("""
                SELECT b.id,b.name,b.kind FROM crm_businesses b
                JOIN crm_business_tasks l ON l.business_id=b.id WHERE l.task_id=? AND b.archived=0 ORDER BY b.id
                """,task);
        return businesses.stream()
                .filter(b -> access.business(actor, ((Number) b.get("id")).longValue(), false))
                .peek(b -> b.put("can_edit", access.business(actor, ((Number) b.get("id")).longValue(), true)))
                .toList();
    }
    public void addForTask(long task, long business) {
        db.update("""
                INSERT INTO crm_business_tasks(business_id,task_id)
                SELECT ?,? WHERE NOT EXISTS (SELECT 1 FROM crm_business_tasks WHERE business_id=? AND task_id=?)
                """, business, task, business, task);
    }
    public void replaceForTask(long actor,long task,List<Long> businesses){var previous=db.queryForList("SELECT business_id FROM crm_business_tasks WHERE task_id=?",Long.class,task);for(long id:previous)if(!businesses.contains(id)&&access.business(actor,id,true))db.update("DELETE FROM crm_business_tasks WHERE task_id=? AND business_id=?",task,id);for(long id:businesses)if(!previous.contains(id))db.update("INSERT INTO crm_business_tasks(business_id,task_id) VALUES(?,?)",id,task);}
}

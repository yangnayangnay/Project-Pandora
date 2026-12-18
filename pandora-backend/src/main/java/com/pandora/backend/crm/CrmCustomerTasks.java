package com.pandora.backend.crm;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;

final class CrmCustomerTasks {
    private final JdbcTemplate db;
    private final CrmAccess access;

    CrmCustomerTasks(JdbcTemplate db, CrmAccess access) {
        this.db = db;
        this.access = access;
    }

    List<Map<String, Object>> visibleTasks(long actor, long customer) {
        var tasks=db.queryForList("""
                SELECT t.id,t.name,t.status,t.end_time,
                    (SELECT GROUP_CONCAT(COALESCE(NULLIF(TRIM(u.real_name),''),u.username) ORDER BY u.id SEPARATOR '、')
                        FROM users u WHERE u.id=t.assignee_id OR EXISTS (
                        SELECT 1 FROM task_assignees s WHERE s.task_id=t.id AND s.user_id=u.id)) AS assignee_names
                FROM crm_customer_tasks l
                JOIN tasks t ON t.id=l.task_id
                WHERE l.customer_id=? AND t.deleted=0
                  AND (t.dispatcher_id=? OR t.assignee_id=?
                    OR EXISTS(SELECT 1 FROM task_assignees a WHERE a.task_id=t.id AND a.user_id=?))
                ORDER BY CASE WHEN t.status='COMPLETED' THEN 1 ELSE 0 END,t.end_time,t.id DESC
                """, customer, actor, actor, actor);
        for(var row:tasks)CrmFollowUps.localTimes(row,"end_time");
        return tasks;
    }

    List<Map<String, Object>> visibleCustomers(long actor, long task) {
        return db.queryForList("""
                SELECT c.id,c.name,c.kind FROM crm_customer_tasks l
                JOIN crm_customers c ON c.id=l.customer_id
                WHERE l.task_id=? AND c.archived=0 ORDER BY c.id
                """, task).stream()
                .filter(customer -> access.customer(actor, id(customer), false))
                .toList();
    }

    void replaceVisible(long actor, long customer, List<Long> tasks) {
        var taskAccess = new CrmTaskLinks(db, access);
        for (long task : tasks) {
            access.require(taskAccess.taskEditable(actor, task));
        }
        var selected = new HashSet<>(tasks);
        var previous = new HashSet<>(db.queryForList(
                "SELECT task_id FROM crm_customer_tasks WHERE customer_id=?", Long.class, customer));
        for (var record : visibleTasks(actor, customer)) {
            long task = id(record);
            if (!selected.contains(task)) {
                db.update("DELETE FROM crm_customer_tasks WHERE customer_id=? AND task_id=?", customer, task);
            }
        }
        for (long task : tasks) {
            if (!previous.contains(task)) {
                db.update("INSERT INTO crm_customer_tasks(customer_id,task_id) VALUES(?,?)", customer, task);
            }
        }
    }

    private static long id(Map<String, Object> row) {
        return ((Number) row.get("id")).longValue();
    }
}

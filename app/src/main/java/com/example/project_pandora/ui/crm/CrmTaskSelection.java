package com.example.project_pandora.ui.crm;
import java.util.*;
import com.example.project_pandora.ui.task.TaskDetailFilter;

/** Selection adds only the existing business-person overlap rule to the original task filters. */
public final class CrmTaskSelection {
    private CrmTaskSelection(){}
    public static List<Map<String,Object>> apply(List<Map<String,Object>> tasks,Long actor,TaskDetailFilter.Query query,Set<Long> members){var rows=TaskDetailFilter.apply(tasks,actor,query);if(members.isEmpty())return rows;var out=new ArrayList<Map<String,Object>>();for(var task:rows)if(TaskDetailFilter.assigneeIds(task).stream().anyMatch(members::contains))out.add(task);return out;}
}

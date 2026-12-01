package com.example.project_pandora.ui.crm;
import org.junit.Test;
import java.util.*;
import com.example.project_pandora.ui.task.TaskDetailFilter;
import static org.junit.Assert.*;
public class CrmTaskSelectionTest {
    @Test public void combinesOriginalTaskFiltersVisibilityAndBusinessPersonnel(){var task=new HashMap<String,Object>();task.put("id",1);task.put("name","嘉宾接待");task.put("dispatcher_id",9);task.put("assignee_id",3);task.put("status","IN_PROGRESS");task.put("start_time","2026-11-30 10:00");task.put("end_time","2026-12-03 18:00");task.put("tags",List.of(Map.of("id",7,"name","参访")));var hidden=new HashMap<>(task);hidden.put("dispatcher_id",5);hidden.put("assignee_id",5);var unrelated=new HashMap<>(task);unrelated.put("assignee_id",8);var query=new TaskDetailFilter.Query();query.keyword="嘉宾";query.status="IN_PROGRESS";query.assignee=3L;query.tag=7L;query.from="2026-12-02";query.to="2026-12-03";assertEquals(List.of(task),CrmTaskSelection.apply(List.of(task,hidden,unrelated),9L,query,Set.of(3L)));query.from="2026-12-04";assertTrue(CrmTaskSelection.apply(List.of(task),9L,query,Set.of(3L)).isEmpty());}
    @Test public void relationshipFilterWithoutBusinessDraftRetainsOriginalTaskScope(){var query=new TaskDetailFilter.Query();var mine=Map.<String,Object>of("id",1,"dispatcher_id",2,"assignee_id",3);assertEquals(List.of(mine),CrmTaskSelection.apply(List.of(mine),2L,query,Set.of()));assertTrue(CrmTaskSelection.apply(List.of(mine),2L,query,Set.of(4L)).isEmpty());}
}

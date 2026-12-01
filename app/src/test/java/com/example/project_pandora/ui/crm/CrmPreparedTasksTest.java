package com.example.project_pandora.ui.crm;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class CrmPreparedTasksTest {
    @Test public void crmStateRestorationKeepsCanonicalTaskKeysAndDropsPresentationFields(){var task=Map.<String,Object>of("name","场地确认","content","确认接待时间","assigneeids",List.of(2.0),"starttime","2026-12-01 09:00:00","endtime","2026-12-02 18:00:00","isurgent",true,"tagids",List.of(7.0),"can_edit",true);var payload=CrmPreparedTasks.payload(List.of(task)).get(0);assertEquals(List.of(2.0),payload.get("assigneeIds"));assertEquals("2026-12-01 09:00:00",payload.get("startTime"));assertEquals(true,payload.get("isUrgent"));assertFalse(payload.containsKey("can_edit"));assertFalse(payload.containsKey("assigneeids"));assertEquals(payload,CrmPreparedTasks.payload(List.of(payload)).get(0));}
    @Test public void businessFormPreservesPreparedTaskPayloadForFinalSubmission(){var form=Map.<String,Object>of("name","音乐会","kind","演出票务","new_tasks",List.of(Map.of("name","接待准备","assigneeIds",List.of(2L),"content","安排座席")));var payload=CrmForms.payload("businesses",form);assertEquals(List.of(Map.of("name","接待准备","assigneeIds",List.of(2L),"content","安排座席")),payload.get("new_tasks"));}
}

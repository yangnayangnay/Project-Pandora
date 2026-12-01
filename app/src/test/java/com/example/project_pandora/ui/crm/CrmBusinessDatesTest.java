package com.example.project_pandora.ui.crm;
import org.junit.Test;
import java.time.LocalDate;
import java.util.*;
import static org.junit.Assert.*;
public class CrmBusinessDatesTest {
    @Test public void selectedDayIncludesContinuousBusinessAndExcludesUndatedOrUnrelatedDays(){var record=new HashMap<String,Object>(Map.of("id",1,"starts_on","2026-11-30","ends_on","2026-12-03"));List<Map<String,Object>> records=List.of(record,new HashMap<String,Object>(Map.of("id",2)));assertEquals(1,CrmBusinessDates.onDay(records,LocalDate.parse("2026-12-01")).size());assertEquals(1,CrmBusinessDates.onDay(records,LocalDate.parse("2026-12-03")).size());assertTrue(CrmBusinessDates.onDay(records,LocalDate.parse("2026-12-04")).isEmpty());}
    @Test public void scopedRelationAndDateFiltersDoNotMatchMissingIds(){var record=new HashMap<String,Object>(Map.of("starts_on","2026-12-01","ends_on","2026-12-05","customer_ids",List.of(8L),"task_ids",List.of(11L)));assertTrue(CrmBusinessDates.related(record,"customer_ids",8L));assertFalse(CrmBusinessDates.related(record,"task_ids",12L));assertFalse(CrmBusinessDates.overlaps(record,LocalDate.parse("2026-12-06"),null));assertTrue(CrmBusinessDates.overlaps(record,LocalDate.parse("2026-12-05"),LocalDate.parse("2026-12-07")));}
}

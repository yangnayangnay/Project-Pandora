package com.example.project_pandora.ui.crm;

import com.example.project_pandora.R;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class CrmArchiveTest {
    private final LocalDateTime now=LocalDateTime.of(2026,12,14,15,0);
    @Test public void onlyExplicitBanquetNamesAppearInCustomerBenefitSummary(){
        assertFalse(CrmArchive.includesBanquet(List.of(Map.of("name","商品返还"),Map.of("name","抽奖"))));
        assertTrue(CrmArchive.includesBanquet(List.of(Map.of("name","商品返还"),Map.of("name","私人宴请"))));
    }
    @Test public void unknownOrUnlinkedIsNeverUnused(){
        var filter=new CrmArchive();
        var row=new HashMap<String,Object>();
        assertTrue(filter.matches(row,8,now));
        assertFalse(filter.matches(row,7,now));
        row.put("mall_linked",true);
        assertFalse(filter.matches(row,7,now));
        assertFalse(filter.matches(row,9,now));
        row.put("banquet_used",false);
        assertTrue(filter.matches(row,7,now));
        row.put("banquet_used",1.0);
        assertTrue(filter.matches(row,9,now));
        assertFalse(filter.matches(row,7,now));
        row.put("banquet_used","false");
        assertFalse(filter.matches(row,7,now));
    }
    @Test public void expiryAndInactivityAreIndependentAndBounded(){
        var filter=new CrmArchive();
        assertTrue(filter.matches(Map.of(),4,now));
        assertFalse(filter.matches(Map.of(),5,now));
        assertTrue(filter.matches(Map.of("last_follow","2026-11-11T14:15"),5,now));
        filter.expiryDays=7;
        assertFalse(filter.matches(Map.of("mall_expiry","2026-12-13"),6,now));
        assertTrue(filter.matches(Map.of("mall_expiry","2026-12-21"),6,now));
        assertFalse(filter.matches(Map.of("mall_expiry","2026-12-22"),6,now));
    }
    @Test public void plansAtTheCurrentMinuteAreDueAndEarlierPlansAreOverdue(){
        var filter=new CrmArchive();filter.actor=3;
        var customer=Map.<String,Object>of("responsible_people",List.of(Map.of("id",3.0)),
                "tags",List.of(Map.of("id",2.0,"name","重点客户")),
                "open_contacts",List.of(Map.of("next_at","2026-12-14T15:00","author_id",3),
                        Map.of("next_at","2026-12-14T14:59","author_id",3)),
                "follow_summary",List.of(Map.of("author_id",3,"renewals",1),Map.of("author_id",4,"events",2)));
        assertTrue(filter.matches(customer,1,now));
        assertTrue(filter.matches(customer,2,now));assertTrue(filter.matches(customer,3,now));
        filter.staff=4;filter.tag=2;
        assertTrue(filter.base(customer));assertFalse(filter.matches(customer,2,now));
        assertTrue(filter.matches(customer,11,now));assertFalse(filter.matches(customer,10,now));
        filter.tag=1;assertFalse(filter.base(customer));
    }
    @Test public void followFormRetainsTaskApiKeysAndDoesNotSendDerivedFields(){
        var form=new HashMap<String,Object>(Map.of("occurred_at","2026-12-14T14:00",
                "author_id",32,"author_name","甲","can_edit",true,"channel","电话沟通","content","核对人数"));
        assertEquals(0,CrmArchive.validate(form,now));
        form.put("next_at","2026-12-15T18:00");
        assertEquals(R.string.cf_plan_error,CrmArchive.validate(form,now));
        form.put("next_action","确认地点");form.put("task_ids",List.of(17.0));
        assertEquals(17.0,CrmForms.payload("followups",form).get("task_id"));
        form.put("new_tasks",List.of(Map.of("assigneeids",List.of(3L),"name","选餐厅")));
        assertEquals(R.string.cf_task_one,CrmArchive.validate(form,now));
        form.remove("task_ids");
        var payload=CrmForms.payload("followups",form);
        assertFalse(payload.containsKey("author_id"));assertFalse(payload.containsKey("can_edit"));
        assertTrue(((Map<?,?>)payload.get("new_task")).containsKey("assigneeIds"));
        form.put("id",1);assertFalse(CrmForms.payload("followups",form).containsKey("new_task"));
    }
    @Test public void banquetPayloadNeverIncludesOrdersOrSavings(){
        var payload=CrmForms.payload("banquet",Map.of("member_id",2L,"revision",7L,"used",false,
                "saved_amount",9999,"orders",List.of(),"guests","10"));
        assertEquals(Map.of("member_id",2L,"revision",7L,"used",true,"guests","10"),payload);
    }
}

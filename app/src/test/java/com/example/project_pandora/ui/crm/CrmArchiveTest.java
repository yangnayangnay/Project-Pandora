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
        filter.staff=4;
        assertTrue(filter.base(customer));assertFalse(filter.matches(customer,2,now));
        assertTrue(filter.matches(customer,11,now));assertFalse(filter.matches(customer,10,now));
        filter.staff=5;assertFalse(filter.base(customer));
    }
    @Test public void birthdaysUseTheRecordedCalendarAndInclusiveWindow(){
        var today=java.time.LocalDate.of(2026,12,21);
        var window=new CrmBirthdays(today,d->d.equals(today.plusDays(5))?1118:-1);
        var customer=new HashMap<String,Object>();
        customer.put("birthday","1990-01-05");
        assertEquals(-1,window.remaining(customer));
        customer.put("can_contact",true);
        assertEquals(15,window.remaining(customer));
        customer.put("birthday","1990-01-06");assertEquals(-1,window.remaining(customer));
        customer.put("birthday","1990-12-21");assertEquals(0,window.remaining(customer));
        customer.put("birthday","1990-11-18");assertEquals(-1,window.remaining(customer));
        customer.put("birthday_calendar","LUNAR");assertEquals(5,window.remaining(customer));
        customer.put("birthday","");assertEquals(-1,window.remaining(customer));
    }
    @Test public void managerOrderListIncludesOtherSourcesWithoutCrossingCustomerScope(){
        var customer=Map.<String,Object>of("id",5,"can_order",true,"can_view_all_orders",true,
                "orders",List.of(Map.of("source","shop","customer_id",5),Map.of("source","shop","customer_id",6)));
        assertEquals(1,CrmData.visibleOrders(customer).size());
    }
    @Test public void pendingModeIncludesAllOpenPlansRegardlessOfDueDateAndRespectsStaff(){
        assertEquals(CrmArchive.MODES.length,java.util.Arrays.stream(CrmArchive.MODES).distinct().count());
        var filter=new CrmArchive();
        var past=Map.of("next_at","2026-12-01T10:00","author_id",2);
        var future=Map.of("next_at","2027-03-01T09:00","author_id",3);
        var closed=Map.of("next_at","2026-12-01T10:00","done_at","2026-12-02T12:00");
        assertFalse(filter.matches(Map.of("open_contacts",List.of(closed,Map.of())),CrmArchive.PENDING,now));
        for(var plan:List.of(past,future))assertTrue(filter.matches(Map.of("open_contacts",List.of(plan)),CrmArchive.PENDING,now));
        filter.staff=2;
        assertFalse(filter.matches(Map.of("open_contacts",List.of(future)),CrmArchive.PENDING,now));
        var customer=Map.<String,Object>of("followups",List.of(future,closed,past));
        assertEquals(List.of(past,future),CrmArchive.plans(customer,0));
        assertEquals(List.of(future),CrmArchive.plans(customer,3));
    }
    @Test public void fullCallbackDoesNotInheritReminderAndAllowsUndatedNotes(){
        var draft=CrmForms.callbackFollowDraft(Map.of("id",3,"revision",4,"next_at","2026-10-10T10:00",
                "next_action","原计划","channel","微信沟通","content","旧记录"));
        assertEquals(3,draft.get("callback_plan"));
        assertEquals("原计划",draft.get("content"));
        assertFalse(draft.containsKey("next_action"));
        assertFalse(draft.containsKey("next_at"));
        assertEquals("原计划",CrmForms.payload("followups",draft).get("content"));
        draft.put("occurred_at",now.toString());
        draft.put("content","已确认");draft.put("next_action","准备资料");draft.put("task_ids",List.of(9));
        assertEquals(0,CrmArchive.validate(draft,now));
        var payload=CrmForms.payload("followups",draft);
        assertFalse(payload.containsKey("task_id"));assertEquals(4,payload.get("revision"));
        assertEquals("已确认",payload.get("content"));
        assertFalse(payload.containsKey("next_at"));assertFalse(payload.containsKey("callback_plan"));
        assertFalse(payload.containsKey("original_action"));assertEquals("准备资料",payload.get("next_action"));
    }
    @Test public void excelOrdersStayScopedAndRedacted(){
        var customer=new HashMap<String,Object>();
        customer.put("id",2);customer.put("orders",List.of(
                Map.of("source","ADMIN_EXCEL","recipient","甲","recipient_phone","123","recipient_address","地址"),
                Map.of("source","ADMIN_EXCEL","customer_id",2),Map.of("source","ADMIN_EXCEL","customer_id",3),
                Map.of("source","OTHER","customer_id",2),Map.of("source","SHOP","excel_imported",true,"customer_id",2)));
        assertTrue(CrmData.importedOrders(customer).isEmpty());
        customer.put("can_order",true);
        var orders=CrmData.importedOrders(customer);
        assertEquals(3,orders.size());assertEquals(Map.of("source","ADMIN_EXCEL"),orders.get(0));
        customer.put("can_contact",true);
        assertEquals("甲",CrmData.importedOrders(customer).get(0).get("recipient"));
        assertEquals("0.00",CrmData.mallSavings(0));assertEquals("",CrmData.mallSavings(null));
    }
    @Test public void missingActionNeverCopiesPreviousContent(){
        var plan=new HashMap<String,Object>(Map.of("id",8,"content","旧正文"));
        for(String action:new String[]{null,"","  "}){
            plan.put("next_action",action);
            assertFalse(CrmForms.callbackDraft(plan).containsKey("content"));
            assertFalse(CrmForms.callbackFollowDraft(plan).containsKey("content"));
        }
        plan.put("next_action","核对地址\n确认时间");
        var draft=CrmForms.callbackFollowDraft(plan);
        assertEquals(plan.get("next_action"),draft.get("content"));
        draft.put("content","");
        assertEquals("",CrmForms.payload("followups",draft).get("content"));
        assertEquals("核对地址\n确认时间",plan.get("next_action"));
        assertEquals("旧正文",CrmForms.payload("followups",plan).get("content"));
    }
    @Test public void onlyCustomerBirthdayOptsIntoLunarSelection(){
        assertTrue(CrmForms.isCustomerBirthday("customers","birthday"));
        assertFalse(CrmForms.isCustomerBirthday("employees","birthday"));
        for(String kind:List.of("customers","employees","contracts","memberships","services","banquet","followups","callback")){
            for(var field:CrmForms.fields(kind)){
                if(!"customers".equals(kind)||!"birthday".equals(field.key))
                    assertFalse(CrmForms.isCustomerBirthday(kind,field.key));
            }
        }
    }
    @Test public void callbackStartsFromTheActionAndOnlySubmitsTheActualVisit(){
        var draft=CrmForms.callbackDraft(Map.of("id",9,"revision",2,"channel","电话沟通",
                "content","原始沟通","outcome","等待客户回复","contact_id",6,
                "next_at","2025-02-13T10:00","next_action","核对人数","task_id",11));
        assertEquals("核对人数",draft.get("content"));
        assertFalse(draft.containsKey("outcome"));
        assertNotNull(CrmArchive.parse(draft.get("occurred_at")));
        assertEquals(9,draft.get("id"));
        draft.put("content","确认八位");
        draft.put("outcome","已确认安排");
        assertEquals(Map.of("channel","电话沟通","contact_id",6,"content","确认八位",
                "occurred_at",draft.get("occurred_at"),"outcome","已确认安排","revision",2),
                CrmForms.payload("callback",draft));
    }
    @Test public void followFormOmitsTasksAndDerivedFields(){
        var form=new HashMap<String,Object>(Map.of("occurred_at","2026-12-14T14:00",
                "author_id",32,"author_name","甲","can_edit",true,"channel","电话沟通","content","核对人数"));
        assertEquals(0,CrmArchive.validate(form,now));
        form.put("next_at","2026-12-15T18:00");
        assertEquals(0,CrmArchive.validate(form,now));
        assertEquals("2026-12-15",CrmArchive.reminderDate(form.get("next_at")));
        form.put("next_at",CrmArchive.reminderAt(now.toLocalDate().minusDays(1)));
        assertEquals(R.string.cf_plan_error,CrmArchive.validate(form,now));
        form.put("next_at",CrmArchive.reminderAt(now.toLocalDate()));
        assertEquals(0,CrmArchive.validate(form,now));
        form.put("next_action","确认地点");form.put("task_ids",List.of(17.0));
        assertFalse(CrmForms.fields("followups").stream().anyMatch(f->f.key.contains("task")));
        form.put("new_tasks",List.of(Map.of("assigneeids",List.of(3L),"name","选餐厅")));
        assertEquals(0,CrmArchive.validate(form,now));
        var payload=CrmForms.payload("followups",form);
        assertFalse(payload.containsKey("author_id"));assertFalse(payload.containsKey("can_edit"));
        assertTrue(Collections.disjoint(payload.keySet(),List.of("task_ids","task_id","new_tasks","new_task")));
        form.put("id",1);assertFalse(CrmForms.payload("followups",form).containsKey("new_task"));
    }
    @Test public void onlyAnEditableOpenReminderCanBeCompleted(){
        var record=new HashMap<String,Object>(Map.of("id",4,"revision",1,"occurred_at",now.toString(),
                "channel","微信沟通","content","电话确认","next_action","约见"));
        assertFalse(CrmArchive.canComplete(record));
        record.put("next_at","2026-12-16T10:00");
        assertFalse(CrmArchive.canComplete(record));
        record.put("can_edit",true);
        assertTrue(CrmArchive.canComplete(record));
        record.put("is_callback",true);
        assertTrue(CrmArchive.canComplete(record));
        record.put("done_at",now.toString());
        assertFalse(CrmArchive.canComplete(record));
        var edit=CrmForms.payload("followups",record);
        assertEquals("电话确认",edit.get("content"));
        assertFalse(edit.containsKey("next_at"));
        assertFalse(edit.containsKey("next_action"));
        assertFalse(edit.containsKey("done_at"));
    }
    @Test public void banquetPayloadNeverIncludesOrdersOrSavings(){
        var payload=CrmForms.payload("banquet",Map.of("member_id",2L,"revision",7L,"used",false,
                "saved_amount",9999,"orders",List.of(),"guests","10"));
        assertEquals(Map.of("member_id",2L,"revision",7L,"used",true,"guests","10"),payload);
    }
}

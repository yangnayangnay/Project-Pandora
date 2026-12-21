package com.example.project_pandora.ui.crm;

import com.example.project_pandora.R;
import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.*;
import static com.example.project_pandora.ui.crm.CrmData.*;

final class CrmArchive {
    static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    static final int[] MODES={R.string.cf_all,R.string.cf_mine,R.string.cf_today,R.string.cf_late,
            R.string.cf_never,R.string.cf_inactive,R.string.cf_expiring,R.string.cf_unused,
            R.string.cf_unlinked,R.string.cf_used,R.string.cf_renew,R.string.cf_events,R.string.ca_pending};
    static final int PENDING=12;
    static final int[] MAIN_MODES={0,1,2,PENDING};
    static boolean pending(Map<String,Object> plan,long staff){
        return (staff==0||id(plan.get("author_id"))==staff)
                && plan.get("done_at")==null && parse(plan.get("next_at"))!=null;
    }
    static boolean canComplete(Map<String,Object> record){
        return yes(record.get("can_edit"))&&pending(record,0);
    }
    static List<Map<String,Object>> plans(Map<String,Object> customer,long staff){
        var plans=rows(customer.get("followups"));
        plans.removeIf(plan->!pending(plan,staff));
        plans.sort(Comparator.comparing(plan->parse(plan.get("next_at"))));
        return plans;
    }
    int mode,quietDays=30,expiryDays=30;
    long actor,staff;
    static LocalDateTime now(){return LocalDateTime.now(ZONE).withSecond(0).withNano(0);}
    static LocalDateTime parse(Object value){
        try{return LocalDateTime.parse(text(value).replace(' ','T'));}
        catch(DateTimeParseException ex){return null;}
    }
    static String display(Object value){
        var time=parse(value);
        return time==null?"":time.toString().substring(0,16).replace('T',' ');
    }
    static String reminderDate(Object value){
        var moment=parse(value);
        return moment==null?"":moment.toLocalDate().toString();
    }
    static String reminderAt(LocalDate day){
        return day.atTime(23,59).toString();
    }
    static int expiry(Object value,LocalDate today,int days){
        try{
            LocalDate date=LocalDate.parse(text(value));
            return date.isBefore(today)?R.string.cf_expired:date.isAfter(today.plusDays(days))?R.string.cf_valid:R.string.cf_soon;
        }catch(DateTimeParseException ex){return 0;}
    }
    static int due(Object value,LocalDateTime now){
        var next=parse(value);
        if(next==null)return 0;
        if(next.isBefore(now))return R.string.cf_overdue;
        return next.toLocalDate().equals(now.toLocalDate())?R.string.cf_due:0;
    }
    boolean base(Map<String,Object> row){
        return staff==0||rows(row.get("follow_summary")).stream().anyMatch(f->id(f.get("author_id"))==staff);
    }
    boolean matches(Map<String,Object> row,int index,LocalDateTime now){
        switch(index){
            case 0:return true;
            case 1:return actor>0&&(id(row.get("owner_id"))==actor||rows(row.get("responsible_people")).stream().anyMatch(t->id(t.get("id"))==actor));
            case PENDING:return rows(row.get("open_contacts")).stream().anyMatch(plan->pending(plan,staff));
            case 2:case 3:
                for(var summary:rows(row.get("open_contacts"))){
                    if(staff>0 && id(summary.get("author_id"))!=staff)continue;
                    if(due(summary.get("next_at"),now)==(index==2?R.string.cf_due:R.string.cf_overdue))return true;
                }
                return false;
            case 4:return row.get("last_follow")==null;
            case 5:var last=parse(row.get("last_follow"));return last!=null&&last.isBefore(now.minusDays(quietDays));
            case 6:return expiry(row.get("mall_expiry"),now.toLocalDate(),expiryDays)==R.string.cf_soon;
            case 7:case 9:return yes(row.get("mall_linked"))&&knownBanquet(row.get("banquet_used"))&&yes(row.get("banquet_used"))==(index==9);
            case 8:return !yes(row.get("mall_linked"));
            case 10:case 11:return rows(row.get("follow_summary")).stream().anyMatch(f->
                    (staff==0||staff==id(f.get("author_id"))) && id(f.get(index==10?"renewals":"events"))>0);
            default:return false;
        }
    }
    static boolean includesBanquet(List<Map<String,Object>> definitions){
        for(var definition:definitions)
            if(List.of("宴请","私人宴请","私宴","高端私宴").contains(name(definition).trim()))return true;
        return false;
    }
    static boolean knownBanquet(Object v){
        return v instanceof Boolean || v instanceof Number&&(((Number)v).doubleValue()==0||((Number)v).doubleValue()==1);
    }
    static int validate(Map<String,Object> form,LocalDateTime now){
        var actual=parse(form.get("occurred_at"));
        if(actual==null||actual.isAfter(now))return R.string.cf_time_error;
        if(form.get("done_at")!=null)return 0;
        var next=parse(form.get("next_at"));
        if(!text(form.get("next_at")).isEmpty()&&next==null||
                next!=null&&!next.isAfter(actual))
            return R.string.cf_plan_error;
        return 0;
    }
}

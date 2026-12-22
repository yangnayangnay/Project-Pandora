package com.pandora.backend.crm;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;

/** One calendar-month rule shared by lists, details and reminder generation. */
public final class ContractExpiry {
    public static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    private ContractExpiry(){}
    public static LocalDate date(Object value){return value==null?null:LocalDate.parse(value.toString().substring(0,10));}
    public static boolean due(LocalDate end,LocalDate today){return end!=null&&!today.isBefore(end.minusMonths(1))&&!today.isAfter(end);}
    public static void enrich(Map<String,Object> row,LocalDate today){
        LocalDate end=date(row.get("ends_on"));
        row.put("expiry_state",end==null?"UNSPECIFIED":today.isAfter(end)?"EXPIRED":due(end,today)?"EXPIRING":"ACTIVE");
        row.put("days_remaining",end==null?null:ChronoUnit.DAYS.between(today,end));
        row.put("reminder_starts_on",end==null?null:end.minusMonths(1).toString());
    }
    public static List<Map<String,Object>> prioritize(List<Map<String,Object>> rows){
        var sorted=new ArrayList<>(rows);
        sorted.sort((a,b)->{
            boolean first="EXPIRING".equals(a.get("expiry_state")),second="EXPIRING".equals(b.get("expiry_state"));
            if(first!=second)return first?-1:1;
            return first?Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()).compare(date(a.get("ends_on")),date(b.get("ends_on"))):0;
        });
        return sorted;
    }
}

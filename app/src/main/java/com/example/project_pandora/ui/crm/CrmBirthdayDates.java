package com.example.project_pandora.ui.crm;

import com.nlf.calendar.Lunar;
import com.nlf.calendar.Solar;
import java.time.LocalDate;
import java.util.Map;

/** A new picker stores a real date; legacy lunar records retain their entered month/day. */
final class CrmBirthdayDates {
    static boolean lunar(Map<String,Object> row){return "LUNAR".equals(row.get("birthday_calendar"));}
    static boolean solarBasis(Map<String,Object> row){return "SOLAR".equals(row.get("birthday_basis"));}
    static LocalDate solarDate(Map<String,Object> row){
        LocalDate stored=LocalDate.parse(CrmData.text(row.get("birthday")));
        if(!lunar(row)||solarBasis(row))return stored;
        var solar=Lunar.fromYmd(stored.getYear(),stored.getMonthValue(),stored.getDayOfMonth()).getSolar();
        return LocalDate.of(solar.getYear(),solar.getMonth(),solar.getDay());
    }
    static String display(Map<String,Object> row){
        String value=CrmData.text(row.get("birthday"));
        if(value.isEmpty()||!lunar(row)||!solarBasis(row))return value;
        LocalDate date=LocalDate.parse(value);
        var lunar=Solar.fromYmd(date.getYear(),date.getMonthValue(),date.getDayOfMonth()).getLunar();
        return lunar.getYear()+"年"+(lunar.getMonth()<0?"闰":"")+Math.abs(lunar.getMonth())+"月"+lunar.getDay()+"日";
    }
    static int monthDay(Map<String,Object> row){
        LocalDate stored=LocalDate.parse(CrmData.text(row.get("birthday")));
        if(!lunar(row)||!solarBasis(row))return stored.getMonthValue()*100+stored.getDayOfMonth();
        var lunar=Solar.fromYmd(stored.getYear(),stored.getMonthValue(),stored.getDayOfMonth()).getLunar();
        return Math.abs(lunar.getMonth())*100+lunar.getDay();
    }
    static void select(Map<String,Object> form,LocalDate date,boolean lunar){
        form.put("birthday",date.toString());form.put("birthday_basis","SOLAR");
        form.put("birthday_calendar",lunar?"LUNAR":"GREGORIAN");
    }
}

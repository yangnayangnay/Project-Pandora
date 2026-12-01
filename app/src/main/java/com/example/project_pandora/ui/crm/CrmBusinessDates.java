package com.example.project_pandora.ui.crm;
import java.time.LocalDate;
import java.util.*;

/** Shared, date-only selection semantics for calendar and scoped detail lists. */
public final class CrmBusinessDates {
    private CrmBusinessDates(){}
    public static LocalDate date(Object value){try{return LocalDate.parse(value.toString().substring(0,10));}catch(Exception error){return null;}}
    public static boolean overlaps(Map<String,Object> row,LocalDate from,LocalDate to){LocalDate start=date(row.get("starts_on")),end=date(row.get("ends_on"));if(start==null)start=end;if(end==null)end=start;if(start==null||end.isBefore(start))return from==null&&to==null;return (from==null||!end.isBefore(from))&&(to==null||!start.isAfter(to));}
    public static List<Map<String,Object>> onDay(List<Map<String,Object>> rows,LocalDate day){var matches=new ArrayList<Map<String,Object>>();for(var row:rows)if(overlaps(row,day,day))matches.add(row);return matches;}
    public static boolean related(Map<String,Object> row,String key,Long id){if(id==null)return true;Object raw=row.get(key);if(!(raw instanceof List<?>))return false;for(Object value:(List<?>)raw)try{if(new java.math.BigDecimal(value.toString()).longValueExact()==id)return true;}catch(Exception ignored){}return false;}
}

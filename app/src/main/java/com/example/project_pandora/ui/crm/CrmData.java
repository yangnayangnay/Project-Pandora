package com.example.project_pandora.ui.crm;
import java.util.*;
import com.example.project_pandora.R;
import com.example.project_pandora.core.util.NumberCompat;
public final class CrmData {
    private CrmData(){}
    public static Object normalize(Object raw) {
        if(raw instanceof Map<?,?>){var out=new LinkedHashMap<String,Object>();for(var e:((Map<?,?>)raw).entrySet())out.put(e.getKey().toString().toLowerCase(Locale.ROOT),normalize(e.getValue()));return out;}
        if(raw instanceof List<?>){var out=new ArrayList<Object>();for(Object item:(List<?>)raw)out.add(normalize(item));return out;}return raw;
    }
    @SuppressWarnings("unchecked") public static Map<String,Object> map(Object raw){return raw instanceof Map<?,?>?(Map<String,Object>)normalize(raw):new LinkedHashMap<>();}
    @SuppressWarnings("unchecked") public static List<Map<String,Object>> rows(Object raw){return raw instanceof List<?>?(List<Map<String,Object>>)normalize(raw):new ArrayList<>();}
    public static long id(Object raw){return NumberCompat.toLongOrDefault(raw,0);}
    public static boolean yes(Object raw){return NumberCompat.toBool(raw);}
    public static String text(Object raw){return raw==null?"":raw.toString();}
    public static String name(Map<String,Object> row){return text(row.getOrDefault("name",row.getOrDefault("real_name",row.get("username"))));}

    static boolean canManageCustomer(Map<String,Object> row) {
        return yes(row.getOrDefault("can_manage",row.get("can_edit")));
    }

    static String customerOwnerName(Map<String,Object> row) {
        String name=text(row.get("owner_name")).trim();
        return !name.isEmpty()?name:personName(rows(row.get("responsible_people")),id(row.get("owner_id")));
    }

    static String personName(List<Map<String,Object>> people,long personId) {
        if (personId<=0) return "";
        for (var person : people) {
            if (id(person.get("id"))!=personId) continue;
            String name=name(person).trim();
            return name.isEmpty()?text(person.get("username")).trim():name;
        }
        return "";
    }

    public static int label(String value){switch(value){case "PERSON":return R.string.crm_person;case "ENTERPRISE":return R.string.crm_enterprise;case "PLANNED":return R.string.crm_planned;case "IN_PROGRESS":return R.string.crm_progress;case "COMPLETED":return R.string.crm_completed;case "CANCELLED":return R.string.crm_cancelled;default:return 0;}}
}

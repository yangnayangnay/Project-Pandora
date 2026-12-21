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
    static List<Map<String,Object>> responsibleCandidates(List<Map<String,Object>> customers,List<Map<String,Object>> directory){
        var people=new LinkedHashMap<Long,Map<String,Object>>();
        for(var person:directory)people.put(id(person.get("id")),person);
        var responsible=new LinkedHashMap<Long,Map<String,Object>>();
        for(var customer:customers){
            var assigned=rows(customer.get("responsible_people"));
            long owner=id(customer.get("owner_id"));
            if(owner>0)assigned.add(Map.of("id",owner,"name",text(customer.get("owner_name"))));
            for(var person:assigned){
                long personId=id(person.get("id"));if(personId<=0||responsible.containsKey(personId))continue;
                var merged=new LinkedHashMap<>(people.getOrDefault(personId,person));
                if(!name(person).isBlank())merged.put("name",name(person));
                if(com.example.project_pandora.ui.people.PeopleDirectory.isMobilePerson(merged))responsible.put(personId,merged);
            }
        }
        return new ArrayList<>(responsible.values());
    }

    static List<Map<String,Object>> visibleOrders(Map<String,Object> customer){
        if(yes(customer.get("can_view_all_orders"))&&yes(customer.get("can_order"))){
            var orders=rows(customer.get("orders"));
            restrictOrders(customer,orders);
            return orders;
        }
        return importedOrders(customer);
    }

    static List<Map<String,Object>> importedOrders(Map<String,Object> customer){
        if(!yes(customer.get("can_order")))return List.of();
        var orders=rows(customer.get("orders"));
        orders.removeIf(order->!"ADMIN_EXCEL".equals(order.get("source"))&&!yes(order.get("excel_imported")));
        restrictOrders(customer,orders);
        return orders;
    }

    private static void restrictOrders(Map<String,Object> customer,List<Map<String,Object>> orders){
        orders.removeIf(order->order.get("customer_id")!=null&&id(order.get("customer_id"))!=id(customer.get("id")));
        if(!yes(customer.get("can_contact")))for(var order:orders){
            order.remove("recipient");order.remove("recipient_phone");order.remove("recipient_address");
        }
    }

    static String mallSavings(Object value) {
        if (!(value instanceof Number)) return "";
        return new java.math.BigDecimal(value.toString()).setScale(2,java.math.RoundingMode.HALF_UP).toPlainString();
    }

    static String mallRemarks(Map<String,Object> member) {
        String name=text(member.get("real_name")).trim();
        String notes=text(member.get("notes")).trim();
        if (name.isEmpty() || name.equals(notes)) return notes;
        return notes.isEmpty() ? name : name+"；"+notes;
    }

    static boolean canManageCustomer(Map<String,Object> row) {
        return yes(row.getOrDefault("can_manage",row.get("can_edit")));
    }

    static String customerOwnerName(Map<String,Object> row) {
        String name=text(row.get("owner_name")).trim();
        return !name.isEmpty()?name:personName(rows(row.get("responsible_people")),id(row.get("owner_id")));
    }

    static List<String> customerResponsibleNames(Map<String, Object> customer) {
        var people = new TreeMap<Long, String>();
        for (var person : rows(customer.get("responsible_people"))) {
            long id = id(person.get("id"));
            String name = name(person).trim();
            if (id > 0 && !name.isEmpty()) people.put(id, name);
        }
        String previousName = customerOwnerName(customer);
        if (!previousName.isEmpty()) people.putIfAbsent(id(customer.get("owner_id")), previousName);
        return List.copyOf(people.values());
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

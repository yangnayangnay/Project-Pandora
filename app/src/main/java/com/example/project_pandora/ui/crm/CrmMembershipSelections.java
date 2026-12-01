package com.example.project_pandora.ui.crm;
import java.util.*;

/** Only stable identities, revisions and chosen dates leave the client; labels are server-owned. */
public final class CrmMembershipSelections {
    private CrmMembershipSelections(){}
    @SuppressWarnings("unchecked") private static List<Map<String,Object>> rows(Object raw){return raw instanceof List<?>?(List<Map<String,Object>>)raw:List.of();}
    private static Map<String,Object> copy(Map<String,Object> source,String...keys){var out=new LinkedHashMap<String,Object>();for(String key:keys)if(source.containsKey(key))out.put(key,source.get(key));return out;}
    private static boolean sameId(Object a,Object b){if(a==null||b==null)return false;try{return new java.math.BigDecimal(a.toString()).compareTo(new java.math.BigDecimal(b.toString()))==0;}catch(NumberFormatException e){return false;}}
    public static List<Map<String,Object>> fromDetail(Map<String,Object> detail){var out=new ArrayList<Map<String,Object>>();for(var row:rows(detail.get("memberships"))){var item=copy(row,"id","revision","option_id","starts_on","ends_on","name","system_name");var rights=new ArrayList<Map<String,Object>>();for(var right:rows(detail.get("entitlements")))if(sameId(right.get("membership_id"),row.get("id")))rights.add(copy(right,"id","revision","option_id","name"));item.put("entitlements",rights);out.add(item);}return out;}
    public static List<Map<String,Object>> payload(Object raw){var out=new ArrayList<Map<String,Object>>();for(var row:rows(raw)){var item=copy(row,"id","revision","option_id","starts_on","ends_on");out.add(item);}return out;}
    public static List<Map<String,Object>> included(Map<String,Object> membership,Map<String,Object> catalog){
        Object option=membership.get("option_id");if(option==null)for(var item:rows(catalog.get("memberships")))if(Objects.equals(membership.get("system_name"),item.get("system_name"))&&Objects.equals(membership.get("name"),item.get("name"))){option=item.get("id");break;}
        if(option==null)return new ArrayList<>(rows(membership.get("entitlements")));
        var out=new ArrayList<Map<String,Object>>();
        for(var definition:rows(catalog.get("entitlements")))if(sameId(option,definition.get("membership_option_id"))){Map<String,Object> assigned=null;for(var old:rows(membership.get("entitlements")))if(sameId(old.get("option_id"),definition.get("id"))||(old.get("option_id")==null&&Objects.equals(old.get("name"),definition.get("name")))){assigned=old;break;}
            boolean active=Objects.toString(definition.get("enabled"),"0").equals("1")||Objects.toString(definition.get("enabled"),"0").equals("1.0");if(active||assigned!=null){out.add(assigned==null?definition:assigned);}}
        return out;
    }

}

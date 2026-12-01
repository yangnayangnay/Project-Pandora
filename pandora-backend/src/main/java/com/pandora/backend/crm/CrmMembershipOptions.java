package com.pandora.backend.crm;

import com.pandora.backend.common.*;
import com.pandora.backend.audit.AuditService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import java.util.*;
import java.time.LocalDate;
import java.math.BigDecimal;

/** Shared catalog choices and atomic customer assignment; never alters service history. */
final class CrmMembershipOptions {
    private final JdbcTemplate db;private final CrmAccess access;
    CrmMembershipOptions(JdbcTemplate db,CrmAccess access){this.db=db;this.access=access;}
    Map<String,Object> catalog(long actor){access.role(actor);return Map.of(
        "memberships",db.queryForList("SELECT * FROM crm_membership_options ORDER BY sort_order,id"),
        "entitlements",db.queryForList("SELECT * FROM crm_entitlement_options ORDER BY sort_order,id"));}
    static void fields(Map<String,Object> data,String...allowed){var keys=Set.of(allowed);for(String key:data.keySet())if(!keys.contains(key))throw CrmService.invalid("不支持的字段："+key);}
    private Map<String,Object> row(String table,long id){var rows=db.queryForList("SELECT * FROM "+table+" WHERE id=?",id);if(rows.isEmpty())throw CrmService.invalid("会员资格或权益选项不存在");return rows.get(0);}
    private long insert(String table,LinkedHashMap<String,Object> values){var key=new GeneratedKeyHolder();db.update(c->{var s=c.prepareStatement("INSERT INTO "+table+"("+String.join(",",values.keySet())+") VALUES("+String.join(",",Collections.nCopies(values.size(),"?"))+")",new String[]{"id"});int i=1;for(Object v:values.values())s.setObject(i++,v);return s;},key);return key.getKey().longValue();}
    private static LinkedHashMap<String,Object> values(Object...pairs){var map=new LinkedHashMap<String,Object>();for(int i=0;i<pairs.length;i+=2)map.put(pairs[i].toString(),pairs[i+1]);return map;}
    private static long id(Map<String,Object> r,String key){return CrmService.number(r.get(key));}
    private static long revision(Map<String,Object> r){try{long v=new BigDecimal(Objects.toString(r.get("revision"),"-1")).longValueExact();if(v<0)throw new IllegalArgumentException();return v;}catch(Exception e){throw CrmService.invalid("缺少或无效的资料修订号，请刷新");}}
    private void update(String table,long id,Map<String,Object> request,LinkedHashMap<String,Object> values){var args=new ArrayList<Object>(values.values());args.add(id);args.add(revision(request));if(db.update("UPDATE "+table+" SET "+String.join(",",values.keySet().stream().map(k->k+"=?").toList())+",revision=revision+1 WHERE id=? AND revision=?",args.toArray())!=1)throw new BusinessException(ErrorCode.CONFLICT,"资料已变更，请刷新后重新修改");}
    long saveOption(long actor,String kind,Long id,Map<String,Object> data){access.admin(actor);boolean membership=kind.equals("memberships");if(!membership&&!kind.equals("entitlements"))throw CrmService.invalid("选项类型错误");
        fields(data,"system_name","name","notes","description","membership_option_id","enabled","sort_order","revision");
        String table=membership?"crm_membership_options":"crm_entitlement_options";
        var v=values("name",CrmService.text(data,"name",120,true));
        if(membership){v.put("system_name",CrmService.text(data,"system_name",80,true));v.put("notes",CrmService.text(data,"notes",1000,false));}
        else {long parent=id(data,"membership_option_id");row("crm_membership_options",parent);if(id!=null&&id(row(table,id),"membership_option_id")!=parent)throw CrmService.invalid("已有权益不能变更所属资格，请新增选项");v.put("membership_option_id",parent);v.put("description",CrmService.text(data,"description",1000,false));}
        try{int enabled=new BigDecimal(data.getOrDefault("enabled",1).toString()).intValueExact(),order=new BigDecimal(data.getOrDefault("sort_order",0).toString()).intValueExact();if(enabled<0||enabled>1||order<0||order>99999)throw new IllegalArgumentException();v.put("enabled",enabled);v.put("sort_order",order);}catch(Exception e){throw CrmService.invalid("启用状态或排序格式错误");}
        try{if(id==null)id=insert(table,v);else update(table,id,data,v);}catch(org.springframework.dao.DuplicateKeyException e){throw new BusinessException(ErrorCode.CONFLICT,"同一体系/资格下已存在同名选项");}
        completeAll();
        new AuditService(db).record(actor,"crmMembershipOption",membership?"MEMBERSHIP_OPTION":"ENTITLEMENT_OPTION",id,"维护会员资格与权益选项","CRM_CHANGE","维护会员资格与权益选项");return id;
    }
    private static List<Map<String,Object>> list(Object raw){if(!(raw instanceof List<?> entries)||entries.size()>100)throw CrmService.invalid("会员资格或权益列表格式错误");var out=new ArrayList<Map<String,Object>>();for(Object value:entries){if(!(value instanceof Map<?,?>))throw CrmService.invalid("会员资格或权益列表格式错误");out.add((Map<String,Object>)value);}return out;}
    private static LocalDate date(Map<String,Object> data,String key){String value=CrmService.text(data,key,10,false);try{return value.isEmpty()?null:LocalDate.parse(value);}catch(Exception e){throw CrmService.invalid("日期格式错误");}}
    private static Long optional(Map<String,Object> data,String key){return data.get(key)==null?null:id(data,key);}
    private void owned(Map<String,Object> row,long customer){access.require(id(row,"customer_id")==customer);}
    private void enabled(Map<String,Object> option,boolean retained){if(!retained&&((Number)option.get("enabled")).intValue()!=1)throw CrmService.invalid("该会员资格或权益已停用，请重新选择");}
    List<Long> apply(long actor,long customer,Object raw){var saved=new ArrayList<Long>();access.require(access.customer(actor,customer,true));var seen=new HashSet<Long>();var seenEntitlements=new HashSet<Long>();
        for(var selection:list(raw)){
            fields(selection,"id","revision","option_id","starts_on","ends_on","entitlements");
            Long recordId=optional(selection,"id"),optionId=optional(selection,"option_id");Map<String,Object> old=recordId==null?null:row("crm_memberships",recordId);
            if(old!=null){owned(old,customer);if(!seen.add(recordId))throw CrmService.invalid("会员资格重复");}
            if(old==null&&optionId==null)throw CrmService.invalid("请选择会员资格");
            Map<String,Object> option=optionId==null?null:row("crm_membership_options",optionId);
            boolean same=old!=null&&(Objects.equals(optional(old,"option_id"),optionId)||(old.get("option_id")==null&&option!=null&&Objects.equals(old.get("system_name"),option.get("system_name"))&&Objects.equals(old.get("name"),option.get("name"))));
            if(optionId==null&&!same)throw CrmService.invalid("请选择会员资格");if(option!=null)enabled(option,same);
            if(old!=null&&!same&&db.queryForObject("SELECT COUNT(*) FROM crm_services WHERE membership_id=?",Integer.class,recordId)>0)throw CrmService.invalid("该资格已有关联服务，请保留历史资格并新增所需资格");
            LocalDate start=date(selection,"starts_on"),end=date(selection,"ends_on");if(start!=null&&end!=null&&start.isAfter(end))throw CrmService.invalid("结束日期不能早于开始日期");
            var v=values("customer_id",customer,"option_id",optionId,"system_name",old!=null&&same?old.get("system_name"):option.get("system_name"),"name",old!=null&&same?old.get("name"):option.get("name"),"notes",old!=null&&same?old.get("notes"):option.get("notes"),"starts_on",start,"ends_on",end);
            if(recordId==null)recordId=insert("crm_memberships",v);else update("crm_memberships",recordId,selection,v);
            // Old clients may still send a subset; validate it, but never use it to trim the bundle.
            for(var right:list(selection.getOrDefault("entitlements",List.of()))){
                fields(right,"id","revision","option_id");Long rightId=optional(right,"id"),rightOption=optional(right,"option_id");Map<String,Object> previous=null;
                if(rightId!=null){previous=row("crm_entitlements",rightId);owned(previous,customer);access.require(id(previous,"membership_id")==recordId);if(!seenEntitlements.add(rightId))throw CrmService.invalid("权益重复");if(revision(right)!=((Number)previous.get("revision")).longValue())throw new BusinessException(ErrorCode.CONFLICT,"资料已变更，请刷新后重新修改");}
                if(rightOption!=null){var configured=row("crm_entitlement_options",rightOption);boolean retained=previous!=null&&Objects.equals(optional(previous,"option_id"),rightOption);enabled(configured,retained);
                    if(optionId==null||id(configured,"membership_option_id")!=optionId){if(same||!retained)throw CrmService.invalid("权益与会员资格不匹配");}
                }
            }
            if(old!=null&&!same)db.update("UPDATE crm_entitlements SET archived=1,revision=revision+1 WHERE membership_id=? AND archived=0",recordId);
            complete(recordId);saved.add(recordId);

        }return saved;
    }
    CrmMembershipBundles.Result complete(long membership){return db.execute((org.springframework.jdbc.core.ConnectionCallback<CrmMembershipBundles.Result>)connection->new CrmMembershipBundles(connection).complete(membership));}
    CrmMembershipBundles.Result completeAll(){return db.execute((org.springframework.jdbc.core.ConnectionCallback<CrmMembershipBundles.Result>)connection->new CrmMembershipBundles(connection).completeAll());}
}

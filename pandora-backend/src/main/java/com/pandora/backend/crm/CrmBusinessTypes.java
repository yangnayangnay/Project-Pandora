package com.pandora.backend.crm;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;

/** Stable type identities shared by calendar, form and history. No destructive delete operation. */
final class CrmBusinessTypes {
    private final JdbcTemplate db;private final CrmAccess access;
    CrmBusinessTypes(JdbcTemplate db,CrmAccess access){this.db=db;this.access=access;}
    List<Map<String,Object>> list(long actor){access.role(actor);return db.queryForList("SELECT id,name,color_index,sort_order,enabled,revision FROM crm_business_types ORDER BY sort_order,id");}
    long resolve(String name,Long business){var rows=db.queryForList("SELECT id,enabled FROM crm_business_types WHERE name=?",name);if(rows.isEmpty())throw CrmService.invalid("业务类型错误");if(((Number)rows.get(0).get("enabled")).intValue()==0&&(business==null||db.queryForObject("SELECT COUNT(*) FROM crm_businesses WHERE id=? AND kind=?",Integer.class,business,name)==0))throw CrmService.invalid("该业务类型已停用，请选择启用类型");return ((Number)rows.get(0).get("id")).longValue();}
    void save(long actor,Long id,Map<String,Object> data){access.admin(actor);if(!Set.of("name","color_index","sort_order","enabled","revision").containsAll(data.keySet()))throw CrmService.invalid("不支持的类型字段");String name=CrmService.text(data,"name",40,true);int color=integer(data.get("color_index"),0,7),order=integer(data.getOrDefault("sort_order",0),0,9999),enabled=integer(data.getOrDefault("enabled",1),0,1);
        if(db.queryForObject("SELECT COUNT(*) FROM crm_business_types WHERE name=? AND id<>?",Integer.class,name,id==null?-1:id)>0)throw CrmService.invalid("业务类型名称重复");
        if(id==null)db.update("INSERT INTO crm_business_types(name,color_index,sort_order,enabled) VALUES(?,?,?,?)",name,color,order,enabled);
        else{var old=db.queryForList("SELECT name FROM crm_business_types WHERE id=? FOR UPDATE",String.class,id);if(old.isEmpty())throw CrmService.invalid("业务类型不存在");long revision=data.containsKey("revision")?new java.math.BigDecimal(data.get("revision").toString()).longValueExact():-1;if(db.update("UPDATE crm_business_types SET name=?,color_index=?,sort_order=?,enabled=?,revision=revision+1 WHERE id=? AND revision=?",name,color,order,enabled,id,revision)!=1)throw new com.pandora.backend.common.BusinessException(com.pandora.backend.common.ErrorCode.CONFLICT,"类型已变更，请刷新");if(!name.equals(old.get(0)))db.update("UPDATE crm_businesses SET kind=?,revision=revision+1 WHERE kind_id=?",name,id);}
        new com.pandora.backend.audit.AuditService(db).record(actor,"crmTypeSave","CRM_TYPE",id,"业务类型配置变更","CRM_CHANGE","调整业务类型、排序、颜色或启用状态");
    }
    private int integer(Object raw,int min,int max){try{int value=new java.math.BigDecimal(raw.toString()).intValueExact();if(value<min||value>max)throw new IllegalArgumentException();return value;}catch(Exception error){throw CrmService.invalid("业务类型配置格式错误");}}
}

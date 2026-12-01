package com.example.project_pandora.ui.crm;
import java.util.*;

/** Canonical task API keys survive CRM's lowercase response/state normalization. */
public final class CrmPreparedTasks {
    private CrmPreparedTasks(){}
    public static List<Map<String,Object>> payload(Object raw){var out=new ArrayList<Map<String,Object>>();if(!(raw instanceof List<?>))return out;for(Object entry:(List<?>)raw)if(entry instanceof Map<?,?>){var row=(Map<?,?>)entry;var task=new LinkedHashMap<String,Object>();for(String key:List.of("name","content","assigneeIds","isUrgent","startTime","endTime","progressNote","tagIds","businessIds"))for(var field:row.entrySet())if(key.equalsIgnoreCase(field.getKey().toString())){task.put(key,field.getValue());break;}out.add(task);}return out;}
}

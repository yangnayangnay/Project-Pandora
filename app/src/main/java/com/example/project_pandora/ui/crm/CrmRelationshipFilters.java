package com.example.project_pandora.ui.crm;

import android.content.Context;
import android.view.View;
import android.widget.*;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.example.project_pandora.R;
import com.example.project_pandora.ui.widget.SpacedActionRow;
import java.util.*;
import java.util.function.*;

/** One relationship filter implementation used by the list and its business-selection mode. */
final class CrmRelationshipFilters extends LinearLayout {
    private final Map<String,Long> selected=new LinkedHashMap<>();
    private final Map<String,String> labels=new HashMap<>();
    private final Map<String,MaterialButton> buttons=new LinkedHashMap<>();
    private final CrmScreen screen;
    private final Runnable changed;
    private String currentKind;
    CrmRelationshipFilters(CrmScreen screen,Runnable changed){super(screen);this.screen=screen;this.changed=changed;SpacedActionRow actions=new SpacedActionRow(screen);addView(actions,new LinearLayout.LayoutParams(-1,-2));
        for(String key:List.of("owner","participant","customer","task")){MaterialButton button=screen.secondary(R.string.crm_filter,()->choose(key));buttons.put(key,button);actions.addView(button);}
        refresh("customers");for(String key:buttons.keySet())screen.observeSelection("crm_relation_"+key,data->{long[] ids=data.getLongArrayExtra("selectedIds");var names=data.getStringArrayListExtra("selectedNames");if(ids==null)return;if(ids.length==0){selected.remove(key);labels.remove(key);}else{selected.put(key,ids[0]);labels.put(key,names!=null&&!names.isEmpty()?names.get(0):title(key));}changed.run();});
    }
    private String title(String key){return getContext().getString(key.equals("owner")?("customers".equals(currentKind)?R.string.crm_customer_responsible:R.string.crm_owner):key.equals("participant")?R.string.crm_participants:key.equals("customer")?R.string.crm_link_customers:R.string.crm_link_tasks);}
    void refresh(String kind) {
        currentKind=kind;
        boolean details="businessDetail".equals(kind);
        setVisibility(details||"customers".equals(kind)||"businesses".equals(kind)?VISIBLE:GONE);
        for(var item:buttons.entrySet()){
            String key=item.getKey();
            boolean hidden="customers".equals(kind)&&!"owner".equals(key)
                    || details&&("owner".equals(key)||"participant".equals(key));
            item.getValue().setVisibility(hidden?GONE:VISIBLE);
            item.getValue().setText(labels.getOrDefault(key,title(key)));
        }
    }
    void clear(){selected.clear();labels.clear();}
    void save(android.os.Bundle state){selected.forEach((key,value)->{state.putLong("relation_"+key,value);state.putString("relation_label_"+key,labels.get(key));});}
    void restore(android.os.Bundle state){for(String key:List.of("owner","participant","customer","task"))if(state.containsKey("relation_"+key)){selected.put(key,state.getLong("relation_"+key));String label=state.getString("relation_label_"+key);if(label!=null)labels.put(key,label);}}
    int count(){return selected.size();}
    Long selected(String key){return selected.get(key);}
    String parameters(){StringBuilder result=new StringBuilder();selected.forEach((k,v)->result.append('&').append(k).append('=').append(v));return result.toString();}
    private void choose(String key){
        if (key.equals("owner") && "customers".equals(currentKind)) {
            screen.call(screen.api.get("crm/customers"), raw -> {
                if (!"customers".equals(currentKind)) return;
                var responsible = new LinkedHashMap<Long,Map<String,Object>>();
                for (var customer : CrmData.rows(raw)) {
                    var people = CrmData.rows(customer.get("responsible_people"));
                    if (people.isEmpty()) {
                        long id = CrmData.id(customer.get("owner_id"));
                        if (id > 0) responsible.putIfAbsent(id, Map.of("id",id,"name",CrmData.text(customer.get("owner_name"))));
                    }
                    for (var person : people) responsible.putIfAbsent(CrmData.id(person.get("id")), person);
                }
                launchPicker(key, responsible.values().stream().filter(person -> CrmData.id(person.get("id")) > 0).collect(java.util.stream.Collectors.toList()));
            });
            return;
        }
        launchPicker(key,null);
    }

    private void launchPicker(String key,List<Map<String,Object>> scopedPeople){
        android.content.Intent intent;
        if(key.equals("owner")||key.equals("participant"))intent=new android.content.Intent(screen,com.example.project_pandora.ui.task.TaskAssigneesActivity.class).putExtra("crm",true).putExtra("singleSelect",true).putExtra("allowEmpty",true).putExtra("selectionTitle",screen.getString(R.string.crm_choose,title(key)));
        else if(key.equals("customer"))intent=new android.content.Intent(screen,CrmActivity.class).putExtra("selectCustomers",true).putExtra("singleSelect",true);
        else intent=new android.content.Intent(screen,CrmTaskPickerActivity.class).putExtra("singleSelect",true);
        if(scopedPeople!=null)intent.putExtra("scopedPeople",new com.google.gson.Gson().toJson(scopedPeople));
        long[] ids=selected.containsKey(key)?new long[]{selected.get(key)}:new long[0];intent.putExtra("selectedIds",ids);screen.pick("crm_relation_"+key,intent);
    }
}

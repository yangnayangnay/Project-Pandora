package com.example.project_pandora.ui.crm;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import com.example.project_pandora.R;
import com.example.project_pandora.ui.widget.SpacedActionRow;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.*;
import static com.example.project_pandora.ui.crm.CrmData.*;

final class CrmArchiveFilters {
    private final CrmScreen screen;
    private final CrmArchive filter=new CrmArchive();
    private final Runnable changed,refresh;
    private final HorizontalScrollView tabs;
    private final SpacedActionRow options;
    private final MaterialButton tags,manage,staff;
    private final TextView reminder;
    private List<Map<String,Object>> catalog=List.of(),source=List.of();
    private boolean ready;

    CrmArchiveFilters(CrmScreen screen,LinearLayout panel,Bundle state,Runnable changed,Runnable refresh){
        this.screen=screen;this.changed=changed;this.refresh=refresh;
        if(state!=null){
            filter.mode=state.getInt("archive.mode");filter.staff=state.getLong("archive.staff");
            filter.tag=state.getLong("archive.tag");filter.quietDays=state.getInt("archive.quiet",30);
            filter.expiryDays=state.getInt("archive.expiry",30);
        }
        tabs=new HorizontalScrollView(screen);
        tabs.setHorizontalScrollBarEnabled(false);
        screen.controls.addView(tabs,screen.controls.indexOfChild(panel),new LinearLayout.LayoutParams(-1,-2));
        reminder=new TextView(screen);
        reminder.setTextAppearance(R.style.TextAppearance_Pandora_BodySmall);
        reminder.setTextColor(androidx.core.content.ContextCompat.getColor(screen,R.color.color_text_secondary));
        reminder.setPadding(0,screen.dp(4),0,0);
        screen.controls.addView(reminder,screen.controls.indexOfChild(panel));
        options=new SpacedActionRow(screen);panel.addView(options);
        tags=screen.secondary(R.string.cf_alltags,this::chooseTag);
        staff=screen.secondary(R.string.cf_staff,this::chooseStaff);
        manage=screen.secondary(R.string.cf_manage_tags,this::manageTags);
        options.addView(tags);options.addView(staff);options.addView(screen.secondary(R.string.cf_range,this::ranges));options.addView(manage);
        bind(Map.of());
    }

    void bind(Map<String,Object> meta){
        ready=meta.containsKey("follow_channels");
        filter.actor=id(meta.get("actor_id"));
        catalog=rows(meta.get("customer_tags"));
        tabs.setVisibility(ready?View.VISIBLE:View.GONE);
        options.setVisibility(ready?View.VISIBLE:View.GONE);
        manage.setVisibility(yes(meta.get("can_grant"))?View.VISIBLE:View.GONE);
        reminder.setVisibility(View.GONE);source=List.of();
        if(ready)showTabs();
    }
    void save(Bundle state){
        state.putInt("archive.mode",filter.mode);state.putLong("archive.tag",filter.tag);
        state.putLong("archive.staff",filter.staff);state.putInt("archive.quiet",filter.quietDays);
        state.putInt("archive.expiry",filter.expiryDays);
    }
    int count(){return (filter.mode>0?1:0)+(filter.staff>0?1:0)+(filter.tag>0?1:0);}
    void reset(){
        filter.mode=0;filter.tag=0;filter.staff=0;filter.expiryDays=filter.quietDays=30;
        if(ready)showTabs();
    }
    private void showTabs(){
        var strip=new LinearLayout(screen);
        tabs.removeAllViews();tabs.addView(strip);
        for(int i=0;i<CrmArchive.MODES.length;i++){
            int index=i,label=CrmArchive.MODES[i];
            Runnable select=()->{filter.mode=index;showTabs();changed.run();};
            var button=i==filter.mode?screen.button(label,select):screen.secondary(label,select);
            button.setSelected(i==filter.mode);
            add(strip,button);
            if(i==3)add(strip,screen.textAction(R.string.cf_statistics,this::stats));
            if(i==filter.mode)tabs.post(()->tabs.scrollTo(index==0?0:button.getLeft()-screen.dp(12),0));
        }
        tags.setText(catalog.stream().filter(t->id(t.get("id"))==filter.tag).map(CrmData::name)
                .findFirst().orElse(screen.getString(R.string.cf_alltags)));
    }
    private void add(LinearLayout strip,View item){
        var params=new LinearLayout.LayoutParams(-2,-2);params.setMarginEnd(screen.dp(8));strip.addView(item,params);
    }
    List<Map<String,Object>> apply(List<Map<String,Object>> all){
        if(!ready)return all;
        source=all;
        var now=CrmArchive.now();
        var result=new ArrayList<Map<String,Object>>();
        int today=0,late=0;
        String display=screen.getString(filter.staff==0?R.string.cf_staff:R.string.crm_stale_filter);
        for(var row:all){
            if(filter.staff>0)for(var person:rows(row.get("follow_summary")))
                if(id(person.get("author_id"))==filter.staff)display=text(person.get("author_name"));
            if(!filter.base(row))continue;
            if(filter.matches(row,2,now))today++;
            if(filter.matches(row,3,now))late++;
            if(filter.matches(row,filter.mode,now)){
                row.put("_expiry_days",filter.expiryDays);
                result.add(row);
            }
        }
        staff.setText(display);
        reminder.setVisibility(today+late==0?View.GONE:View.VISIBLE);
        reminder.setText(screen.getString(R.string.cf_remind,today,late));
        return result;
    }
    private void stats(){
        var now=CrmArchive.now();
        int total=0,records=0;
        var counts=new int[CrmArchive.MODES.length];
        for(var row:source)if(filter.base(row)){
            total++;
            for(var f:rows(row.get("follow_summary")))if(filter.staff==0||id(f.get("author_id"))==filter.staff)
                records+=id(f.get("follow_count"));
            for(int i=0;i<counts.length;i++)if(filter.matches(row,i,now))counts[i]++;
        }
        var labels=new String[counts.length+1];
        for(int i=0;i<counts.length;i++)labels[i]=screen.getString(R.string.cf_stat_count,screen.getString(CrmArchive.MODES[i]),counts[i]);
        labels[counts.length]=screen.getString(R.string.cf_staff);
        new MaterialAlertDialogBuilder(screen).setTitle(screen.getString(R.string.cf_totals,total,records))
                .setItems(labels,(dialog,i)->{if(i==counts.length)chooseStaff();else{filter.mode=i;showTabs();changed.run();}})
                .setNeutralButton(R.string.cf_stat_help,(d,w)->new MaterialAlertDialogBuilder(screen)
                        .setMessage(R.string.cf_stat_note).setPositiveButton(R.string.crm_confirm,null).show())
                .setNegativeButton(R.string.crm_cancel,null).show();
    }
    private void chooseStaff(){
        var names=new LinkedHashMap<Long,String>();var totals=new HashMap<Long,Long>();
        for(var row:source)for(var f:rows(row.get("follow_summary"))){
            long person=id(f.get("author_id"));names.put(person,text(f.get("author_name")));
            totals.merge(person,id(f.get("follow_count")),Long::sum);
        }
        var ids=new ArrayList<>(names.keySet());
        var labels=new ArrayList<String>();labels.add(screen.getString(R.string.cf_all_staff));
        for(long person:ids)labels.add(screen.getString(R.string.cf_stat_staff,names.get(person),totals.get(person)));
        new MaterialAlertDialogBuilder(screen).setTitle(R.string.cf_staff).setItems(labels.toArray(new String[0]),
                (dialog,i)->{filter.staff=i==0?0:ids.get(i-1);filter.mode=0;showTabs();changed.run();}).show();
    }
    private void chooseTag(){
        var labels=new ArrayList<String>();labels.add(screen.getString(R.string.cf_alltags));
        for(var tag:catalog)labels.add(name(tag));
        new MaterialAlertDialogBuilder(screen).setTitle(R.string.cf_tags).setItems(labels.toArray(new String[0]),
                (dialog,i)->{filter.tag=i==0?0:id(catalog.get(i-1).get("id"));showTabs();changed.run();}).show();
    }
    private void manageTags(){
        var labels=new ArrayList<String>();
        for(var tag:catalog)labels.add(screen.getString(R.string.cf_tag_toggle,name(tag),
                screen.getString(yes(tag.get("enabled"))?R.string.cf_enabled:R.string.cf_disabled)));
        new MaterialAlertDialogBuilder(screen).setTitle(R.string.cf_manage_tags)
                .setItems(labels.toArray(new String[0]),(d,i)->{
                    var tag=catalog.get(i);boolean enabled=yes(tag.get("enabled"));
                    new MaterialAlertDialogBuilder(screen).setTitle(name(tag)).setNegativeButton(R.string.crm_cancel,null)
                            .setPositiveButton(enabled?R.string.cf_disable:R.string.cf_enable,(dlg,w)->
                                    saveTag(Map.of("id",tag.get("id"),"enabled",!enabled))).show();
                }).setPositiveButton(R.string.crm_add,(d,w)->{
                    var name=new EditText(screen);name.setHint(R.string.cf_tag_hint);name.setSingleLine();
                    name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
                    new MaterialAlertDialogBuilder(screen).setTitle(R.string.cf_tags).setView(name)
                            .setPositiveButton(R.string.crm_save,(dlg,i)->saveTag(Map.of("name",name.getText().toString().trim())))
                            .setNegativeButton(R.string.crm_cancel,null).show();
                }).setNegativeButton(R.string.crm_cancel,null).show();
    }
    private void saveTag(Map<String,Object> payload){screen.call(screen.api.create("crm/customer-tags",payload),r->refresh.run());}
    private void ranges(){
        var box=new LinearLayout(screen);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(screen.dp(20),0,screen.dp(20),0);
        EditText expiry=days(box,R.string.cf_due_window,filter.expiryDays),quiet=days(box,R.string.cf_quiet_window,filter.quietDays);
        var dialog=new MaterialAlertDialogBuilder(screen).setTitle(R.string.cf_range).setView(box)
                .setPositiveButton(R.string.crm_confirm,null).setNegativeButton(R.string.crm_cancel,null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            int a=(int)id(expiry.getText().toString()),b=(int)id(quiet.getText().toString());
            if(a<1||a>3650||b<1||b>3650){(a<1||a>3650?expiry:quiet).setError(screen.getString(R.string.cf_day_error));return;}
            filter.expiryDays=a;filter.quietDays=b;dialog.dismiss();changed.run();
        });
    }
    private EditText days(LinearLayout box,int title,int value){
        var label=new TextView(screen);label.setText(title);box.addView(label);
        var input=new EditText(screen);input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
        input.setText(Integer.toString(value));box.addView(input);return input;
    }
}

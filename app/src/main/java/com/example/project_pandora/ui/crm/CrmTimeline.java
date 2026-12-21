package com.example.project_pandora.ui.crm;

import android.os.Bundle;
import android.widget.LinearLayout;
import com.example.project_pandora.R;
import com.example.project_pandora.ui.widget.QuickDatePickerDialog;
import com.example.project_pandora.ui.widget.SpacedActionRow;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.*;
import java.util.function.Consumer;
import static com.example.project_pandora.ui.crm.CrmData.*;

final class CrmTimeline {
    private final CrmScreen screen;
    private final List<Map<String,Object>> rows;
    private final Consumer<Map<String,Object>> complete;
    private final Consumer<Map<String,Object>> edit,download;
    private final Consumer<Map<String,Object>> remove;
    private final LinearLayout list;
    private long author;
    private String channel="",date="";

    CrmTimeline(CrmScreen screen,Map<String,Object> customer,Bundle state,Consumer<Map<String,Object>> complete,
                Consumer<Map<String,Object>> edit,Consumer<Map<String,Object>> remove,Consumer<Map<String,Object>> download){
        this.screen=screen;this.complete=complete;this.edit=edit;this.remove=remove;this.download=download;
        rows=rows(customer.get("followups"));
        list=new LinearLayout(screen);list.setOrientation(LinearLayout.VERTICAL);
        if(state!=null){
            author=state.getLong("author");channel=state.getString("channel","");date=state.getString("date","");
        }
    }
    Bundle state(){
        var state=new Bundle();state.putLong("author",author);state.putString("channel",channel);state.putString("date",date);
        return state;
    }
    void show(){
        if(rows.isEmpty()){screen.text(screen.getString(R.string.cf_empty),false);return;}
        screen.body.addView(list,new LinearLayout.LayoutParams(-1,-2));
        render();
    }
    private void render(){
        list.removeAllViews();
        var controls=new SpacedActionRow(screen);
        var people=new LinkedHashMap<Long,String>();var methods=new LinkedHashSet<String>();
        for(var f:rows){
            people.put(id(f.get("author_id")),text(f.get("author_name")));methods.add(text(f.get("channel")));
        }
        var names=new ArrayList<>(people.values());
        var ids=new ArrayList<>(people.keySet());
        names.add(0,screen.getString(R.string.cf_all_staff));
        var staff=screen.secondary(R.string.cf_all_staff,()->{});
        staff.setOnClickListener(v->choose(staff,names,i->{author=i==0?0:ids.get(i-1);render();}));
        if(author!=0)staff.setText(people.getOrDefault(author,screen.getString(R.string.crm_stale_filter)));
        controls.addView(staff);
        var channels=new ArrayList<>(methods);channels.add(0,screen.getString(R.string.cf_all_channels));
        var method=screen.secondary(R.string.cf_all_channels,()->{});
        method.setOnClickListener(v->choose(method,channels,i->{channel=i==0?"":channels.get(i);render();}));
        if(!channel.isEmpty())method.setText(channel);
        controls.addView(method);
        var day=screen.secondary(R.string.cf_all_days,()->{
            var picker=QuickDatePickerDialog.create(screen,Calendar.getInstance(),value->{
                date=java.time.LocalDate.of(value.get(Calendar.YEAR),value.get(Calendar.MONTH)+1,value.get(Calendar.DAY_OF_MONTH)).toString();
                render();
            });
            picker.setButton(-3,screen.getString(R.string.cf_all_days),(d,w)->{date="";render();});
            picker.show();
        });
        if(!date.isEmpty())day.setText(date);
        controls.addView(day);
        controls.setPadding(0,0,0,screen.dp(8));list.addView(controls);
        for(var f:rows){
            if(author>0&&author!=id(f.get("author_id"))||!channel.isEmpty()&&!channel.equals(f.get("channel"))
                    ||!text(f.get("occurred_at")).startsWith(date))continue;
            record(f);
        }
        if(list.getChildCount()==1)CrmProfileCards.fields(list,screen.getString(R.string.cf_no_matches),Map.of(),null);
    }
    private void choose(android.view.View anchor,List<String> items,Consumer<Integer> action){
        var popup=new androidx.appcompat.widget.PopupMenu(screen,anchor);
        for(int i=0;i<items.size();i++)popup.getMenu().add(0,i,i,items.get(i));
        popup.setOnMenuItemClickListener(item->{action.accept(item.getItemId());return true;});
        popup.show();
    }
    void focus(long recordId){
        author=0;channel="";date="";
        render();
        var card=list.findViewWithTag("follow/"+recordId);
        if(card==null)return;
        var scroll=(android.widget.ScrollView)screen.findViewById(R.id.crmPageScroll);
        androidx.core.view.OneShotPreDrawListener.add(card,()->{
            if(!card.isAttachedToWindow())return;
            var bounds=new android.graphics.Rect();
            card.getDrawingRect(bounds);
            scroll.offsetDescendantRectToMyCoords(card,bounds);
            scroll.smoothScrollTo(0,bounds.top);
        });
    }
    private String reminder(Map<String,Object> record){
        return screen.getString(R.string.cf_next_plan,CrmArchive.reminderDate(record.get("next_at")),
                text(record.get("next_action"))).trim();
    }
    private Map<String,String> fields(Map<String,Object> f){
        var values=new LinkedHashMap<String,String>();
        CrmProfileCards.put(values,screen,R.string.cf_contact,text(f.get("contact_name")));
        CrmProfileCards.put(values,screen,R.string.cf_outcome,text(f.get("outcome")));
        if(f.get("next_at")!=null&&!CrmArchive.canComplete(f))
            values.put(screen.getString(f.get("done_at")==null?R.string.cf_next:R.string.cf_original_plan),reminder(f));
        if(f.get("next_at")==null)CrmProfileCards.put(values,screen,R.string.cf_action,text(f.get("next_action")));
        if(f.get("done_at")!=null)values.put(screen.getString(R.string.cf_finished),CrmArchive.display(f.get("done_at")));
        if(id(f.get("revision"))>0)values.put(screen.getString(R.string.cf_updated),CrmArchive.display(f.get("updated_at")));
        return values;
    }
    private void record(Map<String,Object> f){
        boolean callback=yes(f.get("is_callback"))||id(f.get("plan_id"))>0;
        String title=screen.getString(R.string.cf_record_title,
                screen.getString(callback?R.string.cf_callback_record:R.string.cf_follow),
                screen.getString(R.string.cf_by_person,f.get("author_name"),f.get("channel")));
        String time=CrmArchive.display(f.get("occurred_at"));
        CrmArchiveViews.entry(list,time,text(f.get("content")),screen.getString(R.string.ca_meta,time,title),
                fields(f),null).setTag("follow/"+id(f.get("id")));
        if(CrmArchive.canComplete(f)){
            var row=new com.example.project_pandora.ui.widget.SectionActionRow(screen);
            var label=new android.widget.TextView(screen);
            label.setTextAppearance(R.style.TextAppearance_Pandora_RecordMeta);
            label.setTextColor(androidx.core.content.ContextCompat.getColor(screen,R.color.color_text_secondary));
            label.setText(screen.getString(R.string.ca_pending)+"　"+reminder(f));
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.addView(label,new LinearLayout.LayoutParams(-2,-2));
            row.addView(screen.secondary(R.string.cf_finish,()->complete.accept(f)),new LinearLayout.LayoutParams(-2,-2));
            list.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
        for(var file:rows(f.get("attachments")))CrmRecordCards.add(screen,list,
                screen.getString(R.string.crm_download)+"  "+name(file),()->download.accept(file));
        var actions=new SpacedActionRow(screen);
        if(yes(f.get("can_edit")))actions.addView(screen.textAction(R.string.cf_edit,()->edit.accept(f)));
        if(yes(f.get("can_delete"))){
            var delete=screen.textAction(R.string.ca_remove,()->remove.accept(f));
            delete.setTextColor(androidx.core.content.ContextCompat.getColor(screen,R.color.color_error));
            actions.addView(delete);
        }
        if(actions.getChildCount()>0){actions.setPadding(0,0,0,screen.dp(12));CrmArchiveViews.endActions(list,actions);}
        CrmArchiveViews.divider(list,false);
    }
}

package com.example.project_pandora.ui.crm;

import android.content.Intent;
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
    private final String base;
    private final List<Map<String,Object>> rows;
    private final Runnable reload;
    private final Consumer<Map<String,Object>> edit,download;
    private final Consumer<Long> upload;
    private final LinearLayout list;
    private long author;
    private String channel="",date="";

    CrmTimeline(CrmScreen screen,Map<String,Object> customer,Bundle state,Runnable reload,
                Consumer<Map<String,Object>> edit,Consumer<Long> upload,Consumer<Map<String,Object>> download){
        this.screen=screen;this.reload=reload;this.edit=edit;this.upload=upload;this.download=download;
        base="crm/customers/"+id(customer.get("id"))+"/followups/";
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
        screen.section(R.string.cf_follow);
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
        var staff=screen.secondary(R.string.cf_all_staff,()->choose(names,i->{author=i==0?0:ids.get(i-1);render();}));
        if(author!=0)staff.setText(people.getOrDefault(author,screen.getString(R.string.crm_stale_filter)));
        controls.addView(staff);
        var channels=new ArrayList<>(methods);channels.add(0,screen.getString(R.string.cf_all_channels));
        var method=screen.secondary(R.string.cf_all_channels,()->choose(channels,i->{channel=i==0?"":channels.get(i);render();}));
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
    private void choose(List<String> items,Consumer<Integer> action){
        new MaterialAlertDialogBuilder(screen).setItems(items.toArray(new String[0]),(d,i)->action.accept(i)).show();
    }
    void focus(Map<String,Object> plan){
        author=0;channel="";date="";
        render();
        var card=list.findViewWithTag("follow/"+id(plan.get("id")));
        if(card==null)return;
        var scroll=(android.widget.ScrollView)screen.findViewById(R.id.crmPageScroll);
        card.post(()->{
            if(!card.isAttachedToWindow())return;
            var bounds=new android.graphics.Rect();
            card.getDrawingRect(bounds);
            scroll.offsetDescendantRectToMyCoords(card,bounds);
            scroll.smoothScrollTo(0,bounds.top);
        });
    }
    private Map<String,String> fields(Map<String,Object> f){
        var values=new LinkedHashMap<String,String>();
        values.put(screen.getString(R.string.cf_when),CrmArchive.display(f.get("occurred_at")));
        CrmProfileCards.put(values,screen,R.string.cf_contact,text(f.get("contact_name")));
        values.put(screen.getString(R.string.cf_body),text(f.get("content")));
        CrmProfileCards.put(values,screen,R.string.cf_outcome,text(f.get("outcome")));
        if(f.get("next_at")!=null)values.put(screen.getString(R.string.cf_next),
                screen.getString(R.string.cf_next_plan,CrmArchive.display(f.get("next_at")),text(f.get("next_action"))));
        if(f.get("done_at")!=null)values.put(screen.getString(R.string.cf_finished),CrmArchive.display(f.get("done_at")));
        if(id(f.get("revision"))>0)values.put(screen.getString(R.string.cf_updated),CrmArchive.display(f.get("updated_at")));
        if("PENDING".equals(f.get("approval_status"))||"REJECTED".equals(f.get("approval_status")))
            values.put(screen.getString(R.string.crm_link_tasks),screen.getString("PENDING".equals(f.get("approval_status"))?R.string.cf_pending:R.string.cf_rejected));
        return values;
    }
    private void record(Map<String,Object> f){
        long id=id(f.get("id"));
        CrmProfileCards.fields(list,screen.getString(R.string.cf_by_person,f.get("author_name"),f.get("channel")),fields(f),null)
                .setTag("follow/"+id);
        if(f.get("task_id")!=null)CrmRecordCards.add(screen,list,screen.getString(R.string.cf_linked,f.get("task_name")),
                ()->screen.startActivity(new Intent(screen,com.example.project_pandora.ui.task.TaskDetailActivity.class)
                        .putExtra("taskId",id(f.get("task_id")))));
        for(var file:rows(f.get("attachments")))CrmRecordCards.add(screen,list,
                screen.getString(R.string.crm_download)+"  "+name(file),()->download.accept(file));
        var actions=new SpacedActionRow(screen);
        if(yes(f.get("can_edit"))){
            actions.addView(screen.textAction(R.string.cf_edit,()->edit.accept(f)));
            if(f.get("next_at")!=null)actions.addView(screen.secondary(R.string.cf_finish,()->
                    new MaterialAlertDialogBuilder(screen).setMessage(screen.getString(R.string.cf_complete_prompt,f.get("next_action")))
                            .setNegativeButton(R.string.crm_cancel,null).setPositiveButton(R.string.crm_confirm,(d,w)->
                                    screen.call(screen.api.update(base+id+"/complete",Map.of("revision",f.get("revision"))),v->reload.run())).show()));
        }
        if(yes(f.get("can_upload")))actions.addView(screen.textAction(R.string.cf_attach,()->upload.accept(id)));
        if(id(f.get("revision"))>0)actions.addView(screen.textAction(R.string.cf_history,()->
                screen.call(screen.api.get(base+id+"/history"),raw->{
                    var history=new StringBuilder();
                    for(var old:rows(raw)){
                        history.append(screen.getString(R.string.cf_version,id(old.get("revision"))+1))
                                .append("  ").append(old.get("channel")).append("\n");
                        fields(old).forEach((key,v)->history.append(key).append("　").append(v).append("\n"));
                        history.append("\n");
                    }
                    new MaterialAlertDialogBuilder(screen).setTitle(R.string.cf_history).setMessage(history.toString().trim())
                            .setPositiveButton(R.string.crm_confirm,null).show();
                })));
        if(actions.getChildCount()>0){actions.setPadding(0,0,0,screen.dp(12));list.addView(actions);}
    }
}

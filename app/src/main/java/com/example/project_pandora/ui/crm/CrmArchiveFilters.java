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
    private final Runnable changed;
    private final CrmDropdown mode;
    final MaterialButton pendingAction;
    private final MaterialButton statistics;
    private final TextView reminder;
    private List<Map<String,Object>> source=List.of();
    private boolean ready;

    CrmArchiveFilters(CrmScreen screen,LinearLayout panel,Bundle state,MaterialButton reset,Runnable changed){
        this.screen=screen;this.changed=changed;
        if(state!=null){
            filter.mode=state.getInt("archive.mode");
        }
        if(filter.mode<0||filter.mode>=CrmArchive.MODES.length)filter.mode=0;
        pendingAction=screen.button(R.string.ca_pending_action,()->selectMode(pending()?0:CrmArchive.PENDING));
        mode=new CrmDropdown(screen,R.string.crm_customer_scope);
        panel.addView(mode.layout,new LinearLayout.LayoutParams(-1,-2));
        reminder=new TextView(screen);
        reminder.setTextAppearance(R.style.TextAppearance_Pandora_BodySmall);
        reminder.setTextColor(androidx.core.content.ContextCompat.getColor(screen,R.color.color_text_secondary));
        reminder.setPadding(0,screen.dp(4),0,0);
        screen.controls.addView(reminder,screen.controls.indexOfChild(panel));
        statistics=screen.button(R.string.cf_statistics,this::stats);
        statistics.setIconResource(R.drawable.ic_crm_statistics);
        statistics.setIconSize(screen.dp(20));statistics.setIconPadding(screen.dp(8));
        statistics.setIconTint(statistics.getTextColors());
        var footer=new SpacedActionRow(screen);footer.setPadding(0,screen.dp(8),0,0);
        footer.addView(reset);footer.addView(statistics);panel.addView(footer,new LinearLayout.LayoutParams(-1,-2));
        bind(Map.of());
    }

    void bind(Map<String,Object> meta){
        ready=meta.containsKey("follow_channels");
        filter.actor=id(meta.get("actor_id"));
        mode.layout.setVisibility(ready?View.VISIBLE:View.GONE);
        pendingAction.setVisibility(ready?View.VISIBLE:View.GONE);
        reminder.setVisibility(View.GONE);source=List.of();
        if(ready)updateMode();
    }
    void save(Bundle state){
        state.putInt("archive.mode",filter.mode);
    }
    int count(){return filter.mode>0?1:0;}
    void reset(){
        filter.mode=0;filter.staff=0;filter.expiryDays=filter.quietDays=30;
        if(ready)updateMode();
    }
    boolean pending(){return ready&&filter.mode==CrmArchive.PENDING;}
    private void selectMode(int selected){
        filter.mode=selected;
        updateMode();
        changed.run();
    }
    private void updateMode(){
        pendingAction.setSelected(pending());
        pendingAction.setText(pending()?R.string.ca_pending_selected:R.string.ca_pending_action);
        var choices=new ArrayList<Map<String,Object>>();
        for(int index=0;index<CrmArchive.MODES.length;index++){
            if(index==CrmArchive.PENDING)continue;
            choices.add(Map.of("id",index,"name",screen.getString(CrmArchive.MODES[index])));
        }
        String value=pending()?"":screen.getString(CrmArchive.MODES[filter.mode]);
        mode.options(choices,value,selected->selectMode((int)id(selected.get("id"))));
    }
    List<Map<String,Object>> apply(List<Map<String,Object>> all){
        if(!ready)return all;
        source=all;
        var now=CrmArchive.now();
        var result=new ArrayList<Map<String,Object>>();
        int today=0,late=0;
        for(var row:all){
            if(!filter.base(row))continue;
            if(filter.matches(row,2,now))today++;
            if(filter.matches(row,3,now))late++;
            if(filter.matches(row,filter.mode,now)){
                row.put("_expiry_days",filter.expiryDays);
                result.add(row);
            }
        }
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
            for(var f:rows(row.get("follow_summary")))
                records+=id(f.get("follow_count"));
            for(int i=0;i<counts.length;i++)if(filter.matches(row,i,now))counts[i]++;
        }
        var builder=new MaterialAlertDialogBuilder(screen).setTitle(R.string.cf_statistics);
        builder.setView(new CrmStatisticsView(builder.getContext(),total,records,counts))
                .setNeutralButton(R.string.cf_stat_help,(d,w)->new MaterialAlertDialogBuilder(screen)
                        .setMessage(R.string.cf_stat_note).setPositiveButton(R.string.crm_confirm,null).show())
                .setPositiveButton(R.string.crm_statistics_close,null).show();
    }
}

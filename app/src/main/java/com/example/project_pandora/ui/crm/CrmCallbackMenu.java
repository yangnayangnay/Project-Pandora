package com.example.project_pandora.ui.crm;

import android.content.Intent;
import android.view.Gravity;
import android.widget.*;
import androidx.core.content.ContextCompat;
import com.example.project_pandora.R;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.Gson;
import java.util.*;
import static com.example.project_pandora.ui.crm.CrmData.*;

final class CrmCallbackMenu {
    private final CrmScreen screen;
    private final Map<String,Object> customer;
    private final Runnable reload;
    private final BottomSheetDialog sheet;
    private final LinearLayout panel;

    CrmCallbackMenu(CrmScreen screen,Map<String,Object> customer,Runnable reload){
        this.screen=screen;this.customer=customer;this.reload=reload;
        sheet=new BottomSheetDialog(screen);
        var scroll=new androidx.core.widget.NestedScrollView(screen);
        panel=new LinearLayout(screen);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(screen.dp(16),screen.dp(12),screen.dp(16),screen.dp(16));
        scroll.addView(panel);
        sheet.setContentView(scroll);
    }

    void show(long staff){
        var plans=CrmArchive.plans(customer,staff);
        if(plans.isEmpty()){
            Toast.makeText(screen,R.string.ca_empty,Toast.LENGTH_SHORT).show();
            reload.run();return;
        }
        if(plans.size()==1)actions(plans.get(0));
        else{
            heading(name(customer));
            for(var plan:plans)option(label(plan),()->actions(plan),false);
            cancel();
        }
        sheet.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        sheet.show();
    }

    private String label(Map<String,Object> plan){
        return screen.getString(R.string.ca_plan_label,CrmArchive.reminderDate(plan.get("next_at")),
                text(plan.get("author_name")),text(plan.get("next_action")));
    }
    private void heading(String value){
        var title=new TextView(screen);
        title.setTextAppearance(R.style.TextAppearance_Pandora_RecordMeta);
        title.setGravity(Gravity.CENTER);
        title.setText(value);
        title.setPadding(0,screen.dp(4),0,screen.dp(12));
        panel.addView(title,new LinearLayout.LayoutParams(-1,-2));
    }
    private void actions(Map<String,Object> plan){
        panel.removeAllViews();
        heading(label(plan));
        if(yes(plan.get("can_edit"))){
            option(screen.getString(R.string.ca_done),()->edit("callback",CrmForms.callbackDraft(plan)),false);
            option(screen.getString(R.string.ca_record),()->{
                sheet.dismiss();
                screen.startActivity(CrmEditActivity.completeAndRecord(screen,customer,plan));
            },false);
            option(screen.getString(R.string.crm_edit),()->edit("followups",plan),false);
            option(screen.getString(R.string.ca_remove),()->confirm(plan),true);
        }else{
            heading(screen.getString(R.string.ca_readonly));
            option(screen.getString(R.string.cf_follow),()->{
                sheet.dismiss();
                screen.startActivity(new Intent(screen,CrmDetailActivity.class).putExtra("kind","customers")
                        .putExtra("id",id(customer.get("id"))).putExtra("module","followups"));
            },false);
        }
        cancel();
    }
    private void cancel(){option(screen.getString(R.string.crm_cancel),sheet::dismiss,false);}
    private void option(String title,Runnable action,boolean destructive){
        CrmArchiveViews.divider(panel,false);
        var button=screen.textAction(R.string.crm_confirm,action);
        int split=title.indexOf('\n');
        if(title.equals(screen.getString(R.string.ca_record))&&split>0){
            var caption=new android.text.SpannableString(title);
            caption.setSpan(new android.text.style.RelativeSizeSpan(0.85f),split+1,title.length(),0);
            caption.setSpan(new android.text.style.ForegroundColorSpan(ContextCompat.getColor(screen,R.color.color_text_secondary)),
                    split+1,title.length(),0);
            button.setText(caption);
        }else button.setText(title);
        button.setSingleLine(false);
        button.setMaxLines(Integer.MAX_VALUE);
        button.setMinHeight(screen.dp(56));
        button.setTextColor(ContextCompat.getColor(screen,destructive?R.color.color_error:R.color.color_text_primary));
        panel.addView(button,new LinearLayout.LayoutParams(-1,-2));
    }
    private void edit(String kind,Map<String,Object> draft){
        sheet.dismiss();
        var context=new LinkedHashMap<String,Object>();
        for(String key:List.of("name","contacts","can_manage","can_edit"))context.put(key,customer.get(key));
        screen.startActivity(new Intent(screen,CrmEditActivity.class).putExtra("kind",kind)
                .putExtra("parent_id",id(customer.get("id"))).putExtra("context",new Gson().toJson(context))
                .putExtra("record",new Gson().toJson(draft)));
    }
    private void confirm(Map<String,Object> plan){
        new MaterialAlertDialogBuilder(screen).setMessage(R.string.ca_confirm)
                .setNegativeButton(R.string.crm_cancel,null)
                .setPositiveButton(R.string.ca_remove,(dialog,which)->{
                    sheet.dismiss();
                    var update=CrmForms.payload("followups",plan);
                    update.put("next_at","");update.put("next_action","");
                    screen.call(screen.api.update("crm/customers/"+id(customer.get("id"))+"/followups/"+id(plan.get("id")),
                            update),ignored->reload.run());
                }).show();
    }
}

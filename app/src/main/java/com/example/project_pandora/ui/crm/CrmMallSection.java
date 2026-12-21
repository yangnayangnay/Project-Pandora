package com.example.project_pandora.ui.crm;

import android.net.Uri;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;
import com.example.project_pandora.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.*;

final class CrmMallSection {
    private final CrmScreen screen;
    private final Map<String,Object> customer;
    private final String path;
    private final Runnable reload;
    private final Runnable recordUse;

    CrmMallSection(CrmScreen screen,Map<String,Object> customer,Runnable reload,Runnable recordUse) {
        this.screen = screen;
        this.customer = customer;
        this.path = "crm/customers/" + CrmData.id(customer.get("id"));
        this.reload = reload;
        this.recordUse = recordUse;
    }

    void show() {
        var member = CrmData.map(customer.get("mall_member"));
        if (member.isEmpty() && CrmData.canManageCustomer(customer)) {
            screen.sectionAction(R.string.crm_mall_member,R.string.crm_mall_link,this::search);
        } else screen.section(R.string.crm_mall_member);
        if (member.isEmpty()) {
            screen.text(screen.getString(R.string.crm_mall_empty),false);
            return;
        }
        var fields = new LinkedHashMap<String,String>();
        String unknown = screen.getString(R.string.crm_unregistered);
        fields.put(screen.getString(R.string.crm_mall_expiry),Objects.toString(member.get("ends_on"),unknown));
        if(member.get("activity_count")!=null)fields.put(screen.getString(R.string.crm_mall_activity_count),Objects.toString(member.get("activity_count"),unknown));
        String saved = CrmData.mallSavings(member.get("saved_amount"));
        fields.put(screen.getString(R.string.crm_mall_savings),saved.isEmpty() ? unknown :
                screen.getString(R.string.crm_mall_yuan,saved));
        fields.put(screen.getString(R.string.crm_mall_nickname),Objects.toString(member.get("nickname"),unknown));
        fields.put(screen.getString(R.string.crm_mall_id),identity(member));
        CrmProfileCards.put(fields,screen,R.string.crm_mall_remarks,CrmData.mallRemarks(member));
        CrmProfileCards.fields(screen.body,"",fields,null);
        showBanquet(member);
    }

    private void showBanquet(Map<String,Object> member){
        Object value=member.get("banquet_used");
        boolean known=CrmArchive.knownBanquet(value),used=CrmData.yes(value);
        boolean manage=customer.containsKey("can_follow") && CrmData.canManageCustomer(customer);
        if(manage && known)screen.sectionControl(R.string.cf_entitlement,screen.secondary(
                used?R.string.cf_banquet_fix:R.string.cf_banquet_use,used?()->unused(member):recordUse));
        else screen.section(R.string.cf_entitlement);
        String state=known?screen.getString(used?R.string.crm_mall_used:R.string.crm_mall_unused):
                screen.getString(R.string.cf_banquet_unknown);
        CrmProfileCards.fields(screen.body,"",Map.of(screen.getString(R.string.cf_banquet),state),null);
        screen.text(screen.getString(R.string.cf_banquet_rule),false);
        if(!known&&manage){
            var actions=new com.example.project_pandora.ui.widget.SpacedActionRow(screen);
            actions.addView(screen.secondary(R.string.cf_banquet_unused,()->unused(member)));
            actions.addView(screen.secondary(R.string.cf_banquet_used,recordUse));
            screen.body.addView(actions);
        }
    }

    private void unused(Map<String,Object> member){
        new MaterialAlertDialogBuilder(screen).setTitle(R.string.cf_banquet_confirm)
                .setMessage(R.string.cf_banquet_reset).setNegativeButton(R.string.crm_cancel,null)
                .setPositiveButton(R.string.crm_confirm,(d,w)->screen.call(screen.api.update(path+"/banquet",
                        Map.of("member_id",member.get("id"),"revision",member.get("revision"),"used",false)),
                        ignored->reload.run())).show();
    }

    private static String identity(Map<String,Object> member) {
        return CrmData.text(member.get("source")) + " / " + CrmData.text(member.get("member_no"));
    }

    private void search() {
        var input = new EditText(screen);
        input.setSingleLine();
        input.setHint(R.string.crm_mall_hint);
        var frame = new FrameLayout(screen);
        int inset = screen.dp(24);
        frame.setPadding(inset,screen.dp(8),inset,0);
        frame.addView(input);
        var dialog = new MaterialAlertDialogBuilder(screen).setTitle(R.string.crm_mall_search)
                .setView(frame).setNegativeButton(R.string.crm_cancel,null)
                .setPositiveButton(R.string.crm_query,null).show();
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String term = input.getText().toString().trim();
            if (term.isEmpty()) {
                input.setError(screen.getString(R.string.crm_mall_hint));
                return;
            }
            v.setEnabled(false);
            screen.call(screen.api.get(path+"/mall-candidates?q="+Uri.encode(term)), raw -> {
                if (!dialog.isShowing()) return;
                var matches = CrmData.rows(raw);
                if (matches.isEmpty()) {
                    v.setEnabled(true);
                    input.setError(screen.getString(R.string.crm_mall_no_match));
                    return;
                }
                dialog.dismiss();
                select(matches);
            },error -> dialog.dismiss());
        });
    }

    private void select(List<Map<String,Object>> matches) {
        String[] labels = new String[matches.size()];
        for (int i=0;i<labels.length;i++) {
            var m = matches.get(i);
            labels[i] = (identity(m)+"\n"+CrmData.text(m.get("nickname"))+"  "+CrmData.mallRemarks(m)).trim();
        }
        new MaterialAlertDialogBuilder(screen).setTitle(R.string.crm_mall_select)
                .setItems(labels,(dialog,index) -> confirm(matches.get(index),labels[index]))
                .setNegativeButton(R.string.crm_cancel,null).show();
    }

    private void confirm(Map<String,Object> member,String label) {
        new MaterialAlertDialogBuilder(screen).setTitle(R.string.crm_mall_link)
                .setMessage(screen.getString(R.string.crm_mall_confirm,CrmData.name(customer),label))
                .setNegativeButton(R.string.crm_cancel,null)
                .setPositiveButton(R.string.crm_confirm,(dialog,which) -> {
                    var body = new LinkedHashMap<String,Object>();
                    body.put("revision",customer.get("revision"));
                    body.put("member_id",member.get("id"));
                    body.put("member_revision",member.get("revision"));
                    screen.call(screen.api.update(path+"/mall-member",body), ignored -> {
                        Toast.makeText(screen,R.string.crm_mall_linked,Toast.LENGTH_SHORT).show();
                        reload.run();
                    });
                }).show();
    }
}

package com.example.project_pandora.ui.crm;

import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.project_pandora.R;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Contact drafts belong to the unsaved customer. No requests are made until the customer is saved. */
final class CrmContactDraftEditor extends LinearLayout {
    private final CrmScreen screen;
    private final List<Map<String,Object>> drafts;
    private final List<TextInputLayout> names=new ArrayList<>();

    CrmContactDraftEditor(CrmScreen screen,Map<String,Object> form) {
        super(screen);
        this.screen=screen;
        setOrientation(VERTICAL);
        drafts=new ArrayList<>(CrmData.rows(form.get("contact_drafts")));
        if(drafts.isEmpty())drafts.add(new LinkedHashMap<>());
        form.put("contact_drafts",drafts);
        render();
    }

    private void render() {
        removeAllViews();
        names.clear();
        var heading=new TextView(screen);
        heading.setTextAppearance(R.style.TextAppearance_Pandora_Section);
        heading.setPadding(0,screen.dp(16),0,screen.dp(8));
        heading.setText(R.string.ca_new_contacts);
        addView(heading);
        for(int i=0;i<drafts.size();i++) {
            final int index=i;
            var draft=drafts.get(i);
            var label=new TextView(screen);
            label.setText(screen.getString(R.string.ca_contact_number,i+1));
            label.setTextAppearance(R.style.TextAppearance_Pandora_Body);
            if(drafts.size()==1) {
                addView(label,new LayoutParams(-1,-2));
            } else {
                var header=new com.example.project_pandora.ui.widget.SectionActionRow(screen);
                header.addView(label,new LayoutParams(0,-2,1));
                header.addView(screen.textAction(R.string.crm_remove_selection,()->{
                    drafts.remove(index);
                    render();
                }));
                addView(header,new LayoutParams(-1,-2));
            }
            for(var field:CrmForms.fields("contacts"))addField(draft,field);
        }
        addView(screen.secondary(R.string.ca_more_contacts,()->{
            drafts.add(new LinkedHashMap<>());
            render();
            names.get(names.size()-1).getEditText().requestFocus();
        }),new LayoutParams(-1,-2));
    }

    private void addField(Map<String,Object> draft,CrmForms.Field field) {
        var layout=new TextInputLayout(screen);
        layout.setHint(field.label);
        var input=new TextInputEditText(layout.getContext());
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(CrmForms.limit("contacts",field.key))});
        if("phone".equals(field.key))input.setInputType(InputType.TYPE_CLASS_PHONE);
        if("email".equals(field.key))input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        if("name".equals(field.key))names.add(layout);
        input.setText(CrmData.text(draft.get(field.key)));
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                draft.put(field.key,s.toString());
                layout.setError(null);
            }
            public void afterTextChanged(Editable e){}
        });
        layout.addView(input);
        var params=new LayoutParams(-1,-2);
        params.setMargins(0,screen.dp(6),0,screen.dp(6));
        addView(layout,params);
    }

    boolean validateContacts() {
        if(getVisibility()!=VISIBLE)return true;
        for(int i=0;i<drafts.size();i++) {
            var draft=CrmForms.contactDraft(drafts.get(i));
            var name=names.get(i);
            name.setError(null);
            if(!draft.isEmpty()&&!draft.containsKey("name")) {
                String message=screen.getString(R.string.ca_contact_missing,i+1);
                screen.status.setText(message);
                name.setError(message);
                name.getEditText().requestFocus();
                return false;
            }
        }
        return true;
    }
}

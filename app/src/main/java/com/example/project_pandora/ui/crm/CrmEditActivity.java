package com.example.project_pandora.ui.crm;

import android.os.Bundle;
import com.example.project_pandora.ui.widget.QuickDatePickerDialog;
import android.content.Intent;
import android.widget.*;
import android.text.*;
import android.view.View;
import androidx.activity.OnBackPressedCallback;
import com.google.android.material.textfield.*;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.gson.Gson;
import com.example.project_pandora.R;
import com.example.project_pandora.core.network.TokenManager;
import java.util.*;
import java.time.LocalDate;
import io.reactivex.rxjava3.schedulers.Schedulers;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;

public class CrmEditActivity extends CrmScreen {
    static Intent completeAndRecord(android.content.Context screen,Map<String,Object> customer,Map<String,Object> plan){
        var context=new LinkedHashMap<String,Object>();
        for(String key:List.of("name","contacts"))context.put(key,customer.get(key));
        var gson=new Gson();
        return new Intent(screen,CrmEditActivity.class).putExtra("kind","followups")
                .putExtra("parent_id",CrmData.id(customer.get("id"))).putExtra("context",gson.toJson(context))
                .putExtra("record",gson.toJson(CrmForms.callbackFollowDraft(plan)));
    }

    private String kind,pendingField,original;private long id,parent;private boolean saving,rendering;
    private Map<String,Object> form=new LinkedHashMap<>(),context=new LinkedHashMap<>(),meta=new LinkedHashMap<>();
    private final Map<String,MaterialButton> choices=new HashMap<>();private final Map<String,TextInputLayout> inputs=new HashMap<>();
    private final Map<String,CrmDropdown> dropdowns=new HashMap<>();
    private MaterialButton save;private CrmMembershipEditor membershipEditor;
    private TextView authorLabel;
    private CrmContactDraftEditor contactEditor;
    private CrmFollowFiles followFiles;
    private long callbackPlan;
    private final androidx.activity.result.ActivityResultLauncher<String[]> chooseAttachments=registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments(),uris->{
                if(followFiles!=null&&!saving)followFiles.add(uris);
            });
    private CrmCollaboratorEditor collaborators;
    private final androidx.activity.result.ActivityResultLauncher<Intent> people=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),result->{
        if(result.getResultCode()!=RESULT_OK||result.getData()==null||pendingField==null)return;long[] ids=result.getData().getLongArrayExtra("selectedIds");if(ids==null)return;
        boolean single=pendingField.equals("owner_id")||pendingField.equals("employee_id");
        boolean optional=CrmForms.fields(kind).stream().anyMatch(field->field.key.equals(pendingField)&&!field.required);
        if(single&&ids.length!=1&&!(optional&&ids.length==0)){Toast.makeText(this,R.string.crm_select_one,Toast.LENGTH_SHORT).show();return;}
        if(single&&ids.length>0)form.put(pendingField,ids[0]);else {var values=new ArrayList<Long>();for(long selected:ids)values.add(selected);form.put(pendingField,values);}updateChoices();
    });
    private final androidx.activity.result.ActivityResultLauncher<Intent> records=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),result->{if(result.getResultCode()!=RESULT_OK||result.getData()==null||pendingField==null)return;long[] ids=result.getData().getLongArrayExtra("selectedIds");if(ids==null)return;var selected=new ArrayList<Long>();for(long value:ids)selected.add(value);form.put(pendingField,selected);if(pendingField.equals("task_ids")){form.put("task_names",result.getData().getStringArrayListExtra("selectedNames"));String json=result.getData().getStringExtra("taskDrafts");if(json!=null)form.put("new_tasks",CrmPreparedTasks.payload(new Gson().fromJson(json,List.class)));}updateChoices();});
    @Override protected void onCreate(Bundle state){super.onCreate(state);body.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this,R.color.color_surface));kind=getIntent().getStringExtra("kind");parent=getIntent().getLongExtra("parent_id",0);
        form=parse(state==null?getIntent().getStringExtra("record"):state.getString("form"));context=parse(getIntent().getStringExtra("context"));
        if(kind.equals("businesses")){finish();return;}
        if(kind.equals("employees")){id=CrmData.id(CrmData.map(context.get("person")).get("id"));if(state==null){var rows=CrmData.rows(context.get("profile"));form=rows.isEmpty()?new LinkedHashMap<>():new LinkedHashMap<>(rows.get(0));}}
        else id=CrmData.id(form.get("id"));
        if((kind.equals("customers")||kind.equals("customerMemberships"))&&!form.containsKey("membership_selections"))form.put("membership_selections",CrmMembershipSelections.fromDetail(kind.equals("customerMemberships")?context:form));
        pendingField=state==null?null:state.getString("pending");
        if(kind.equals("customers"))form.putIfAbsent("kind","PERSON");
        if(kind.equals("customers"))form.putIfAbsent("birthday_calendar","GREGORIAN");
        if(kind.equals("followups")){
            form.putIfAbsent("occurred_at",CrmArchive.now().toString());
            callbackPlan=CrmData.id(form.get("callback_plan"));
        }else if(kind.equals("callback"))callbackPlan=id;
        if(kind.equals("followups")||kind.equals("callback"))
            followFiles=new CrmFollowFiles(this,state==null?null:state.getParcelableArrayList("followFiles"));
        if(kind.equals("collaborators"))collaborators=new CrmCollaboratorEditor(this,form,state,this::save);
        if(kind.equals("businesses")){form.putIfAbsent("status","PLANNED");form.putIfAbsent("owner_id",TokenManager.getInstance(this).getUserId());}
        if(kind.equals("businesses")&&form.containsKey("context_task_id")){
            form.remove("task_ids");
            form.remove("new_tasks");
        }
        if(kind.equals("services")){form.putIfAbsent("status","COMPLETED");form.putIfAbsent("quantity","1");}
        if(kind.equals("contacts")&&id>0)form.put("revision",context.get("revision"));
        original=state==null?new Gson().toJson(CrmForms.payload(kind,form)):state.getString("original");
        toolbar.setTitle(kind.equals("contacts")?(id>0?R.string.ca_contact_edit:R.string.ca_contact_create):
                kind.equals("callback")?R.string.cf_finish:kind.equals("followups")?(id==0?R.string.cf_write:R.string.cf_edit):
                kind.equals("banquet")?R.string.cf_banquet_title:
                kind.equals("customerMemberships")?R.string.crm_membership_changes:
                kind.equals("collaborators")?R.string.crm_manage_collaborators:
                id>0?R.string.crm_edit:R.string.crm_add);
        toolbar.inflateMenu(R.menu.menu_crm_reload);
        if(collaborators==null){
            save=button(kind.equals("callback")?R.string.cf_callback_save:R.string.crm_save,this::save);
            if(followFiles!=null){
                var item=toolbar.getMenu().add(R.string.crm_save);
                save.setText(R.string.crm_save);
                item.setActionView(save);
                item.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
            }else if(!kind.equals("customers")) controls.addView(save);
            render();
        }
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){public void handleOnBackPressed(){leave();}});
        toolbar.setOnMenuItemClickListener(item->{if(item.getItemId()==R.id.action_crm_reload){loadOptions();return true;}return false;});loadOptions();
    }
    private void loadOptions(){
        if(collaborators!=null){collaborators.load();return;}
        save.setEnabled(false);
        call(api.get("crm/meta"),raw->{
            meta=CrmData.map(raw);
            if(authorLabel!=null){
                String person=CrmData.personName(CrmData.rows(meta.get("people")),CrmData.id(meta.get("actor_id")));
                authorLabel.setText(getString(R.string.cf_author,person.isEmpty()?getString(R.string.cf_current):person));
            }
            updateChoices();
            if(membershipEditor==null)save.setEnabled(true);
            else call(api.get("crm/membership-options"),options->{
                membershipEditor.catalog(CrmData.map(options));save.setEnabled(true);
            });
        });
    }
    private Map<String,Object> parse(String json){return json==null?new LinkedHashMap<>():CrmData.map(new Gson().fromJson(json,Map.class));}
    private void render(){rendering=true;body.removeAllViews();choices.clear();inputs.clear();dropdowns.clear();
        if(kind.equals("customers"))text("保存客户档案时，创建人由系统记录；负责人可单独选择或留空。联系方式和偏好用于日常联系及服务安排。",false);
        if(kind.equals("callback")){
            text(CrmData.name(context),true);
            text(getString(R.string.cf_callback_plan,CrmArchive.reminderDate(form.get("next_at")),
                    CrmData.text(form.get("next_action"))),false);
            text(getString(R.string.cf_callback_help),false);
            authorLabel=text(getString(R.string.cf_current),false);
        }
        if(kind.equals("followups")||kind.equals("banquet")){
            text(CrmData.name(context),true);
            if(callbackPlan>0){
                text(getString(R.string.cf_callback_plan,CrmArchive.reminderDate(form.get("original_at")),
                        CrmData.text(form.get("original_action"))),false);
                text(getString(R.string.cf_callback_help),false);
            }
            if(kind.equals("followups"))authorLabel=text(getString(R.string.cf_current),false);
            text(getString(kind.equals("banquet")?R.string.cf_banquet_detail:R.string.cf_contact_help),false);
        }
        for(var field:CrmForms.fields(kind)){
            if(kind.equals("followups")||kind.equals("callback")){
                if(field.key.equals("contact_id")&&CrmData.rows(context.get("contacts")).isEmpty())continue;
                if(form.get("done_at")!=null && (field.key.equals("next_at")||field.key.equals("next_action")))continue;
            }
        if (field.key.equals("task_ids") && form.containsKey("context_task_id")) continue;
        if (kind.equals("contracts")) {
            switch (field.key) {
                case "party_a_name": section(R.string.crm_contract_parties_a); break;
                case "party_b_name": section(R.string.crm_contract_parties_b); break;
                case "signed_on": section(R.string.crm_contract_term); break;
            }
        }
        if(field.type.equals("text")||field.type.equals("multiline")||field.type.equals("decimal")){
            TextInputLayout layout=new TextInputLayout(this);layout.setHint(field.label);TextInputEditText input=new TextInputEditText(layout.getContext());
            input.setSingleLine(!field.type.equals("multiline"));if(field.type.equals("multiline"))input.setMinLines(3);
            int limit=CrmForms.limit(kind,field.key);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
            if(field.type.equals("decimal"))input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            if(field.key.equals("phone")||field.key.equals("party_b_contact"))input.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
            if(field.key.equals("party_b_id_number"))
                input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            if(field.key.equals("compensation"))layout.setHelperText(getString(R.string.crm_contract_compensation_hint));
            if(field.key.equals("preferences"))layout.setHelperText("用于记录联系时间、沟通方式和服务安排偏好。");
            if(field.key.equals("referrer"))layout.setHelperText("记录介绍该客户的人，便于追溯客户来源。");
            if(field.key.equals("email"))input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            input.setText(CrmData.text(form.get(field.key)));layout.addView(input);var fieldLayout=new LinearLayout.LayoutParams(-1,-2);fieldLayout.topMargin=dp(8);body.addView(layout,fieldLayout);inputs.put(field.key,layout);
            input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){if(!rendering){form.put(field.key,s.toString());layout.setError(null);}}public void afterTextChanged(Editable e){}});
        }else if(List.of("follow_channels","follow_outcomes","contacts","customerKind","birthdayCalendar","compensationPeriod","compensationTaxBasis","businessKind","status","serviceStatus","memberships","entitlements").contains(field.type)){var dropdown=new CrmDropdown(this,field.label);dropdowns.put(field.key,dropdown);body.addView(dropdown.layout,new LinearLayout.LayoutParams(-1,-2));
        }else {MaterialButton button=secondary(field.label,()->choose(field));button.setMinHeight(dp(48));button.setMaxLines(3);button.setOnClickListener(v->{body.clearFocus();androidx.core.view.WindowCompat.getInsetsController(getWindow(),body).hide(androidx.core.view.WindowInsetsCompat.Type.ime());choose(field);});if (field.key.equals("employee_id")) button.setEnabled(false);
            choices.put(field.key,button);var p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);body.addView(button,p);}
        if(kind.equals("customers")&&id==0&&field.key.equals("kind")){
            contactEditor=new CrmContactDraftEditor(this,form);
            body.addView(contactEditor,new LinearLayout.LayoutParams(-1,-2));
        }
        }
        if(kind.equals("customers")){MaterialCheckBox duplicate=new MaterialCheckBox(this);duplicate.setText(R.string.crm_duplicate);duplicate.setChecked(Boolean.TRUE.equals(form.get("acknowledge_duplicate")));duplicate.setOnCheckedChangeListener((v,checked)->form.put("acknowledge_duplicate",checked));body.addView(duplicate);}
        if(kind.equals("customers")||kind.equals("customerMemberships")){membershipEditor=new CrmMembershipEditor(this,(List<Map<String,Object>>)form.get("membership_selections"));body.addView(membershipEditor,new LinearLayout.LayoutParams(-1,-2));}
        if(followFiles!=null)followFiles.attach(()->{
            if(!saving)chooseAttachments.launch(new String[]{"*/*"});
        });
        if(kind.equals("customers")){
            if(save.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)save.getParent()).removeView(save);
            var saveParams=new LinearLayout.LayoutParams(-1,-2);saveParams.topMargin=dp(16);body.addView(save,saveParams);
        }
        rendering=false;updateChoices();
    }
    private void updateChoices(){
        if(contactEditor!=null)contactEditor.setVisibility("ENTERPRISE".equals(form.get("kind"))?View.VISIBLE:View.GONE);
        for(var field:CrmForms.fields(kind))if(dropdowns.containsKey(field.key)){var options=fieldOptions(field);String value=CrmData.text(form.get(field.key));int label=CrmData.label(value);String display=label==0?value:getString(label);for(var option:options)if(CrmData.text(option.get("id")).equals(value)||List.of("memberships","entitlements","contacts").contains(field.type)&&CrmData.id(option.get("id"))==CrmData.id(form.get(field.key)))display=CrmData.name(option);var dropdown=dropdowns.get(field.key);dropdown.options(options,display,selected->{if("".equals(selected.get("id"))&&!field.key.equals("contact_id"))form.put(field.key,null);else form.put(field.key,selected.get("id"));if(field.key.equals("membership_id"))form.remove("entitlement_id");updateChoices();});if(field.type.equals("businessKind")){int fill=com.example.project_pandora.ui.task.TaskTagColors.color(this,CrmTypeStyles.index(CrmData.rows(meta.get("business_type_catalog")),value));dropdown.layout.setBoxBackgroundColor(fill);int foreground=com.example.project_pandora.ui.task.TaskTagColors.text(this,fill);dropdown.input.setTextColor(foreground);dropdown.layout.setDefaultHintTextColor(android.content.res.ColorStateList.valueOf(foreground));dropdown.layout.setEndIconTintList(android.content.res.ColorStateList.valueOf(foreground));}}
        for(var field:CrmForms.fields(kind))if(choices.containsKey(field.key)){
        Object value=form.get(field.key);String display="";if(field.type.equals("datetime"))display=field.key.equals("next_at")?CrmArchive.reminderDate(value):CrmArchive.display(value);
        else if(field.type.equals("date")&&List.of("employees","contracts").contains(kind)&&CrmData.text(value).isEmpty())display=getString(R.string.crm_unregistered);
        else if(value instanceof List<?>)display=getString(R.string.crm_selected,((List<?>)value).size());
        else if(value!=null){display=value.toString();int label=CrmData.label(display);if(label!=0)display=getString(label);if(field.type.equals("person"))for(var person:CrmData.rows(meta.get("people")))if(CrmData.id(person.get("id"))==CrmData.id(value))display=CrmData.name(person);}
        if(CrmForms.isCustomerBirthday(kind,field.key)&&!CrmData.text(value).isEmpty())display=getString(CrmBirthdayDates.lunar(form)?R.string.cf_lunar:R.string.cf_gregorian)+" "+CrmBirthdayDates.display(form);
        if(field.key.equals("task_ids")&&!CrmPreparedTasks.payload(form.get("new_tasks")).isEmpty())display=display+" · "+getString(R.string.crm_prepared_count,CrmPreparedTasks.payload(form.get("new_tasks")).size());choices.get(field.key).setText(getString(field.label)+(display.isEmpty()?"":"："+display));if(field.type.equals("businessKind"))CrmTypeStyles.tint(choices.get(field.key),CrmData.rows(meta.get("business_type_catalog")),CrmData.text(value));
    }}
    private void choose(CrmForms.Field field){if(saving)return;
        if(field.type.equals("datetime")){pickTime(field);return;}
        if(field.type.equals("person")||field.type.equals("people")){pendingField=field.key;var intent=new Intent(this,com.example.project_pandora.ui.task.TaskAssigneesActivity.class).putExtra("crm",true).putExtra("singleSelect",field.type.equals("person")).putExtra("allowEmpty",!field.required).putExtra("selectionTitle",getString(R.string.crm_choose,getString(field.label)));Object raw=form.get(field.key);long[] ids;
            if(raw instanceof List<?>){ids=new long[((List<?>)raw).size()];for(int i=0;i<ids.length;i++)ids[i]=CrmData.id(((List<?>)raw).get(i));}else ids=raw==null?new long[0]:new long[]{CrmData.id(raw)};
            people.launch(intent.putExtra("selectedIds",ids));return;}
        if(field.type.equals("date")){
            Calendar chosen=Calendar.getInstance();
            try {
                var previous=CrmForms.isCustomerBirthday(kind,field.key)?CrmBirthdayDates.solarDate(form):java.time.LocalDate.parse(CrmData.text(form.get(field.key)));
                chosen.set(previous.getYear(),previous.getMonthValue()-1,previous.getDayOfMonth());
            } catch(java.time.DateTimeException|IllegalArgumentException ignored){}
            java.util.function.Consumer<Calendar> selectDate=date->{
                form.put(field.key,java.time.LocalDate.of(date.get(Calendar.YEAR),date.get(Calendar.MONTH)+1,date.get(Calendar.DAY_OF_MONTH)).toString());
                updateChoices();
            };
            var dialog=CrmForms.isCustomerBirthday(kind,field.key)
                    ?QuickDatePickerDialog.forCustomerBirthday(this,chosen,CrmBirthdayDates.lunar(form),(date,lunar)->{
                        CrmBirthdayDates.select(form,LocalDate.of(date.get(Calendar.YEAR),date.get(Calendar.MONTH)+1,date.get(Calendar.DAY_OF_MONTH)),lunar);updateChoices();
                    })
                    :QuickDatePickerDialog.create(this,chosen,selectDate);
            if (!field.required && !CrmData.text(form.get(field.key)).isEmpty()) {
                dialog.setButton(android.content.DialogInterface.BUTTON_NEUTRAL,getString(R.string.crm_clear_date),(d,which)->{
                    form.put(field.key,"");
                    updateChoices();
                });
            }
            dialog.show();return;
        }
        if(field.type.equals("customers")||field.type.equals("tasks")){pendingField=field.key;var selected=new ArrayList<Long>();Object raw=form.get(field.key);if(raw instanceof List<?>)for(Object value:(List<?>)raw)selected.add(CrmData.id(value));Intent intent;
            if(field.type.equals("customers"))intent=new Intent(this,CrmActivity.class).putExtra("selectCustomers",true);
            else {var members=new LinkedHashSet<Long>();members.add(CrmData.id(form.get("owner_id")));Object participants=form.get("participant_ids");if(participants instanceof List<?>)for(Object person:(List<?>)participants)members.add(CrmData.id(person));members.remove(0L);intent=new Intent(this,CrmTaskPickerActivity.class).putExtra("allowNewTasks",true).putExtra("businessMemberIds",members.stream().mapToLong(Long::longValue).toArray()).putExtra("taskDrafts",new Gson().toJson(CrmPreparedTasks.payload(form.get("new_tasks"))));}
            records.launch(intent.putExtra("selectedIds",selected.stream().mapToLong(Long::longValue).toArray()));return;
        }
        select(field,fieldOptions(field));
    }
    private List<Map<String,Object>> fieldOptions(CrmForms.Field field){var options=new ArrayList<Map<String,Object>>();
        if(field.type.startsWith("follow_")||field.type.equals("contacts")){
            if(!field.required)options.add(option("",getString(R.string.crm_not_selected)));
            if(field.type.equals("contacts"))options.addAll(CrmData.rows(context.get("contacts")));
            else if(meta.get(field.type) instanceof List<?>)for(Object item:(List<?>)meta.get(field.type))options.add(option(item,item.toString()));
            return options;
        }
        if(field.type.equals("customerKind")){options.add(option("PERSON",getString(R.string.crm_person)));options.add(option("ENTERPRISE",getString(R.string.crm_enterprise)));}
        else if(field.type.equals("birthdayCalendar")){options.add(option("GREGORIAN",getString(R.string.cf_gregorian)));options.add(option("LUNAR",getString(R.string.cf_lunar)));}
        else if(field.type.equals("compensationPeriod")){options.add(option("MONTHLY",getString(R.string.crm_compensation_monthly)));options.add(option("YEARLY",getString(R.string.crm_compensation_yearly)));options.add(option("ONE_TIME",getString(R.string.crm_compensation_one_time)));options.add(option("OTHER",getString(R.string.crm_other)));}
        else if(field.type.equals("compensationTaxBasis")){options.add(option("PRE_TAX",getString(R.string.crm_pre_tax)));options.add(option("POST_TAX",getString(R.string.crm_post_tax)));options.add(option("UNSPECIFIED",getString(R.string.crm_unspecified)));}
        else if(field.type.equals("businessKind")){Object raw=meta.get("business_types");if(raw instanceof List<?>)for(Object value:(List<?>)raw)options.add(option(value,value.toString()));}
        else if(field.type.equals("status")||field.type.equals("serviceStatus")){for(String value:List.of("PLANNED","IN_PROGRESS","COMPLETED","CANCELLED"))if(!value.equals("IN_PROGRESS")||field.type.equals("status"))options.add(option(value,getString(CrmData.label(value))));}
        else {options.addAll(CrmData.rows(context.get(field.type)));if(field.type.equals("entitlements"))options.removeIf(row->CrmData.id(row.get("membership_id"))!=CrmData.id(form.get("membership_id")));}
        return options;
    }
    private Map<String,Object> option(Object value,String name){var row=new HashMap<String,Object>();row.put("id",value);row.put("name",name);return row;}
    private void select(CrmForms.Field field,List<Map<String,Object>> options){if(options.isEmpty()){Toast.makeText(this,R.string.crm_no_options,Toast.LENGTH_SHORT).show();return;}
        String[] names=options.stream().map(CrmData::name).toArray(String[]::new);boolean multi=List.of("customers","tasks").contains(field.type);var builder=new MaterialAlertDialogBuilder(this).setTitle(getString(R.string.crm_choose,getString(field.label))).setNegativeButton(R.string.crm_cancel,null);
        if(multi){var selected=new LinkedHashSet<Long>();Object raw=form.get(field.key);if(raw instanceof List<?>)for(Object value:(List<?>)raw)selected.add(CrmData.id(value));boolean[] checked=new boolean[options.size()];for(int i=0;i<checked.length;i++)checked[i]=selected.contains(CrmData.id(options.get(i).get("id")));
            builder.setMultiChoiceItems(names,checked,(dialog,index,on)->{long selectedId=CrmData.id(options.get(index).get("id"));if(on)selected.add(selectedId);else selected.remove(selectedId);}).setPositiveButton(R.string.crm_confirm,(d,w)->{form.put(field.key,new ArrayList<>(selected));updateChoices();});
        }else builder.setItems(names,(d,index)->{form.put(field.key,options.get(index).get("id"));if(field.key.equals("membership_id"))form.remove("entitlement_id");updateChoices();});builder.show();
    }
    private void save(){if(saving)return;for(var field:CrmForms.fields(kind)){Object value=form.get(field.key);if(field.required&&(value==null||value.toString().trim().isEmpty())){status.setText(getString(R.string.crm_required,getString(field.label)));if(inputs.containsKey(field.key))inputs.get(field.key).setError(getString(R.string.crm_required,getString(field.label)));return;}}
        if(contactEditor!=null&&!contactEditor.validateContacts())return;
        if (!CrmForms.validDates(form,"starts_on","ends_on")) {
            status.setText(R.string.crm_invalid_date_range);
            return;
        }
        if (!CrmForms.validDates(form,"hired_on","left_on")) {
            status.setText(R.string.crm_invalid_employment_dates);
            return;
        }
        if (kind.equals("businesses") && id==0 &&
                (CrmData.yes(form.get("customer_context")) || form.containsKey("context_task_id")) &&
                (!(form.get("customer_ids") instanceof List<?>) || ((List<?>)form.get("customer_ids")).isEmpty())) {
            status.setText(R.string.crm_business_customer_required);
            return;
        }
        if(kind.equals("followups")){
            int error=CrmArchive.validate(form,CrmArchive.now());
            if(error!=0){status.setText(error);Toast.makeText(this,error,Toast.LENGTH_LONG).show();return;}
        }
        if(kind.equals("callback")){
            var actual=CrmArchive.parse(form.get("occurred_at"));
            if(actual==null||actual.isAfter(CrmArchive.now())){
                status.setText(R.string.cf_time_error);
                return;
            }
        }
        if(kind.equals("banquet")){
            String guests=CrmData.text(form.get("guests")).trim();
            if(!guests.isEmpty()&&!guests.matches("([1-9]|10)")){inputs.get("guests").setError(getString(R.string.cf_guest_error));return;}
            String date=CrmData.text(form.get("occurred_on"));
            if(date.isEmpty()&&(!guests.isEmpty()||!CrmData.text(form.get("venue")).isEmpty()||!CrmData.text(form.get("notes")).isEmpty())
                    ||!date.isEmpty()&&LocalDate.parse(date).isAfter(CrmArchive.now().toLocalDate())){
                status.setText(R.string.cf_date_error);return;
            }
        }
        String path=kind.equals("collaborators")?"crm/customers/"+id+"/collaborators":kind.equals("customerMemberships")?"crm/customers/"+parent+"/membership-selections":kind.equals("contacts")?CrmForms.contactPath(parent,id):List.of("memberships","entitlements","services").contains(kind)?"crm/customers/"+parent+"/"+kind:"crm/"+kind+(id>0?"/"+id:"");
        if(kind.equals("followups")||kind.equals("banquet"))path="crm/customers/"+parent+"/"+kind+(id>0?"/"+id:"");
        if(callbackPlan>0)path="crm/customers/"+parent+"/followups/"+callbackPlan+"/complete";
        setSaving(true);status.setText(R.string.crm_saving);var payload=CrmForms.payload(kind,form);
        var request=id>0||callbackPlan>0||kind.equals("customerMemberships")||kind.equals("banquet")
                ?api.update(path,payload):api.create(path,payload);
        if(followFiles!=null&&!followFiles.empty()){
            String query=callbackPlan>0?"?planId="+callbackPlan:id>0?"?editId="+id:"";
            request=followFiles.submit("crm/customers/"+parent+"/followups/with-files"+query,payload);
        }
        requests.add(request.subscribeOn(Schedulers.io()).timeout(25,java.util.concurrent.TimeUnit.SECONDS).observeOn(AndroidSchedulers.mainThread()).subscribe(response->{setSaving(false);if(response.isSuccess()){var result=CrmData.map(response.getData());
            if(collaborators!=null){
                Toast.makeText(this,R.string.crm_saved_people,Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            if(callbackPlan>0){
                setResult(RESULT_OK,new Intent().putExtra("callbackId",CrmData.id(result.get("id"))));
                Toast.makeText(this,R.string.cf_callback_saved,Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            int pending=0;for(var task:CrmData.rows(result.get("task_submissions")))if("PENDING".equals(task.get("approvalstatus")))pending++;Toast.makeText(this,pending==0?getString(R.string.crm_saved):getString(R.string.crm_pending_tasks_saved,pending),Toast.LENGTH_LONG).show();finish();}else status.setText(getString(R.string.crm_save_error,response.getMessage()));},error->{setSaving(false);status.setText(getString(R.string.crm_save_error,saveError(error)));}));
    }
    private String saveError(Throwable error){
        if(List.of("customers","contacts","followups","callback").contains(kind)&&error instanceof retrofit2.HttpException){
            int code=((retrofit2.HttpException)error).code();
            if(code==400||code==403||code==409)
                return com.example.project_pandora.core.network.HttpErrorParser.parse(error).getMessage();
        }
        if(followFiles!=null&&!followFiles.empty()){
            if(error instanceof IllegalArgumentException)return getString(R.string.ca_bad_file);
            if(error instanceof retrofit2.HttpException){
                var http=(retrofit2.HttpException)error;
                if(http.code()==404||http.code()==405)return getString(R.string.cf_update_required);
                if(http.code()==400||http.code()==409)
                    return com.example.project_pandora.core.network.HttpErrorParser.parse(error).getMessage();
            }
        }
        return com.example.project_pandora.core.util.NetworkErrorClassifier.classify(error);
    }

    private void pickTime(CrmForms.Field field){
        var previous=CrmArchive.parse(form.get(field.key));
        var initial=previous==null?CrmArchive.now().plusDays(field.required?0:1):previous;
        var calendar=Calendar.getInstance();
        calendar.set(initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth());
        var picker=QuickDatePickerDialog.create(this,calendar,date->{
            if(field.key.equals("next_at")){
                LocalDate day=LocalDate.of(date.get(Calendar.YEAR),date.get(Calendar.MONTH)+1,date.get(Calendar.DAY_OF_MONTH));
                form.put(field.key,CrmArchive.reminderAt(day));
                updateChoices();
                return;
            }
            new android.app.TimePickerDialog(this,(v,hour,minute)->{
                    var value=java.time.LocalDateTime.of(date.get(Calendar.YEAR),date.get(Calendar.MONTH)+1,
                            date.get(Calendar.DAY_OF_MONTH),hour,minute);
                    form.put(field.key,value.toString());updateChoices();
                },initial.getHour(),initial.getMinute(),true).show();
        });
        if(!field.required&&previous!=null)picker.setButton(android.content.DialogInterface.BUTTON_NEUTRAL,
                getString(R.string.cf_clear),(d,w)->{form.put(field.key,"");updateChoices();});
        picker.show();
    }
    private void setSaving(boolean value){
        saving=value;
        if(collaborators!=null)collaborators.setSaving(value);
        else save.setEnabled(!value);
    }
    private void leave(){
        if(saving || (collaborators!=null && collaborators.back()))return;
        if((followFiles==null||followFiles.empty())&&new Gson().toJson(CrmForms.payload(kind,form)).equals(original)){finish();return;}new MaterialAlertDialogBuilder(this).setMessage(R.string.crm_unsaved).setNegativeButton(R.string.crm_cancel,null).setPositiveButton(R.string.crm_discard,(d,w)->finish()).show();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);
        if(followFiles!=null)state.putParcelableArrayList("followFiles",followFiles.snapshot());
        if(collaborators!=null)collaborators.saveState(state);
        state.putString("form",new Gson().toJson(form));state.putString("original",original);state.putString("pending",pendingField);}
}

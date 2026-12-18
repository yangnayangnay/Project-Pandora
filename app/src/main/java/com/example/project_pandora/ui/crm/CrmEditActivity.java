package com.example.project_pandora.ui.crm;

import android.os.Bundle;
import android.app.DatePickerDialog;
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
    private String kind,pendingField,original;private long id,parent;private boolean saving,rendering;
    private Map<String,Object> form=new LinkedHashMap<>(),context=new LinkedHashMap<>(),meta=new LinkedHashMap<>();
    private final Map<String,MaterialButton> choices=new HashMap<>();private final Map<String,TextInputLayout> inputs=new HashMap<>();
    private final Map<String,CrmDropdown> dropdowns=new HashMap<>();
    private MaterialButton save;private CrmMembershipEditor membershipEditor;
    private TextView authorLabel;
    private final androidx.activity.result.ActivityResultLauncher<Intent> people=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),result->{
        if(result.getResultCode()!=RESULT_OK||result.getData()==null||pendingField==null)return;long[] ids=result.getData().getLongArrayExtra("selectedIds");if(ids==null)return;
        boolean single=pendingField.equals("owner_id")||pendingField.equals("employee_id");
        if(single&&ids.length!=1){Toast.makeText(this,R.string.crm_select_one,Toast.LENGTH_SHORT).show();return;}
        if(single&&ids.length>0)form.put(pendingField,ids[0]);else {var values=new ArrayList<Long>();for(long selected:ids)values.add(selected);form.put(pendingField,values);}updateChoices();
    });
    private final androidx.activity.result.ActivityResultLauncher<Intent> records=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),result->{if(result.getResultCode()!=RESULT_OK||result.getData()==null||pendingField==null)return;long[] ids=result.getData().getLongArrayExtra("selectedIds");if(ids==null)return;var selected=new ArrayList<Long>();for(long value:ids)selected.add(value);form.put(pendingField,selected);if(pendingField.equals("task_ids")){form.put("task_names",result.getData().getStringArrayListExtra("selectedNames"));String json=result.getData().getStringExtra("taskDrafts");if(json!=null)form.put("new_tasks",CrmPreparedTasks.payload(new Gson().fromJson(json,List.class)));}updateChoices();});
    @Override protected void onCreate(Bundle state){super.onCreate(state);body.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this,R.color.color_surface));kind=getIntent().getStringExtra("kind");parent=getIntent().getLongExtra("parent_id",0);
        form=parse(state==null?getIntent().getStringExtra("record"):state.getString("form"));context=parse(getIntent().getStringExtra("context"));
        if(kind.equals("employees")){id=CrmData.id(CrmData.map(context.get("person")).get("id"));if(state==null){var rows=CrmData.rows(context.get("profile"));form=rows.isEmpty()?new LinkedHashMap<>():new LinkedHashMap<>(rows.get(0));}}
        else id=CrmData.id(form.get("id"));
        if((kind.equals("customers")||kind.equals("customerMemberships"))&&!form.containsKey("membership_selections"))form.put("membership_selections",CrmMembershipSelections.fromDetail(kind.equals("customerMemberships")?context:form));
        pendingField=state==null?null:state.getString("pending");
        if(kind.equals("customers"))form.putIfAbsent("kind","PERSON");
        if(kind.equals("customers") && form.containsKey("tags")&&!form.containsKey("tag_ids")){
            var ids=new ArrayList<Long>();
            for(var tag:CrmData.rows(form.get("tags")))ids.add(CrmData.id(tag.get("id")));
            form.put("tag_ids",ids);
        }
        if(kind.equals("followups"))form.putIfAbsent("occurred_at",CrmArchive.now().toString());
        if(kind.equals("collaborators"))form.putIfAbsent("collaborator_ids",List.of());if(kind.equals("businesses")){form.putIfAbsent("status","PLANNED");form.putIfAbsent("owner_id",TokenManager.getInstance(this).getUserId());}
        if(kind.equals("businesses")&&form.containsKey("context_task_id")){
            form.remove("task_ids");
            form.remove("new_tasks");
        }
        if(kind.equals("services")){form.putIfAbsent("status","COMPLETED");form.putIfAbsent("quantity","1");}
        original=state==null?new Gson().toJson(CrmForms.payload(kind,form)):state.getString("original");
        toolbar.setTitle(kind.equals("followups")?(id==0?R.string.cf_log:R.string.cf_edit):
                kind.equals("banquet")?R.string.cf_banquet_title:
                kind.equals("customerMemberships")?R.string.crm_membership_changes:
                kind.equals("collaborators")?R.string.crm_manage_collaborators:
                id>0?R.string.crm_edit:R.string.crm_add);save=button(R.string.crm_save,this::save);controls.addView(save);
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){public void handleOnBackPressed(){leave();}});
        render();toolbar.inflateMenu(R.menu.menu_crm_reload);toolbar.setOnMenuItemClickListener(item->{if(item.getItemId()==R.id.action_crm_reload){loadOptions();return true;}return false;});loadOptions();
    }
    private void loadOptions(){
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
        if(kind.equals("followups")||kind.equals("banquet")){
            text(CrmData.name(context),true);
            if(kind.equals("followups"))authorLabel=text(getString(R.string.cf_current),false);
            text(getString(kind.equals("banquet")?R.string.cf_banquet_detail:R.string.cf_contact_help),false);
        }
        for(var field:CrmForms.fields(kind)){
            if(kind.equals("followups")){
                if(field.key.equals("contact_id")&&CrmData.rows(context.get("contacts")).isEmpty())continue;
                if(field.key.equals("task_ids")){
                    if(id>0||!CrmData.canManageCustomer(context))continue;
                    text(getString(R.string.cf_task_help),false);
                }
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
            if(field.key.equals("email"))input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            input.setText(CrmData.text(form.get(field.key)));layout.addView(input);var fieldLayout=new LinearLayout.LayoutParams(-1,-2);fieldLayout.topMargin=dp(8);body.addView(layout,fieldLayout);inputs.put(field.key,layout);
            input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){if(!rendering){form.put(field.key,s.toString());layout.setError(null);}}public void afterTextChanged(Editable e){}});
        }else if(List.of("follow_channels","follow_outcomes","contacts","customerKind","businessKind","status","serviceStatus","memberships","entitlements").contains(field.type)){var dropdown=new CrmDropdown(this,field.label);dropdowns.put(field.key,dropdown);body.addView(dropdown.layout,new LinearLayout.LayoutParams(-1,-2));
        }else {MaterialButton button=secondary(field.label,()->choose(field));button.setMinHeight(dp(48));button.setMaxLines(3);button.setOnClickListener(v->{body.clearFocus();androidx.core.view.WindowCompat.getInsetsController(getWindow(),body).hide(androidx.core.view.WindowInsetsCompat.Type.ime());choose(field);});if (field.key.equals("employee_id")) button.setEnabled(false);
            choices.put(field.key,button);var p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);body.addView(button,p);}
        }
        if(kind.equals("customers")){MaterialCheckBox duplicate=new MaterialCheckBox(this);duplicate.setText(R.string.crm_duplicate);duplicate.setChecked(Boolean.TRUE.equals(form.get("acknowledge_duplicate")));duplicate.setOnCheckedChangeListener((v,checked)->form.put("acknowledge_duplicate",checked));body.addView(duplicate);}
        if(kind.equals("customers")||kind.equals("customerMemberships")){membershipEditor=new CrmMembershipEditor(this,(List<Map<String,Object>>)form.get("membership_selections"));body.addView(membershipEditor,new LinearLayout.LayoutParams(-1,-2));}
        if(kind.equals("followups"))text(getString(R.string.cf_saved_attach),false);
        rendering=false;updateChoices();
    }
    private void updateChoices(){for(var field:CrmForms.fields(kind))if(dropdowns.containsKey(field.key)){var options=fieldOptions(field);String value=CrmData.text(form.get(field.key));int label=CrmData.label(value);String display=label==0?value:getString(label);if(List.of("memberships","entitlements","contacts").contains(field.type))for(var option:options)if(CrmData.id(option.get("id"))==CrmData.id(form.get(field.key)))display=CrmData.name(option);var dropdown=dropdowns.get(field.key);dropdown.options(options,display,selected->{if("".equals(selected.get("id"))&&!field.key.equals("contact_id"))form.put(field.key,null);else form.put(field.key,selected.get("id"));if(field.key.equals("membership_id"))form.remove("entitlement_id");updateChoices();});if(field.type.equals("businessKind")){int fill=com.example.project_pandora.ui.task.TaskTagColors.color(this,CrmTypeStyles.index(CrmData.rows(meta.get("business_type_catalog")),value));dropdown.layout.setBoxBackgroundColor(fill);int foreground=com.example.project_pandora.ui.task.TaskTagColors.text(this,fill);dropdown.input.setTextColor(foreground);dropdown.layout.setDefaultHintTextColor(android.content.res.ColorStateList.valueOf(foreground));dropdown.layout.setEndIconTintList(android.content.res.ColorStateList.valueOf(foreground));}}
        for(var field:CrmForms.fields(kind))if(choices.containsKey(field.key)){
        Object value=form.get(field.key);String display="";if(field.type.equals("datetime"))display=CrmArchive.display(value);
        else if(field.type.equals("tags")){
            var names=new ArrayList<String>();
            if(value instanceof List<?>)for(Object selected:(List<?>)value)
                for(var tag:CrmData.rows(meta.get("customer_tags")))if(CrmData.id(selected)==CrmData.id(tag.get("id")))names.add(CrmData.name(tag));
            display=String.join("、",names);
        }else if(field.type.equals("date")&&List.of("employees","contracts").contains(kind)&&CrmData.text(value).isEmpty())display=getString(R.string.crm_unregistered);
        else if(value instanceof List<?>)display=getString(R.string.crm_selected,((List<?>)value).size());
        else if(value!=null){display=value.toString();int label=CrmData.label(display);if(label!=0)display=getString(label);if(field.type.equals("person"))for(var person:CrmData.rows(meta.get("people")))if(CrmData.id(person.get("id"))==CrmData.id(value))display=CrmData.name(person);}
        if(kind.equals("followups") && field.key.equals("task_ids")){
            var drafts=CrmPreparedTasks.payload(form.get("new_tasks"));
            var selected=form.get("task_names");
            if(!drafts.isEmpty())display=CrmData.name(drafts.get(0));
            else if(selected instanceof List<?> && !((List<?>)selected).isEmpty())display=((List<?>)selected).get(0).toString();
            else display="";
        }else if(field.key.equals("task_ids")&&!CrmPreparedTasks.payload(form.get("new_tasks")).isEmpty())display=display+" · "+getString(R.string.crm_prepared_count,CrmPreparedTasks.payload(form.get("new_tasks")).size());choices.get(field.key).setText(getString(field.label)+(display.isEmpty()?"":"："+display));if(field.type.equals("businessKind"))CrmTypeStyles.tint(choices.get(field.key),CrmData.rows(meta.get("business_type_catalog")),CrmData.text(value));
    }}
    private void choose(CrmForms.Field field){if(saving)return;
        if(field.type.equals("datetime")){pickTime(field);return;}
        if(field.type.equals("tags")){
            var tags=CrmData.rows(meta.get("customer_tags"));
            var existing=new HashSet<Long>();
            for(var tag:CrmData.rows(form.get("tags")))existing.add(CrmData.id(tag.get("id")));
            tags.removeIf(t->!CrmData.yes(t.get("enabled"))&&!existing.contains(CrmData.id(t.get("id"))));
            if(tags.isEmpty()){Toast.makeText(this,R.string.cf_tag_none,Toast.LENGTH_SHORT).show();return;}
            select(field,tags);return;
        }
        if(field.type.equals("person")||field.type.equals("people")){pendingField=field.key;var intent=new Intent(this,com.example.project_pandora.ui.task.TaskAssigneesActivity.class).putExtra("crm",true).putExtra("singleSelect",field.type.equals("person")).putExtra("allowEmpty",!field.required).putExtra("selectionTitle",getString(R.string.crm_choose,getString(field.label)));Object raw=form.get(field.key);long[] ids;
            if(raw instanceof List<?>){ids=new long[((List<?>)raw).size()];for(int i=0;i<ids.length;i++)ids[i]=CrmData.id(((List<?>)raw).get(i));}else ids=raw==null?new long[0]:new long[]{CrmData.id(raw)};
            if(field.key.equals("collaborator_ids")) intent.putExtra("excludedPersonId",CrmData.id(form.get("owner_id")));
            people.launch(intent.putExtra("selectedIds",ids));return;}
        if(field.type.equals("date")){
            Calendar chosen=Calendar.getInstance();
            try {
                var previous=java.time.LocalDate.parse(CrmData.text(form.get(field.key)));
                chosen.set(previous.getYear(),previous.getMonthValue()-1,previous.getDayOfMonth());
            } catch(java.time.format.DateTimeParseException ignored){}
            var dialog=com.example.project_pandora.ui.widget.QuickDatePickerDialog.create(this,chosen,date->{
                form.put(field.key,java.time.LocalDate.of(date.get(Calendar.YEAR),date.get(Calendar.MONTH)+1,date.get(Calendar.DAY_OF_MONTH)).toString());
                updateChoices();
            });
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
            else {var members=new LinkedHashSet<Long>();members.add(CrmData.id(form.get("owner_id")));Object participants=form.get("participant_ids");if(participants instanceof List<?>)for(Object person:(List<?>)participants)members.add(CrmData.id(person));members.remove(0L);if(kind.equals("followups"))members.clear();intent=new Intent(this,CrmTaskPickerActivity.class).putExtra("singleSelect",kind.equals("followups")).putExtra("allowNewTasks",true).putExtra("businessMemberIds",members.stream().mapToLong(Long::longValue).toArray()).putExtra("taskDrafts",new Gson().toJson(CrmPreparedTasks.payload(form.get("new_tasks"))));}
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
        else if(field.type.equals("businessKind")){Object raw=meta.get("business_types");if(raw instanceof List<?>)for(Object value:(List<?>)raw)options.add(option(value,value.toString()));}
        else if(field.type.equals("status")||field.type.equals("serviceStatus")){for(String value:List.of("PLANNED","IN_PROGRESS","COMPLETED","CANCELLED"))if(!value.equals("IN_PROGRESS")||field.type.equals("status"))options.add(option(value,getString(CrmData.label(value))));}
        else {options.addAll(CrmData.rows(context.get(field.type)));if(field.type.equals("entitlements"))options.removeIf(row->CrmData.id(row.get("membership_id"))!=CrmData.id(form.get("membership_id")));}
        return options;
    }
    private Map<String,Object> option(Object value,String name){var row=new HashMap<String,Object>();row.put("id",value);row.put("name",name);return row;}
    private void select(CrmForms.Field field,List<Map<String,Object>> options){if(options.isEmpty()){Toast.makeText(this,R.string.crm_no_options,Toast.LENGTH_SHORT).show();return;}
        String[] names=options.stream().map(CrmData::name).toArray(String[]::new);boolean multi=List.of("customers","tasks","tags").contains(field.type);var builder=new MaterialAlertDialogBuilder(this).setTitle(getString(R.string.crm_choose,getString(field.label))).setNegativeButton(R.string.crm_cancel,null);
        if(multi){var selected=new LinkedHashSet<Long>();Object raw=form.get(field.key);if(raw instanceof List<?>)for(Object value:(List<?>)raw)selected.add(CrmData.id(value));boolean[] checked=new boolean[options.size()];for(int i=0;i<checked.length;i++)checked[i]=selected.contains(CrmData.id(options.get(i).get("id")));
            builder.setMultiChoiceItems(names,checked,(dialog,index,on)->{long selectedId=CrmData.id(options.get(index).get("id"));if(on)selected.add(selectedId);else selected.remove(selectedId);}).setPositiveButton(R.string.crm_confirm,(d,w)->{form.put(field.key,new ArrayList<>(selected));updateChoices();});
        }else builder.setItems(names,(d,index)->{form.put(field.key,options.get(index).get("id"));if(field.key.equals("membership_id"))form.remove("entitlement_id");updateChoices();});builder.show();
    }
    private void save(){if(saving)return;for(var field:CrmForms.fields(kind)){Object value=form.get(field.key);if(field.required&&(value==null||value.toString().trim().isEmpty())){status.setText(getString(R.string.crm_required,getString(field.label)));if(inputs.containsKey(field.key))inputs.get(field.key).setError(getString(R.string.crm_required,getString(field.label)));return;}}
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
        if(kind.equals("banquet")){
            String guests=CrmData.text(form.get("guests")).trim();
            if(!guests.isEmpty()&&!guests.matches("([1-9]|10)")){inputs.get("guests").setError(getString(R.string.cf_guest_error));return;}
            String date=CrmData.text(form.get("occurred_on"));
            if(date.isEmpty()&&(!guests.isEmpty()||!CrmData.text(form.get("venue")).isEmpty()||!CrmData.text(form.get("notes")).isEmpty())
                    ||!date.isEmpty()&&LocalDate.parse(date).isAfter(CrmArchive.now().toLocalDate())){
                status.setText(R.string.cf_date_error);return;
            }
        }
        String path=kind.equals("collaborators")?"crm/customers/"+id+"/collaborators":kind.equals("customerMemberships")?"crm/customers/"+parent+"/membership-selections":List.of("contacts","memberships","entitlements","services").contains(kind)?"crm/customers/"+parent+"/"+kind:"crm/"+kind+(id>0?"/"+id:"");
        if(kind.equals("followups")||kind.equals("banquet"))path="crm/customers/"+parent+"/"+kind+(id>0?"/"+id:"");
        saving=true;save.setEnabled(false);status.setText(R.string.crm_saving);var payload=CrmForms.payload(kind,form);
        requests.add((id>0||kind.equals("customerMemberships")||kind.equals("banquet")?api.update(path,payload):api.create(path,payload)).subscribeOn(Schedulers.io()).timeout(25,java.util.concurrent.TimeUnit.SECONDS).observeOn(AndroidSchedulers.mainThread()).subscribe(response->{saving=false;save.setEnabled(true);if(response.isSuccess()){var result=CrmData.map(response.getData());int pending=0;for(var task:CrmData.rows(result.get("task_submissions")))if("PENDING".equals(task.get("approvalstatus")))pending++;Toast.makeText(this,pending==0?getString(R.string.crm_saved):getString(kind.equals("followups")?R.string.cf_saved_pending:R.string.crm_pending_tasks_saved,pending),Toast.LENGTH_LONG).show();finish();}else status.setText(getString(R.string.crm_save_error,response.getMessage()));},error->{saving=false;save.setEnabled(true);status.setText(getString(R.string.crm_save_error,com.example.project_pandora.core.util.NetworkErrorClassifier.classify(error)));}));
    }
    private void pickTime(CrmForms.Field field){
        var previous=CrmArchive.parse(form.get(field.key));
        var initial=previous==null?CrmArchive.now().plusDays(field.required?0:1):previous;
        var calendar=Calendar.getInstance();
        calendar.set(initial.getYear(),initial.getMonthValue()-1,initial.getDayOfMonth());
        var picker=com.example.project_pandora.ui.widget.QuickDatePickerDialog.create(this,calendar,date->
                new android.app.TimePickerDialog(this,(v,hour,minute)->{
                    var value=java.time.LocalDateTime.of(date.get(Calendar.YEAR),date.get(Calendar.MONTH)+1,
                            date.get(Calendar.DAY_OF_MONTH),hour,minute);
                    form.put(field.key,value.toString());updateChoices();
                },initial.getHour(),initial.getMinute(),true).show());
        if(!field.required&&previous!=null)picker.setButton(android.content.DialogInterface.BUTTON_NEUTRAL,
                getString(R.string.cf_clear),(d,w)->{form.put(field.key,"");inputs.get("next_action").getEditText().setText("");updateChoices();});
        picker.show();
    }
    private void leave(){if(saving)return;if(new Gson().toJson(CrmForms.payload(kind,form)).equals(original)){finish();return;}new MaterialAlertDialogBuilder(this).setMessage(R.string.crm_unsaved).setNegativeButton(R.string.crm_cancel,null).setPositiveButton(R.string.crm_discard,(d,w)->finish()).show();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("form",new Gson().toJson(form));state.putString("original",original);state.putString("pending",pendingField);}
}

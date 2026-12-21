package com.example.project_pandora.ui.crm;
import android.os.Bundle;
import android.content.Intent;
import android.widget.*;
import android.view.View;
import com.example.project_pandora.R;
import com.example.project_pandora.core.network.TokenManager;
import com.example.project_pandora.core.util.TaskTags;
import com.example.project_pandora.repository.TaskRepository;
import com.example.project_pandora.ui.task.*;
import com.example.project_pandora.ui.widget.*;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.*;
import com.google.gson.Gson;
import java.util.*;
import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.disposables.SerialDisposable;

/** Full-page task selection using original task query/filter rules and the standard record typography. */
public final class CrmTaskPickerActivity extends CrmScreen {
    private final TaskDetailFilter.Query query=new TaskDetailFilter.Query();
    private final LinkedHashSet<Long> selected=new LinkedHashSet<>(),members=new LinkedHashSet<>();
    private final List<Map<String,Object>> tasks=new ArrayList<>(),drafts=new ArrayList<>();
    private final SerialDisposable loading=new SerialDisposable();private final Gson gson=new Gson();
    private LinearLayout panel;private MaterialButton toggle,confirm,assignee,from,to;private TextView count;
    private CrmDropdown status,tags;private boolean single,allowNew,ready;private int editingDraft=-1;private Long actor;private String assigneeLabel;
    private long customerId;
    private boolean savingCustomerLinks;
    private boolean customerRevisionConflict;
    private final androidx.activity.result.ActivityResultLauncher<Intent> newTask=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),result->{if(result.getResultCode()!=RESULT_OK||result.getData()==null)return;var task=CrmPreparedTasks.payload(List.of(gson.fromJson(result.getData().getStringExtra("taskDraft"),Map.class))).get(0);if(task.isEmpty())return;if(single){selected.clear();drafts.clear();}if(editingDraft>=0&&editingDraft<drafts.size())drafts.set(editingDraft,task);else drafts.add(task);editingDraft=-1;render();});
    @Override protected void onCreate(Bundle state){super.onCreate(state);actor=TokenManager.getInstance(this).getUserId();single=getIntent().getBooleanExtra("singleSelect",false);allowNew=getIntent().getBooleanExtra("allowNewTasks",false);toolbar.setTitle(R.string.crm_task_picker);
        customerId=getIntent().getLongExtra("customerId",0);
        if (customerId>0) toolbar.setTitle(R.string.crm_choose_existing_tasks);
        customerRevisionConflict=state!=null && state.getBoolean("customerRevisionConflict");
        long[] ids=state==null?getIntent().getLongArrayExtra("selectedIds"):state.getLongArray("selectedIds");if(ids!=null)for(long id:ids)selected.add(id);long[] people=getIntent().getLongArrayExtra("businessMemberIds");if(people!=null)for(long id:people)members.add(id);
        String json=state==null?getIntent().getStringExtra("taskDrafts"):state.getString("taskDrafts");if(json!=null)drafts.addAll(CrmPreparedTasks.payload(gson.fromJson(json,List.class)));
        assigneeLabel=state==null?getString(R.string.crm_all_assignees):state.getString("assigneeLabel",getString(R.string.crm_all_assignees));
        if(state!=null){query.keyword=state.getString("keyword","");query.status=state.getString("status","");query.from=state.getString("from","");query.to=state.getString("to","");if(state.containsKey("assignee"))query.assignee=state.getLong("assignee");if(state.containsKey("tag"))query.tag=state.getLong("tag");editingDraft=state.getInt("editingDraft",-1);}
        toolbar.inflateMenu(R.menu.menu_crm_reload);toolbar.setOnMenuItemClickListener(item->{if(item.getItemId()==R.id.action_crm_reload){load();return true;}return false;});
        var actions=new SpacedActionRow(this);toggle=secondary(R.string.log_filter_action,()->{panel.setVisibility(panel.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);render();});toggle.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_END);toggle.setIconSize(dp(16));toggle.setIconTint(toggle.getTextColors());actions.addView(toggle);actions.addView(secondary(R.string.crm_clear_selection,()->{selected.clear();if(single)drafts.clear();render();}));controls.addView(actions);
        var search=new TextInputLayout(this);search.setHint(R.string.crm_task_keyword);var input=new TextInputEditText(search.getContext());input.setSingleLine(true);input.setText(query.keyword);search.addView(input);controls.addView(search);
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setVisibility(state!=null&&state.getBoolean("filtersOpen")?View.VISIBLE:View.GONE);controls.addView(panel);
        status=new CrmDropdown(this,R.string.crm_task_status);var states=new ArrayList<Map<String,Object>>();states.add(Map.of("id","","name",getString(R.string.crm_all_statuses)));for(String value:List.of("IN_PROGRESS","COMPLETED"))states.add(Map.of("id",value,"name",getString(CrmData.label(value))));status.options(states,query.status.isEmpty()?getString(R.string.crm_all_statuses):getString(CrmData.label(query.status)),row->{query.status=CrmData.text(row.get("id"));render();});panel.addView(status.layout);
        tags=new CrmDropdown(this,R.string.crm_task_tags);panel.addView(tags.layout);
        var dates=new SpacedActionRow(this);assignee=secondary(R.string.crm_all_assignees,()->pick("task_assignee",new Intent(this,TaskAssigneesActivity.class).putExtra("crm",true).putExtra("singleSelect",true).putExtra("allowEmpty",true).putExtra("selectedIds",query.assignee==null?new long[0]:new long[]{query.assignee})));assignee.setText(assigneeLabel);dates.addView(assignee);from=secondary(R.string.crm_start,()->date(true));to=secondary(R.string.crm_end,()->date(false));dates.addView(from);dates.addView(to);dates.addView(textAction(R.string.crm_reset,()->{query.status="";query.assignee=null;query.tag=null;query.from="";query.to="";query.keyword="";input.setText("");status.input.setText(getString(R.string.crm_all_statuses),false);assigneeLabel=getString(R.string.crm_all_assignees);assignee.setText(assigneeLabel);renderTags();render();}));panel.addView(dates);
        count=new TextView(this);count.setTextAppearance(R.style.TextAppearance_Pandora_BodySmall);controls.addView(count);confirm=button(customerId>0?R.string.crm_save_customer_tasks:R.string.crm_confirm,this::finishSelection);confirm.setEnabled(false);controls.addView(confirm);if(allowNew)controls.addView(button(R.string.crm_prepare_task,()->editDraft(-1)));
        observeSelection("task_assignee",data->{long[] chosen=data.getLongArrayExtra("selectedIds");if(chosen==null)return;query.assignee=chosen.length==0?null:chosen[0];var names=data.getStringArrayListExtra("selectedNames");assigneeLabel=names==null||names.isEmpty()?getString(R.string.crm_all_assignees):names.get(0);assignee.setText(assigneeLabel);render();});
        input.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){query.keyword=s.toString();render();}public void afterTextChanged(android.text.Editable e){}});
    }
    @Override protected void onResume(){super.onResume();load();}
    private void load(){if(savingCustomerLinks)return;ready=false;confirm.setEnabled(false);status().setText(R.string.crm_loading);var repo=new TaskRepository(this);loading.set(Observable.zip(repo.listTasksExtended(null,actor,null,true),repo.listTasksExtended(null,null,actor,true),TaskDetailFilter::merge).observeOn(AndroidSchedulers.mainThread()).subscribe(rows->{tasks.clear();tasks.addAll(rows);ready=true;if (customerRevisionConflict) status().setText(R.string.crm_customer_task_conflict);else status().setText("");renderTags();render();},error->{status().setText(getString(R.string.crm_error,com.example.project_pandora.core.util.NetworkErrorClassifier.classify(error)));}));}
    private TextView status(){return super.status;}
    private void renderTags(){var options=new ArrayList<Map<String,Object>>();options.add(Map.of("id",0,"name",getString(R.string.crm_all_tags)));var seen=new HashSet<Long>();String label=getString(R.string.crm_all_tags);for(var task:tasks)for(var tag:TaskTags.of(task)){long id=CrmData.id(TaskTags.value(tag,"id"));if(seen.add(id))options.add(Map.of("id",id,"name","#"+TaskTags.value(tag,"name")));if(Objects.equals(query.tag,id))label="#"+TaskTags.value(tag,"name");}if(query.tag!=null&&!seen.contains(query.tag)){label=getString(R.string.crm_stale_filter);options.add(Map.of("id",query.tag,"name",label));}tags.options(options,label,row->{long id=CrmData.id(row.get("id"));query.tag=id==0?null:id;render();});}
    private void render(){if(count==null)return;boolean open=panel.getVisibility()==View.VISIBLE;int active=(query.assignee==null?0:1)+(query.tag==null?0:1)+(query.status.isEmpty()?0:1)+(query.from.isEmpty()?0:1)+(query.to.isEmpty()?0:1);com.example.project_pandora.ui.widget.FilterActions.bind(toggle,open,active);from.setText(getString(R.string.crm_start)+(query.from.isEmpty()?"":"："+query.from));to.setText(getString(R.string.crm_end)+(query.to.isEmpty()?"":"："+query.to));
        count.setText(customerId>0?getString(R.string.crm_selected,selected.size()):getString(R.string.crm_task_selection_count,selected.size(),drafts.size()));
        if(!ready)return;
        confirm.setEnabled(!savingCustomerLinks && !customerRevisionConflict);
        body.removeAllViews();
        for(int index=0;index<drafts.size();index++){final int position=index;var draft=drafts.get(index);var card=CrmRecordCards.selection(this,body,getString(R.string.crm_task_prepared,CrmData.name(draft))+"\n"+taskTime(draft.get("startTime"))+" — "+taskTime(draft.get("endTime")),false,false,()->editDraft(position));card.setOnLongClickListener(v->{var menu=new androidx.appcompat.widget.PopupMenu(this,card);menu.getMenu().add(R.string.crm_remove_selection).setOnMenuItemClickListener(item->{drafts.remove(position);render();return true;});menu.show();return true;});}
        var rows=CrmTaskSelection.apply(tasks,actor,query,members);for(var row:rows){long id=CrmData.id(row.get("id"));CrmRecordCards.selection(this,body,(selected.contains(id)?getString(R.string.crm_selected_mark,CrmData.name(row)):CrmData.name(row))+"\n"+TaskDetailFilter.assigneeNames(row)+"\n"+getString(R.string.crm_task_time,taskTime(TaskTags.value(row,"start_time")),taskTime(TaskTags.value(row,"end_time"))),true,selected.contains(id),()->{if(!selected.remove(id)){if(single){selected.clear();drafts.clear();}selected.add(id);}render();});}if(rows.isEmpty())text(getString(R.string.crm_empty),false);
    }
    private String taskTime(Object raw){
        String local=com.example.project_pandora.core.util.DateCompat.toLocalDateTime(raw);
        return local==null?getString(R.string.crm_unregistered):local;
    }
    private void editDraft(int index){editingDraft=index;var intent=new Intent(this,TaskCreateActivity.class).putExtra("returnTaskDraft",true);if(index>=0)intent.putExtra("taskDraft",gson.toJson(drafts.get(index)));if(!members.isEmpty())intent.putExtra("assigneeId",members.iterator().next());newTask.launch(intent);}
    private void date(boolean start){Calendar initial=Calendar.getInstance();String value=start?query.from:query.to;try{var date=java.time.LocalDate.parse(value);initial.set(date.getYear(),date.getMonthValue()-1,date.getDayOfMonth());}catch(Exception ignored){}QuickDatePickerDialog.create(this,initial,date->{String chosen=java.time.LocalDate.of(date.get(Calendar.YEAR),date.get(Calendar.MONTH)+1,date.get(Calendar.DAY_OF_MONTH)).toString();if(start&&!query.to.isEmpty()&&chosen.compareTo(query.to)>0||!start&&!query.from.isEmpty()&&chosen.compareTo(query.from)<0){status().setText(R.string.crm_invalid_period);return;}status().setText("");if(start)query.from=chosen;else query.to=chosen;render();}).show();}
    private void finishSelection(){
        if(customerId>0){saveCustomerLinks();return;}
        var names=new ArrayList<String>();for(long id:selected)names.add(tasks.stream().filter(row->CrmData.id(row.get("id"))==id).map(CrmData::name).findFirst().orElse(Long.toString(id)));setResult(RESULT_OK,new Intent().putExtra("selectedIds",selected.stream().mapToLong(Long::longValue).toArray()).putStringArrayListExtra("selectedNames",names).putExtra("taskDrafts",gson.toJson(drafts)));finish();
    }

    private void saveCustomerLinks() {
        if (savingCustomerLinks || customerRevisionConflict || !ready) return;
        savingCustomerLinks=true;
        confirm.setEnabled(false);
        status().setText(R.string.crm_saving);
        Map<String,Object> payload=Map.of("revision",getIntent().getLongExtra("customerRevision",-1),
                "task_ids",new ArrayList<>(selected));
        requests.add(api.update("crm/customers/"+customerId+"/tasks",payload)
                .timeout(25,java.util.concurrent.TimeUnit.SECONDS)
                .subscribeOn(io.reactivex.rxjava3.schedulers.Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(response->{
                    if(response.isSuccess()){
                        Toast.makeText(this,R.string.crm_saved,Toast.LENGTH_SHORT).show();
                        finish();
                    }else showCustomerLinkError(response.getCode(),response.getMessage());
                },error->showCustomerLinkError(error instanceof retrofit2.HttpException
                        ? ((retrofit2.HttpException)error).code() : 0,
                        com.example.project_pandora.core.util.NetworkErrorClassifier.classify(error))));
    }

    private void showCustomerLinkError(int code,String message) {
        savingCustomerLinks=false;
        customerRevisionConflict=code==409;
        confirm.setEnabled(!customerRevisionConflict);
        int label=code==409?R.string.crm_customer_task_conflict
                :code==404||code==405?R.string.crm_task_links_need_server_update:CrmLoadPolicy.message(code);
        if (label!=0) status().setText(label);
        else status().setText(getString(R.string.crm_save_error,message));
    }

    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putLongArray("selectedIds",selected.stream().mapToLong(Long::longValue).toArray());state.putString("taskDrafts",gson.toJson(drafts));state.putString("assigneeLabel",assigneeLabel);state.putString("keyword",query.keyword);state.putString("status",query.status);state.putString("from",query.from);state.putString("to",query.to);if(query.assignee!=null)state.putLong("assignee",query.assignee);if(query.tag!=null)state.putLong("tag",query.tag);state.putInt("editingDraft",editingDraft);state.putBoolean("filtersOpen",panel.getVisibility()==View.VISIBLE);state.putBoolean("customerRevisionConflict",customerRevisionConflict);}
    @Override protected void onDestroy(){loading.dispose();super.onDestroy();}
}

package com.example.project_pandora.ui.crm;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;
import com.example.project_pandora.R;
import com.google.gson.Gson;
import java.util.*;
import io.reactivex.rxjava3.schedulers.Schedulers;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import okhttp3.*;

public class CrmDetailActivity extends CrmScreen {
    private String kind;private long id;private Map<String,Object> data=new LinkedHashMap<>();
    private Map<String,Object> downloadFile;private boolean uploading;
    private CrmDetailBusinesses businessSection;
    private Bundle businessState;
    private CrmTimeline timeline;
    private Bundle timelineState;
    private boolean deleting;
    private long savedCallback;
    private final androidx.activity.result.ActivityResultLauncher<Intent> callbackEditor=registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),result->{
                if(result.getResultCode()==RESULT_OK && result.getData()!=null)
                    savedCallback=result.getData().getLongExtra("callbackId",0);
            });
    private final CrmContractRefresh contractRefresh=new CrmContractRefresh();
    private android.view.MenuItem addAction;
    private final io.reactivex.rxjava3.disposables.SerialDisposable detailRequest=new io.reactivex.rxjava3.disposables.SerialDisposable();
    private com.google.android.material.button.MaterialButton editAction;
    private final androidx.activity.result.ActivityResultLauncher<String[]> chooseFile=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)upload(uri);});
    private final androidx.activity.result.ActivityResultLauncher<String> saveFile=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream"),uri->{if(uri!=null&&downloadFile!=null)download(uri,downloadFile);});
    @Override protected void onCreate(Bundle state){super.onCreate(state);kind=getIntent().getStringExtra("kind");if("businesses".equals(kind)){finish();return;}id=getIntent().getLongExtra("id",0);if(state!=null&&state.containsKey("download"))downloadFile=CrmData.map(new Gson().fromJson(state.getString("download"),Map.class));toolbar.setTitle("customers".equals(kind)?R.string.crm_customers:R.string.crm_title);
        if(state!=null)businessState=state.getBundle("crm_business_filters");
        if(state!=null){
            timelineState=state.getBundle("timeline");
            savedCallback=state.getLong("savedCallback");
        }
        requests.add(detailRequest);
        body.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this,R.color.color_surface));
        toolbar.inflateMenu(R.menu.menu_crm_reload);toolbar.setOnMenuItemClickListener(item->{if(item.getItemId()==R.id.action_crm_reload){load();return true;}return false;});
        if (!"customers".equals(kind)) {
            var actions=new com.example.project_pandora.ui.widget.SpacedActionRow(this);
            actions.setPadding(0,dp(8),0,dp(4));
            editAction=secondary(R.string.crm_edit,()->edit(kind,data));
            editAction.setVisibility(android.view.View.GONE);
            actions.addView(editAction);
            controls.addView(actions,new android.widget.LinearLayout.LayoutParams(-1,-2));
        }
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);if(downloadFile!=null)state.putString("download",new Gson().toJson(downloadFile));
        state.putBundle("crm_business_filters",businessSection==null?businessState:businessSection.state());
        state.putBundle("timeline",timeline==null?timelineState:timeline.state());
        state.putLong("savedCallback",savedCallback);
    }
    @Override protected void onResume(){super.onResume();if(!isFinishing()&&!deleting)load();}
    @Override protected void onPause(){contractRefresh.stop();super.onPause();}
    private void load(){
        contractRefresh.stop();
        if(businessSection!=null)businessState=businessSection.state();
        if(timeline!=null)timelineState=timeline.state();
        timeline=null;
        businessSection=null;
        detailRequest.set(null);
        body.removeAllViews();
        if(addAction!=null)addAction.setVisible(false);
        if (editAction!=null) editAction.setVisibility(android.view.View.GONE);
        var request=api.get("crm/"+kind+"/"+id);
        if ("employees".equals(kind)) {
            request=io.reactivex.rxjava3.core.Observable.zip(request,api.get("crm/meta"),(record,meta)->{
                if(!record.isSuccess())return record;
                if(!meta.isSuccess())return meta;
                var detail=CrmData.map(record.getData());
                detail.put("_catalog",CrmData.map(meta.getData()).get("business_type_catalog"));
                record.setData(detail);
                return record;
            });
        }
        if ("customers".equals(kind)) request=request.flatMap(record->{
            if (!record.isSuccess()) return io.reactivex.rxjava3.core.Observable.just(record);
            var detail=CrmData.map(record.getData());
            long owner=CrmData.id(detail.get("owner_id"));
            if (owner<=0 || !CrmData.customerOwnerName(detail).isEmpty())
                return io.reactivex.rxjava3.core.Observable.just(record);
            String listedName=getIntent().getStringExtra("ownerName");
            if (owner==getIntent().getLongExtra("ownerId",0) && listedName!=null && !listedName.trim().isEmpty()) {
                detail.put("owner_name",listedName);
                record.setData(detail);
                return io.reactivex.rxjava3.core.Observable.just(record);
            }
            return api.get("crm/meta").timeout(5,java.util.concurrent.TimeUnit.SECONDS).map(meta->{
                if (meta.isSuccess()) {
                    String name=CrmData.personName(CrmData.rows(CrmData.map(meta.getData()).get("people")),owner);
                    if (!name.isEmpty()) {
                        detail.put("owner_name",name);
                        record.setData(detail);
                    }
                }
                return record;
            }).onErrorReturnItem(record);
        });
        detailRequest.set(call(request,raw->{
            data=CrmData.map(raw);
            render();
            if("contracts".equals(kind)&&getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))contractRefresh.start(api,"crm/contracts/"+id,raw,fresh->{
                int y=((android.widget.ScrollView)findViewById(R.id.crmPageScroll)).getScrollY();
                status.setText("");data=CrmData.map(fresh);render();
                ((android.widget.ScrollView)findViewById(R.id.crmPageScroll)).post(()->((android.widget.ScrollView)findViewById(R.id.crmPageScroll)).scrollTo(0,y));
            },code->{
                if(code==401||code==403||code==404){data.clear();body.removeAllViews();editAction.setVisibility(android.view.View.GONE);}
                int label=CrmLoadPolicy.message(code);status.setText(label==0?R.string.contract_sync_error:label);
            });
            if(savedCallback>0 && timeline!=null){
                timeline.focus(savedCallback);
                savedCallback=0;
            }else restoreReadingPosition();
        },error->data.clear()));
    }
    private void edit(String formKind,Map<String,Object> record){
        var context=new LinkedHashMap<>(data);
        if(kind.equals("customers")){
            for(String key:List.of("followups","orders","services","direct_tasks","follow_summary","open_contacts"))context.remove(key);
            if(record==data)record=context;
        }
        Intent editor=new Intent(this,CrmEditActivity.class).putExtra("kind",formKind)
                .putExtra("record",new Gson().toJson(record)).putExtra("parent_id",id)
                .putExtra("context",new Gson().toJson(context));
        startActivity(editor);
    }
    private void render(){body.removeAllViews();
        if(kind.equals("customers")){
            showCustomerProfile();
            return;
        }
        toolbar.setTitle(CrmData.name(data).isEmpty()?getString(R.string.crm_title):CrmData.name(data));
        section(R.string.crm_basic_info);if(!kind.equals("employees"))text(getString(R.string.crm_count_id,id),false);
        editAction.setVisibility(CrmData.yes(data.get("can_edit"))?android.view.View.VISIBLE:android.view.View.GONE);
        if(kind.equals("services")){String[] serviceFields={"occurred_on","status","quantity","venue","guests","membership_name","entitlement_name","notes"};int[] serviceLabels={R.string.crm_date,R.string.crm_status_label,R.string.crm_quantity,R.string.cf_venue,R.string.cf_guests,R.string.crm_membership,R.string.crm_entitlement,R.string.crm_notes};for(int i=0;i<serviceFields.length;i++){String value=CrmData.text(data.get(serviceFields[i]));if(!value.isEmpty()){int label=CrmData.label(value);text(getString(serviceLabels[i])+"："+(label==0?value:getString(label)),false);}}section(R.string.crm_link_customers);link(CrmData.text(data.get("customer_name")),()->open("customers",CrmData.id(data.get("customer_id"))));return;}
        String[] keys={"kind","status","phone","email","address","source","external_id","starts_on","ends_on","notes","owner_name"};int[] labels={kind.equals("businesses")?R.string.crm_business_kind:R.string.crm_customer_kind,R.string.crm_status_label,R.string.crm_phone,R.string.crm_email,R.string.crm_address,R.string.crm_source,R.string.crm_external,R.string.crm_start,R.string.crm_end,R.string.crm_notes,R.string.crm_owner};
        for(int i=0;i<keys.length;i++){if(kind.equals("contracts")&&List.of("starts_on","ends_on","notes").contains(keys[i]))continue;String value=CrmData.text(data.get(keys[i]));if(keys[i].equals("source")&&value.startsWith("CODEX_CRM_"))value=getString(R.string.crm_manual_source);if(kind.equals("businesses")&&keys[i].equals("owner_name"))continue;if(!value.isEmpty()){int resource=CrmData.label(value);text(getString(labels[i])+"："+(resource==0?value:getString(resource)),false);}}
        if(kind.equals("businesses")){section(R.string.crm_owner);link(CrmData.text(data.get("owner_name")),()->open("employees",CrmData.id(data.get("owner_id"))));links("customers",R.string.crm_link_customers,"customers");links("participants",R.string.crm_participants,"employees");section(R.string.crm_link_tasks);if(CrmData.yes(data.get("can_edit")))body.addView(button(R.string.crm_create_task,()->startActivity(new Intent(this,com.example.project_pandora.ui.task.TaskCreateActivity.class).putExtra("businessId",id).putExtra("assigneeId",CrmData.id(data.get("owner_id"))))));
            for(var task:CrmData.rows(data.get("tasks"))) {
                link(CrmData.name(task),()->startActivity(new Intent(this,com.example.project_pandora.ui.task.TaskDetailActivity.class)
                        .putExtra("taskId",CrmData.id(task.get("id")))));
            }
        }else if(kind.equals("employees")){
            var person=CrmData.map(data.get("person"));toolbar.setTitle(CrmData.name(person));text(CrmDirectoryUi.summary(this,person),false);
            var profiles=CrmData.rows(data.get("profile"));
            if(CrmData.yes(data.get("can_read_profile"))||!profiles.isEmpty()){
                Map<String,Object> profile=profiles.isEmpty()?Map.of():profiles.get(0);
                field(R.string.crm_hired_on,profile.get("hired_on"));
                field(R.string.crm_left_on,profile.get("left_on"));
            }
            section(R.string.crm_duties);
            if(CrmData.rows(data.get("profile")).isEmpty())text(getString(R.string.crm_no_profile),false);
            for(var profile:CrmData.rows(data.get("profile"))){text(CrmData.text(profile.get("duties")),false);text(CrmData.text(profile.get("business_identity")),false);}
            group("services",R.string.crm_services,false);
            showEmployeeContracts();
            if(CrmData.yes(data.get("can_contract_create")))body.addView(button(R.string.crm_add,()->edit("contracts",Map.of("employee_id",id))));
        }else if(kind.equals("contracts")){
            var expiry=text(CrmContractExpiry.label(this,data),true);
            if(CrmContractExpiry.warning(data))expiry.setTextColor(androidx.core.content.ContextCompat.getColor(this,R.color.color_error));
            showContractParty(R.string.crm_contract_parties_a,CrmForms.PARTY_A);
            showContractParty(R.string.crm_contract_parties_b,CrmForms.PARTY_B);
            section(R.string.crm_contract_term);
            field(R.string.crm_contract_signed,data.get("signed_on"));
            field(R.string.crm_effective_date,data.get("starts_on"));
            field(R.string.crm_contract_end,data.get("ends_on"));
            section(R.string.crm_contract_duties);
            String duties=CrmData.text(data.get("duties"));
            text(registered(duties),false);
            section(R.string.crm_contract_compensation);
            text(registered(data.get("compensation")),false);
            field(R.string.crm_compensation_amount,data.get("compensation_amount"));
            field(R.string.crm_compensation_currency,data.get("compensation_currency"));
            field(R.string.crm_compensation_period,compensationLabel(data.get("compensation_period")));
            field(R.string.crm_compensation_tax_basis,compensationLabel(data.get("compensation_tax_basis")));
            String notes=CrmData.text(data.get("notes"));
            if(!notes.trim().isEmpty()){
                section(R.string.crm_notes);
                text(notes,false);
            }
            section(R.string.crm_attachment);
            if(CrmData.yes(data.get("can_edit")))body.addView(button(R.string.crm_upload,()->{if(!uploading)chooseFile.launch(new String[]{"application/pdf","image/png","image/jpeg"});}));
            var attachments=CrmData.rows(data.get("attachments"));
            if(attachments.isEmpty())text(getString(R.string.crm_no_attachments),false);
            for(var file:attachments)link(getString(R.string.crm_download)+" · "+CrmData.name(file),()->{downloadFile=file;saveFile.launch(CrmData.name(file));});
        }
    }
    private void module(String key,int title,String summary,boolean group){
        CrmArchiveViews.divider(body,group);
        CrmArchiveViews.module(body,title,summary,()->startActivity(
                new Intent(this,CrmDetailActivity.class).putExtra("kind","customers")
                        .putExtra("id",id).putExtra("module",key)));
    }

    private String count(String key){return getString(R.string.ca_count,CrmData.rows(data.get(key)).size());}

    private void recordTitle(int label,String key,int addLabel,boolean allowed){
        toolbar.setTitle(getString(R.string.ca_title,getString(label),CrmData.rows(data.get(key)).size()));
        if(!allowed)return;
        if(addAction==null){
            var icon=androidx.appcompat.content.res.AppCompatResources.getDrawable(this,R.drawable.ic_add).mutate();
            icon.setTint(androidx.core.content.ContextCompat.getColor(this,R.color.color_accent));
            addAction=toolbar.getMenu().add(addLabel).setIcon(icon);
            addAction.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
            addAction.setOnMenuItemClickListener(item->{edit(key,Map.of());return true;});
        }
        addAction.setVisible(true);
    }

    private void showCustomerProfile() {
        boolean canManage=CrmData.canManageCustomer(data);
        String page=getIntent().getStringExtra("module");
        if(page!=null)switch(page){
            case "followups":
                recordTitle(R.string.cf_follow,page,R.string.cf_write,CrmData.yes(data.get("can_follow")));
                showFollowups();return;
            case "services":
                recordTitle(R.string.cf_delivery,page,R.string.crm_record_delivery,canManage);
                group(page,R.string.cf_delivery,false);return;
            case "direct_tasks":
                toolbar.setTitle(R.string.crm_link_tasks);
                showCustomerTasks(canManage);return;
            case "memberships":
                toolbar.setTitle(R.string.crm_memberships);
                group("memberships",R.string.crm_memberships,canManage);
                group("entitlements",R.string.crm_entitlements,false);
                showMallMember();return;
            case "orders":
                toolbar.setTitle(R.string.ca_orders);
                showOrders();return;
            case "profile":
                toolbar.setTitle(R.string.crm_customer_profile);
                showProfileFields();return;
            case "contacts":
                toolbar.setTitle(R.string.crm_contacts);
                if(CrmData.yes(data.get("can_contact")))
                    group("contacts",R.string.crm_contacts,canManage&&"ENTERPRISE".equals(data.get("kind")));
                else text(getString(R.string.crm_contact_hidden),false);
                return;
        }
        CrmProfileCards.customer(body,data,null);
        var shortcuts=new com.example.project_pandora.ui.widget.SpacedActionRow(this);
        if(canManage){
            var manage=button(R.string.crm_manage_collaborators,()->edit("collaborators",data));
            manage.setEnabled(data.get("collaborator_ids") instanceof List<?>);
            shortcuts.addView(manage);
        }
        String phone=CrmData.text(data.get("phone")).trim();
        if(!phone.isEmpty()&&CrmData.yes(data.get("can_contact")))shortcuts.addView(secondary(R.string.cf_dial,()->{
            try{startActivity(new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",phone,null)));}
            catch(android.content.ActivityNotFoundException error){Toast.makeText(this,R.string.cf_no_dial,Toast.LENGTH_SHORT).show();}
        }));
        if(shortcuts.getChildCount()>0){
            shortcuts.setPadding(0,0,0,dp(12));
            body.addView(shortcuts);
        }
        if(canManage&&!(data.get("collaborator_ids") instanceof List<?>))
            text(getString(R.string.crm_collaborators_need_server_update),false);
        module("followups",R.string.cf_follow,count("followups"),true);
        module("services",R.string.cf_delivery,count("services"),false);
        module("direct_tasks",R.string.crm_link_tasks,count("direct_tasks"),false);
        if(CrmData.yes(data.get("can_order")))
            module("orders",R.string.ca_orders,getString(R.string.ca_count,CrmData.visibleOrders(data).size()),true);
        else{
            CrmArchiveViews.divider(body,true);
            CrmArchiveViews.module(body,R.string.ca_orders,getString(R.string.ca_no_order_access),null);
        }
        var member=CrmData.map(data.get("mall_member"));
        String nickname=CrmData.text(member.get("nickname"));
        module("memberships",R.string.crm_memberships,count("memberships")+(nickname.isEmpty()?"":" · "+nickname),false);
        module("profile",R.string.crm_customer_profile,"",true);
        if("ENTERPRISE".equals(data.get("kind"))||!CrmData.rows(data.get("contacts")).isEmpty()){
            if(CrmData.yes(data.get("can_contact")))module("contacts",R.string.crm_contacts,count("contacts"),false);
            else{
                CrmArchiveViews.divider(body,false);
                CrmArchiveViews.module(body,R.string.crm_contacts,getString(R.string.crm_contact_hidden),null);
            }
        }
        if(CrmData.yes(data.get("can_delete"))){
            var remove=textAction(R.string.ca_delete_customer,this::confirmDelete);
            remove.setTextColor(androidx.core.content.ContextCompat.getColor(this,R.color.color_error));
            var layout=new android.widget.LinearLayout.LayoutParams(-1,-2);
            layout.topMargin=dp(20);
            body.addView(remove,layout);
        }
    }

    private void confirmDelete(){
        if(deleting)return;
        long revision=CrmData.id(data.get("revision"));
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.ca_delete_customer)
                .setMessage(getString(R.string.ca_confirm_delete,CrmData.name(data)))
                .setNegativeButton(R.string.crm_cancel,null)
                .setPositiveButton(R.string.ca_remove,(dialog,which)->{
                    deleting=true;
                    call(api.deleteCustomer("crm/customers/"+id,revision),ignored->{
                        Toast.makeText(this,R.string.ca_deleted,Toast.LENGTH_SHORT).show();
                        finish();
                    },error->{
                        deleting=false;
                        Toast.makeText(this,status.getText(),Toast.LENGTH_LONG).show();
                    });
                }).show();
    }

    private void showOrders(){
        if(!CrmData.yes(data.get("can_order"))){text(getString(R.string.ca_no_order_access),false);return;}
        var orders=CrmData.visibleOrders(data);
        if(orders.isEmpty()){text(getString(CrmData.yes(data.get("can_view_all_orders"))?R.string.ca_all_orders_empty:R.string.ca_no_orders),false);return;}
        String[] keys={"ordered_at","product_info","order_amount","paid_amount","status","payment_status",
                "transaction_no","carrier","tracking_no","recipient","recipient_phone","recipient_address"};
        var labels=getResources().getStringArray(R.array.ca_order_fields);
        for(var order:orders){
            var fields=new LinkedHashMap<String,String>();
            for(int i=0;i<keys.length;i++){
                Object raw=order.get(keys[i]);
                String value=CrmData.text(raw);
                if(i==0)value=value.replace('T',' ');
                if((i==2||i==3)&&raw instanceof Number)value=getString(R.string.crm_mall_yuan,CrmData.mallSavings(raw));
                if(!value.isEmpty())fields.put(labels[i],value);
            }
            CrmProfileCards.fields(body,getString(R.string.ca_order_id,CrmData.text(order.get("external_id"))),fields,null);
        }
    }

    private void showMallMember(){
        if(data.get("mall_member") instanceof Map<?,?>)
            new CrmMallSection(this,data,this::load,()->{
                var member=CrmData.map(data.get("mall_member"));
                edit("banquet",Map.of("member_id",member.get("id"),"revision",member.get("revision")));
            }).show();
    }

    private void confirmDeleteFollow(Map<String,Object> record){
        if(deleting||!CrmData.yes(record.get("can_delete")))return;
        String path="crm/customers/"+id+"/followups/"+CrmData.id(record.get("id"));
        long revision=CrmData.id(record.get("revision"));
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cf_delete_record)
                .setMessage(getString(CrmArchive.pending(record,0)?R.string.cf_delete_plan_confirm:R.string.cf_delete_confirm,
                        CrmArchive.display(record.get("occurred_at"))))
                .setNegativeButton(R.string.crm_cancel,null)
                .setPositiveButton(R.string.ca_remove,(dialog,which)->{
                    deleting=true;
                    call(api.deleteFollow(path,revision),ignored->{
                        deleting=false;
                        Toast.makeText(this,R.string.cf_deleted,Toast.LENGTH_SHORT).show();
                        load();
                    },error->{
                        deleting=false;
                        if(error instanceof retrofit2.HttpException&&((retrofit2.HttpException)error).code()==409)
                            status.setText(com.example.project_pandora.core.network.HttpErrorParser.parse(error).getMessage());
                        Toast.makeText(this,status.getText(),Toast.LENGTH_LONG).show();
                    });
                }).show();
    }

    private void showFollowups(){
        if(data.containsKey("followups")){
            timeline=new CrmTimeline(this,data,timelineState,
                    plan->callbackEditor.launch(CrmEditActivity.completeAndRecord(this,data,plan)),
                    f->edit("followups",f),this::confirmDeleteFollow,
                    file->{downloadFile=file;saveFile.launch(CrmData.name(file));});
            timeline.show();
        }else text(getString(R.string.cf_update_required),false);
    }

    private void showProfileFields(){
        section(R.string.cf_staff_recent);
        var perPerson=new LinkedHashMap<String,String>();
        var summary=CrmData.rows(data.get("follow_summary"));
        for(var person:CrmData.rows(data.get("responsible_people"))){
            long employee=CrmData.id(person.get("id"));
            String last=summary.stream().filter(t->CrmData.id(t.get("author_id"))==employee)
                    .map(t->CrmArchive.display(t.get("last_at"))).findFirst().orElse(getString(R.string.cf_none));
            String name=CrmData.name(person);
            perPerson.put(perPerson.containsKey(name)?name+" #"+employee:name,last);
        }
        if(!perPerson.isEmpty())CrmProfileCards.fields(body,"",perPerson,null);

        if (CrmData.yes(data.get("can_edit"))) {
            sectionAction(R.string.crm_customer_profile,R.string.crm_edit,()->edit("customers",data));
        } else {
            section(R.string.crm_customer_profile);
        }
        boolean canContact=CrmData.yes(data.get("can_contact"));
        var fields=new LinkedHashMap<String,String>();
        if (canContact) {
            customerField(fields,R.string.crm_phone,"phone");
            customerField(fields,R.string.cf_wechat,"wechat");
            customerField(fields,R.string.cf_city,"city");
            String birthday=CrmBirthdayDates.display(data);
            String calendar="LUNAR".equals(data.get("birthday_calendar"))?getString(R.string.cf_lunar):getString(R.string.cf_gregorian);
            if(!birthday.isEmpty())fields.put(getString(R.string.cf_birthday),calendar+" "+birthday);
            customerField(fields,R.string.cf_company,"company");
            customerField(fields,R.string.cf_referrer,"referrer");
            customerField(fields,R.string.cf_preferences,"preferences");
            customerField(fields,R.string.crm_email,"email");
            customerField(fields,R.string.crm_address,"address");
        }
        fields.put(getString(R.string.crm_customer_number),Long.toString(id));
        customerField(fields,R.string.cf_creator,"creator_name");
        CrmProfileCards.put(fields,this,R.string.cf_created,CrmArchive.display(data.get("created_at")));
        String source=CrmData.text(data.get("source"));
        CrmProfileCards.put(fields,this,R.string.crm_source,
                source.startsWith("CODEX_CRM_") ? getString(R.string.crm_manual_source) : source);
        if (canContact) {
            customerField(fields,R.string.crm_external,"external_id");
            customerField(fields,R.string.crm_notes,"notes");
        }
        CrmProfileCards.fields(body,"",fields,null);
        if(!canContact)text(getString(R.string.crm_contact_hidden),false);
    }

    private void customerField(Map<String,String> fields,int label,String key) {
        CrmProfileCards.put(fields,this,label,CrmData.text(data.get(key)));
    }

    private void showCustomerTasks(boolean canManage) {
        var tasks=CrmData.rows(data.get("direct_tasks"));
        boolean supported=data.get("direct_tasks") instanceof List<?>;
        if (canManage) {
            var actions=new com.example.project_pandora.ui.widget.SpacedActionRow(this);
            var linkTasks=button(R.string.crm_choose_existing_tasks,()->startActivity(
                    new Intent(this,CrmTaskPickerActivity.class)
                            .putExtra("customerId",id)
                            .putExtra("customerRevision",CrmData.id(data.get("revision")))
                            .putExtra("selectedIds",tasks.stream().mapToLong(row->CrmData.id(row.get("id"))).toArray())));
            linkTasks.setEnabled(supported);
            actions.addView(linkTasks);
            if (supported) actions.addView(button(R.string.crm_create_task,this::createCustomerTask));
            actions.setPadding(0,0,0,dp(16));
            body.addView(actions,new android.widget.LinearLayout.LayoutParams(-1,-2));
        } else {
            text(getString(R.string.crm_customer_manage_permission),false);
        }
        if (!supported) {
            if (canManage) text(getString(R.string.crm_task_links_need_server_update),false);
            return;
        }
        if (tasks.isEmpty()) text(getString(R.string.crm_no_linked_tasks),false);
        for (var task : tasks) {
            var fields=new LinkedHashMap<String,String>();
            CrmProfileCards.put(fields,this,R.string.cf_task_people,CrmData.text(task.get("assignee_names")));
            CrmProfileCards.put(fields,this,R.string.cf_deadline,CrmArchive.display(task.get("end_time")));
            CrmProfileCards.put(fields,this,R.string.crm_task_status,
                    CrmProfileCards.label(this,CrmData.text(task.get("status"))));
            CrmProfileCards.fields(body,CrmData.name(task),fields,()->startActivity(
                    new Intent(this,com.example.project_pandora.ui.task.TaskDetailActivity.class)
                            .putExtra("taskId",CrmData.id(task.get("id")))));
        }
    }

    private void createCustomerTask() {
        long lead=CrmData.id(data.get("owner_id"));
        var team=new LinkedHashSet<Long>();
        if (lead>0) team.add(lead);
        for (var person : CrmData.rows(data.get("responsible_people"))) {
            long personId=CrmData.id(person.get("id"));
            if (personId>0) team.add(personId);
        }
        startActivity(new Intent(this,com.example.project_pandora.ui.task.TaskCreateActivity.class)
                .putExtra("customerId",id)
                .putExtra("customerName",CrmData.name(data))
                .putExtra("customerResponsibleIds",team.stream().mapToLong(Long::longValue).toArray()));
    }

    private void showContractParty(int label,List<CrmForms.Field> fields) {
        section(label);
        for(var info:fields)field(info.label,data.get(info.key));
    }

    private void showEmployeeContracts() {
        section(R.string.crm_contracts);
        var contracts=CrmData.rows(data.get("contracts"));
        if(contracts.isEmpty()) text(getString(R.string.crm_empty),false);
        for(var contract:contracts) {
            var fields=new LinkedHashMap<String,String>();
            fields.put(getString(R.string.crm_contract_signed),registered(contract.get("signed_on")));
            fields.put(getString(R.string.crm_contract_end),registered(contract.get("ends_on")));
            CrmRecordCards.fields(this,body,CrmData.name(contract),fields,()->open("contracts",CrmData.id(contract.get("id"))));
        }
    }

    private String registered(Object value) {
        String displayed=CrmData.text(value);
        return displayed.trim().isEmpty()?getString(R.string.crm_unregistered):displayed;
    }

    private String compensationLabel(Object value) {
        String raw=CrmData.text(value);
        if(raw.isEmpty())return "";
        int label;
        switch(raw) {
            case "MONTHLY": label=R.string.crm_compensation_monthly; break;
            case "YEARLY": label=R.string.crm_compensation_yearly; break;
            case "ONE_TIME": label=R.string.crm_compensation_one_time; break;
            case "OTHER": label=R.string.crm_other; break;
            case "PRE_TAX": label=R.string.crm_pre_tax; break;
            case "POST_TAX": label=R.string.crm_post_tax; break;
            case "UNSPECIFIED": label=R.string.crm_unspecified; break;
            default: label=0;
        }
        return label==0?raw:getString(label);
    }

    private void field(int label,Object value) {
        text(getString(label)+"："+registered(value),false);
    }
    private void links(String field,int label,String target){if(target.equals("businesses")){
        businessSection=new CrmDetailBusinesses(this,CrmData.rows(data.get(field)),CrmData.rows(data.get("_catalog")),label,businessState);
        return;
    }section(label);var rows=CrmData.rows(data.get(field));if(rows.isEmpty())text(getString(R.string.crm_empty),false);for(var row:rows)link(CrmData.name(row)+(target.equals("employees")?"\n"+getString(R.string.crm_employee_number,CrmDirectoryUi.number(row)):""),()->open(target,CrmData.id(row.get("id"))));}
    private void group(String key,int label,boolean add){
        boolean membership=key.equals("memberships")||key.equals("entitlements");
        boolean servicePage=key.equals("services")&&kind.equals("customers");
        if(!servicePage){
            if(add&&!key.equals("entitlements"))
                sectionAction(label,membership?R.string.crm_modify:R.string.crm_add,
                        ()->edit(membership?"customerMemberships":key,Map.of()));
            else section(label);
        }
        var rows=CrmData.rows(data.get(key));if(rows.isEmpty()){text(getString(R.string.crm_empty),false);return;}
        for(var row:rows){var fields=new LinkedHashMap<String,String>();for(String field:List.of("system_name","phone","email","title","starts_on","ends_on","description","occurred_on","status","quantity","notes")){
            String value=CrmData.text(row.get(field));if(value.isEmpty())continue;int resource=CrmData.label(value);
            int fieldLabel=field.equals("system_name")?R.string.crm_system:field.equals("starts_on")?R.string.crm_effective_date:field.equals("ends_on")?R.string.crm_expiry_date:field.equals("occurred_on")?R.string.crm_date:field.equals("phone")?R.string.crm_phone:field.equals("email")?R.string.crm_email:field.equals("title")?R.string.crm_contact_title:field.equals("status")?R.string.crm_status_label:field.equals("quantity")?R.string.crm_quantity:R.string.crm_notes;
            fields.put(getString(fieldLabel),resource==0?value:getString(resource));
        }
        if(key.equals("services")){
            CrmProfileCards.put(fields,this,R.string.cf_recorded,CrmData.text(row.get("recorded_by")));
            CrmProfileCards.put(fields,this,R.string.cf_venue,CrmData.text(row.get("venue")));
            if(row.get("guests")!=null)fields.put(getString(R.string.cf_guests),Long.toString(CrmData.id(row.get("guests"))));
            for(String name:List.of("membership_name","entitlement_name")){
                String value=CrmData.text(row.get(name));
                if(!value.isEmpty())fields.put(getString(name.equals("membership_name")?R.string.crm_membership:R.string.crm_entitlement),value);
            }
        }
        if(key.equals("entitlements"))for(var qualification:CrmData.rows(data.get("memberships")))if(CrmData.id(qualification.get("id"))==CrmData.id(row.get("membership_id")))fields.put(getString(R.string.crm_membership),CrmData.name(qualification));
        Runnable openRecord=key.equals("services")?()->open("services",CrmData.id(row.get("id"))):null;
        if(servicePage){
            fields.remove(getString(R.string.crm_date));
            fields.remove(getString(R.string.cf_recorded));
            CrmArchiveViews.entry(body,CrmData.text(row.get("occurred_on")),CrmData.name(row),
                    getString(R.string.ca_meta,CrmData.text(row.get("occurred_on")),CrmData.text(row.get("recorded_by"))),
                    fields,openRecord);
            CrmArchiveViews.divider(body,false);
        }else if (kind.equals("customers")) {
            CrmProfileCards.fields(body,CrmData.name(row),fields,openRecord);
            if(add&&key.equals("contacts")){
                var editContact=secondary(R.string.ca_contact_edit,()->edit("contacts",row));
                editContact.setContentDescription(getString(R.string.ca_contact_edit)+" "+CrmData.name(row));
                body.addView(editContact,new android.widget.LinearLayout.LayoutParams(-1,-2));
            }
        } else {
            CrmRecordCards.fields(this,body,CrmData.name(row),fields,openRecord);
        }
        }
    }

    private void upload(Uri uri){String uploadPath="crm/contracts/"+id+"/attachments";uploading=true;status.setText(R.string.crm_loading);
        requests.add(io.reactivex.rxjava3.core.Observable.fromCallable(()->{
            byte[] bytes;try(var input=getContentResolver().openInputStream(uri);var output=new java.io.ByteArrayOutputStream()){
                byte[] chunk=new byte[8192];int count;while((count=input.read(chunk))!=-1){if(output.size()+count>5*1024*1024)throw new java.io.IOException(getString(R.string.crm_file_large));output.write(chunk,0,count);}bytes=output.toByteArray();}
            String name="attachment";try(var cursor=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);}
            return MultipartBody.Part.createFormData("file",name,RequestBody.create(MediaType.parse("application/octet-stream"),bytes));
        }).subscribeOn(Schedulers.io()).flatMap(part->api.upload(uploadPath,part)).observeOn(AndroidSchedulers.mainThread()).subscribe(response->{uploading=false;if(response.isSuccess())load();else status.setText(getString(R.string.crm_save_error,response.getMessage()));},error->{uploading=false;status.setText(getString(R.string.crm_save_error,error.getMessage()));}));
    }
    private void download(Uri uri,Map<String,Object> file){requests.add(api.download((file.containsKey("followup_id")?"crm/followup-attachments/":"crm/attachments/")+CrmData.id(file.get("id"))).subscribeOn(Schedulers.io()).map(response->{try(response;var output=getContentResolver().openOutputStream(uri)){if(output==null)throw new java.io.IOException();byte[] bytes=new byte[8192];int read;while((read=response.byteStream().read(bytes))!=-1)output.write(bytes,0,read);}return true;}).observeOn(AndroidSchedulers.mainThread()).subscribe(ok->Toast.makeText(this,R.string.crm_file_saved,Toast.LENGTH_SHORT).show(),error->status.setText(getString(R.string.crm_error,error.getMessage()))));}
}

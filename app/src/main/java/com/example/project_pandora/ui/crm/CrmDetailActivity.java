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
    private com.google.android.material.button.MaterialButton editAction;
    private final androidx.activity.result.ActivityResultLauncher<String[]> chooseFile=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)upload(uri);});
    private final androidx.activity.result.ActivityResultLauncher<String> saveFile=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream"),uri->{if(uri!=null&&downloadFile!=null)download(uri,downloadFile);});
    @Override protected void onCreate(Bundle state){super.onCreate(state);kind=getIntent().getStringExtra("kind");id=getIntent().getLongExtra("id",0);if(state!=null&&state.containsKey("download"))downloadFile=CrmData.map(new Gson().fromJson(state.getString("download"),Map.class));toolbar.setTitle(R.string.crm_title);
        body.setBackgroundColor(androidx.core.content.ContextCompat.getColor(this,R.color.color_surface));
        toolbar.inflateMenu(R.menu.menu_crm_reload);toolbar.setOnMenuItemClickListener(item->{if(item.getItemId()==R.id.action_crm_reload){load();return true;}return false;});
        var actions=new com.example.project_pandora.ui.widget.SpacedActionRow(this);actions.setPadding(0,dp(8),0,dp(4));editAction=button(R.string.crm_edit,()->edit(kind,data));editAction.setVisibility(android.view.View.GONE);actions.addView(editAction);controls.addView(actions,new android.widget.LinearLayout.LayoutParams(-1,-2));
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);if(downloadFile!=null)state.putString("download",new Gson().toJson(downloadFile));}
    @Override protected void onResume(){super.onResume();load();}
    private void load(){body.removeAllViews();editAction.setVisibility(android.view.View.GONE);call(io.reactivex.rxjava3.core.Observable.zip(api.get("crm/"+kind+"/"+id),api.get("crm/meta"),(record,meta)->{if(!record.isSuccess())return record;if(!meta.isSuccess())return meta;var detail=CrmData.map(record.getData());detail.put("_catalog",CrmData.map(meta.getData()).get("business_type_catalog"));record.setData(detail);return record;}),raw->{data=CrmData.map(raw);render();},error->data.clear());}
    private void edit(String formKind,Map<String,Object> record){Intent intent=new Intent(this,CrmEditActivity.class).putExtra("kind",formKind).putExtra("record",new Gson().toJson(record)).putExtra("parent_id",id).putExtra("context",new Gson().toJson(data));startActivity(intent);}
    private void render(){body.removeAllViews();toolbar.setTitle(CrmData.name(data).isEmpty()?getString(R.string.crm_title):CrmData.name(data));section(R.string.crm_basic_info);if(!kind.equals("employees"))text(getString(R.string.crm_count_id,id),false);
        editAction.setVisibility(CrmData.yes(data.get("can_edit"))?android.view.View.VISIBLE:android.view.View.GONE);
        if(kind.equals("services")){String[] serviceFields={"occurred_on","status","quantity","membership_name","entitlement_name","notes"};int[] serviceLabels={R.string.crm_date,R.string.crm_status_label,R.string.crm_quantity,R.string.crm_membership,R.string.crm_entitlement,R.string.crm_notes};for(int i=0;i<serviceFields.length;i++){String value=CrmData.text(data.get(serviceFields[i]));if(!value.isEmpty()){int label=CrmData.label(value);text(getString(serviceLabels[i])+"："+(label==0?value:getString(label)),false);}}section(R.string.crm_link_customers);link(CrmData.text(data.get("customer_name")),()->open("customers",CrmData.id(data.get("customer_id"))));if(CrmData.id(data.get("business_id"))>0){section(R.string.crm_business);link(CrmData.text(data.get("business_name")),()->open("businesses",CrmData.id(data.get("business_id"))));}return;}
        String[] keys={"kind","status","phone","email","address","source","external_id","starts_on","ends_on","notes","owner_name"};int[] labels={kind.equals("businesses")?R.string.crm_business_kind:R.string.crm_customer_kind,R.string.crm_status_label,R.string.crm_phone,R.string.crm_email,R.string.crm_address,R.string.crm_source,R.string.crm_external,R.string.crm_start,R.string.crm_end,R.string.crm_notes,R.string.crm_owner};
        for(int i=0;i<keys.length;i++){if(kind.equals("customers")&&java.util.List.of("source","external_id","notes").contains(keys[i]))continue;String value=CrmData.text(data.get(keys[i]));if(keys[i].equals("source")&&value.startsWith("CODEX_CRM_"))value=getString(R.string.crm_manual_source);if(kind.equals("businesses")&&keys[i].equals("owner_name"))continue;if(!value.isEmpty()){int resource=CrmData.label(value);text(getString(labels[i])+"："+(resource==0?value:getString(resource)),false);}}
        if(kind.equals("customers")){
            var more=new StringBuilder();for(String key:List.of("source","external_id","notes")){String value=CrmData.text(data.get(key));if(key.equals("source")&&value.startsWith("CODEX_CRM_"))value=getString(R.string.crm_manual_source);if(!value.isEmpty())more.append(getString(key.equals("source")?R.string.crm_source:key.equals("external_id")?R.string.crm_external:R.string.crm_notes)).append("：").append(value).append("\n");}if(more.length()>0)body.addView(secondary(R.string.crm_more_details,()->new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle(R.string.crm_more_details).setMessage(more.toString()).setPositiveButton(R.string.crm_confirm,null).show()));
            if(!CrmData.yes(data.get("can_contact")))text(getString(R.string.crm_contact_hidden),false);
            group("contacts",R.string.crm_contacts,CrmData.yes(data.get("can_manage"))&&CrmData.yes(data.get("can_contact"))&&"ENTERPRISE".equals(data.get("kind")));
            group("memberships",R.string.crm_memberships,CrmData.yes(data.get("can_manage")));group("entitlements",R.string.crm_entitlements,CrmData.yes(data.get("can_manage")));group("services",R.string.crm_services,CrmData.yes(data.get("can_manage")));
            links("businesses",R.string.crm_businesses,"businesses");text(getString(R.string.crm_order_note),false);
            if(CrmData.yes(data.get("can_order")))for(var order:CrmData.rows(data.get("orders")))text(CrmData.text(order.get("source"))+" · "+CrmData.text(order.get("external_id")),false);
        }else if(kind.equals("businesses")){section(R.string.crm_owner);link(CrmData.text(data.get("owner_name")),()->open("employees",CrmData.id(data.get("owner_id"))));links("customers",R.string.crm_link_customers,"customers");links("participants",R.string.crm_participants,"employees");section(R.string.crm_link_tasks);if(CrmData.yes(data.get("can_edit")))body.addView(button(R.string.crm_create_task,()->startActivity(new Intent(this,com.example.project_pandora.ui.task.TaskCreateActivity.class).putExtra("businessId",id).putExtra("assigneeId",CrmData.id(data.get("owner_id"))))));for(var task:CrmData.rows(data.get("tasks")))link(CrmData.name(task),()->startActivity(new Intent(this,com.example.project_pandora.ui.task.TaskDetailActivity.class).putExtra("taskId",CrmData.id(task.get("id"))).putExtra("businessId",id).putExtra("businessOwnerId",CrmData.id(data.get("owner_id"))).putExtra("allowCreateInBusiness",CrmData.yes(data.get("can_edit")))));
        }else if(kind.equals("employees")){
            var person=CrmData.map(data.get("person"));toolbar.setTitle(CrmData.name(person));text(CrmDirectoryUi.summary(this,person),false);section(R.string.crm_duties);
            if(CrmData.rows(data.get("profile")).isEmpty())text(getString(R.string.crm_no_profile),false);
            for(var profile:CrmData.rows(data.get("profile"))){text(CrmData.text(profile.get("duties")),false);text(CrmData.text(profile.get("business_identity")),false);}
            links("businesses",R.string.crm_businesses,"businesses");group("services",R.string.crm_services,false);links("contracts",R.string.crm_contracts,"contracts");
            if(CrmData.yes(data.get("can_contract_create")))body.addView(button(R.string.crm_add,()->edit("contracts",Map.of("employee_id",id))));
        }else if(kind.equals("contracts")){
            text(getString(R.string.crm_contract_note),false);section(R.string.crm_attachment);
            if(CrmData.yes(data.get("can_edit")))body.addView(button(R.string.crm_upload,()->{if(!uploading)chooseFile.launch(new String[]{"application/pdf","image/png","image/jpeg"});}));
            for(var file:CrmData.rows(data.get("attachments")))link(getString(R.string.crm_download)+" · "+CrmData.name(file),()->{downloadFile=file;saveFile.launch(CrmData.name(file));});
        }
    }
    private void links(String field,int label,String target){if(target.equals("businesses")){new CrmDetailBusinesses(this,CrmData.rows(data.get(field)),CrmData.rows(data.get("_catalog")));return;}section(label);var rows=CrmData.rows(data.get(field));if(rows.isEmpty())text(getString(R.string.crm_empty),false);for(var row:rows)link(CrmData.name(row)+(target.equals("employees")?"\n"+getString(R.string.crm_employee_number,CrmDirectoryUi.number(row)):""),()->open(target,CrmData.id(row.get("id"))));}
    private void group(String key,int label,boolean add){
        boolean membership=key.equals("memberships")||key.equals("entitlements");
        if(add&&!key.equals("entitlements"))sectionAction(label,membership?R.string.crm_modify:R.string.crm_add,()->edit(membership?"customerMemberships":key,Map.of()));else section(label);
        var rows=CrmData.rows(data.get(key));if(rows.isEmpty()){text(getString(R.string.crm_empty),false);return;}
        for(var row:rows){StringBuilder details=new StringBuilder();for(String field:List.of("system_name","phone","email","title","starts_on","ends_on","description","occurred_on","status","quantity","notes")){
            String value=CrmData.text(row.get(field));if(value.isEmpty())continue;int resource=CrmData.label(value);
            int fieldLabel=field.equals("system_name")?R.string.crm_system:field.equals("starts_on")?R.string.crm_effective_date:field.equals("ends_on")?R.string.crm_expiry_date:field.equals("occurred_on")?R.string.crm_date:field.equals("phone")?R.string.crm_phone:field.equals("email")?R.string.crm_email:field.equals("title")?R.string.crm_contact_title:field.equals("status")?R.string.crm_status_label:field.equals("quantity")?R.string.crm_quantity:R.string.crm_notes;
            if(details.length()>0)details.append("\n");details.append(getString(fieldLabel)).append("：").append(resource==0?value:getString(resource));
        }
        if(key.equals("entitlements"))for(var qualification:CrmData.rows(data.get("memberships")))if(CrmData.id(qualification.get("id"))==CrmData.id(row.get("membership_id")))details.insert(0,getString(R.string.crm_membership)+"："+CrmData.name(qualification)+"\n");
        var card=CrmRecordCards.add(this,body,CrmData.name(row)+(details.length()==0?"":"\n"+details),()->{if(key.equals("services"))open("services",CrmData.id(row.get("id")));});card.setClickable(key.equals("services"));card.setFocusable(key.equals("services"));
        }
    }
    private void upload(Uri uri){uploading=true;status.setText(R.string.crm_loading);
        requests.add(io.reactivex.rxjava3.core.Observable.fromCallable(()->{
            byte[] bytes;try(var input=getContentResolver().openInputStream(uri);var output=new java.io.ByteArrayOutputStream()){
                byte[] chunk=new byte[8192];int count;while((count=input.read(chunk))!=-1){if(output.size()+count>5*1024*1024)throw new java.io.IOException(getString(R.string.crm_file_large));output.write(chunk,0,count);}bytes=output.toByteArray();}
            String name="attachment";try(var cursor=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){if(cursor!=null&&cursor.moveToFirst())name=cursor.getString(0);}
            return MultipartBody.Part.createFormData("file",name,RequestBody.create(MediaType.parse("application/octet-stream"),bytes));
        }).subscribeOn(Schedulers.io()).flatMap(part->api.upload("crm/contracts/"+id+"/attachments",part)).observeOn(AndroidSchedulers.mainThread()).subscribe(response->{uploading=false;if(response.isSuccess())load();else status.setText(getString(R.string.crm_save_error,response.getMessage()));},error->{uploading=false;status.setText(getString(R.string.crm_save_error,error.getMessage()));}));
    }
    private void download(Uri uri,Map<String,Object> file){requests.add(api.download("crm/attachments/"+CrmData.id(file.get("id"))).subscribeOn(Schedulers.io()).map(response->{try(response;var output=getContentResolver().openOutputStream(uri)){if(output==null)throw new java.io.IOException();byte[] bytes=new byte[8192];int read;while((read=response.byteStream().read(bytes))!=-1)output.write(bytes,0,read);}return true;}).observeOn(AndroidSchedulers.mainThread()).subscribe(ok->Toast.makeText(this,R.string.crm_file_saved,Toast.LENGTH_SHORT).show(),error->status.setText(getString(R.string.crm_error,error.getMessage()))));}
}

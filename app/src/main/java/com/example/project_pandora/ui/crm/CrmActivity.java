package com.example.project_pandora.ui.crm;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.*;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.example.project_pandora.ui.widget.SpacedActionRow;
import com.example.project_pandora.R;
import java.util.*;

public class CrmActivity extends CrmScreen {
    private final CrmContractRefresh contractRefresh=new CrmContractRefresh();
    private String kind="customers",type="",role="",department="",team="";
    private TextInputEditText query;private TextInputLayout searchField;private LinearLayout filterPanel;
    private MaterialButton create,filter,roleAction,departmentAction,teamAction,typeAction,sortAction;
    private boolean sortByName;
    private final Map<String, View> customerGroups = new LinkedHashMap<>();
    private CrmCustomerIndex customerIndex;
    private List<Map<String,Object>> displayedCustomers=List.of();
    private Map<String,Object> meta=new LinkedHashMap<>();private int generation;private boolean initialized;
    private CrmRelationshipFilters relationshipFilters;
    private CrmArchiveFilters archiveFilters;
    private LinearLayout businessRows;private CrmBusinessCalendar businessCalendar;private final java.util.LinkedHashSet<Long> selectedBusinessIds=new java.util.LinkedHashSet<>();private final Map<Long,String> selectedBusinessNames=new LinkedHashMap<>();private boolean selecting;private final java.util.LinkedHashSet<Long> taskAssignees=new java.util.LinkedHashSet<>();
    private TextView resultCount;private final android.os.Handler searchHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable searchTask=()->load();
    private final io.reactivex.rxjava3.disposables.SerialDisposable initializing=new io.reactivex.rxjava3.disposables.SerialDisposable(),listing=new io.reactivex.rxjava3.disposables.SerialDisposable();
    @Override protected void onCreate(Bundle state){super.onCreate(state);
        if(getIntent().getBooleanExtra("selectBusinesses",false)){finish();return;}
        boolean personnel=getIntent().getBooleanExtra("personnelArchives",false);
        kind=personnel?"contracts":"customers";
        toolbar.setTitle(personnel?R.string.crm_personnel_archives:R.string.crm_customers);
        long[] assignees=getIntent().getLongArrayExtra("taskAssigneeIds");if(assignees!=null)for(long person:assignees)taskAssignees.add(person);
        selecting=getIntent().getBooleanExtra("selectBusinesses",false)||getIntent().getBooleanExtra("selectCustomers",false);if(selecting){kind=getIntent().getBooleanExtra("selectCustomers",false)?"customers":"businesses";long[] selected=getIntent().getLongArrayExtra(kind.equals("customers")?"selectedIds":"selectedBusinessIds");if(selected!=null)for(long id:selected)selectedBusinessIds.add(id);}
        if(state!=null && !selecting && personnel && "contracts".equals(state.getString("kind")))kind="contracts";
        boolean restore=state!=null && kind.equals(state.getString("kind",kind));
        if(restore){long[] previous=state.getLongArray("selectedBusinessIds");if(previous!=null){selectedBusinessIds.clear();for(long id:previous)selectedBusinessIds.add(id);}sortByName=state.getBoolean("sortByName");type=state.getString("type","");role=state.getString("role","");department=state.getString("department","");team=state.getString("team","");}
        if (!personnel && !selecting) {
            customerIndex = new CrmCustomerIndex(this,this::jumpToCustomerGroup,this::positionCustomerIndex);
            var indexParams = new FrameLayout.LayoutParams(dp(36),-2,
                    android.view.Gravity.RIGHT | android.view.Gravity.TOP);
            indexParams.rightMargin = dp(4);
            indexParams.topMargin = dp(8);
            indexParams.bottomMargin = dp(8);
            ((FrameLayout)findViewById(R.id.crmPageContent)).addView(customerIndex,indexParams);
            ScrollView scroll=findViewById(R.id.crmPageScroll);
            scroll.setOnScrollChangeListener((view,x,y,oldX,oldY)->positionCustomerIndex());
            body.addOnLayoutChangeListener((view,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom)->
                    positionCustomerIndex());
        }
        if(selecting){toolbar.setTitle(kind.equals("customers")?R.string.crm_link_customers:R.string.crm_businesses);controls.addView(button(R.string.crm_confirm,()->{long[] ids=selectedBusinessIds.stream().mapToLong(Long::longValue).toArray();setResult(RESULT_OK,new android.content.Intent().putExtra("selectedBusinessIds",ids).putExtra("selectedIds",ids).putStringArrayListExtra("selectedNames",new ArrayList<>(selectedBusinessNames.values())).putStringArrayListExtra("selectedBusinessNames",new ArrayList<>(selectedBusinessNames.values())));finish();}));controls.addView(secondary(R.string.crm_clear_selection,()->{selectedBusinessIds.clear();selectedBusinessNames.clear();load();}));}
        toolbar.inflateMenu(R.menu.menu_crm_reload);
        toolbar.setOnMenuItemClickListener(item->{
            if(item.getItemId()==R.id.action_crm_reload){initialize();return true;}
            return false;
        });
        SpacedActionRow actions=new SpacedActionRow(this);actions.setPadding(0,dp(8),0,dp(8));
        filter=secondary(R.string.log_filter_action,()->{filterPanel.setVisibility(filterPanel.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);updateFilters();});filter.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_END);filter.setIconSize(dp(16));filter.setIconPadding(dp(4));filter.setIconTint(filter.getTextColors());actions.addView(filter);
        create=button(R.string.crm_add,()->startActivity(new android.content.Intent(this,CrmEditActivity.class).putExtra("kind",kind)));actions.addView(create);controls.addView(actions,new LinearLayout.LayoutParams(-1,-2));create.setVisibility(View.GONE);filter.setEnabled(false);
        filterPanel=new LinearLayout(this);filterPanel.setOrientation(LinearLayout.VERTICAL);filterPanel.setPadding(0,0,0,dp(8));controls.addView(filterPanel);
        searchField=new TextInputLayout(this);query=new TextInputEditText(searchField.getContext());query.setSingleLine(true);query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);query.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){load();return true;}return false;});searchField.addView(query);controls.addView(searchField,controls.indexOfChild(filterPanel));
        if(restore)query.setText(state.getString("query",""));
        SpacedActionRow options=new SpacedActionRow(this);options.setPadding(0,dp(8),0,0);filterPanel.addView(options);
        typeAction=secondary(R.string.crm_filter,this::chooseType);options.addView(typeAction);
        sortAction=secondary(R.string.crm_sort_recent,()->{
            if(!initialized)return;
            sortByName=!sortByName;
            clearReadingPosition();
            updateFilters();
            render(new ArrayList<>(displayedCustomers), "customers", 0);
        });
        sortAction.setPaddingRelative(dp(6),sortAction.getPaddingTop(),dp(6),sortAction.getPaddingBottom());
        options.reserveLabels(sortAction,getString(R.string.crm_sort_recent),getString(R.string.crm_sort_initial));
        options.addView(sortAction);
        roleAction=secondary(R.string.crm_all_roles,this::chooseRole);options.addView(roleAction);
        departmentAction=secondary(R.string.crm_all_departments,()->chooseOrganization(false));options.addView(departmentAction);
        teamAction=secondary(R.string.crm_all_teams,()->chooseOrganization(true));options.addView(teamAction);
        MaterialButton reset=button(R.string.crm_reset,()->{query.setText("");sortByName=false;clearFilters();updateFilters();load();});
        relationshipFilters=new CrmRelationshipFilters(this,()->{clearReadingPosition();updateFilters();load();});filterPanel.addView(relationshipFilters,new LinearLayout.LayoutParams(-1,-2));if(restore)relationshipFilters.restore(state);
        if(customerIndex!=null){
            archiveFilters=new CrmArchiveFilters(this,filterPanel,state,reset,()->{
                clearReadingPosition();updateFilters();load();
            });
            actions.setSingleRow(true);
            filter.setPaddingRelative(dp(4),filter.getPaddingTop(),dp(4),filter.getPaddingBottom());
            actions.addView(archiveFilters.pendingAction,actions.indexOfChild(create));
        }
        if(archiveFilters==null)filterPanel.addView(reset);
        resultCount=new TextView(this);resultCount.setTextAppearance(R.style.TextAppearance_Pandora_BodySmall);resultCount.setTextColor(androidx.core.content.ContextCompat.getColor(this,R.color.color_text_secondary));resultCount.setPadding(0,dp(8),0,dp(12));resultCount.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);controls.addView(resultCount);
        filterPanel.setVisibility(restore&&state.getBoolean("expanded",false)?View.VISIBLE:View.GONE);updateFilters();
        query.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){clearReadingPosition();sortAction.setEnabled(false);updateFilters();searchHandler.removeCallbacks(searchTask);generation++;listing.set(null);if(initialized)searchHandler.postDelayed(searchTask,350);}public void afterTextChanged(android.text.Editable e){}});
    }
    private void clearFilters(){clearReadingPosition();if(archiveFilters!=null)archiveFilters.reset();if(relationshipFilters!=null)relationshipFilters.clear();type="";role="";department="";team="";}
    @Override protected void onResume(){super.onResume();if(!isFinishing())initialize();}
    private void initialize(){contractRefresh.stop();searchHandler.removeCallbacks(searchTask);initialized=false;if(archiveFilters!=null)archiveFilters.bind(Map.of());generation++;listing.set(null);create.setVisibility(View.GONE);filter.setEnabled(false);filterPanel.setEnabled(false);body.removeAllViews();resetCustomerIndex();resultCount.setText("");
        initializing.set(call(api.get("crm/meta"),raw->{meta=CrmData.map(raw);if(archiveFilters!=null)archiveFilters.bind(meta);initialized=true;filter.setEnabled(true);filterPanel.setEnabled(true);updateFilters();load();},error->{initialized=false;meta.clear();create.setVisibility(View.GONE);filter.setEnabled(false);}));
    }
    private void updateFilters(){if(relationshipFilters!=null)relationshipFilters.refresh(kind);boolean employee=kind.equals("employees");searchField.setHint(employee?R.string.crm_employee_search:kind.equals("customers")?R.string.cf_keyword:R.string.crm_search);
        roleAction.setVisibility(employee?View.VISIBLE:View.GONE);departmentAction.setVisibility(employee?View.VISIBLE:View.GONE);teamAction.setVisibility(employee?View.VISIBLE:View.GONE);typeAction.setVisibility(kind.equals("customers")||kind.equals("businesses")?View.VISIBLE:View.GONE);
        sortAction.setVisibility(kind.equals("customers")?View.VISIBLE:View.GONE);
        sortAction.setText(sortByName?R.string.crm_sort_initial:R.string.crm_sort_recent);
        roleAction.setText(role.isEmpty()?getString(R.string.crm_all_roles):CrmDirectoryUi.role(this,role));departmentAction.setText(orgName(department,false));teamAction.setText(orgName(team,true));typeAction.setText(type.isEmpty()?getString(R.string.crm_all_types):type.equals("PERSON")?getString(R.string.crm_person):type.equals("ENTERPRISE")?getString(R.string.crm_enterprise):type);
        int count=(archiveFilters==null?0:archiveFilters.count())+(relationshipFilters==null?0:relationshipFilters.count())+(query.getText().toString().trim().isEmpty()?0:1)+(type.isEmpty()?0:1)+(role.isEmpty()?0:1)+(department.isEmpty()?0:1)+(team.isEmpty()?0:1);
        com.example.project_pandora.ui.widget.FilterActions.bind(filter,filterPanel.getVisibility()==View.VISIBLE,count);
    }

    private String orgName(String id,boolean isTeam){if(id.isEmpty())return getString(isTeam?R.string.crm_all_teams:R.string.crm_all_departments);for(var p:CrmData.rows(meta.get("people")))if(Long.toString(CrmData.id(p.get(isTeam?"team_id":"department_id"))).equals(id))return CrmData.text(p.get(isTeam?"team_name":"department_name"));return getString(R.string.crm_org_unassigned);}
    private void load(){contractRefresh.stop();searchHandler.removeCallbacks(searchTask);if(!initialized){initialize();return;}int current=++generation;String selected=kind;listing.set(null);sortAction.setEnabled(false);create.setVisibility(CrmData.yes(meta.get("can_create"))&&!selecting&&kind.equals("customers")?View.VISIBLE:View.GONE);body.removeAllViews();resetCustomerIndex();resultCount.setText("");
        String path="crm/"+kind+"?q="+android.net.Uri.encode(query.getText().toString().trim());
        if(kind.equals("employees")){if(!role.isEmpty())path+="&role="+role;if(!department.isEmpty())path+="&department="+department;if(!team.isEmpty())path+="&team="+team;}else path+="&kind="+android.net.Uri.encode(type)+relationshipFilters.parameters();
        io.reactivex.rxjava3.core.Observable<com.example.project_pandora.core.network.ApiResponse<Object>> request=api.get(path);
        if(selected.equals("employees"))request=io.reactivex.rxjava3.core.Observable.zip(request,api.get("crm/meta"),(rows,metadata)->{if(!rows.isSuccess())return rows;if(!metadata.isSuccess())return metadata;var result=CrmData.map(rows.getData());result.put("_meta",metadata.getData());rows.setData(result);return rows;});
        listing.set(call(request,raw->{if(current!=generation)return;if(selected.equals("employees")){var result=CrmData.map(raw);meta=CrmData.map(result.remove("_meta"));updateFilters();render(CrmData.rows(result.get("people")),selected,(int)CrmData.id(result.get("total")));}else { render(CrmData.rows(raw),selected,0); if(selected.equals("contracts")&&getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED))contractRefresh.start(api,"crm/contracts",raw,fresh->{status.setText("");int y=((ScrollView)findViewById(R.id.crmPageScroll)).getScrollY();render(CrmData.rows(fresh),"contracts",0);((ScrollView)findViewById(R.id.crmPageScroll)).post(()->((ScrollView)findViewById(R.id.crmPageScroll)).scrollTo(0,y));},code->contractRefreshError(code)); }}));
    }
    private void chooseRole(){if(!initialized)return;var names=new ArrayList<String>();names.add(getString(R.string.crm_all_roles));for(String value:CrmDirectoryUi.ROLES)names.add(CrmDirectoryUi.role(this,value));new MaterialAlertDialogBuilder(this).setTitle(R.string.crm_role).setItems(names.toArray(new String[0]),(d,i)->{role=i==0?"":CrmDirectoryUi.ROLES[i-1];clearReadingPosition();updateFilters();load();}).show();}
    private void chooseOrganization(boolean isTeam){if(!initialized)return;var choices=new LinkedHashMap<String,String>();choices.put("",getString(isTeam?R.string.crm_all_teams:R.string.crm_all_departments));for(var p:CrmData.rows(meta.get("people"))){if(isTeam&&!department.isEmpty()&&!department.equals(Long.toString(CrmData.id(p.get("department_id")))))continue;long id=CrmData.id(p.get(isTeam?"team_id":"department_id"));if(id>0)choices.put(Long.toString(id),CrmData.text(p.get(isTeam?"team_name":"department_name")));}var ids=new ArrayList<>(choices.keySet());new MaterialAlertDialogBuilder(this).setTitle(isTeam?R.string.crm_team:R.string.crm_department).setItems(choices.values().toArray(new String[0]),(d,i)->{if(isTeam)team=ids.get(i);else{department=ids.get(i);team="";}clearReadingPosition();updateFilters();load();}).show();}
    private void chooseType(){if(!initialized)return;var values=new ArrayList<String>();var names=new ArrayList<String>();values.add("");names.add(getString(R.string.crm_all_types));if(kind.equals("customers")){values.add("PERSON");names.add(getString(R.string.crm_person));values.add("ENTERPRISE");names.add(getString(R.string.crm_enterprise));}else for(Object item:(List<?>)meta.getOrDefault("business_types",List.of())){values.add(item.toString());names.add(item.toString());}var popup=new androidx.appcompat.widget.PopupMenu(this,typeAction);for(int i=0;i<names.size();i++)popup.getMenu().add(0,i,i,names.get(i));popup.setOnMenuItemClickListener(item->{type=values.get(item.getItemId());clearReadingPosition();updateFilters();load();return true;});popup.show();}
    private void render(List<Map<String,Object>> rows,String selected,int total){
        resetCustomerIndex();
        if(selected.equals("customers")){
            displayedCustomers=new ArrayList<>(rows);
            if(archiveFilters!=null)rows=archiveFilters.apply(rows);
            sortAction.setEnabled(true);
            if(sortByName) rows=CrmCustomerNames.sort(rows);
        }
        if(selecting&&selected.equals("businesses")){var eligible=new ArrayList<Map<String,Object>>();for(var row:rows){var members=new java.util.HashSet<Long>();members.add(CrmData.id(row.get("owner_id")));Object participants=row.get("participant_ids");if(participants instanceof List<?>)for(Object person:(List<?>)participants)members.add(CrmData.id(person));if(CrmData.yes(row.get("can_edit"))&&(taskAssignees.isEmpty()||taskAssignees.stream().anyMatch(members::contains)))eligible.add(row);}rows=eligible;}if(selected.equals("contracts")){String term=query.getText().toString().trim().toLowerCase(Locale.ROOT);var matching=new ArrayList<Map<String,Object>>();for(var row:rows)if((CrmData.name(row)+" "+CrmData.text(row.get("employee_name"))).toLowerCase(Locale.ROOT).contains(term))matching.add(row);rows=matching;}body.removeAllViews();resultCount.setText(getString(selected.equals("employees")?R.string.crm_directory_count:R.string.crm_record_count,selected.equals("employees")?new Object[]{rows.size(),total}:new Object[]{rows.size()}));
        if(selected.equals("businesses")&&!selecting){
            if(businessCalendar==null)businessCalendar=new CrmBusinessCalendar(this,dayRows->{if(businessRows==null)return;businessRows.removeAllViews();resultCount.setText(getString(R.string.crm_business_day_count,businessCalendar.selectedDay(),dayRows.size()));renderRecords(dayRows,"businesses",businessRows);},row->open("businesses",CrmData.id(row.get("id"))));
            body.addView(businessCalendar,new LinearLayout.LayoutParams(-1,-2));businessRows=new LinearLayout(this);businessRows.setOrientation(LinearLayout.VERTICAL);body.addView(businessRows,new LinearLayout.LayoutParams(-1,-2));businessCalendar.setRecords(rows,CrmData.rows(meta.get("business_type_catalog")));restoreReadingPosition();return;
        }
        renderRecords(rows,selected,body);
        if (customerIndex!=null && !customerGroups.isEmpty()) {
            customerIndex.setInitials(customerGroups.keySet());
            body.setPadding(dp(16),dp(16),dp(48),dp(16));
            body.post(this::positionCustomerIndex);
        }
        restoreReadingPosition();
    }

    private void resetCustomerIndex() {
        if (customerIndex==null) return;
        customerGroups.clear();
        customerIndex.setInitials(Set.of());
        body.setPadding(dp(16),dp(16),dp(16),dp(16));
    }

    private void jumpToCustomerGroup(String initial) {
        View group=customerGroups.get(initial);
        if (group==null) return;
        ScrollView scroll=findViewById(R.id.crmPageScroll);
        var bounds=new android.graphics.Rect();
        group.getDrawingRect(bounds);
        scroll.offsetDescendantRectToMyCoords(group,bounds);
        scroll.scrollTo(0,bounds.top);
    }

    private void positionCustomerIndex() {
        if (customerIndex.getVisibility()!=View.VISIBLE || customerIndex.isTracking()) return;
        ScrollView scroll=findViewById(R.id.crmPageScroll);
        var params=(FrameLayout.LayoutParams)customerIndex.getLayoutParams();
        int minimumIndexArea=Math.min(dp(310),scroll.getHeight());
        int visibleHeader=Math.max(0,body.getTop()-scroll.getScrollY());
        int top=dp(8)+Math.min(visibleHeader,Math.max(0,scroll.getHeight()-minimumIndexArea));
        top+=Math.max(0,scroll.getHeight()-top-dp(8)-customerIndex.preferredHeight())/2;
        if (top!=params.topMargin) {
            params.topMargin=top;
            customerIndex.setLayoutParams(params);
        }
    }
    private void renderRecords(List<Map<String,Object>> rows,String selected,LinearLayout container){
        if(selecting)resultCount.setText(getString(R.string.crm_record_count,rows.size())+" · "+getString(R.string.crm_selected,selectedBusinessIds.size()));
        if(rows.isEmpty()){TextView empty=new TextView(this);empty.setText(selected.equals("businesses")?R.string.crm_no_business_today:R.string.crm_empty);empty.setPadding(dp(12),dp(16),dp(12),dp(16));empty.setTextColor(androidx.core.content.ContextCompat.getColor(this,R.color.color_text_primary));container.addView(empty);return;}
        String lastInitial="";
        for(var row:rows){
            if(selected.equals("customers")&&sortByName){
                String initial=CrmCustomerNames.initial(CrmData.name(row));
                if(!lastInitial.equals(initial)){
                    TextView label=new TextView(this);
                    label.setTextAppearance(R.style.TextAppearance_Pandora_Section);
                    label.setText(initial);
                    androidx.core.view.ViewCompat.setAccessibilityHeading(label,true);
                    label.setPadding(dp(8),dp(12),0,dp(8));
                    container.addView(label);
                    if (customerIndex!=null) customerGroups.put(initial,label);
                    lastInitial=initial;
                }
            }
            long id=CrmData.id(row.get("id"));
            if(selected.equals("customers")&&!selecting){
                CrmProfileCards.customer(container,row,()->{
                    if(archiveFilters!=null&&archiveFilters.pending()){
                        int current=generation;
                        listing.set(call(api.get("crm/customers/"+id),raw->{
                            if(current==generation&&archiveFilters.pending()&&!isFinishing()&&!isDestroyed())
                                new CrmCallbackMenu(this,CrmData.map(raw),this::load).show(0);
                        }));
                    }else startActivity(new android.content.Intent(this,CrmDetailActivity.class)
                            .putExtra("kind","customers").putExtra("id",id)
                            .putExtra("ownerId",CrmData.id(row.get("owner_id")))
                            .putExtra("ownerName",CrmData.customerOwnerName(row)));
                }).setTag(id);
                continue;
            }
            if(selecting&&selectedBusinessIds.contains(id))selectedBusinessNames.putIfAbsent(id,CrmData.name(row));String extra;if(selected.equals("employees"))extra=CrmDirectoryUi.summary(this,row);else {String value=CrmData.text(row.getOrDefault("owner_name",row.getOrDefault("employee_name",row.get("ends_on"))));
            if(selected.equals("customers"))value=CrmProfileCards.responsiblePeople(row);
            if(selected.equals("contracts")){
                value=value+(value.isEmpty()?"":" · ")+CrmContractExpiry.label(this,row)+"\n"+getString(R.string.crm_contract_end)+"："+CrmData.text(row.get("ends_on"))+" · "+getString(R.string.crm_contract_signed)+"："+
                        (CrmData.text(row.get("signed_on")).isEmpty()?getString(R.string.crm_unregistered):CrmData.text(row.get("signed_on")));
            }
            String category=CrmData.text(row.getOrDefault("status",row.get("kind")));int label=CrmData.label(category);String categoryText=label==0?category:getString(label);extra=categoryText+(value.isEmpty()?"":categoryText.isEmpty()?value:" · "+value);}
            String cardLabel=(selecting&&selectedBusinessIds.contains(id)?"已选 · ":"")+CrmData.name(row)+(extra.isEmpty()?"":"\n"+extra);Runnable action=()->{if(selecting){if(selectedBusinessIds.remove(id))selectedBusinessNames.remove(id);else{if(getIntent().getBooleanExtra("singleSelect",false)){selectedBusinessIds.clear();selectedBusinessNames.clear();}selectedBusinessIds.add(id);selectedBusinessNames.put(id,CrmData.name(row));}resultCount.setText(getString(R.string.crm_record_count,rows.size())+" · "+getString(R.string.crm_selected,selectedBusinessIds.size()));for(var candidate:rows){long candidateId=CrmData.id(candidate.get("id"));var chosen=container.findViewWithTag(candidateId);if(chosen!=null){((TextView)chosen.findViewById(R.id.crmRecordTitle)).setText((selectedBusinessIds.contains(candidateId)?"已选 · ":"")+CrmData.name(candidate));CheckBox check=chosen.findViewById(R.id.checkSelected);if(check!=null)check.setChecked(selectedBusinessIds.contains(candidateId));chosen.setContentDescription((selectedBusinessIds.contains(candidateId)?"已选 · ":"")+CrmData.name(candidate));}}}else open(selected,id);};android.view.View card=selecting?CrmRecordCards.selection(this,container,cardLabel,true,selectedBusinessIds.contains(id),action):CrmRecordCards.add(this,container,cardLabel,action);
            if(selected.equals("businesses"))CrmTypeStyles.tintCard(card,CrmData.rows(meta.get("business_type_catalog")),CrmData.text(row.get("kind")));card.setTag(id);card.setSelected(selectedBusinessIds.contains(id));
        }
    }

    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);relationshipFilters.save(state);if(archiveFilters!=null)archiveFilters.save(state);state.putLongArray("selectedBusinessIds",selectedBusinessIds.stream().mapToLong(Long::longValue).toArray());state.putString("kind",kind);state.putString("type",type);state.putBoolean("sortByName",sortByName);state.putString("role",role);state.putString("department",department);state.putString("team",team);state.putString("query",query.getText().toString());state.putBoolean("expanded",filterPanel.getVisibility()==View.VISIBLE);}
    private void contractRefreshError(int code){if(code==401||code==403||code==404){body.removeAllViews();resultCount.setText("");}int label=CrmLoadPolicy.message(code);status.setText(label==0?R.string.contract_sync_error:label);}
    @Override protected void onPause(){contractRefresh.stop();super.onPause();}
    @Override protected void onDestroy(){contractRefresh.stop();searchHandler.removeCallbacksAndMessages(null);initializing.dispose();listing.dispose();super.onDestroy();}
}

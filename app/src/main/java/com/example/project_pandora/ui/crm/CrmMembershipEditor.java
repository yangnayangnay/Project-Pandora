package com.example.project_pandora.ui.crm;
import android.widget.*;
import com.example.project_pandora.R;
import com.example.project_pandora.ui.widget.QuickDatePickerDialog;
import java.util.*;
import java.util.function.Consumer;

/** Direct field selection, shared by customer creation and membership editing. */
final class CrmMembershipEditor extends LinearLayout {
    private final CrmScreen screen;private final List<Map<String,Object>> selections;private Map<String,Object> catalog=Map.of();
    CrmMembershipEditor(CrmScreen screen,List<Map<String,Object>> selections){super(screen);this.screen=screen;this.selections=selections;setOrientation(VERTICAL);render();}
    void catalog(Map<String,Object> value){catalog=value;render();}
    private List<Map<String,Object>> options(String kind,long parent,long existing){var out=new ArrayList<Map<String,Object>>();for(var row:CrmData.rows(catalog.get(kind)))if((CrmData.id(row.get("enabled"))==1||CrmData.id(row.get("id"))==existing)&&(parent==0||CrmData.id(row.get("membership_option_id"))==parent)){var item=new LinkedHashMap<>(row);if(kind.equals("memberships"))item.put("name",CrmData.text(row.get("system_name"))+" · "+CrmData.name(row));out.add(item);}return out;}
    private void dropdown(int label,List<Map<String,Object>> options,String display,boolean removable,Consumer<Map<String,Object>> selected){var field=new CrmDropdown(screen,label);if(removable){options=new ArrayList<>(options);options.add(0,Map.of("id",0,"name",screen.getString(R.string.crm_not_selected)));}field.options(options,display,selected);addView(field.layout,new LayoutParams(-1,-2));}
    private void setQualification(Map<String,Object> row,Map<String,Object> option){row.put("option_id",option.get("id"));String name=CrmData.name(option),system=CrmData.text(option.get("system_name"));row.put("name",name.startsWith(system+" · ")?name.substring(system.length()+3):name);row.put("system_name",system);}
    private void render(){android.view.ViewParent parentView=getParent();android.widget.ScrollView scroll=null;while(parentView instanceof android.view.View){if(parentView instanceof android.widget.ScrollView){scroll=(android.widget.ScrollView)parentView;break;}parentView=parentView.getParent();}final var previousScroll=scroll;final int position=scroll==null?0:scroll.getScrollY();removeAllViews();for(var row:selections){
        dropdown(R.string.crm_memberships,options("memberships",0,CrmData.id(row.get("option_id"))),CrmData.text(row.get("system_name"))+" · "+CrmData.name(row),!row.containsKey("id"),option->{if(CrmData.id(option.get("id"))==0)selections.remove(row);else setQualification(row,option);render();});
        var dates=new com.example.project_pandora.ui.widget.SpacedActionRow(screen);var from=screen.secondary(R.string.crm_effective_date,()->date(row,"starts_on"));from.setText(screen.getString(R.string.crm_effective_date)+(row.get("starts_on")==null?"":"："+row.get("starts_on")));var to=screen.secondary(R.string.crm_expiry_date,()->date(row,"ends_on"));to.setText(screen.getString(R.string.crm_expiry_date)+(row.get("ends_on")==null?"":"："+row.get("ends_on")));dates.addView(from);dates.addView(to);addView(dates);
        var included=CrmMembershipSelections.included(row,catalog);var summary=new TextView(screen);summary.setTextAppearance(R.style.TextAppearance_Pandora_BodySmall);summary.setTextColor(androidx.core.content.ContextCompat.getColor(screen,R.color.color_text_primary));summary.setPadding(0,screen.dp(8),0,screen.dp(12));var description=new StringBuilder(screen.getString(R.string.crm_included_entitlements));for(var right:included)description.append("\n· ").append(CrmData.name(right));if(included.isEmpty())description.append("\n").append(screen.getString(R.string.crm_no_included_entitlements));summary.setText(description);addView(summary,new LayoutParams(-1,-2));

    }
    dropdown(selections.isEmpty()?R.string.crm_memberships:R.string.crm_extra_membership,options("memberships",0,0),"",false,option->{var row=new LinkedHashMap<String,Object>();setQualification(row,option);row.put("entitlements",new ArrayList<Map<String,Object>>());selections.add(row);render();});if(previousScroll!=null)post(()->previousScroll.scrollTo(0,position));
    }
    private void date(Map<String,Object> row,String key){Calendar date=Calendar.getInstance();try{var value=java.time.LocalDate.parse(CrmData.text(row.get(key)));date.set(value.getYear(),value.getMonthValue()-1,value.getDayOfMonth());}catch(Exception ignored){}QuickDatePickerDialog.create(screen,date,selected->{row.put(key,java.time.LocalDate.of(selected.get(Calendar.YEAR),selected.get(Calendar.MONTH)+1,selected.get(Calendar.DAY_OF_MONTH)).toString());render();}).show();}
}

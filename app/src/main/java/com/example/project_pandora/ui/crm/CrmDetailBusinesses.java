package com.example.project_pandora.ui.crm;
import android.widget.*;
import android.view.View;
import java.time.LocalDate;
import java.util.*;
import com.example.project_pandora.R;
import com.example.project_pandora.ui.widget.QuickDatePickerDialog;
import com.google.android.material.button.MaterialButton;

/** Scoped business cards with the same filter toggle as the main list. */
final class CrmDetailBusinesses {
    private final CrmScreen screen;private final List<Map<String,Object>> records,catalog;
    private final LinearLayout results,panel;private final CrmRelationshipFilters filters;
    private final MaterialButton toggle;private LocalDate from,to;
    CrmDetailBusinesses(CrmScreen screen,List<Map<String,Object>> records,List<Map<String,Object>> catalog){
        this.screen=screen;this.records=records;this.catalog=catalog;
        toggle=screen.secondary(R.string.log_filter_action,this::togglePanel);
        toggle.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_END);toggle.setIconSize(screen.dp(16));toggle.setIconPadding(screen.dp(4));toggle.setIconTint(toggle.getTextColors());
        screen.sectionControl(R.string.crm_businesses,toggle);
        panel=new LinearLayout(screen);panel.setOrientation(LinearLayout.VERTICAL);panel.setVisibility(View.GONE);screen.body.addView(panel);
        filters=new CrmRelationshipFilters(screen,this::render);filters.refresh("businessDetail");panel.addView(filters,new LinearLayout.LayoutParams(-1,-2));
        var dates=new com.example.project_pandora.ui.widget.SpacedActionRow(screen);dates.addView(screen.secondary(R.string.crm_start,()->pick(false)));dates.addView(screen.secondary(R.string.crm_end,()->pick(true)));dates.addView(screen.secondary(R.string.crm_reset,()->{from=null;to=null;filters.clear();render();}));panel.addView(dates);
        results=new LinearLayout(screen);results.setOrientation(LinearLayout.VERTICAL);screen.body.addView(results,new LinearLayout.LayoutParams(-1,-2));render();
    }
    private void togglePanel(){panel.setVisibility(panel.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);updateToggle();}
    private void updateToggle(){int count=filters.count()+(from==null?0:1)+(to==null?0:1);toggle.setText(count==0?screen.getString(R.string.log_filter_action):screen.getString(R.string.crm_filters_count,count));boolean open=panel.getVisibility()==View.VISIBLE;toggle.setIconResource(open?R.drawable.ic_triangle_up:R.drawable.ic_triangle_down);toggle.setContentDescription(screen.getString(open?R.string.crm_collapse_filters:R.string.crm_expand_filters));androidx.core.view.ViewCompat.setStateDescription(toggle,screen.getString(open?R.string.crm_collapse_filters:R.string.crm_expand_filters));}
    private void pick(boolean end){Calendar date=Calendar.getInstance();LocalDate value=end?to:from;if(value!=null)date.set(value.getYear(),value.getMonthValue()-1,value.getDayOfMonth());QuickDatePickerDialog.create(screen,date,selected->{LocalDate chosen=LocalDate.of(selected.get(Calendar.YEAR),selected.get(Calendar.MONTH)+1,selected.get(Calendar.DAY_OF_MONTH));if(end)to=chosen;else from=chosen;render();}).show();}
    private void render(){if(results==null)return;filters.refresh("businessDetail");updateToggle();results.removeAllViews();
        if(from!=null||to!=null){TextView summary=new TextView(screen);summary.setText((from==null?screen.getString(R.string.crm_no_start_limit):from.toString())+" — "+(to==null?screen.getString(R.string.crm_no_end_limit):to.toString()));summary.setTextColor(androidx.core.content.ContextCompat.getColor(screen,R.color.color_text_secondary));results.addView(summary);}
        int count=0;for(var row:records)if(CrmBusinessDates.related(row,"customer_ids",filters.selected("customer"))&&CrmBusinessDates.related(row,"task_ids",filters.selected("task"))&&CrmBusinessDates.overlaps(row,from,to)){count++;var card=CrmRecordCards.add(screen,results,CrmData.name(row)+"\n"+CrmData.text(row.get("kind"))+" · "+CrmData.text(row.get("starts_on"))+" — "+CrmData.text(row.get("ends_on")),()->screen.open("businesses",CrmData.id(row.get("id"))));CrmTypeStyles.tintCard(card,catalog,CrmData.text(row.get("kind")));}if(count==0){TextView empty=new TextView(screen);empty.setText(R.string.crm_empty);results.addView(empty);}
    }
}

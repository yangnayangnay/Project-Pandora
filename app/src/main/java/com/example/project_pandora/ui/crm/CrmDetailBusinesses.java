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
    CrmDetailBusinesses(CrmScreen screen,List<Map<String,Object>> records,List<Map<String,Object>> catalog,
                        int title,android.os.Bundle state){
        this.screen=screen;this.records=records;this.catalog=catalog;
        toggle=screen.secondary(R.string.log_filter_action,this::togglePanel);
        toggle.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_END);toggle.setIconSize(screen.dp(16));toggle.setIconPadding(screen.dp(4));toggle.setIconTint(toggle.getTextColors());
        screen.sectionControl(title,toggle);
        panel=new LinearLayout(screen);panel.setOrientation(LinearLayout.VERTICAL);panel.setVisibility(View.GONE);screen.body.addView(panel);
        filters=new CrmRelationshipFilters(screen,this::render);
        if(state!=null){
            filters.restore(state);
            from=readDate(state,"from");
            to=readDate(state,"to");
            panel.setVisibility(state.getBoolean("expanded")?View.VISIBLE:View.GONE);
        }
        filters.refresh("businessDetail");
        panel.addView(filters,new LinearLayout.LayoutParams(-1,-2));
        var dates=new com.example.project_pandora.ui.widget.SpacedActionRow(screen);dates.addView(screen.secondary(R.string.crm_start,()->pick(false)));dates.addView(screen.secondary(R.string.crm_end,()->pick(true)));dates.addView(screen.textAction(R.string.crm_reset,()->{from=null;to=null;filters.clear();render();}));panel.addView(dates);
        results=new LinearLayout(screen);results.setOrientation(LinearLayout.VERTICAL);screen.body.addView(results,new LinearLayout.LayoutParams(-1,-2));render();
    }
    android.os.Bundle state() {
        var state=new android.os.Bundle();
        filters.save(state);
        if(from!=null)state.putString("from",from.toString());
        if(to!=null)state.putString("to",to.toString());
        state.putBoolean("expanded",panel.getVisibility()==View.VISIBLE);
        return state;
    }

    private static LocalDate readDate(android.os.Bundle state,String key) {
        String value=state.getString(key);
        return value==null?null:LocalDate.parse(value);
    }

    private void togglePanel(){panel.setVisibility(panel.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);updateToggle();}
    private void updateToggle(){int count=filters.count()+(from==null?0:1)+(to==null?0:1);com.example.project_pandora.ui.widget.FilterActions.bind(toggle,panel.getVisibility()==View.VISIBLE,count);}

    private void pick(boolean end){Calendar date=Calendar.getInstance();LocalDate value=end?to:from;if(value!=null)date.set(value.getYear(),value.getMonthValue()-1,value.getDayOfMonth());QuickDatePickerDialog.create(screen,date,selected->{LocalDate chosen=LocalDate.of(selected.get(Calendar.YEAR),selected.get(Calendar.MONTH)+1,selected.get(Calendar.DAY_OF_MONTH));if(end)to=chosen;else from=chosen;render();}).show();}
    private void render(){if(results==null)return;filters.refresh("businessDetail");updateToggle();results.removeAllViews();
        if(from!=null||to!=null){TextView summary=new TextView(screen);summary.setText((from==null?screen.getString(R.string.crm_no_start_limit):from.toString())+" — "+(to==null?screen.getString(R.string.crm_no_end_limit):to.toString()));summary.setTextColor(androidx.core.content.ContextCompat.getColor(screen,R.color.color_text_secondary));results.addView(summary);}
        int firstRecord=results.getChildCount();
        for(var row:records){
            if(!CrmBusinessDates.related(row,"customer_ids",filters.selected("customer"))
                    ||!CrmBusinessDates.related(row,"task_ids",filters.selected("task"))
                    ||!CrmBusinessDates.overlaps(row,from,to)) continue;
            Runnable open=()->screen.open("businesses",CrmData.id(row.get("id")));
            String type=CrmData.text(row.get("kind"));
            var card=CrmRecordCards.add(screen,results,CrmData.name(row)+"\n"+type+" · "
                    +CrmData.text(row.get("starts_on"))+" — "+CrmData.text(row.get("ends_on")),open);
            CrmTypeStyles.tintCard(card,catalog,type);
        }
        if(results.getChildCount()==firstRecord){
            TextView empty=new TextView(screen);
            empty.setText(R.string.crm_empty);
            results.addView(empty);
        }
    }
}

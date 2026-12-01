package com.example.project_pandora.ui.crm;

import android.content.Context;
import android.widget.*;
import com.example.project_pandora.ui.widget.*;
import com.example.project_pandora.ui.task.TaskTagColors;
import com.google.android.material.button.MaterialButton;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;

/** Adapts business dates to the task calendar and its existing overflow popup. */
final class CrmBusinessCalendar extends LinearLayout {
    private final Calendar selected=Calendar.getInstance();
    private final PhoneMonthView calendar;
    private final MaterialButton heading;
    private final SpacedActionRow legend;
    private final Consumer<List<Map<String,Object>>> onSelection;
    private final Consumer<Map<String,Object>> onOpen;
    private List<Map<String,Object>> records=List.of();
    private List<Map<String,Object>> catalog=List.of();
    private DayTasksPopup popup;

    CrmBusinessCalendar(Context context,Consumer<List<Map<String,Object>>> onSelection,Consumer<Map<String,Object>> onOpen){
        super(context);this.onSelection=onSelection;this.onOpen=onOpen;setOrientation(VERTICAL);
        setBackgroundColor(androidx.core.content.ContextCompat.getColor(context,com.example.project_pandora.R.color.color_surface));
        LinearLayout navigation=new LinearLayout(context);
        MaterialButton previous=action("‹","上个月"),next=action("›","下个月");heading=action("","选择业务日期");
        navigation.addView(previous,new LayoutParams(0,-2,1));navigation.addView(heading,new LayoutParams(0,-2,3));navigation.addView(next,new LayoutParams(0,-2,1));addView(navigation);
        calendar=new PhoneMonthView(context);calendar.setDetailed(true);calendar.setParentScrollingEnabled(true);
        // Let the task calendar measure every week at its actual font-dependent row height.
        addView(calendar,new LayoutParams(-1,LayoutParams.WRAP_CONTENT));
        calendar.setOnDateSelectedListener((year,month,day)->{selected.set(year,month-1,day);publishSelection();});
        calendar.setOnTaskClick(onOpen);calendar.setOnDayTasksClick(this::showOverflow);
        calendar.setOnPeriodSwipe(this::shiftMonth);
        previous.setOnClickListener(v->shiftMonth(-1));next.setOnClickListener(v->shiftMonth(1));
        heading.setOnClickListener(v->QuickDatePickerDialog.create(context,selected,date->{selected.setTime(date.getTime());publishSelection();}).show());
        legend=new SpacedActionRow(context);legend.setPadding(dp(8),dp(8),dp(8),dp(12));addView(legend,new LayoutParams(-1,-2));
    }
    private MaterialButton action(String text,String description){MaterialButton button=new MaterialButton(getContext(),null,com.google.android.material.R.attr.borderlessButtonStyle);button.setText(text);button.setContentDescription(description);button.setMinHeight(dp(48));return button;}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    String selectedDay(){return LocalDate.of(selected.get(Calendar.YEAR),selected.get(Calendar.MONTH)+1,selected.get(Calendar.DAY_OF_MONTH)).toString();}
    private void shiftMonth(int direction){selected.add(Calendar.MONTH,direction);publishSelection();}
    void setRecords(List<Map<String,Object>> rows,List<Map<String,Object>> types){
        records=rows;catalog=types;legend.removeAllViews();
        for(var type:types){TextView label=new TextView(getContext());label.setText(CrmData.text(type.get("name")));label.setGravity(android.view.Gravity.CENTER);label.setPadding(dp(8),dp(8),dp(8),dp(8));int fill=TaskTagColors.color(getContext(),(int)CrmData.id(type.get("color_index")));label.setBackgroundColor(fill);label.setTextColor(TaskTagColors.text(getContext(),fill));legend.addView(label);}
        var entries=new ArrayList<Map<String,Object>>();
        for(var row:rows){LocalDate start=CrmBusinessDates.date(row.get("starts_on")),end=CrmBusinessDates.date(row.get("ends_on"));if(start==null)start=end;if(end==null)end=start;if(start==null||end.isBefore(start))continue;var entry=new LinkedHashMap<String,Object>(row);entry.put("start_time",start+"T00:00:00");entry.put("end_time",end+"T23:59:59");entry.put("tags",List.of(Map.of("name",CrmData.text(row.get("kind")),"color_index",CrmTypeStyles.index(types,CrmData.text(row.get("kind"))))));entries.add(entry);}
        calendar.setTasks(entries);publishSelection();
    }
    private void publishSelection(){heading.setText(String.format(Locale.CHINA,"%d年%d月",selected.get(Calendar.YEAR),selected.get(Calendar.MONTH)+1));calendar.setDate(selected);onSelection.accept(CrmBusinessDates.onDay(records,LocalDate.parse(selectedDay())));}
    private void showOverflow(Calendar date){selected.setTime(date.getTime());publishSelection();var rows=CrmBusinessDates.onDay(records,LocalDate.parse(selectedDay()));if(rows.isEmpty())return;if(rows.size()==1){onOpen.accept(rows.get(0));return;}if(popup!=null&&popup.isShowing())popup.dismiss();var entries=new ArrayList<Map<String,Object>>();for(var row:rows){var entry=new LinkedHashMap<String,Object>(row);LocalDate start=CrmBusinessDates.date(row.get("starts_on")),end=CrmBusinessDates.date(row.get("ends_on"));entry.put("start_time",(start==null?end:start)+"T00:00:00");entry.put("end_time",(end==null?start:end)+"T23:59:59");entry.put("tags",List.of(Map.of("name",CrmData.text(row.get("kind")),"color_index",CrmTypeStyles.index(catalog,CrmData.text(row.get("kind"))))));entries.add(entry);}popup=new DayTasksPopup(getContext(),date,entries,onOpen,false,"项业务");popup.show(calendar,calendar.getDayTasksAnchor());}
    @Override protected void onDetachedFromWindow(){if(popup!=null)popup.dismiss();super.onDetachedFromWindow();}
}

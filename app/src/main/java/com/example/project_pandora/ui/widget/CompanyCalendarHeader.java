package com.example.project_pandora.ui.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.*;
import com.google.android.material.tabs.TabLayout;

/** Keeps complete mode labels at their actual text size; moves actions below when necessary. */
public final class CompanyCalendarHeader extends LinearLayout {
    public CompanyCalendarHeader(Context context,AttributeSet attrs){super(context,attrs);}
    public static void addModeTab(TabLayout tabs,int labelResource){
        TextView label=(TextView)android.view.LayoutInflater.from(tabs.getContext()).inflate(
                com.example.project_pandora.R.layout.view_company_calendar_tab,tabs,false);
        label.setText(labelResource);
        tabs.addTab(tabs.newTab().setText(labelResource).setContentDescription(labelResource).setCustomView(label));
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        TabLayout tabs=(TabLayout)getChildAt(0);View actions=getChildAt(1);
        int available=Math.max(0,MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight());
        int cell=dp(48);
        for(int i=0;i<tabs.getTabCount();i++){
            var tab=tabs.getTabAt(i);if(tab!=null&&tab.getCustomView() instanceof TextView){TextView label=(TextView)tab.getCustomView();cell=Math.max(cell,(int)Math.ceil(label.getPaint().measureText(label.getText().toString()))+dp(16));}
        }
        int desiredTabs=cell*tabs.getTabCount();
        actions.measure(MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
        int actionWidth=actions.getMeasuredWidth();
        boolean unbounded=MeasureSpec.getMode(widthSpec)==MeasureSpec.UNSPECIFIED;
        boolean oneRow=unbounded||CalendarHeaderMetrics.fitsOneRow(available,desiredTabs,actionWidth,dp(8));
        setOrientation(oneRow?HORIZONTAL:VERTICAL);
        LayoutParams tabParams=(LayoutParams)tabs.getLayoutParams(),actionParams=(LayoutParams)actions.getLayoutParams();
        // WRAP_CONTENT actions can expand to their AT_MOST limit. Reserve both slots before
        // LinearLayout's final pass so those actions cannot reduce weighted tabs to zero width.
        tabParams.width=oneRow?(unbounded?desiredTabs:available-actionWidth-dp(8)):LayoutParams.MATCH_PARENT;tabParams.weight=0;
        actionParams.width=oneRow?actionWidth:LayoutParams.MATCH_PARENT;actionParams.weight=0;
        actionParams.setMarginStart(oneRow?dp(8):0);actionParams.topMargin=oneRow?0:dp(8);
        int tabMode=desiredTabs>available?TabLayout.MODE_SCROLLABLE:TabLayout.MODE_FIXED;
        if(tabs.getTabMode()!=tabMode)tabs.setTabMode(tabMode);
        super.onMeasure(widthSpec,heightSpec);
    }
}

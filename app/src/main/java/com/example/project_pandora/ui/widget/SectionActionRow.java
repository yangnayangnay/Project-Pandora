package com.example.project_pandora.ui.widget;
import android.content.Context;
import android.view.*;
import android.widget.*;
/** Section labels stay readable when a large-font action no longer fits alongside them. */
public final class SectionActionRow extends LinearLayout {
    public SectionActionRow(Context context){super(context);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){TextView title=(TextView)getChildAt(0);View action=getChildAt(1);int gap=Math.round(12*getResources().getDisplayMetrics().density);int width=MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight();action.measure(MeasureSpec.makeMeasureSpec(Math.max(0,width),MeasureSpec.AT_MOST),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));boolean inline=CalendarHeaderMetrics.fitsOneRow(width,(int)Math.ceil(title.getPaint().measureText(title.getText().toString())),action.getMeasuredWidth(),gap);setOrientation(inline?HORIZONTAL:VERTICAL);LayoutParams label=(LayoutParams)title.getLayoutParams(),button=(LayoutParams)action.getLayoutParams();label.width=inline?0:LayoutParams.MATCH_PARENT;label.weight=inline?1:0;button.setMarginStart(inline?gap:0);button.topMargin=inline?0:gap;super.onMeasure(widthSpec,heightSpec);}
}

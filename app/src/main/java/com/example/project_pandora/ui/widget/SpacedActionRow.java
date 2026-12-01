package com.example.project_pandora.ui.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.*;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;
import java.util.*;

/** Measures labels at the actual font scale, wrapping equal-width actions instead of clipping them. */
public final class SpacedActionRow extends ViewGroup {
    private int columns,cellWidth,rowHeight;
    private final List<View> visible=new ArrayList<>();
    public SpacedActionRow(Context context){super(context);}
    public SpacedActionRow(Context context,AttributeSet attrs){super(context,attrs);}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        visible.clear();int preferred=dp(88),gap=dp(12);
        for(int i=0;i<getChildCount();i++){
            View child=getChildAt(i);if(child.getVisibility()==GONE)continue;visible.add(child);
            int wanted=child.getMinimumWidth();
            if(child instanceof TextView){TextView text=(TextView)child;float longest=0;for(String line:text.getText().toString().split("\n"))longest=Math.max(longest,text.getPaint().measureText(line));wanted=Math.max(wanted,(int)Math.ceil(longest)+text.getPaddingLeft()+text.getPaddingRight());}
            if(child instanceof MaterialButton){MaterialButton button=(MaterialButton)child;if(button.getIcon()!=null)wanted+=button.getIconSize()+button.getIconPadding();}
            preferred=Math.max(preferred,wanted);
        }
        int width=MeasureSpec.getSize(widthSpec);if(MeasureSpec.getMode(widthSpec)==MeasureSpec.UNSPECIFIED)width=preferred*visible.size()+Math.max(0,visible.size()-1)*gap+getPaddingLeft()+getPaddingRight();
        int available=Math.max(0,width-getPaddingLeft()-getPaddingRight());
        columns=ActionRowMetrics.columns(available,preferred,gap,visible.size());cellWidth=ActionRowMetrics.cellWidth(available,gap,columns);rowHeight=dp(48);
        for(View child:visible){child.measure(MeasureSpec.makeMeasureSpec(cellWidth,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));rowHeight=Math.max(rowHeight,child.getMeasuredHeight());}
        for(View child:visible)child.measure(MeasureSpec.makeMeasureSpec(cellWidth,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(rowHeight,MeasureSpec.EXACTLY));
        int rows=ActionRowMetrics.rows(visible.size(),columns);
        setMeasuredDimension(resolveSize(width,widthSpec),resolveSize(getPaddingTop()+getPaddingBottom()+rows*rowHeight+Math.max(0,rows-1)*gap,heightSpec));
    }
    @Override protected void onLayout(boolean changed,int left,int top,int right,int bottom){
        if(columns==0)return;int gap=dp(12);boolean rtl=getLayoutDirection()==LAYOUT_DIRECTION_RTL;
        for(int i=0;i<visible.size();i++){int column=i%columns;int x=rtl?getWidth()-getPaddingRight()-cellWidth-column*(cellWidth+gap):getPaddingLeft()+column*(cellWidth+gap);int y=getPaddingTop()+(i/columns)*(rowHeight+gap);visible.get(i).layout(x,y,x+cellWidth,y+rowHeight);}
    }
    @Override protected LayoutParams generateDefaultLayoutParams(){return new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT);}
    @Override public LayoutParams generateLayoutParams(AttributeSet attrs){return new LayoutParams(getContext(),attrs);}
}

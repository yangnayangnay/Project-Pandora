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
    private boolean singleRow;
    private final List<View> visible=new ArrayList<>();
    private final Map<TextView, String[]> labelVariants=new HashMap<>();
    public SpacedActionRow(Context context){super(context);}
    public SpacedActionRow(Context context,AttributeSet attrs){super(context,attrs);}
    /** Keep short actions together and let their labels wrap within equal-width cells. */
    public void setSingleRow(boolean singleRow){
        this.singleRow=singleRow;
        requestLayout();
    }
    public void reserveLabels(TextView action,String... labels){
        labelVariants.put(action,labels.clone());
        requestLayout();
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        visible.clear();int preferred=dp(88),gap=dp(12);
        for(int i=0;i<getChildCount();i++){
            View child=getChildAt(i);if(child.getVisibility()==GONE)continue;visible.add(child);
            int wanted=child.getMinimumWidth();
            if(child instanceof TextView){
                TextView text=(TextView)child;
                float longest=0;
                String[] labels=labelVariants.get(text);
                if(labels==null) labels=new String[]{text.getText().toString()};
                for(String label:labels) for(String line:label.split("\n"))
                    longest=Math.max(longest,text.getPaint().measureText(line));
                wanted=Math.max(wanted,(int)Math.ceil(longest)+text.getPaddingLeft()+text.getPaddingRight());
            }
            if(child instanceof MaterialButton){MaterialButton button=(MaterialButton)child;if(button.getIcon()!=null)wanted+=button.getIconSize()+button.getIconPadding();}
            preferred=Math.max(preferred,wanted);
        }
        int width=MeasureSpec.getSize(widthSpec);if(MeasureSpec.getMode(widthSpec)==MeasureSpec.UNSPECIFIED)width=preferred*visible.size()+Math.max(0,visible.size()-1)*gap+getPaddingLeft()+getPaddingRight();
        int available=Math.max(0,width-getPaddingLeft()-getPaddingRight());
        columns=singleRow?visible.size():ActionRowMetrics.columns(available,preferred,gap,visible.size());
        cellWidth=ActionRowMetrics.cellWidth(available,gap,columns);rowHeight=dp(48);
        for(View child:visible){
            child.measure(MeasureSpec.makeMeasureSpec(cellWidth,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
            int height=child.getMeasuredHeight();
            if(labelVariants.containsKey(child) && ((TextView)child).getLayout()!=null){
                TextView text=(TextView)child;
                int contentWidth=Math.max(1,cellWidth-text.getCompoundPaddingLeft()-text.getCompoundPaddingRight());
                int padding=height-text.getLayout().getHeight();
                for(String label:labelVariants.get(text)){
                    var layout=android.text.StaticLayout.Builder.obtain(label,0,label.length(),text.getPaint(),contentWidth)
                            .setIncludePad(text.getIncludeFontPadding()).setMaxLines(text.getMaxLines()).build();
                    height=Math.max(height,layout.getHeight()+Math.min(padding,
                            text.getCompoundPaddingTop()+text.getCompoundPaddingBottom()));
                }
            }
            rowHeight=Math.max(rowHeight,height);
        }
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

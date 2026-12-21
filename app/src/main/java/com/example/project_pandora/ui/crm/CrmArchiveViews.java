package com.example.project_pandora.ui.crm;

import android.content.Context;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import androidx.core.content.ContextCompat;
import com.example.project_pandora.R;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class CrmArchiveViews {
    private CrmArchiveViews(){}
    private static int dp(Context context,int value){
        return Math.round(context.getResources().getDisplayMetrics().density*value);
    }
    /** Two pairs let all four shortcuts stay visible even at a large font scale. */
    static final class FilterStrip extends LinearLayout {
        private final int gap;
        private int preferred;
        FilterStrip(Context context){super(context);gap=dp(context,8);setBaselineAligned(false);}
        void addFilter(TextView button){
            if(getChildCount()==0)preferred=0;
            preferred=Math.max(preferred,(int)Math.ceil(button.getPaint().measureText(button.getText().toString()))
                    +button.getPaddingLeft()+button.getPaddingRight());
            LinearLayout pair=getChildCount()==0?null:(LinearLayout)getChildAt(getChildCount()-1);
            if(pair==null||pair.getChildCount()==2){
                pair=new LinearLayout(getContext());
                pair.setBaselineAligned(false);
                addView(pair,new LayoutParams(0,-2,1));
            }
            var params=new LayoutParams(0,-2,1);
            if(pair.getChildCount()>0)params.setMarginStart(gap);
            pair.addView(button,params);
        }
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            boolean stacked=MeasureSpec.getSize(widthSpec)<4*preferred+3*gap;
            setOrientation(stacked?VERTICAL:HORIZONTAL);
            for(int i=0;i<getChildCount();i++){
                var params=(LayoutParams)getChildAt(i).getLayoutParams();
                params.width=stacked?LayoutParams.MATCH_PARENT:0;
                params.weight=stacked?0:1;
                params.topMargin=stacked&&i>0?gap:0;
                params.setMarginStart(!stacked&&i>0?gap:0);
                params.resolveLayoutDirection(getLayoutDirection());
            }
            super.onMeasure(widthSpec,heightSpec);
        }
    }

    static void endActions(LinearLayout parent,com.example.project_pandora.ui.widget.SpacedActionRow actions){
        // SpacedActionRow fills an AT_MOST spec. Bound it to its measured labels on wide screens.
        var container=new FrameLayout(parent.getContext()){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                actions.measure(MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED),
                        MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
                int available=MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight();
                actions.getLayoutParams().width=Math.min(Math.max(0,available),actions.getMeasuredWidth());
                super.onMeasure(widthSpec,heightSpec);
            }
        };
        container.addView(actions,new FrameLayout.LayoutParams(-2,-2,Gravity.END));
        parent.addView(container,new LinearLayout.LayoutParams(-1,-2));
    }

    static void divider(LinearLayout parent,boolean group){
        Context context=parent.getContext();
        var line=new View(context);
        line.setBackgroundColor(ContextCompat.getColor(context,group?R.color.color_bg_page:R.color.color_divider));
        parent.addView(line,new LinearLayout.LayoutParams(-1,dp(context,group?10:1)));
    }
    private static void clickable(View row,Runnable open){
        Context context=row.getContext();
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(ContextCompat.getColor(context,R.color.color_accent_soft)),
                new ColorDrawable(ContextCompat.getColor(context,R.color.color_surface)),null));
        row.setFocusable(true);
        row.setOnClickListener(v->open.run());
    }
    private static TextView label(Context context,String text,boolean muted){
        var view=new TextView(context);
        view.setTextAppearance(muted?R.style.TextAppearance_Pandora_RecordMeta:R.style.TextAppearance_Pandora_Body);
        view.setTextColor(ContextCompat.getColor(context,muted?R.color.color_text_secondary:R.color.color_text_primary));
        view.setText(text);
        return view;
    }
    static LinearLayout module(LinearLayout parent,int title,String summary,Runnable open){
        Context context=parent.getContext();
        var row=new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(context,60));
        row.setPadding(dp(context,4),dp(context,14),dp(context,4),dp(context,14));
        row.setBaselineAligned(false);
        var caption=label(context,context.getString(title),false);
        var value=label(context,summary,true);
        value.setGravity(Gravity.END);
        value.setPaddingRelative(dp(context,8),0,dp(context,8),0);
        value.setMaxLines(2);
        value.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(caption,new LinearLayout.LayoutParams(0,-2,1));
        row.addView(value,new LinearLayout.LayoutParams(0,-2,1));
        if(open!=null){
            var arrow=new ImageView(context);
            arrow.setImageResource(R.drawable.ic_back);
            arrow.setRotation(180);
            arrow.setColorFilter(ContextCompat.getColor(context,R.color.color_text_secondary));
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(arrow,new LinearLayout.LayoutParams(dp(context,18),dp(context,18)));
            clickable(row,open);
        }
        parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
        return row;
    }
    static LinearLayout entry(LinearLayout parent,String date,String content,String meta,
                              Map<String,String> details,Runnable open){
        Context context=parent.getContext();
        var block=new LinearLayout(context);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(dp(context,4),dp(context,16),dp(context,4),dp(context,8));
        try{
            date=LocalDate.parse(date.substring(0,10)).format(DateTimeFormatter.ofPattern("yyyy年M月d日",Locale.CHINA));
        }catch(java.time.DateTimeException|IndexOutOfBoundsException ignored){}
        var day=label(context,context.getString(R.string.ca_entry,date),false);
        day.setTypeface(day.getTypeface(),android.graphics.Typeface.BOLD);
        block.addView(day);
        var body=label(context,content,false);
        body.setPadding(0,dp(context,10),0,dp(context,8));
        if(open!=null){
            clickable(block,open);
            var arrow=label(context,"›",true);
            arrow.setTextSize(22);
            arrow.setGravity(Gravity.CENTER);
            var line=new LinearLayout(context);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.addView(body,new LinearLayout.LayoutParams(0,-2,1));
            line.addView(arrow,new LinearLayout.LayoutParams(dp(context,24),-2));
            block.addView(line);
        }else block.addView(body);
        details.forEach((key,value)->{
            var detail=label(context,key+"　"+value,true);
            detail.setPadding(0,0,0,dp(context,6));
            block.addView(detail);
        });
        block.addView(label(context,meta,true));
        parent.addView(block,new LinearLayout.LayoutParams(-1,-2));
        return block;
    }
}

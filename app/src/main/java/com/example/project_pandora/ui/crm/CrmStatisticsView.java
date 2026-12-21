package com.example.project_pandora.ui.crm;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import com.example.project_pandora.R;
import com.example.project_pandora.ui.widget.SectionActionRow;
import com.example.project_pandora.ui.widget.SpacedActionRow;
import com.google.android.material.card.MaterialCardView;
import java.util.Locale;

/** Presentation only: counts are supplied by the existing archive filter. */
final class CrmStatisticsView extends ScrollView {
    private final LinearLayout content;

    CrmStatisticsView(Context context,long customers,long followups,int[] counts){
        super(context);
        if(counts.length!=CrmArchive.MODES.length)throw new IllegalArgumentException("Missing archive counts");
        setFillViewport(false);
        setBackgroundColor(color(R.color.color_bg_page));
        content=new LinearLayout(context);content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20),dp(16),dp(20),dp(20));
        addView(content,new LayoutParams(-1,-2));

        var scope=label(R.string.crm_statistics_scope,R.style.TextAppearance_Pandora_BodySmall);
        scope.setTextColor(color(R.color.color_text_secondary));
        content.addView(scope,params(0,12));

        var summary=new SpacedActionRow(context);summary.setTag("statistics-summary");
        summary.addView(metric(R.string.crm_statistics_customers,customers,"statistics-customers"));
        summary.addView(metric(R.string.crm_statistics_followups,followups,"statistics-followups"));
        content.addView(summary,new LinearLayout.LayoutParams(-1,-2));

        group(R.string.crm_statistics_followup_status,new int[]{1,2,CrmArchive.PENDING,3,4,5},counts);
        group(R.string.crm_statistics_membership_status,new int[]{6,8},counts);
        group(R.string.crm_statistics_service_outcomes,new int[]{7,9,10,11},counts);
        var note=label(R.string.crm_statistics_overlap,R.style.TextAppearance_Pandora_BodySmall);
        note.setTextColor(color(R.color.color_text_secondary));content.addView(note,params(16,0));
    }

    private MaterialCardView metric(int title,long value,String tag){
        var card=surface();card.setTag(tag);
        var box=new LinearLayout(getContext());box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(16),dp(16),dp(16));
        var caption=label(title,R.style.TextAppearance_Pandora_BodySmall);
        caption.setTextColor(color(R.color.color_text_secondary));
        var number=new TextView(getContext());number.setTextAppearance(R.style.TextAppearance_Pandora_Title);
        number.setTextColor(color(R.color.color_text_primary));number.setTypeface(number.getTypeface(),Typeface.BOLD);
        number.setText(String.format(Locale.CHINA,"%,d",value));
        box.addView(caption,new LinearLayout.LayoutParams(-1,-2));
        box.addView(number,params(8,0));card.addView(box);
        int textWidth=(int)Math.ceil(Math.max(caption.getPaint().measureText(caption.getText().toString()),number.getPaint().measureText(number.getText().toString())));
        card.setMinimumWidth(Math.max(dp(112),textWidth+dp(32)));
        ViewCompat.setScreenReaderFocusable(card,true);
        return card;
    }

    private void group(int title,int[] modes,int[] counts){
        var heading=label(title,R.style.TextAppearance_Pandora_Section);
        ViewCompat.setAccessibilityHeading(heading,true);
        content.addView(heading,params(20,8));
        var card=surface();var rows=new LinearLayout(getContext());rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(dp(16),0,dp(16),0);card.addView(rows);
        for(int i=0;i<modes.length;i++){
            int index=modes[i];
            if(i>0){var line=new View(getContext());line.setBackgroundColor(color(R.color.color_divider));rows.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));}
            var row=new SectionActionRow(getContext());row.setTag("statistics-mode-"+index);
            row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(dp(48));row.setPadding(0,dp(12),0,dp(12));
            var name=label(CrmArchive.MODES[index],R.style.TextAppearance_Pandora_Body);
            var value=new TextView(getContext());value.setTextAppearance(R.style.TextAppearance_Pandora_Body);
            value.setTextColor(color(R.color.color_text_primary));value.setTypeface(value.getTypeface(),Typeface.BOLD);
            value.setText(getContext().getString(R.string.crm_statistics_customer_count,counts[index]));
            row.addView(name,new LinearLayout.LayoutParams(0,-2,1));row.addView(value,new LinearLayout.LayoutParams(-2,-2));
            ViewCompat.setScreenReaderFocusable(row,true);rows.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
        content.addView(card,new LinearLayout.LayoutParams(-1,-2));
    }

    private MaterialCardView surface(){
        var card=new MaterialCardView(getContext());card.setCardBackgroundColor(color(R.color.color_surface));
        card.setRadius(dp(16));card.setCardElevation(0);card.setStrokeColor(color(R.color.color_divider));card.setStrokeWidth(dp(1));
        card.setClickable(false);card.setFocusable(false);return card;
    }
    private TextView label(int text,int appearance){
        var view=new TextView(getContext());view.setTextAppearance(appearance);view.setTextColor(color(R.color.color_text_primary));view.setText(text);return view;
    }
    private LinearLayout.LayoutParams params(int top,int bottom){var p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);p.bottomMargin=dp(bottom);return p;}
    private int color(int id){return ContextCompat.getColor(getContext(),id);}
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
}

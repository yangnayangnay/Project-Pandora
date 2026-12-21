package com.example.project_pandora.ui.crm;

import android.content.Context;
import android.content.res.Configuration;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.core.graphics.ColorUtils;
import androidx.core.content.ContextCompat;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.project_pandora.R;
import org.junit.Test;
import static org.junit.Assert.*;

/** Compile-only unless the user authorizes an APK/device run. */
public class CrmStatisticsViewTest {
    @Test public void summariesAndEveryCategoryRemainReadableAcrossThemesAndSizes(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context base=ApplicationProvider.getApplicationContext();
            for(int night:new int[]{Configuration.UI_MODE_NIGHT_NO,Configuration.UI_MODE_NIGHT_YES})
                for(float scale:new float[]{1f,1.6f,2f}){
                    var config=new Configuration(base.getResources().getConfiguration());config.fontScale=scale;
                    config.uiMode=(config.uiMode&~Configuration.UI_MODE_NIGHT_MASK)|night;
                    Context context=new ContextThemeWrapper(base.createConfigurationContext(config),R.style.Theme_Project_Pandora);
                    var counts=new int[CrmArchive.MODES.length];for(int i=1;i<counts.length;i++)counts[i]=i*10;
                    var view=new CrmStatisticsView(context,0,987654321,counts);
                    for(int dp:new int[]{240,360,600,240}){
                        int width=Math.round(dp*context.getResources().getDisplayMetrics().density);
                        view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                        view.layout(0,0,width,view.getMeasuredHeight());
                        View summary=view.findViewWithTag("statistics-summary");assertNotNull(summary);
                        assertNotNull(view.findViewWithTag("statistics-customers"));assertNotNull(view.findViewWithTag("statistics-followups"));
                        for(int i=1;i<counts.length;i++){
                            ViewGroup row=view.findViewWithTag("statistics-mode-"+i);assertNotNull(row);assertFalse(row.isClickable());
                            assertEquals(context.getString(CrmArchive.MODES[i]),((TextView)row.getChildAt(0)).getText().toString());
                            assertEquals(context.getString(R.string.crm_statistics_customer_count,counts[i]),((TextView)row.getChildAt(1)).getText().toString());
                        }
                        assertReadable(view);
                    }
                    int surface=ContextCompat.getColor(context,R.color.color_surface);
                    assertTrue(ColorUtils.calculateContrast(ContextCompat.getColor(context,R.color.color_text_primary),surface)>=4.5);
                    assertTrue(ColorUtils.calculateContrast(ContextCompat.getColor(context,R.color.color_text_secondary),surface)>=4.5);
                }
        });
    }
    private static void assertReadable(View view){
        if(view instanceof TextView){
            TextView text=(TextView)view;assertNotNull(text.getLayout());
            for(int i=0;i<text.getLineCount();i++)assertEquals(0,text.getLayout().getEllipsisCount(i));
            assertTrue(text.getLayout().getHeight()<=text.getHeight()-text.getCompoundPaddingTop()-text.getCompoundPaddingBottom());
        }
        if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)assertReadable(((ViewGroup)view).getChildAt(i));
    }
}

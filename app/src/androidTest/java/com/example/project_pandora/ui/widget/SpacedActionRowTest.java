package com.example.project_pandora.ui.widget;

import android.content.Context;
import android.content.res.Configuration;
import android.view.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.example.project_pandora.R;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Source-compiled in normal checks; device execution requires explicit APK authorization. */
@RunWith(AndroidJUnit4.class)
public class SpacedActionRowTest {
    @Test public void crmAndLogActionsStaySpacedAtActualFontScale(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context base=ApplicationProvider.getApplicationContext();
            for(float scale:new float[]{1f,1.5f,2f})for(int width:new int[]{288,328,448}){
                Configuration config=new Configuration(base.getResources().getConfiguration());config.fontScale=scale;
                Context context=new ContextThemeWrapper(base.createConfigurationContext(config),R.style.Theme_Project_Pandora);
                for(int[] labels:new int[][]{{R.string.crm_query,R.string.crm_filter,R.string.crm_add},{R.string.log_filter_action,R.string.crm_directory}}){
                    SpacedActionRow row=new SpacedActionRow(context);for(int label:labels)row.addView(ActionButtons.create(context,label));
                    if(labels.length==2)((com.google.android.material.button.MaterialButton)row.getChildAt(0)).setText(context.getString(R.string.log_filter_action_count,3));
                    int available=Math.round(width*context.getResources().getDisplayMetrics().density);
                    row.measure(View.MeasureSpec.makeMeasureSpec(available,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));row.layout(0,0,available,row.getMeasuredHeight());
                    int gap=Math.round(12*context.getResources().getDisplayMetrics().density);
                    for(int i=0;i<row.getChildCount();i++){
                        View child=row.getChildAt(i);assertTrue(child.getLeft()>=0);assertTrue(child.getRight()<=available);assertEquals(row.getChildAt(0).getWidth(),child.getWidth());assertEquals(row.getChildAt(0).getHeight(),child.getHeight());
                        assertTrue(child.getHeight()>=48*context.getResources().getDisplayMetrics().density);
                        if(i>0){View prior=row.getChildAt(i-1);assertTrue(child.getLeft()-prior.getRight()>=gap||child.getTop()-prior.getBottom()>=gap);}
                    }
                }
            }
        });
    }
}

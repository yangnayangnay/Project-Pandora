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
    @Test public void archiveActionsStayTogetherWhenPendingIsSelected(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context base=ApplicationProvider.getApplicationContext();
            for(float scale:new float[]{1f,1.5f,2f}){
                Configuration config=new Configuration(base.getResources().getConfiguration());
                config.fontScale=scale;
                Context context=new ContextThemeWrapper(base.createConfigurationContext(config),R.style.Theme_Project_Pandora);
                float density=context.getResources().getDisplayMetrics().density;
                SpacedActionRow row=new SpacedActionRow(context);
                row.setSingleRow(true);
                var filter=ActionButtons.secondary(context,R.string.log_filter_action);
                FilterActions.bind(filter,true,3);
                int padding=Math.round(4*density);
                filter.setPaddingRelative(padding,filter.getPaddingTop(),padding,filter.getPaddingBottom());
                row.addView(filter);
                var pending=ActionButtons.create(context,R.string.ca_pending_selected);
                row.addView(pending);
                var create=ActionButtons.create(context,R.string.crm_add);
                row.addView(create);
                int width=Math.round(288*density),gap=Math.round(12*density);
                for(int visibility:new int[]{View.VISIBLE,View.GONE}){
                    create.setVisibility(visibility);
                    row.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                            View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                    row.layout(0,0,width,row.getMeasuredHeight());
                    int count=visibility==View.VISIBLE?3:2;
                    for(int i=0;i<count;i++){
                        View child=row.getChildAt(i);
                        assertEquals(0,child.getTop());
                        assertEquals(ActionRowMetrics.cellWidth(width,gap,count),child.getWidth());
                        assertEquals(row.getHeight(),child.getHeight());
                        assertTrue(child.getHeight()>=Math.round(48*density));
                        if(i>0)assertEquals(gap,child.getLeft()-row.getChildAt(i-1).getRight());
                    }
                }
            }
        });
    }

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

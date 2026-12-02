package com.example.project_pandora.ui.widget;
import android.content.*;
import android.content.res.Configuration;
import android.view.*;
import android.widget.*;
import com.example.project_pandora.R;
import com.google.android.material.tabs.TabLayout;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
/** Compile only unless APK/device execution has separately been authorized. */
public class CompanyCalendarHeaderTest {
    @Test public void actualHeaderReflowsWithoutWrappingLabelsOrChangingSelection(){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
        Context base=ApplicationProvider.getApplicationContext();for(int night:new int[]{Configuration.UI_MODE_NIGHT_NO,Configuration.UI_MODE_NIGHT_YES})for(float scale:new float[]{1,1.3f,1.5f,2})for(int width:new int[]{320,360,412}){
            var config=new Configuration(base.getResources().getConfiguration());config.fontScale=scale;config.uiMode=(config.uiMode&~Configuration.UI_MODE_NIGHT_MASK)|night;
            Context context=new ContextThemeWrapper(base.createConfigurationContext(config),R.style.Theme_Project_Pandora);
            View root=LayoutInflater.from(context).inflate(R.layout.fragment_view,null,false);TabLayout tabs=root.findViewById(R.id.tabLayout);
            var header=(CompanyCalendarHeader)tabs.getParent();for(int label:new int[]{R.string.company_calendar_month,R.string.company_calendar_week,R.string.company_calendar_day})CompanyCalendarHeader.addModeTab(tabs,label);
            int pixels=Math.round(width*context.getResources().getDisplayMetrics().density);header.measure(View.MeasureSpec.makeMeasureSpec(pixels,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));header.layout(0,0,pixels,header.getMeasuredHeight());
            View actions=header.getChildAt(1);assertTrue(tabs.getWidth()>=Math.round(144*context.getResources().getDisplayMetrics().density));assertTrue(tabs.getHeight()>0);assertTrue(tabs.getLeft()>=0);assertTrue(tabs.getRight()<=pixels);assertTrue(actions.getRight()<=pixels);
            if(header.getOrientation()==LinearLayout.VERTICAL)assertTrue(actions.getTop()>=tabs.getBottom());else assertTrue(actions.getLeft()>=tabs.getRight());
            String[] expected={"月视图","周视图","日视图"};for(int i=0;i<3;i++){var tab=tabs.getTabAt(i);TextView label=(TextView)tab.getCustomView();assertEquals(expected[i],label.getText().toString());assertEquals(View.VISIBLE,label.getVisibility());assertTrue(label.getWidth()>0);assertTrue(label.getHeight()>0);assertEquals(1,label.getMaxLines());assertEquals(1,label.getLineCount());assertTrue(label.getLayout().getEllipsisCount(0)==0);assertTrue(label.getPaint().measureText(label.getText().toString())<=label.getWidth());tabs.selectTab(tab);assertEquals(i,tabs.getSelectedTabPosition());assertEquals(expected[i],label.getText().toString());}
        }
    });}

    @Test public void wholePageReservesTabsWhenActionsWouldFillTheirAtMostLimit(){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
        Context base=ApplicationProvider.getApplicationContext();
        var config=new Configuration(base.getResources().getConfiguration());config.fontScale=1;
        Context context=new ContextThemeWrapper(base.createConfigurationContext(config),R.style.Theme_Project_Pandora);
        View root=LayoutInflater.from(context).inflate(R.layout.fragment_view,null,false);
        TabLayout tabs=root.findViewById(R.id.tabLayout);CompanyCalendarHeader header=(CompanyCalendarHeader)tabs.getParent();
        for(int label:new int[]{R.string.company_calendar_month,R.string.company_calendar_week,R.string.company_calendar_day})CompanyCalendarHeader.addModeTab(tabs,label);
        View actions=header.getChildAt(1);boolean sawInline=false,sawStacked=false;
        float density=context.getResources().getDisplayMetrics().density;
        for(int width:new int[]{320,412,448,600,320,448}){
            int pixels=Math.round(width*density),height=Math.round(900*density);
            root.measure(View.MeasureSpec.makeMeasureSpec(pixels,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
            root.layout(0,0,pixels,height);
            assertTrue("The rendered tabs must never collapse to zero width",tabs.getWidth()>=Math.round(144*density));
            assertTrue(tabs.getHeight()>=Math.round(48*density));assertTrue(header.getBottom()<=height);
            assertEquals(0,((LinearLayout.LayoutParams)tabs.getLayoutParams()).weight,0);
            if(header.getOrientation()==LinearLayout.HORIZONTAL){
                sawInline=true;assertTrue(((LinearLayout.LayoutParams)actions.getLayoutParams()).width>0);
                assertTrue(tabs.getRight()<=actions.getLeft());assertTrue(actions.getRight()<=header.getWidth());
            }else{sawStacked=true;assertTrue(tabs.getBottom()<=actions.getTop());}
            String[] expected={"月视图","周视图","日视图"};
            for(int i=0;i<3;i++){
                TextView label=(TextView)tabs.getTabAt(i).getCustomView();assertEquals(expected[i],label.getText().toString());
                android.graphics.Rect bounds=new android.graphics.Rect();label.getDrawingRect(bounds);header.offsetDescendantRectToMyCoords(label,bounds);
                assertTrue(bounds.width()>0);assertTrue(bounds.height()>0);assertTrue(bounds.left>=0);assertTrue(bounds.right<=header.getWidth());
                assertTrue(bounds.top>=0);assertTrue(bounds.bottom<=header.getHeight());assertEquals(1,label.getLineCount());
            }
        }
        assertTrue("Cover the previously broken inline layout",sawInline);assertTrue("Keep the narrow-screen fallback",sawStacked);
    });}
}

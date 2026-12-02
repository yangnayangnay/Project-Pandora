package com.example.project_pandora.ui.crm;
import org.junit.Test;
import android.content.*;
import android.view.*;
import android.widget.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.project_pandora.R;
import com.example.project_pandora.ui.widget.*;
import java.util.*;
import static org.junit.Assert.*;
/** Source-compiled only; not a claim of device acceptance. */
public class CrmRecordPresentationTest {
    @Test public void staticEntitlementAndServiceLinkHaveDifferentInteractionSemantics(){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
        Context context=new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),R.style.Theme_Project_Pandora);var parent=new LinearLayout(context);parent.setOrientation(LinearLayout.VERTICAL);var fields=new LinkedHashMap<String,String>();fields.put("权益说明","预约确认与现场接待，保留完整说明");
        var readOnly=CrmRecordCards.fields(context,parent,"会员包含权益",fields,null);assertFalse(readOnly.isClickable());assertFalse(readOnly.isFocusable());assertEquals(View.GONE,readOnly.findViewById(R.id.crmRecordChevron).getVisibility());
        int[] opened={0};var link=CrmRecordCards.fields(context,parent,"实际服务",fields,()->opened[0]++);assertTrue(link.isClickable());assertEquals(View.VISIBLE,link.findViewById(R.id.crmRecordChevron).getVisibility());link.performClick();assertEquals(1,opened[0]);assertTrue(link.getContentDescription().toString().contains("查看详情"));
    });}
    @Test public void filterStateAndSearchPlacementStayConsistent(){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
        Context context=new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),R.style.Theme_Project_Pandora);var filter=ActionButtons.secondary(context,R.string.log_filter_action);FilterActions.bind(filter,false,3);assertTrue(filter.getText().toString().contains("3"));assertTrue(filter.getContentDescription().toString().contains("展开"));FilterActions.bind(filter,true,3);assertTrue(filter.getContentDescription().toString().contains("收起"));assertTrue(filter.getText().toString().contains("3"));
        View log=LayoutInflater.from(context).inflate(R.layout.fragment_log,null,false);View keyword=log.findViewById(R.id.editKeyword),panel=log.findViewById(R.id.cardLogFilters);ViewParent cursor=keyword.getParent();while(cursor instanceof View){assertNotSame(panel,cursor);cursor=cursor.getParent();}assertNotNull(log.findViewById(R.id.textLogResultCount));
    });}
    @Test public void normalCrmTabLabelsFitWithoutForcedHorizontalScrolling(){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
        Context base=ApplicationProvider.getApplicationContext();var config=new android.content.res.Configuration(base.getResources().getConfiguration());config.fontScale=1;
        Context context=new ContextThemeWrapper(base.createConfigurationContext(config),R.style.Theme_Project_Pandora);
        for(int width:new int[]{320,360,412}){var tabs=(com.google.android.material.tabs.TabLayout)LayoutInflater.from(context).inflate(R.layout.view_crm_tabs,null,false);for(int label:new int[]{R.string.crm_customers,R.string.crm_businesses,R.string.crm_employees,R.string.crm_contracts})tabs.addTab(tabs.newTab().setText(label).setCustomView(R.layout.view_record_tab));int pixels=Math.round((width-32)*context.getResources().getDisplayMetrics().density);tabs.measure(View.MeasureSpec.makeMeasureSpec(pixels,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));tabs.layout(0,0,pixels,tabs.getMeasuredHeight());View content=tabs.getChildAt(0);assertTrue("Tab content should fit at "+width,content.getWidth()<=pixels+1);for(int i=0;i<4;i++){TextView label=(TextView)tabs.getTabAt(i).getCustomView();assertEquals(1,label.getLineCount());assertTrue(label.getPaint().measureText(label.getText().toString())<=label.getWidth());}}
    });}
}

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
    @Test public void customerSummariesShowOnlyKnownBanquetStatusAtLargeFont(){
        InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{
            Context base=ApplicationProvider.getApplicationContext();
            var config=new android.content.res.Configuration(base.getResources().getConfiguration());
            config.fontScale=1.6f;
            Context context=new ContextThemeWrapper(base.createConfigurationContext(config),R.style.Theme_Project_Pandora);
            var parent=new LinearLayout(context);
            var customer=new HashMap<String,Object>();
            customer.put("name","张女士");customer.put("kind","PERSON");
            customer.put("mall_linked",true);customer.put("follow_summary",List.of());
            customer.put("last_follow","2026-12-01T14:30");customer.put("last_channel","微信沟通");
            customer.put("next_follow","2026-12-18T10:00");customer.put("mall_expiry","2027-06-18");
            customer.put("tags",List.of(Map.of("name","重点客户")));
            var unknown=CrmProfileCards.customer(parent,customer,()->{});
            measureCard(unknown,288);
            assertFalse(unknown.getContentDescription().toString().contains("宴请未使用"));
            customer.put("banquet_used",false);
            var card=CrmProfileCards.customer(parent,customer,()->{});
            measureCard(card,288);
            var value=card.getContentDescription().toString();
            assertTrue(value.contains("宴请未使用"));assertTrue(value.contains("重点客户"));
            assertTrue(value.contains("微信沟通"));assertTrue(value.contains("12-18 10:00"));
            var fields=(LinearLayout)card.findViewById(R.id.crmProfileFields);
            for(int i=0;i<fields.getChildCount();i++){
                var row=(LinearLayout)fields.getChildAt(i);
                assertEquals(LinearLayout.VERTICAL,row.getOrientation());
                assertTrue(row.getChildAt(1).getRight()<=row.getWidth());
            }
        });
    }
    @Test public void alphabeticalIndexActivatesOnlyAvailableGroups() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context base=ApplicationProvider.getApplicationContext();
            Context context=new ContextThemeWrapper(base,R.style.Theme_Project_Pandora);
            var jumps=new ArrayList<String>();
            var index=new CrmCustomerIndex(context,jumps::add,()->{});
            index.setInitials(Set.of("C","G","#"));
            assertEquals(View.VISIBLE,index.getVisibility());
            assertFalse(index.getChildAt(0).isEnabled());
            assertTrue(index.getChildAt(2).performClick());
            assertTrue(index.getChildAt(26).performClick());
            assertEquals(List.of("C","#"),jumps);
            index.setInitials(Set.of());
            assertEquals(View.GONE,index.getVisibility());
        });
    }
    @Test public void customerSortLabelsKeepIdenticalBounds() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context base=ApplicationProvider.getApplicationContext();
            for(float scale:new float[]{1f,1.5f}) {
                var config=new android.content.res.Configuration(base.getResources().getConfiguration());
                config.fontScale=scale;
                Context context=new ContextThemeWrapper(base.createConfigurationContext(config),R.style.Theme_Project_Pandora);
                var row=new SpacedActionRow(context);
                var sort=ActionButtons.secondary(context,R.string.crm_sort_recent);
                int inset=Math.round(6*context.getResources().getDisplayMetrics().density);
                sort.setPaddingRelative(inset,sort.getPaddingTop(),inset,sort.getPaddingBottom());
                row.reserveLabels(sort,context.getString(R.string.crm_sort_recent),context.getString(R.string.crm_sort_initial));
                row.addView(ActionButtons.secondary(context,R.string.crm_all_types));
                row.addView(sort);
                row.addView(ActionButtons.text(context,R.string.crm_reset));
                for(int width:new int[]{320,384,420}){
                    sort.setText(R.string.crm_sort_recent);
                    measureCard(row,width);
                    final var bounds=new android.graphics.Rect(sort.getLeft(),sort.getTop(),sort.getRight(),sort.getBottom());
                    sort.setText(R.string.crm_sort_initial);
                    measureCard(row,width);
                    assertEquals(bounds,new android.graphics.Rect(sort.getLeft(),sort.getTop(),sort.getRight(),sort.getBottom()));
                }
            }
        });
    }
    @Test public void customerCardWrapsItsNameAndFieldsAcrossWidths() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context base = ApplicationProvider.getApplicationContext();
            String name = "华东地区新材料研发与销售客户服务有限公司";
            Map<String, Object> record = Map.of(
                    "name", name, "kind", "ENTERPRISE", "owner_id", 1L,
                    "responsible_people", List.of(Map.of("id", 1L, "name", "王文"), Map.of("id", 2L, "name", "陈雨")));
            for (float fontScale : new float[]{1f, 1.6f}) {
                var config = new android.content.res.Configuration(base.getResources().getConfiguration());
                config.fontScale = fontScale;
                Context context = new ContextThemeWrapper(base.createConfigurationContext(config),
                        R.style.Theme_Project_Pandora);
                for (int width : new int[]{320, 412}) {
                    var parent = new LinearLayout(context);
                    int[] opened = {0};
                    View card = CrmProfileCards.customer(parent, record, () -> opened[0]++);
                    measureCard(card, width - 32);

                    TextView title = card.findViewById(R.id.crmRecordTitle);
                    assertEquals(name, title.getText().toString());
                    assertEquals(0, title.getLayout().getEllipsisCount(title.getLineCount() - 1));
                    assertTrue(card.getContentDescription().toString().contains("对接人员：王文、陈雨"));
                    assertEquals(context.getString(R.string.crm_enterprise),
                            ((TextView) card.findViewById(R.id.crmProfileCategory)).getText().toString());
                    var fields = (LinearLayout) card.findViewById(R.id.crmProfileFields);
                    assertEquals(1, fields.getChildCount());
                    var team = (LinearLayout) fields.getChildAt(0);
                    TextView value = (TextView) team.getChildAt(1);
                    assertEquals(width == 412 && fontScale == 1f ? LinearLayout.HORIZONTAL
                            : LinearLayout.VERTICAL, team.getOrientation());
                    assertTrue(value.getRight() <= team.getWidth());
                    assertTrue(card.performClick());
                    assertEquals(1, opened[0]);
                }
            }
        });
    }

    private static void measureCard(View card, int widthDp) {
        int width = Math.round(widthDp * card.getResources().getDisplayMetrics().density);
        card.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        card.layout(0, 0, width, card.getMeasuredHeight());
    }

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

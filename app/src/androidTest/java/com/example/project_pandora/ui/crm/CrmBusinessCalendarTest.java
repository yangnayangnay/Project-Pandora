package com.example.project_pandora.ui.crm;
import android.content.Context;
import android.view.*;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.project_pandora.R;
import com.example.project_pandora.ui.widget.PhoneMonthView;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
/** Source compilation is allowed; no device execution without APK authorization. */
public class CrmBusinessCalendarTest {
    @Test public void sixWeekCalendarUsesItsNaturalHeight(){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{Context context=new ContextThemeWrapper(ApplicationProvider.getApplicationContext(),R.style.Theme_Project_Pandora);CrmBusinessCalendar panel=new CrmBusinessCalendar(context,rows->{},row->{});PhoneMonthView calendar=(PhoneMonthView)panel.getChildAt(1);Calendar last=Calendar.getInstance();last.set(2026,Calendar.AUGUST,31);calendar.setDate(last);int width=Math.round(360*context.getResources().getDisplayMetrics().density);panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));assertTrue(calendar.getMeasuredHeight()>380*context.getResources().getDisplayMetrics().density);assertTrue(calendar.selectedDateTop()<calendar.getMeasuredHeight());});}
}

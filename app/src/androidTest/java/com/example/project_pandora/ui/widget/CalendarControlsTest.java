package com.example.project_pandora.ui.widget;

import android.content.Context;
import android.content.res.Configuration;
import android.view.*;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.project_pandora.R;
import com.google.android.material.button.MaterialButton;
import java.util.Calendar;
import org.junit.Test;
import static org.junit.Assert.*;

/** Source-compiled only unless device testing is separately authorized. */
public class CalendarControlsTest {
    @Test public void todayStaysCompleteInEveryCalendarHeader() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context base = ApplicationProvider.getApplicationContext();
            for (int night : new int[]{Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES})
                for (float scale : new float[]{1, 1.3f, 1.5f, 2}) for (int width : new int[]{320, 360, 412}) {
                    Configuration config = new Configuration(base.getResources().getConfiguration());
                    config.fontScale = scale; config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | night;
                    Context context = new ContextThemeWrapper(base.createConfigurationContext(config), R.style.Theme_Project_Pandora);
                    int[][] layouts = {{R.layout.fragment_view,R.id.btnResetZoom}, {R.layout.fragment_mindmap,R.id.btnDailyToday},
                            {R.layout.activity_company_person_logs,R.id.buttonToday}, {R.layout.preview_schedule_month,R.id.btnResetZoom}};
                    for (int[] layout : layouts) {
                        View root = LayoutInflater.from(context).inflate(layout[0], null, false);
                        TextView today = root.findViewById(layout[1]);
                        checkHeader(context, (CalendarDateHeader) today.getParent(), today, width);
                    }
                    TaskScheduleView schedule = new TaskScheduleView(context);
                    CalendarDateHeader header = (CalendarDateHeader) schedule.getChildAt(0);
                    TextView today = (TextView) header.getChildAt(2);
                    checkHeader(context, header, today, width);
                    Calendar old = Calendar.getInstance(); old.add(Calendar.MONTH, -2); schedule.setDate(old);
                    Calendar[] chosen = {null}; schedule.setOnDateChanged(date -> chosen[0] = date);
                    today.performClick(); assertNotNull(chosen[0]);
                    Calendar now = Calendar.getInstance();
                    assertEquals(now.get(Calendar.YEAR), chosen[0].get(Calendar.YEAR));
                    assertEquals(now.get(Calendar.DAY_OF_YEAR), chosen[0].get(Calendar.DAY_OF_YEAR));
                }
        });
    }

    private void checkHeader(Context context, CalendarDateHeader header, TextView today, int width) {
        for (int i = 0; i < header.getChildCount(); i++) if (header.getChildAt(i).getLayoutParams().width == 0)
            ((TextView) header.getChildAt(i)).setText("2026年12月");
        int pixels = Math.round(width * context.getResources().getDisplayMetrics().density);
        header.measure(View.MeasureSpec.makeMeasureSpec(pixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        header.layout(0, 0, pixels, header.getMeasuredHeight());
        assertEquals("今天", today.getText().toString()); assertEquals(View.VISIBLE, today.getVisibility());
        assertEquals(1, today.getLineCount()); assertEquals(0, today.getLayout().getEllipsisCount(0));
        assertTrue(today.getPaint().measureText("今天") <= today.getWidth() - today.getCompoundPaddingLeft() - today.getCompoundPaddingRight());
        int touch = Math.round(48 * context.getResources().getDisplayMetrics().density);
        assertTrue(today.getWidth() >= touch); assertTrue(today.getHeight() >= touch);
        for (int i = 0; i < header.getChildCount(); i++) {
            View child = header.getChildAt(i); assertTrue(child.getLeft() >= 0); assertTrue(child.getRight() <= pixels);
            assertTrue(child.getTop() >= 0); assertTrue(child.getBottom() <= header.getHeight());
            for (int j = 0; j < i; j++) {
                View previous = header.getChildAt(j);
                assertFalse(android.graphics.Rect.intersects(new android.graphics.Rect(child.getLeft(),child.getTop(),child.getRight(),child.getBottom()),
                        new android.graphics.Rect(previous.getLeft(),previous.getTop(),previous.getRight(),previous.getBottom())));
            }
        }
    }

    @Test public void specifiedButtonsUseSharedBrownAndSecondaryColors() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Context context = new ContextThemeWrapper(ApplicationProvider.getApplicationContext(), R.style.Theme_Project_Pandora);
            View company = LayoutInflater.from(context).inflate(R.layout.fragment_view, null, false);
            View log = LayoutInflater.from(context).inflate(R.layout.fragment_log, null, false);
            for (MaterialButton button : new MaterialButton[]{company.findViewById(R.id.btnCompanyDirectory),
                    company.findViewById(R.id.btnTaskDetails), log.findViewById(R.id.btnCompanyDirectory)}) {
                assertEquals(ContextCompat.getColorStateList(context,R.color.pandora_brown_action_fill).getDefaultColor(), button.getBackgroundTintList().getDefaultColor());
                assertEquals(android.graphics.Color.WHITE, button.getCurrentTextColor());
            }
            MaterialButton filter = log.findViewById(R.id.btnLogFilters), reference = ActionButtons.secondary(context,R.string.log_filter_action);
            assertEquals(reference.getBackgroundTintList().getDefaultColor(),filter.getBackgroundTintList().getDefaultColor());
            assertEquals(reference.getCurrentTextColor(),filter.getCurrentTextColor());
            FilterActions.bind(filter,true,2); assertTrue(filter.getText().toString().contains("2"));
        });
    }
}

package com.example.project_pandora.ui.widget;
import org.junit.Test;
import static org.junit.Assert.*;
public class CalendarHeaderMetricsTest {
    @Test public void exactFitStaysInlineButOnePixelLessReflows(){assertTrue(CalendarHeaderMetrics.fitsOneRow(356,168,180,8));assertFalse(CalendarHeaderMetrics.fitsOneRow(355,168,180,8));}
    @Test public void narrowScreensAndLargerLabelsUseMoreRowsWithoutShrinking(){assertFalse(CalendarHeaderMetrics.fitsOneRow(296,174,188,8));assertTrue(CalendarHeaderMetrics.fitsOneRow(424,174,188,8));assertFalse(CalendarHeaderMetrics.fitsOneRow(424,270,252,8));}
    @Test public void fitCalculationDoesNotOverflow(){assertFalse(CalendarHeaderMetrics.fitsOneRow(Integer.MAX_VALUE,Integer.MAX_VALUE,48,8));}
}

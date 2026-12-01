package com.example.project_pandora.ui.widget;
import org.junit.Test;
import static org.junit.Assert.*;
public class ActionRowMetricsTest {
    @Test public void regularCrmAndLogActionsFitWithExplicitGaps(){assertEquals(3,ActionRowMetrics.columns(288,88,12,3));assertEquals(88,ActionRowMetrics.cellWidth(288,12,3));assertEquals(2,ActionRowMetrics.columns(288,100,12,2));assertEquals(138,ActionRowMetrics.cellWidth(288,12,2));}
    @Test public void largeTextWrapsRatherThanClippingAndHiddenActionsReflow(){assertEquals(1,ActionRowMetrics.columns(288,190,12,2));assertEquals(2,ActionRowMetrics.rows(2,1));assertEquals(2,ActionRowMetrics.columns(288,88,12,2));assertEquals(0,ActionRowMetrics.columns(288,88,12,0));}
    @Test public void gridNeverOverlapsOrEscapesTheAvailableWidth(){for(int width=200;width<=800;width+=7)for(int preferred=64;preferred<=240;preferred+=13)for(int count=1;count<=5;count++){int columns=ActionRowMetrics.columns(width,preferred,12,count);int cell=ActionRowMetrics.cellWidth(width,12,columns);assertTrue(columns>=1&&columns<=count);assertTrue(cell>=48);assertTrue(columns*cell+(columns-1)*12<=width);assertTrue(ActionRowMetrics.rows(count,columns)*columns>=count);}}
}

package com.example.project_pandora.ui.widget;

/** Pixel-based fit decision; no device width or font-scale assumptions. */
public final class CalendarHeaderMetrics {
    private CalendarHeaderMetrics() {}
    public static boolean fitsOneRow(int available,int tabs,int actions,int gap){
        return (long)Math.max(0,tabs)+Math.max(0,actions)+Math.max(0,gap)<=Math.max(0,available);
    }
}

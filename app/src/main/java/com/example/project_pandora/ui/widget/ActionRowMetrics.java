package com.example.project_pandora.ui.widget;

/** Equal-width grid policy shared by spaced action rows; independent of Android for verification. */
public final class ActionRowMetrics {
    private ActionRowMetrics() {}
    public static int columns(int width,int preferredWidth,int gap,int count) {
        if(count<=0) return 0;
        return Math.min(count,Math.max(1,(Math.max(0,width)+Math.max(0,gap))/(Math.max(1,preferredWidth)+Math.max(0,gap))));
    }
    public static int cellWidth(int width,int gap,int columns) {
        return columns<=0?0:Math.max(0,(width-Math.max(0,gap)*(columns-1))/columns);
    }
    public static int rows(int count,int columns) {return count<=0||columns<=0?0:(count+columns-1)/columns;}
}

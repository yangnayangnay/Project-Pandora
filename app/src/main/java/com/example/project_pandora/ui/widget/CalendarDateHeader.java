package com.example.project_pandora.ui.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.List;

/** A zero-width child is the flexible date; actions retain their intrinsic text width. */
public final class CalendarDateHeader extends ViewGroup {
    private final List<View> children = new ArrayList<>();
    private final List<View> actions = new ArrayList<>();
    private View date;
    private boolean inline;
    private int firstRowHeight;

    public CalendarDateHeader(Context context) { this(context, null); }
    public CalendarDateHeader(Context context, AttributeSet attrs) { super(context, attrs); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        children.clear(); actions.clear(); date = null;
        int actionWidth = 0, naturalWidth = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            children.add(child);
            LayoutParams params = child.getLayoutParams();
            boolean isDate = params.width == 0;
            int childWidth = params.width > 0 ? MeasureSpec.makeMeasureSpec(params.width, MeasureSpec.EXACTLY)
                    : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            child.measure(childWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            naturalWidth += child.getMeasuredWidth();
            if (isDate) date = child;
            else { actions.add(child); actionWidth += child.getMeasuredWidth(); }
        }
        int gap = dp(4), padding = getPaddingLeft() + getPaddingRight();
        int totalGap = Math.max(0, children.size() - 1) * gap;
        int width = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED
                ? naturalWidth + totalGap + padding : MeasureSpec.getSize(widthSpec);
        int available = Math.max(0, width - padding);
        inline = CalendarHeaderMetrics.fitsOneRow(available,
                date == null ? 0 : date.getMeasuredWidth(), actionWidth, totalGap);
        if (date != null) date.measure(MeasureSpec.makeMeasureSpec(
                inline ? Math.max(0, available - actionWidth - totalGap) : available,
                MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        firstRowHeight = date == null ? 0 : date.getMeasuredHeight();
        int height;
        if (inline) {
            for (View child : children) firstRowHeight = Math.max(firstRowHeight, child.getMeasuredHeight());
            height = firstRowHeight;
        } else {
            int used = 0, rowHeight = 0, rowsHeight = 0;
            for (View action : actions) {
                if (used > 0 && used + gap + action.getMeasuredWidth() > available) {
                    rowsHeight += rowHeight + gap; used = 0; rowHeight = 0;
                }
                used += (used == 0 ? 0 : gap) + action.getMeasuredWidth();
                rowHeight = Math.max(rowHeight, action.getMeasuredHeight());
            }
            height = firstRowHeight + (date != null && !actions.isEmpty() ? gap : 0) + rowsHeight + rowHeight;
        }
        setMeasuredDimension(resolveSize(width, widthSpec), resolveSize(Math.max(getSuggestedMinimumHeight(),
                height + getPaddingTop() + getPaddingBottom()), heightSpec));
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int gap = dp(4), x = getPaddingLeft(), y = getPaddingTop();
        if (inline) {
            for (View child : children) {
                int childTop = y + (firstRowHeight - child.getMeasuredHeight()) / 2;
                child.layout(x, childTop, x + child.getMeasuredWidth(), childTop + child.getMeasuredHeight());
                x += child.getMeasuredWidth() + gap;
            }
        } else {
            if (date != null) { date.layout(x, y, x + date.getMeasuredWidth(), y + date.getMeasuredHeight()); y += firstRowHeight + gap; }
            int rowHeight = 0;
            for (View action : actions) {
                if (x > getPaddingLeft() && x + action.getMeasuredWidth() > getWidth() - getPaddingRight()) {
                    x = getPaddingLeft(); y += rowHeight + gap; rowHeight = 0;
                }
                action.layout(x, y, x + action.getMeasuredWidth(), y + action.getMeasuredHeight());
                x += action.getMeasuredWidth() + gap;
                rowHeight = Math.max(rowHeight, action.getMeasuredHeight());
            }
        }
    }
    @Override protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT); }
    @Override public LayoutParams generateLayoutParams(AttributeSet attrs) { return new LayoutParams(getContext(), attrs); }
}

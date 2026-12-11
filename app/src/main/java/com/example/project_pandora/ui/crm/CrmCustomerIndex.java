package com.example.project_pandora.ui.crm;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import com.example.project_pandora.R;
import java.util.Set;
import java.util.function.Consumer;

final class CrmCustomerIndex extends LinearLayout {
    private static final String INITIALS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ#";
    private final Consumer<String> jumpTo;
    private final Runnable gestureFinished;
    private final int rowHeight;
    private final int touchSlop;
    private TextView active;
    private float downY;
    private boolean tracking;

    CrmCustomerIndex(Context context, Consumer<String> jumpTo, Runnable gestureFinished) {
        super(context);
        this.jumpTo = jumpTo;
        this.gestureFinished = gestureFinished;
        rowHeight = Math.round(22 * getResources().getDisplayMetrics().density);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setOrientation(VERTICAL);
        var background = new GradientDrawable();
        background.setColor(ContextCompat.getColor(context, R.color.color_surface));
        background.setCornerRadius(rowHeight);
        setBackground(background);
        int[][] states = {{-android.R.attr.state_enabled}, {android.R.attr.state_selected}, {}};
        int[] colors = {
                ContextCompat.getColor(context, R.color.color_text_tertiary),
                ContextCompat.getColor(context, R.color.color_accent),
                ContextCompat.getColor(context, R.color.color_text_primary)};
        var textColors = new ColorStateList(states, colors);
        for (int index = 0; index < INITIALS.length(); index++) {
            String letter = INITIALS.substring(index, index + 1);
            var item = new TextView(context);
            item.setGravity(Gravity.CENTER);
            item.setText(letter);
            item.setTextSize(12);
            item.setIncludeFontPadding(false);
            item.setTextColor(textColors);
            item.setContentDescription(context.getString(R.string.crm_jump_to_initial, letter));
            item.setOnClickListener(view -> activate(item));
            addView(item, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        }
        setInitials(Set.of());
    }

    void setInitials(Set<String> available) {
        if (active != null) active.setSelected(false);
        active = null;
        for (int i = 0; i < getChildCount(); i++) {
            var item = (TextView) getChildAt(i);
            boolean enabled = available.contains(item.getText().toString());
            item.setEnabled(enabled);
            item.setFocusable(enabled);
            item.setImportantForAccessibility(enabled ? IMPORTANT_FOR_ACCESSIBILITY_YES
                    : IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        setVisibility(available.isEmpty() ? GONE : VISIBLE);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int fitted = resolveSize(preferredHeight(), heightSpec);
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(fitted, MeasureSpec.EXACTLY));
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downY = event.getY();
        }
        return event.getActionMasked() == MotionEvent.ACTION_MOVE
                && Math.abs(event.getY() - downY) > touchSlop;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) tracking = true;
        boolean handled=super.dispatchTouchEvent(event);
        if (event.getActionMasked() == MotionEvent.ACTION_UP || event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            tracking = false;
            gestureFinished.run();
        }
        return handled;
    }

    boolean isTracking() {
        return tracking;
    }

    int preferredHeight() {
        return rowHeight * getChildCount();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                for (int i = 0; i < getChildCount(); i++) {
                    var item = (TextView) getChildAt(i);
                    if (event.getY() >= item.getTop() && event.getY() < item.getBottom()) {
                        if (item != active) activate(item);
                        break;
                    }
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void activate(TextView item) {
        if (!item.isEnabled()) return;
        if (active != null) active.setSelected(false);
        active = item;
        active.setSelected(true);
        jumpTo.accept(item.getText().toString());
    }
}

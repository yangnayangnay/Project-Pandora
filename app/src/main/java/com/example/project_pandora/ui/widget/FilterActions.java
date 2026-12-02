package com.example.project_pandora.ui.widget;
import com.example.project_pandora.R;
import com.google.android.material.button.MaterialButton;
import androidx.core.view.ViewCompat;

/** A shared label, triangle and accessibility state for all collapsible search filters. */
public final class FilterActions {
    private FilterActions(){}
    public static void bind(MaterialButton button,boolean expanded,int count){
        var context=button.getContext();float density=context.getResources().getDisplayMetrics().density;
        button.setText(count==0?context.getString(R.string.log_filter_action):context.getString(R.string.crm_filters_count,count));
        button.setIconResource(expanded?R.drawable.ic_triangle_up:R.drawable.ic_triangle_down);
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_END);button.setIconSize(Math.round(16*density));button.setIconPadding(Math.round(4*density));button.setIconTint(button.getTextColors());
        String state=context.getString(expanded?R.string.crm_collapse_filters:R.string.crm_expand_filters);button.setContentDescription(state);ViewCompat.setStateDescription(button,state);
    }
}

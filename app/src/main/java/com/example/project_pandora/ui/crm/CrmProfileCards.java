package com.example.project_pandora.ui.crm;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import com.example.project_pandora.R;
import com.google.android.material.card.MaterialCardView;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

final class CrmProfileCards {
    private CrmProfileCards() {}

    static View customer(LinearLayout parent, Map<String, Object> row, Runnable open) {
        Context context = parent.getContext();
        String category = CrmData.text(row.get("kind"));
        boolean enterprise = category.equals("ENTERPRISE");
        var fields = customerResponsibilities(context,row);
        View card = add(parent, CrmData.name(row), label(context, category),
                color(context, enterprise ? R.color.color_success_surface : R.color.color_accent_soft),
                color(context, enterprise ? R.color.color_success : R.color.color_accent), fields, open);
        if (open == null) {
            ViewCompat.setAccessibilityHeading(card.findViewById(R.id.crmRecordTitle), true);
        }
        return card;
    }

    static String responsiblePeople(Map<String, Object> row) {
        String team = CrmData.rows(row.get("responsible_people")).stream()
                .map(CrmData::name).filter(name -> !name.trim().isEmpty()).collect(Collectors.joining("、"));
        return team.isEmpty() ? CrmData.text(row.get("owner_name")) : team;
    }

    private static Map<String, String> customerResponsibilities(Context context, Map<String, Object> row) {
        long owner = CrmData.id(row.get("owner_id"));
        String lead = CrmData.customerOwnerName(row);
        var secondary = new java.util.StringJoiner("、");
        for (var person : CrmData.rows(row.get("responsible_people"))) {
            String name = CrmData.name(person);
            if (name.trim().isEmpty()) continue;
            if (CrmData.id(person.get("id")) != owner) {
                secondary.add(name);
            }
        }
        var fields = new LinkedHashMap<String, String>();
        fields.put(context.getString(R.string.crm_customer_lead),
                lead.isEmpty() ? context.getString(owner>0?R.string.crm_owner_name_unavailable:R.string.crm_unregistered) : lead);
        put(fields, context, R.string.crm_collaborators, secondary.toString());
        return fields;
    }

    static View fields(LinearLayout parent, String title, Map<String, String> fields, Runnable open) {
        return add(parent, title, "", 0, 0, fields, open);
    }

    static void put(Map<String, String> fields, Context context, int label, String value) {
        if (!value.trim().isEmpty()) {
            fields.put(context.getString(label), value);
        }
    }

    static String label(Context context, String value) {
        int resource = CrmData.label(value);
        return resource == 0 ? value : context.getString(resource);
    }

    private static View add(LinearLayout parent, String title, String category, int fill, int ink,
                            Map<String, String> fields, Runnable open) {
        Context context = parent.getContext();
        var card = (MaterialCardView) LayoutInflater.from(context)
                .inflate(R.layout.view_crm_profile_card, parent, false);
        TextView titleView = card.findViewById(R.id.crmRecordTitle);
        titleView.setText(title);
        boolean clickable = open != null;
        boolean hasTitle = !title.trim().isEmpty();
        boolean hasCategory = !category.trim().isEmpty();
        card.findViewById(R.id.crmProfileTitleRow)
                .setVisibility(hasTitle || clickable ? View.VISIBLE : View.GONE);
        card.findViewById(R.id.crmRecordChevron).setVisibility(clickable ? View.VISIBLE : View.GONE);

        TextView tag = card.findViewById(R.id.crmProfileCategory);
        if (hasCategory) {
            var background = new GradientDrawable();
            background.setCornerRadius(dp(context, 12));
            background.setColor(fill);
            tag.setBackground(background);
            tag.setTextColor(ink);
            tag.setText(category);
            tag.setVisibility(View.VISIBLE);
        }

        LinearLayout values = card.findViewById(R.id.crmProfileFields);
        for (var field : fields.entrySet()) {
            var row = new FieldRow(context, field.getKey(), field.getValue());
            if (hasTitle || hasCategory || values.getChildCount() > 0) {
                row.setPadding(0, dp(context, 8), 0, 0);
            }
            values.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }

        card.setClickable(clickable);
        card.setFocusable(clickable);
        if (clickable) {
            card.setMinimumHeight(dp(context, 64));
            card.findViewById(R.id.crmProfileContent)
                    .setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            var description = new StringBuilder(title);
            if (hasCategory) description.append('\n').append(category);
            fields.forEach((key, value) -> description.append('\n').append(key).append('：').append(value));
            card.setContentDescription(context.getString(R.string.ui_open_record, description));
            card.setOnClickListener(view -> open.run());
        }
        var params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(context, 8);
        parent.addView(card, params);
        return card;
    }

    private static int color(Context context, int resource) {
        return ContextCompat.getColor(context, resource);
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static final class FieldRow extends LinearLayout {
        private final LayoutParams labelParams = new LayoutParams(-1, -2);
        private final LayoutParams valueParams = new LayoutParams(-1, -2);

        FieldRow(Context context, String label, String value) {
            super(context);
            setBaselineAligned(false);
            TextView caption = new TextView(context);
            caption.setTextAppearance(R.style.TextAppearance_Pandora_RecordMeta);
            caption.setText(label);
            addView(caption, labelParams);
            TextView content = new TextView(context);
            content.setTextAppearance(R.style.TextAppearance_Pandora_RecordMeta);
            content.setTextColor(color(context, R.color.color_text_primary));
            content.setText(value);
            addView(content, valueParams);
            ViewCompat.setScreenReaderFocusable(this, true);
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec);
            boolean inline = width >= dp(getContext(), 280)
                    && getResources().getConfiguration().fontScale < 1.3f;
            setOrientation(inline ? HORIZONTAL : VERTICAL);
            labelParams.width = inline ? width / 3 : LayoutParams.MATCH_PARENT;
            valueParams.width = inline ? 0 : LayoutParams.MATCH_PARENT;
            valueParams.weight = inline ? 1 : 0;
            valueParams.setMarginStart(inline ? dp(getContext(), 12) : 0);
            valueParams.resolveLayoutDirection(getLayoutDirection());
            valueParams.topMargin = inline ? 0 : dp(getContext(), 2);
            super.onMeasure(widthSpec, heightSpec);
        }
    }
}

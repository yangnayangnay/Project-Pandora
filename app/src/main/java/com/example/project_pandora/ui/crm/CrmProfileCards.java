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
import java.util.ArrayList;
import java.util.Map;

final class CrmProfileCards {
    private CrmProfileCards() {}
    private static java.time.LocalDate calendarDay;
    private static CrmBirthdays birthdays;

    // Views bind on the main thread. Convert the same 16 Shanghai days just once per day.
    static int birthdayCountdown(Map<String,Object> customer,java.time.LocalDate today){
        if(!today.equals(calendarDay)){
            calendarDay=today;
            birthdays=new CrmBirthdays(today,date->{
                var day=java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Shanghai"));
                day.clear();
                day.set(date.getYear(),date.getMonthValue()-1,date.getDayOfMonth(),12,0);
                var lunar=com.example.project_pandora.ui.widget.LunarDateWheelModel.from(day);
                return lunar.leap?-1:lunar.month*100+lunar.day;
            });
        }
        return birthdays.remaining(customer);
    }

    static View customer(LinearLayout parent, Map<String, Object> row, Runnable open) {
        Context context = parent.getContext();
        String category = CrmData.text(row.get("kind"));
        boolean enterprise = category.equals("ENTERPRISE");
        var fields = customerResponsibilities(context,row);
        if(open==null && CrmData.yes(row.get("can_contact")))
            put(fields,context,R.string.crm_phone,CrmData.text(row.get("phone")));
        var now=CrmArchive.now();
        if(row.containsKey("follow_summary")){
            String last=CrmArchive.display(row.get("last_follow"));
            fields.put(context.getString(R.string.cf_recent),last.isEmpty()?context.getString(R.string.cf_none)
                    :last+"  "+CrmData.text(row.get("last_channel")));
            String saved=CrmData.mallSavings(row.getOrDefault("saved_amount",CrmData.map(row.get("mall_member")).get("saved_amount")));
            fields.put(context.getString(R.string.ca_saved),saved.isEmpty()?context.getString(R.string.crm_unregistered)
                    :context.getString(R.string.crm_mall_yuan,saved));
            String next=CrmArchive.reminderDate(row.get("next_follow"));
            int due=CrmArchive.due(row.get("next_follow"),now);
            put(fields,context,R.string.cf_next,due==0?next:context.getString(due,next));
        }
        if(open!=null && CrmData.yes(row.get("mall_linked"))){
            int state=CrmArchive.expiry(row.get("mall_expiry"),now.toLocalDate(),
                    (int)CrmData.id(row.getOrDefault("_expiry_days",30)));
            var status=new ArrayList<String>();
            if(state!=0)status.add(context.getString(state,row.get("mall_expiry")));
            if(CrmArchive.knownBanquet(row.get("banquet_used")))
                status.add(context.getString(CrmData.yes(row.get("banquet_used"))?R.string.cf_used:R.string.cf_unused));
            put(fields,context,R.string.crm_mall_member,String.join("　",status));
        }
        int remaining=birthdayCountdown(row,now.toLocalDate());
        if(remaining>=0){
            String calendar=context.getString("LUNAR".equals(row.get("birthday_calendar"))?R.string.cf_lunar:R.string.cf_gregorian);
            String birthday=CrmData.text(row.get("birthday"));
            fields.put(context.getString(R.string.ca_birthday),remaining==0
                    ?context.getString(R.string.ca_birthday_today,calendar,birthday)
                    :context.getString(R.string.ca_birthday_soon,calendar,birthday,remaining));
        }
        View card = add(parent, CrmData.name(row), label(context, category),
                color(context, enterprise ? R.color.color_success_surface : R.color.color_accent_soft),
                color(context, enterprise ? R.color.color_success : R.color.color_accent), fields, open);
        if (open == null) {
            ViewCompat.setAccessibilityHeading(card.findViewById(R.id.crmRecordTitle), true);
        }
        return card;
    }

    static String responsiblePeople(Map<String, Object> row) {
        return String.join("、", CrmData.customerResponsibleNames(row));
    }

    private static Map<String, String> customerResponsibilities(Context context, Map<String, Object> row) {
        String people = responsiblePeople(row);
        var fields = new LinkedHashMap<String, String>();
        fields.put(context.getString(R.string.crm_customer_responsible),
                people.isEmpty() ? context.getString(R.string.crm_unregistered) : people);
        put(fields,context,R.string.cf_creator,CrmData.text(row.get("creator_name")));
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
            if(label.equals(context.getString(R.string.ca_birthday)))
                content.setTextColor(color(context,R.color.color_accent));
            if(label.equals(context.getString(R.string.cf_next))){
                if(value.startsWith(context.getString(R.string.cf_overdue,"")))content.setTextColor(color(context,R.color.color_error));
                if(value.startsWith(context.getString(R.string.cf_due,"")))content.setTextColor(color(context,R.color.cf_today_ink));
            }
            if(label.equals(context.getString(R.string.crm_mall_member))){
                if(value.startsWith(context.getString(R.string.cf_soon,"")))content.setTextColor(color(context,R.color.color_warning));
                if(value.startsWith(context.getString(R.string.cf_valid,"")))content.setTextColor(color(context,R.color.color_success));
                if(value.startsWith(context.getString(R.string.cf_expired,"")))content.setTextColor(color(context,R.color.color_text_secondary));
            }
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

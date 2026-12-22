package com.example.project_pandora.ui.crm;

import java.util.Map;
import android.content.Context;
import com.example.project_pandora.R;

/** Uses the server's calendar-month decision; device time cannot change the reminder window. */
final class CrmContractExpiry {
    private CrmContractExpiry() {}
    static boolean warning(Map<String,Object> row) {
        return "EXPIRING".equals(row.get("expiry_state")) || "EXPIRED".equals(row.get("expiry_state"));
    }
    static String label(Context context,Map<String,Object> row) {
        return context.getString(labelResource(row),CrmData.id(row.get("days_remaining")));
    }
    static int labelResource(Map<String,Object> row) {
        switch(CrmData.text(row.get("expiry_state"))) {
            case "EXPIRING": return CrmData.id(row.get("days_remaining"))==0 ? R.string.contract_expires_today : R.string.contract_expires_soon;
            case "EXPIRED": return R.string.contract_expired;
            case "ACTIVE": return R.string.contract_active;
            default: return CrmData.text(row.get("ends_on")).isBlank()?R.string.contract_deadline_unregistered:R.string.contract_state_pending;
        }
    }
}

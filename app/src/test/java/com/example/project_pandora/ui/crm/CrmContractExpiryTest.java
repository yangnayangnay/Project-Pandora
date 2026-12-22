package com.example.project_pandora.ui.crm;
import org.junit.Test;
import com.example.project_pandora.R;
import java.util.Map;
import static org.junit.Assert.*;
public class CrmContractExpiryTest {
    @Test public void legacyDatedResponseIsPendingRatherThanUnregistered() {
        assertEquals(R.string.contract_state_pending,CrmContractExpiry.labelResource(Map.of("ends_on","2027-01-06")));
        assertFalse(CrmContractExpiry.warning(Map.of("ends_on","2027-01-06")));
        assertEquals(R.string.contract_state_pending,CrmContractExpiry.labelResource(Map.of("ends_on","2027-01-06","expiry_state","LEGACY")));
    }
    @Test public void expiryUsesServerStateAndPreservesToday() {
        assertEquals(R.string.contract_expires_today,CrmContractExpiry.labelResource(Map.of("expiry_state","EXPIRING","days_remaining",0.0)));
        assertEquals(R.string.contract_expires_soon,CrmContractExpiry.labelResource(Map.of("expiry_state","EXPIRING","days_remaining",31)));
        assertEquals(R.string.contract_deadline_unregistered,CrmContractExpiry.labelResource(Map.of()));
        assertEquals(R.string.contract_expired,CrmContractExpiry.labelResource(Map.of("expiry_state","EXPIRED")));
        assertEquals(R.string.contract_active,CrmContractExpiry.labelResource(Map.of("expiry_state","ACTIVE")));
        assertTrue(CrmContractExpiry.warning(Map.of("expiry_state","EXPIRING")));
        assertFalse(CrmContractExpiry.warning(Map.of("expiry_state","ACTIVE")));
    }
}

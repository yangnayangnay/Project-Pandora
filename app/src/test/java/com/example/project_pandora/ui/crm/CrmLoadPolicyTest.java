package com.example.project_pandora.ui.crm;
import org.junit.Test;
import com.example.project_pandora.R;
import static org.junit.Assert.*;
public class CrmLoadPolicyTest {
    @Test public void missingRoutesNeverMasqueradeAsEmptyRecords(){assertEquals(R.string.crm_service_unavailable,CrmLoadPolicy.message(404));assertEquals(R.string.crm_service_unavailable,CrmLoadPolicy.message(405));}
    @Test public void expiredSessionAndDeniedPermissionHaveDifferentRecoveryAdvice(){assertEquals(R.string.crm_session_expired,CrmLoadPolicy.message(401));assertEquals(R.string.crm_access_denied,CrmLoadPolicy.message(403));assertNotEquals(CrmLoadPolicy.message(401),CrmLoadPolicy.message(403));}
    @Test public void unavailableServersAreDistinctFromSuccessfulEmptyData(){assertEquals(R.string.crm_server_error,CrmLoadPolicy.message(503));assertEquals(0,CrmLoadPolicy.message(200));}
}

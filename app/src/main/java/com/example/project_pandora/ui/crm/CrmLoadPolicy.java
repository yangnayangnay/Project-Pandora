package com.example.project_pandora.ui.crm;
import com.example.project_pandora.R;
/** Messages are selected by HTTP status, never by assuming empty data means the feature is missing. */
public final class CrmLoadPolicy {
    private CrmLoadPolicy(){}
    public static int message(int status){switch(status){case 404:case 405:return R.string.crm_service_unavailable;case 401:return R.string.crm_session_expired;case 403:return R.string.crm_access_denied;case 500:case 502:case 503:case 504:return R.string.crm_server_error;default:return 0;}}
}

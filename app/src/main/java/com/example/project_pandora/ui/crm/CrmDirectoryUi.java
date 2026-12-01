package com.example.project_pandora.ui.crm;
import android.content.Context;
import com.example.project_pandora.R;
import java.util.Map;

final class CrmDirectoryUi {
    static final String[] ROLES={"FOUNDER","DEPT_HEAD","TEAM_LEADER","EMPLOYEE"};
    static String role(Context context,String role) {
        int resource;switch(role){case "FOUNDER":resource=R.string.crm_founder;break;case "DEPT_HEAD":resource=R.string.crm_dept_head;break;case "TEAM_LEADER":resource=R.string.crm_team_leader;break;default:resource=R.string.crm_employee;}
        return context.getString(resource);
    }
    static String number(Map<String,Object> person){return CrmData.text(person.getOrDefault("employee_no",person.get("username")));}
    static String organization(Context context,Map<String,Object> person) {
        String role=CrmData.text(person.get("role"));
        if("FOUNDER".equals(role))return context.getString(R.string.crm_no_department);
        String department=CrmData.text(person.get("department_name")),team=CrmData.text(person.get("team_name"));
        if(department.isEmpty())department=context.getString(R.string.crm_org_unassigned);
        return department+" · "+("DEPT_HEAD".equals(role)?context.getString(R.string.crm_no_team):team.isEmpty()?context.getString(R.string.crm_org_unassigned):team);
    }
    static String summary(Context context,Map<String,Object> person){return context.getString(R.string.crm_employee_number,number(person))+" · "+role(context,CrmData.text(person.get("role")))+"\n"+organization(context,person);}
}

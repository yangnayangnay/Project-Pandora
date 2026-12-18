package com.example.project_pandora.ui.crm;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class CrmFormsTest {
    @Test public void serviceFormDropsLegacyBusinessAndKeepsMembership() {
        assertFalse(CrmForms.fields("services").stream().anyMatch(f->f.key.equals("business_id")));
        assertEquals(Map.of("membership_id",4,"entitlement_id",7),
                CrmForms.payload("services",Map.of("business_id",1,"membership_id",4,"entitlement_id",7)));
    }
    @Test public void legacyCustomerNameUsesTheActualOwnerId() {
        var legacy=Map.<String,Object>of("owner_id",7.0,"can_edit",true);
        assertTrue(CrmData.customerOwnerName(legacy).isEmpty());
        var people=List.<Map<String,Object>>of(Map.of("id",3L,"name","其他员工"),
                Map.of("id",7L,"real_name"," ","username","owner7"));
        assertEquals("owner7",CrmData.personName(people,CrmData.id(legacy.get("owner_id"))));
        assertEquals("主负责人",CrmData.customerOwnerName(Map.of("owner_id",7L,
                "responsible_people",List.of(Map.of("id",3L,"name","次级负责人"),Map.of("id",7L,"name","主负责人")))));
    }

    @Test public void explicitCustomerManagePermissionTakesPriorityOverLegacyEditFlag() {
        assertTrue(CrmData.canManageCustomer(Map.of("can_edit",true)));
        assertTrue(CrmData.canManageCustomer(Map.of("can_manage",true,"can_edit",false)));
        assertFalse(CrmData.canManageCustomer(Map.of("can_manage",false,"can_edit",true)));
        assertFalse(CrmData.canManageCustomer(Map.of("owner_id",7L)));
    }

    @Test public void customerResponsibleNamesListAllAssignedPeopleWithoutPrioritizingTheOriginalOwner() {
        var assigned = List.of(Map.of("id", 7L, "name", "王文"), Map.of("id", 3L, "name", "陈雨"));
        assertEquals(List.of("陈雨", "王文"), CrmData.customerResponsibleNames(
                Map.of("owner_id", 7L, "owner_name", "王文", "responsible_people", assigned)));
        assertEquals(List.of("王文"), CrmData.customerResponsibleNames(Map.of("owner_id", 7L, "owner_name", "王文")));
    }
    @Test public void outgoingBusinessKeepsIndependentMultiRelationsButOmitsServerFlags(){var values=new HashMap<String,Object>();values.put("customer_ids",List.of(1,2));values.put("participant_ids",List.of(3,4));values.put("revision",2);values.put("can_edit",true);var result=CrmForms.payload("businesses",values);assertEquals(List.of(1,2),result.get("customer_ids"));assertEquals(List.of(3,4),result.get("participant_ids"));assertFalse(result.containsKey("can_edit"));}
    @Test public void businessIdentityCannotChangeActualRole(){assertFalse(CrmForms.payload("employees",Map.of("duties","接待","business_identity","资源合伙人","role","ADMIN")).containsKey("role"));}
    @Test public void contactNamesRemainSeparateFromCustomerAccount(){assertEquals(Set.of("name","phone"),CrmForms.payload("contacts",Map.of("name","联系人","phone","13800000000","username","admin")).keySet());}

    @Test public void agreementFieldsStayIndependentAndCanClearADate() {
        var form = Map.<String,Object>of("name","劳务协议","employee_id",2L,"signed_on","2026-01-01",
                "starts_on","2026-01-02","ends_on","","duties","接待","can_edit",true);
        var payload = CrmForms.payload("contracts",form);
        assertEquals("2026-01-01",payload.get("signed_on"));
        assertEquals("2026-01-02",payload.get("starts_on"));
        assertEquals("",payload.get("ends_on"));
        assertEquals("接待",payload.get("duties"));
        assertFalse(payload.containsKey("can_edit"));
        assertTrue(CrmForms.validDates(form,"starts_on","ends_on"));
        assertFalse(CrmForms.validDates(Map.of("hired_on","2026-01-05","left_on","2026-01-04"),"hired_on","left_on"));
    }

    @Test public void responsibilityAndTaskContextHaveIndependentPayloads() {
        assertEquals(Map.of("collaborator_ids",List.of(3L,4L),"revision",7),
                CrmForms.payload("collaborators",Map.of("collaborator_ids",List.of(3L,4L),"revision",7,"owner_id",2L)));
        var payload = CrmForms.payload("businesses",Map.of("context_task_id",9L,"customer_ids",List.of(10L)));
        assertEquals(9L,payload.get("context_task_id"));
        assertEquals(List.of(10L),payload.get("customer_ids"));
        assertFalse(payload.containsKey("task_ids"));
    }

    @Test public void contractKeepsBothPartiesAndExistingPersonnelIdentitySeparate() {
        var stored=Map.<String,Object>of("employee_id",2L,"party_a_name","示例公司",
                "party_a_representative","代表","party_b_name","签约人",
                "party_b_gender","女","party_b_id_number","TEST-ID","party_b_contact","TEST-PHONE",
                "party_b_address","原合同地址","compensation","按周支付");
        var form=new LinkedHashMap<>(stored);
        form.put("employee_name","现人员姓名");
        form.put("id_card","当前人事证件");
        assertEquals(stored,CrmForms.payload("contracts",form));
    }
}

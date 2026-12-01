package com.example.project_pandora.ui.crm;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class CrmFormsTest {
    @Test public void outgoingBusinessKeepsIndependentMultiRelationsButOmitsServerFlags(){var values=new HashMap<String,Object>();values.put("customer_ids",List.of(1,2));values.put("participant_ids",List.of(3,4));values.put("revision",2);values.put("can_edit",true);var result=CrmForms.payload("businesses",values);assertEquals(List.of(1,2),result.get("customer_ids"));assertEquals(List.of(3,4),result.get("participant_ids"));assertFalse(result.containsKey("can_edit"));}
    @Test public void businessIdentityCannotChangeActualRole(){assertFalse(CrmForms.payload("employees",Map.of("duties","接待","business_identity","资源合伙人","role","ADMIN")).containsKey("role"));}
    @Test public void contactNamesRemainSeparateFromCustomerAccount(){assertEquals(Set.of("name","phone"),CrmForms.payload("contacts",Map.of("name","联系人","phone","13800000000","username","admin")).keySet());}
}

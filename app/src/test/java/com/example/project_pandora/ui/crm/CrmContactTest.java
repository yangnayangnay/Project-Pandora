package com.example.project_pandora.ui.crm;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class CrmContactTest {
    @Test public void newEnterpriseSubmitsOnlyFilledDraftsAndNoIds(){
        var form=new HashMap<String,Object>();
        form.put("kind","ENTERPRISE");
        form.put("contact_drafts",List.of(
                Map.of("name"," 甲 ","phone","13000000000","id",21,"customer_id",7),
                Map.of("name","   ","title",""),
                Map.of("name","乙","title","经理","email","b@example.org")));
        assertEquals(List.of(Map.of("name","甲","phone","13000000000"),
                Map.of("name","乙","title","经理","email","b@example.org")),CrmForms.payload("customers",form).get("contacts"));
        form.put("kind","PERSON");
        assertFalse(CrmForms.payload("customers",form).containsKey("contacts"));
        form.put("kind","ENTERPRISE");
        form.put("id",1);
        form.put("contacts",List.of(Map.of("name","已存在")));
        assertFalse(CrmForms.payload("customers",form).containsKey("contacts"));
    }
    @Test public void blankRowsAreOptionalButPartialRowsNeedName(){
        assertTrue(CrmForms.contactDraft(Map.of("phone"," ")).isEmpty());
        var draft=CrmForms.contactDraft(Map.of("email","person@example.org","name"," "));
        assertFalse(draft.isEmpty());
        assertFalse(draft.containsKey("name"));
    }
    @Test public void editUsesOriginalContactAndCustomerVersion(){
        assertEquals("crm/customers/9/contacts",CrmForms.contactPath(9,0));
        assertEquals("crm/customers/9/contacts/12",CrmForms.contactPath(9,12));
        var row=Map.<String,Object>of("id",12,"customer_id",9,"name","新姓名","revision",2,"phone","","title","主管");
        assertEquals(Map.of("name","新姓名","revision",2,"phone","","title","主管"),CrmForms.payload("contacts",row));
    }
}

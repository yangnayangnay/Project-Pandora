package com.example.project_pandora.ui.crm;

import com.example.project_pandora.ui.people.PeopleDirectory;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class CrmCollaboratorsTest {
    private final Map<String,Object> first = Map.of("id", 3.0, "department_name", "研发", "team_name", "一组", "real_name", "甲");
    private final Map<String,Object> second = Map.of("id", "4", "department_name", "运营", "real_name", "乙");
    private final Map<String,Object> direct = Map.of("id", 5, "real_name", "丙");

    @Test public void saveFromAnotherDepartmentIncludesPriorAndUnassignedSelections() {
        var form = new HashMap<String,Object>(Map.of("owner_id", 2.0, "collaborator_ids", List.of(3.0), "revision", 7));
        var editor = new CrmCollaborators(form);
        editor.load(List.of(first, second, direct, Map.of("id", 2), Map.of("id", 7, "role", "ADMIN"), first));
        assertEquals(4, editor.people().size());
        assertEquals(Set.of(2L,3L),editor.displayedSelection());
        assertEquals(Set.of(3L), editor.selection());
        assertEquals("甲", editor.name(3L));
        editor.toggle(List.of(direct));
        var department = PeopleDirectory.departments(editor.people()).stream()
                .filter(d -> d.name.equals("运营")).findFirst().get();
        editor.toggle(department.people);
        assertEquals(Map.of("revision",7,"collaborator_ids", List.of(3L,4L,5L)), CrmForms.payload("collaborators",form));
        editor.toggle(department.people);
        assertEquals(Set.of(3L,5L),editor.selection());
        editor.clear();
        assertEquals(Set.of(2L),editor.displayedSelection());
        assertEquals(Map.of("revision",7,"collaborator_ids", List.of()), CrmForms.payload("collaborators",form));
    }

    @Test public void refreshingDirectoryKeepsSelectionAndAllowsExplicitRemoval() {
        var form = new HashMap<String,Object>(Map.of("revision", 0, "collaborator_ids", List.of(9,9)));
        var editor = new CrmCollaborators(form);
        editor.load(List.of(direct));
        editor.toggle(editor.people());
        editor.load(List.of(first,second));
        assertEquals(Set.of(5L,9L),editor.selection());
        var restored = new CrmCollaborators(form);
        restored.remove(9);
        assertEquals(List.of(5L), form.get("collaborator_ids"));
        assertFalse(form.containsKey("owner_id"));
    }
}

package com.example.project_pandora.ui.crm;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class CrmResponsiblePeopleTest {
    @Test public void ownersAndCollaboratorsAppearWithoutAnyFollowUpHistory(){
        var owner=Map.<String,Object>of("id",2,"real_name","本人","role","FOUNDER");
        var worker=Map.<String,Object>of("id",3,"real_name","同事","department_name","产品部");
        var customers=List.of(Map.<String,Object>of("owner_id",2,"responsible_people",List.of(Map.of("id",3,"name","同事"))));
        var choices=CrmData.responsibleCandidates(customers,List.of(owner,worker));
        assertEquals(Set.of(2L,3L),new HashSet<>(choices.stream().map(p->CrmData.id(p.get("id"))).collect(java.util.stream.Collectors.toList())));
        assertEquals("产品部",choices.get(0).get("department_name"));
        assertEquals("本人",CrmData.name(choices.get(1)));
    }
    @Test public void candidatesStayInsideVisibleCustomerAssignmentsAndKeepUnassignedPeople(){
        var directory=List.of(Map.<String,Object>of("id",2,"real_name","无部门员工"),Map.<String,Object>of("id",9,"real_name","无关员工"));
        var rows=List.of(Map.<String,Object>of("owner_id",2,"owner_name","无部门员工"),Map.<String,Object>of("owner_id",2));
        var candidates=CrmData.responsibleCandidates(rows,directory);
        assertEquals(1,candidates.size());assertEquals(2,CrmData.id(candidates.get(0).get("id")));
        assertEquals("无部门员工",CrmData.name(candidates.get(0)));
    }
}

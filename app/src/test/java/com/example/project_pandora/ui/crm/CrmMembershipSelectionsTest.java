package com.example.project_pandora.ui.crm;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class CrmMembershipSelectionsTest {
    @Test public void restoredJsonNumericShapesStillGroupRights(){var rows=CrmMembershipSelections.fromDetail(Map.of("memberships",List.of(Map.of("id",4L)),"entitlements",List.of(Map.of("id",8.0,"membership_id",4.0))));assertEquals(1,((List<?>)rows.get(0).get("entitlements")).size());}
    @Test public void historicalRecordsKeepIdentityAndRevisionAndGroupRights(){var detail=Map.<String,Object>of("memberships",List.of(Map.of("id",4L,"revision",2,"name","历史资格")),"entitlements",List.of(Map.of("id",8L,"membership_id",4L,"revision",3,"name","历史权益"),Map.of("id",9L,"membership_id",5L,"name","其他资格权益")));var rows=CrmMembershipSelections.fromDetail(detail);assertEquals(1,rows.size());var payload=CrmMembershipSelections.payload(rows);assertEquals(4L,payload.get(0).get("id"));assertEquals(2,payload.get(0).get("revision"));assertFalse(payload.get(0).containsKey("entitlements"));assertFalse(payload.get(0).containsKey("name"));assertFalse(payload.get(0).containsKey("option_id"));}
    @Test public void createSendsChosenIdsAndDatesWithoutTrustingLabels(){var rows=List.of(Map.of("option_id",2,"name","不可作为服务端定义","starts_on","2026-12-01","entitlements",List.of(Map.of("option_id",7,"name","不可作为服务端权益"))));assertEquals(List.of(Map.of("option_id",2,"starts_on","2026-12-01")),CrmMembershipSelections.payload(rows));}
    @Test public void bundlePreviewIncludesAllMatchingRightsWithoutSelection(){var member=Map.<String,Object>of("option_id",2);var catalog=Map.<String,Object>of("entitlements",List.of(Map.of("id",7,"membership_option_id",2,"name","接待","enabled",1),Map.of("id",8,"membership_option_id",2,"name","预约","enabled",1),Map.of("id",9,"membership_option_id",3,"name","其他会员","enabled",1),Map.of("id",10,"membership_option_id",2,"name","停用","enabled",0)));assertEquals(2,CrmMembershipSelections.included(member,catalog).size());assertFalse(CrmMembershipSelections.payload(List.of(member)).get(0).containsKey("entitlements"));}

}

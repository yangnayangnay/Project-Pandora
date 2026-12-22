package com.pandora.backend.crm;

import com.pandora.backend.common.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CrmWorkflowTest {
    @Test void founderSeesClosestExpiringContractsFirstWhileOtherOrderAndPermissionsRemain(){
        var today=java.time.LocalDate.now(ContractExpiry.ZONE);
        db.update("INSERT INTO crm_contracts(id,employee_id,name,ends_on) VALUES(1001,2,'近到期',?),(1002,2,'较晚到期',?),(1003,3,'正常合同',?),(1004,3,'无固定期限',NULL)",today.plusDays(3),today.plusDays(12),today.plusMonths(8));
        assertEquals(List.of(1001L,1002L,1004L,1003L),crm.contracts(4).stream().map(r->((Number)r.get("id")).longValue()).toList());
        assertEquals(List.of(1004L,1003L,1002L,1001L),crm.contracts(1).stream().map(r->((Number)r.get("id")).longValue()).toList());
        assertTrue(crm.contracts(2).isEmpty());
        db.update("UPDATE crm_contracts SET ends_on=? WHERE id=1001",today.plusMonths(6));
        assertEquals(1002L,((Number)crm.contracts(4).get(0).get("id")).longValue());
    }
    @Test void contractEditsShareRevisionStatusAndImmediatelyReconcileReminders(){
        long id=contract();
        var end=java.time.LocalDate.now(ContractExpiry.ZONE).plusWeeks(2);
        tx.executeWithoutResult(t->crm.contract(1,id,Map.of("employee_id",2,"name","网页更新合同","ends_on",end.toString(),"revision",0)));
        var mobile=crm.contractDetail(4,id);
        assertEquals("EXPIRING",mobile.get("expiry_state"));assertEquals(1L,((Number)mobile.get("revision")).longValue());
        assertEquals(3,db.queryForObject("SELECT COUNT(*) FROM notifications WHERE contract_id=? AND is_active=1",Integer.class,id));
        tx.executeWithoutResult(t->crm.contract(4,id,Map.of("employee_id",2,"name","手机更新合同","ends_on",end.plusMonths(3).toString(),"revision",1)));
        assertEquals("手机更新合同",crm.contractDetail(1,id).get("name"));
        assertEquals("ACTIVE",crm.contracts(1).stream().filter(r->((Number)r.get("id")).longValue()==id).findFirst().orElseThrow().get("expiry_state"));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM notifications WHERE contract_id=? AND is_active=1",Integer.class,id));
        assertThrows(BusinessException.class,()->tx.executeWithoutResult(t->crm.contract(1,id,Map.of("employee_id",2,"name","过时合同","revision",1))));
        assertEquals("手机更新合同",crm.contractDetail(4,id).get("name"));
    }
    @Test void pickerBirthdayBasisPersistsWithoutRewritingLegacyLunarValues(){
        var created=tx.execute(t->crm.saveCustomer(2,null,Map.of("name","农历客户","kind","PERSON",
                "birthday","2024-04-08","birthday_calendar","LUNAR","birthday_basis","SOLAR")));
        long id=((Number)created.get("id")).longValue();
        assertEquals("LUNAR",crm.customer(2,id).get("birthday_calendar"));
        assertEquals("SOLAR",crm.customer(2,id).get("birthday_basis"));
        assertEquals(java.time.LocalDate.of(2024,4,8),db.queryForObject("SELECT birthday FROM crm_customers WHERE id=?",java.time.LocalDate.class,id));
        long legacy=((Number)tx.execute(t->crm.saveCustomer(2,null,Map.of("name","历史生日","kind","PERSON",
                "birthday","1990-01-01","birthday_calendar","LUNAR"))).get("id")).longValue();
        assertEquals("CALENDAR",crm.customer(2,legacy).get("birthday_basis"));
        migration.afterPropertiesSet();
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=16",Integer.class));
        assertEquals("CALENDAR",crm.customer(2,legacy).get("birthday_basis"));
    }
    JdbcTemplate db; CrmAccess access;CrmService crm;CrmAttachments files;TransactionTemplate tx;CrmMigration migration;
    @TempDir Path temporary;
    @BeforeEach void setup(){
        var ds=new DriverManagerDataSource("jdbc:h2:mem:crm-"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa","");
        new ResourceDatabasePopulator(new FileSystemResource("src/main/resources/db/h2_schema.sql")).execute(ds);
        db=new JdbcTemplate(ds);db.update("DELETE FROM users");
        db.update("INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES(1,'admin','管理员','keep-admin','ADMIN','APPROVED'),(2,'a','员工甲','keep-a','EMPLOYEE','APPROVED'),(3,'b','员工乙','keep-b','EMPLOYEE','APPROVED'),(4,'founder','创始人','keep-f','FOUNDER','APPROVED'),(5,'c','员工丙','keep-c','EMPLOYEE','APPROVED')");
        migration=new CrmMigration(db);migration.afterPropertiesSet();access=new CrmAccess(db);crm=new CrmService(db,access);files=new CrmAttachments(db,access,temporary.toString());tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
    }
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    long membershipOption(String name){return tx.execute(t->((Number)crm.saveMembershipOption(1,"memberships",null,Map.of("system_name","演出服务","name",name)).get("id")).longValue());}
    long entitlementOption(long parent){return tx.execute(t->((Number)crm.saveMembershipOption(1,"entitlements",null,Map.of("membership_option_id",parent,"name","预约接待")).get("id")).longValue());}
    Map<String,Object> selection(long option,long right){return new HashMap<>(Map.of("option_id",option,"starts_on","2026-12-01","ends_on","2027-11-30","entitlements",List.of(Map.of("option_id",right))));}
    @Test void catalogRequiresAdministratorAndHasNoCustomerPrivateFields(){
        assertThrows(BusinessException.class,()->crm.saveMembershipOption(2,"memberships",null,Map.of("name","越权","system_name","x")));
        long option=membershipOption("年度资格");entitlementOption(option);
        assertEquals(Set.of("memberships","entitlements"),crm.membershipOptions(2).keySet());
        assertEquals(1,((List<?>)crm.membershipOptions(2).get("memberships")).size());
        assertThrows(BusinessException.class,()->crm.saveMembershipOption(1,"memberships",null,Map.of("name","年度资格","system_name","演出服务")));
    }
    @Test void invalidNestedMembershipRollsBackWholeCustomerCreation(){
        long option=membershipOption("年度资格"),other=membershipOption("另一资格"),right=entitlementOption(other);
        var payload=customer("不可部分保存");payload.put("membership_selections",List.of(selection(option,right)));
        assertThrows(BusinessException.class,()->tx.execute(t->crm.saveCustomer(2,null,payload)));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_customers",Integer.class));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_memberships",Integer.class));
    }
    @Test void nestedCreationSavesChoicesAndRevisionsWithoutDuplicates(){
        long option=membershipOption("年度资格"),right=entitlementOption(option);var payload=customer("完整客户");payload.put("membership_selections",List.of(selection(option,right)));
        var detail=tx.execute(t->crm.saveCustomer(2,null,payload));long customer=((Number)detail.get("id")).longValue();
        var membership=((List<Map<String,Object>>)detail.get("memberships")).get(0);var entitlement=((List<Map<String,Object>>)detail.get("entitlements")).get(0);
        var change=new HashMap<String,Object>(Map.of("id",membership.get("id"),"revision",0,"option_id",option,"ends_on","2028-01-01","entitlements",List.of(Map.of("id",entitlement.get("id"),"revision",0,"option_id",right))));
        tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(change))));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_memberships",Integer.class));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_entitlements",Integer.class));
        assertEquals("2028-01-01",db.queryForObject("SELECT CAST(ends_on AS VARCHAR) FROM crm_memberships",String.class));
        assertThrows(BusinessException.class,()->tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(change)))));
    }
    @Test void readOnlyAndCrossCustomerChangesCannotAlterMemberships(){
        long a=customer(2,"客户甲"),b=customer(3,"客户乙"),option=membershipOption("年度资格"),right=entitlementOption(option);
        tx.execute(t->crm.saveMembershipSelections(2,a,Map.of("membership_selections",List.of(selection(option,right)))));
        grant("CUSTOMER",a,3,"READ");assertThrows(BusinessException.class,()->tx.execute(t->crm.saveMembershipSelections(3,a,Map.of("membership_selections",List.of()))));
        long record=db.queryForObject("SELECT id FROM crm_memberships WHERE customer_id=?",Long.class,a);
        assertThrows(BusinessException.class,()->tx.execute(t->crm.saveMembershipSelections(3,b,Map.of("membership_selections",List.of(Map.of("id",record,"revision",0,"option_id",option,"entitlements",List.of()))))));
        assertEquals(a,db.queryForObject("SELECT customer_id FROM crm_memberships WHERE id=?",Long.class,record));
    }
    @Test void disabledOptionsPreserveHistoryAndCannotBeNewlySelected(){
        long customer=customer(2,"客户"),option=membershipOption("年度资格"),right=entitlementOption(option);
        var detail=tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(selection(option,right)))));
        tx.execute(t->crm.saveMembershipOption(1,"memberships",option,Map.of("system_name","演出服务","name","已改名","enabled",0,"revision",0)));
        assertEquals("年度资格",((List<Map<String,Object>>)crm.customer(2,customer).get("memberships")).get(0).get("name"));
        assertThrows(BusinessException.class,()->tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(selection(option,right))))));
        var old=((List<Map<String,Object>>)detail.get("memberships")).get(0);tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(Map.of("id",old.get("id"),"revision",0,"option_id",option,"entitlements",List.of())))));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_entitlements",Integer.class));
    }
    @Test void modifyingLegacyMembershipPreservesItAndServiceReferences(){
        long customer=customer(2,"历史客户");long record=((Number)tx.execute(t->crm.addCustomerRecord(2,customer,"memberships",Map.of("system_name","旧体系","name","历史资格"))).get("id")).longValue();
        tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(Map.of("id",record,"revision",0,"ends_on","2027-12-31","entitlements",List.of())))));
        assertEquals("历史资格",db.queryForObject("SELECT name FROM crm_memberships WHERE id=?",String.class,record));
        tx.execute(t->crm.addCustomerRecord(2,customer,"services",Map.of("name","已交付服务","membership_id",record,"status","COMPLETED","occurred_on","2026-12-01")));
        long option=membershipOption("新资格");assertThrows(BusinessException.class,()->tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(Map.of("id",record,"revision",1,"option_id",option,"entitlements",List.of()))))));
        assertEquals(record,db.queryForObject("SELECT membership_id FROM crm_services",Long.class));
    }
    @Test void matchingCatalogChoicesCanAdoptLegacyRecordsWithoutRewritingServiceHistory(){
        long customer=customer(2,"历史客户");db.update("INSERT INTO crm_memberships(id,customer_id,system_name,name,notes) VALUES(501,?,'演出服务','年度资格','保留原说明')",customer);db.update("INSERT INTO crm_entitlements(id,customer_id,membership_id,name,description) VALUES(601,?,501,'预约接待','已约定的历史权益')",customer);
        tx.execute(t->crm.addCustomerRecord(2,customer,"services",Map.of("name","已交付","membership_id",501,"entitlement_id",601,"status","COMPLETED","occurred_on","2026-12-01")));
        long option=membershipOption("年度资格"),right=entitlementOption(option);
        assertEquals("保留原说明",db.queryForObject("SELECT notes FROM crm_memberships WHERE id=501",String.class));assertEquals("已约定的历史权益",db.queryForObject("SELECT description FROM crm_entitlements WHERE id=601",String.class));assertEquals(601L,db.queryForObject("SELECT entitlement_id FROM crm_services",Long.class));assertEquals(right,db.queryForObject("SELECT option_id FROM crm_entitlements WHERE id=601",Long.class));
    }
    @Test void membershipAutomaticallyIncludesAllEnabledEntitlementsAndIgnoresLegacySubset(){
        long customer=customer(2,"全套客户"),option=membershipOption("全套资格"),one=entitlementOption(option);
        long two=((Number)tx.execute(t->crm.saveMembershipOption(1,"entitlements",null,Map.of("membership_option_id",option,"name","演出接待"))).get("id")).longValue();
        tx.execute(t->crm.saveMembershipOption(1,"entitlements",null,Map.of("membership_option_id",option,"name","暂不提供","enabled",0)));
        var detail=tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(Map.of("option_id",option)))));assertEquals(2,((List<?>)detail.get("entitlements")).size());
        long other=customer(3,"旧客户端客户");tx.execute(t->crm.saveMembershipSelections(3,other,Map.of("membership_selections",List.of(selection(option,one)))));assertEquals(2,((List<?>)crm.customer(3,other).get("entitlements")).size());
    }
    @Test void newAndReenabledCatalogRightsCompleteExistingMembershipsWithoutDuplicates(){
        long customer=customer(2,"客户"),option=membershipOption("资格");tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(Map.of("option_id",option)))));long right=entitlementOption(option);assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_entitlements",Integer.class));
        tx.execute(t->crm.saveMembershipOption(1,"entitlements",right,Map.of("membership_option_id",option,"name","预约接待","enabled",0,"revision",0)));
        long other=customer(3,"另一客户");tx.execute(t->crm.saveMembershipSelections(3,other,Map.of("membership_selections",List.of(Map.of("option_id",option)))));assertTrue(((List<?>)crm.customer(3,other).get("entitlements")).isEmpty());
        tx.execute(t->crm.saveMembershipOption(1,"entitlements",right,Map.of("membership_option_id",option,"name","预约接待","enabled",1,"revision",1)));assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM crm_entitlements",Integer.class));
        tx.execute(t->new CrmMembershipOptions(db,access).completeAll());assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM crm_entitlements",Integer.class));
    }
    @Test void qualificationChangeRetainsObsoleteRowsAndOnlyOffersTheNewBundle(){
        long customer=customer(2,"换会员客户"),a=membershipOption("原资格"),aRight=entitlementOption(a),b=membershipOption("新资格"),bRight=entitlementOption(b);
        var detail=tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(Map.of("option_id",a)))));long member=((Number)((List<Map<String,Object>>)detail.get("memberships")).get(0).get("id")).longValue();long original=((Number)((List<Map<String,Object>>)detail.get("entitlements")).get(0).get("id")).longValue();
        tx.execute(t->crm.saveMembershipSelections(2,customer,Map.of("membership_selections",List.of(Map.of("id",member,"revision",0,"option_id",b)))));
        assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM crm_entitlements",Integer.class));assertEquals(1,((List<?>)crm.customer(2,customer).get("entitlements")).size());assertEquals(1,db.queryForObject("SELECT archived FROM crm_entitlements WHERE id=?",Integer.class,original));
        assertThrows(BusinessException.class,()->tx.execute(t->crm.addCustomerRecord(2,customer,"services",Map.of("name","错误旧权益","membership_id",member,"entitlement_id",original,"status","COMPLETED","occurred_on","2026-12-01"))));
    }
    @Test void repairUsesExactIdentityAndPreservesLegacyTextAndServices(){
        long customer=customer(2,"补齐客户"),option=membershipOption("资格"),right=entitlementOption(option);tx.execute(t->crm.saveMembershipOption(1,"entitlements",null,Map.of("membership_option_id",option,"name","新增服务")));
        db.update("INSERT INTO crm_memberships(id,customer_id,system_name,name,notes) VALUES(501,?,'演出服务','资格','旧说明')",customer);db.update("INSERT INTO crm_entitlements(id,customer_id,membership_id,name,description) VALUES(601,?,501,'预约接待','原服务说明')",customer);
        tx.execute(t->crm.addCustomerRecord(2,customer,"services",Map.of("name","旧交付","membership_id",501,"entitlement_id",601,"status","COMPLETED","occurred_on","2026-12-01")));var before=db.queryForList("SELECT * FROM crm_services");
        var result=tx.execute(t->new CrmMembershipOptions(db,access).completeAll());assertEquals(1,result.added);assertEquals(1,result.boundMemberships);assertEquals(1,result.boundEntitlements);assertEquals(0,tx.execute(t->new CrmMembershipOptions(db,access).completeAll()).added);assertEquals(before,db.queryForList("SELECT * FROM crm_services"));assertEquals("原服务说明",db.queryForObject("SELECT description FROM crm_entitlements WHERE id=601",String.class));
        db.update("INSERT INTO crm_memberships(id,customer_id,system_name,name) VALUES(502,?,'其他体系','资格')",customer);var unmatched=tx.execute(t->new CrmMembershipOptions(db,access).completeAll());assertEquals(List.of(502L),unmatched.unidentified);assertNull(db.queryForObject("SELECT option_id FROM crm_memberships WHERE id=502",Long.class));
    }
    @Test void concurrentBundleCompletionDoesNotDuplicateRights()throws Exception{
        long customer=customer(2,"并发客户"),option=membershipOption("资格"),right=entitlementOption(option);db.update("INSERT INTO crm_memberships(id,customer_id,option_id,system_name,name) VALUES(501,?,?,'演出服务','资格')",customer,option);
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);try{var one=pool.submit(()->tx.execute(t->new CrmMembershipOptions(db,access).complete(501)));var two=pool.submit(()->tx.execute(t->new CrmMembershipOptions(db,access).complete(501)));assertEquals(1,one.get(5,java.util.concurrent.TimeUnit.SECONDS).added+two.get(5,java.util.concurrent.TimeUnit.SECONDS).added);}finally{pool.shutdownNow();}assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_entitlements WHERE membership_id=501",Integer.class));
    }
    @Test void administratorAndFounderCanEditExistingContractsWithoutGrants(){
        long first=contract();
        var secondForm=Map.<String,Object>of("employee_id",5,"name","第二份合同");
        assertThrows(BusinessException.class,()->crm.contract(4,null,secondForm));
        grant("EMPLOYEE",5,4,"CONTRACT_EDIT");
        long second=tx.execute(t->((Number)crm.contract(4,null,secondForm).get("id")).longValue());
        assertEquals(2,crm.contracts(1).size());
        assertEquals(2,crm.contracts(4).size());
        assertTrue(crm.contracts(2).isEmpty());
        assertEquals("创始人修改",crm.contract(4,first,Map.of("employee_id",2,"name","创始人修改","revision",0)).get("name"));
        assertEquals("管理员修改",crm.contract(1,second,Map.of("employee_id",5,"name","管理员修改","revision",0)).get("name"));
        db.update("UPDATE users SET deleted=1 WHERE id=4");assertThrows(BusinessException.class,()->crm.contracts(4));
    }
    @Test void serviceAccessFollowsCustomerOnlyAndLegacyLinksAreClearedOnce(){
        long customer=customer(2,"服务客户"), business=business(2,business(2,List.of(customer),List.of(3L)));
        var form=new HashMap<String,Object>(Map.of("name","活动接待","status","COMPLETED",
                "occurred_on","2026-12-01","quantity",2,"notes","保留履约说明","business_id",business));
        assertThrows(BusinessException.class,()->tx.execute(t->crm.addCustomerRecord(2,customer,"services",form)));
        form.remove("business_id");
        long service=CrmService.number(tx.execute(t->crm.addCustomerRecord(2,customer,"services",form)).get("id"));
        var original=db.queryForMap("SELECT * FROM crm_services WHERE id=?",service);
        assertNull(original.get("business_id"));
        db.update("UPDATE crm_services SET business_id=? WHERE id=?",business,service);
        db.update("DELETE FROM crm_migrations WHERE version=10");
        migration.afterPropertiesSet();
        migration.afterPropertiesSet();
        assertEquals(original,db.queryForMap("SELECT * FROM crm_services WHERE id=?",service));
        assertFalse(crm.business(2,business).containsKey("services"));
        assertThrows(BusinessException.class,()->crm.serviceDetail(3,service));
        grant("CUSTOMER",customer,3,"READ");
        db.update("DELETE FROM crm_participants WHERE business_id=?",business);
        var detail=crm.serviceDetail(3,service);
        assertEquals("活动接待",detail.get("name"));
        assertEquals("服务客户",detail.get("customer_name"));
        assertFalse(detail.containsKey("business_id")||detail.containsKey("business_name"));
        var summary=(Map<?,?>)((List<?>)crm.customer(3,customer).get("services")).get(0);
        assertFalse(summary.containsKey("business_id"));
    }
    @Test void preparedBusinessTasksUseOriginalExemptionAndAreLinkedAtomically(){
        db.update("UPDATE users SET role='FOUNDER' WHERE id=2");crm.setTaskChanges(changes());var payload=business(2,List.of(),List.of(3L));payload.put("new_tasks",List.of(Map.of("name","随业务新建","content","准备接待","assigneeIds",List.of(2L))));
        var saved=tx.execute(t->crm.saveBusiness(2,null,payload));assertEquals("APPROVED",((List<Map<String,Object>>)saved.get("task_submissions")).get(0).get("approvalStatus"));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM tasks",Integer.class));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_business_tasks WHERE business_id=?",Integer.class,saved.get("id")));
    }
    @Test void invalidPreparedTaskRollsBackBusinessAndAllOtherPreparedTasks(){
        db.update("UPDATE users SET role='FOUNDER' WHERE id=2");crm.setTaskChanges(changes());int audit=db.queryForObject("SELECT COUNT(*) FROM audit_logs",Integer.class);
        var payload=business(2,List.of(),List.of());payload.put("new_tasks",List.of(Map.of("name","有效任务","content","内容","assigneeIds",List.of(2L)),Map.of("name","无交集任务","content","内容","assigneeIds",List.of(5L))));
        assertThrows(BusinessException.class,()->tx.execute(t->crm.saveBusiness(2,null,payload)));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM tasks",Integer.class));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_businesses",Integer.class));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM task_change_requests",Integer.class));assertEquals(audit,db.queryForObject("SELECT COUNT(*) FROM audit_logs",Integer.class));
    }
    @Test void preparedTasksWaitForOriginalApprovalAndRecheckBusinessScope(){
        db.update("UPDATE users SET role='DEPT_HEAD' WHERE id=2");db.update("INSERT INTO user_hierarchy(superior_id,subordinate_id) VALUES(4,2)");var changes=changes();crm.setTaskChanges(changes);
        var payload=business(2,List.of(),List.of());payload.put("new_tasks",List.of(Map.of("name","待审任务","content","内容","assigneeIds",List.of(2L))));var saved=tx.execute(t->crm.saveBusiness(2,null,payload));var submission=((List<Map<String,Object>>)saved.get("task_submissions")).get(0);long request=((Number)submission.get("requestId")).longValue();
        assertEquals("PENDING",submission.get("approvalStatus"));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM tasks",Integer.class));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_business_tasks",Integer.class));
        db.update("UPDATE crm_businesses SET owner_id=3 WHERE id=?",saved.get("id"));assertThrows(BusinessException.class,()->tx.execute(t->changes.decide(4,request,true,null)));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM tasks",Integer.class));
        db.update("UPDATE crm_businesses SET owner_id=2 WHERE id=?",saved.get("id"));tx.execute(t->changes.decide(4,request,true,null));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_business_tasks WHERE business_id=?",Integer.class,saved.get("id")));
    }
    @Test void relationshipFiltersRemainInsideVisibilityAndCombineExactly(){
        long customer=customer(2,"筛选客户");
        assertTrue(crm.filteredCustomers(2,"",null,2L).isEmpty());
        db.update("UPDATE crm_customers SET owner_id=2 WHERE id=?",customer);
        long business=business(2,business(2,List.of(customer),List.of(3L)));
        db.update("INSERT INTO tasks(id,name,assignee_id,dispatcher_id) VALUES(701,'关联任务',3,2),(702,'他人任务',5,5)");
        db.update("INSERT INTO crm_business_tasks(business_id,task_id) VALUES(?,701)",business);
        db.update("INSERT INTO crm_business_tasks(business_id,task_id) VALUES(?,702)",business);
        assertEquals(List.of(701L),crm.businesses(2,"",null).get(0).get("task_ids"));
        assertEquals(1,crm.filteredCustomers(2,"",null,2L).size());assertEquals(0,crm.filteredCustomers(2,"",null,3L).size());
        assertEquals(1,crm.filteredBusinesses(2,"","商业参访",null,2L,3L,customer,701L).size());
        assertTrue(crm.filteredBusinesses(5,"",null,null,null,null,customer,null).isEmpty());
        assertTrue(crm.filteredBusinesses(2,"",null,null,null,null,null,702L).isEmpty());
    }
    @Test void typeRenameRetainsIdentityAndDisabledTypeRemainsReadableButCannotBeNewlySelected(){
        long business=business(2,business(2,List.of(),List.of(3L)));
        var type=crm.businessTypes(1).stream().filter(t->"商业参访".equals(t.get("name"))).findFirst().orElseThrow();long typeId=((Number)type.get("id")).longValue();
        assertThrows(BusinessException.class,()->tx.executeWithoutResult(s->crm.saveBusinessType(2,typeId,Map.of("name","企业参访","color_index",2,"sort_order",0,"enabled",1,"revision",0))));
        tx.executeWithoutResult(s->crm.saveBusinessType(1,typeId,Map.of("name","企业参访","color_index",2,"sort_order",0,"enabled",0,"revision",0)));
        assertEquals("企业参访",crm.business(2,business).get("kind"));assertEquals(typeId,((Number)crm.business(2,business).get("kind_id")).longValue());
        var data=business(2,List.of(),List.of());data.put("kind","企业参访");assertThrows(BusinessException.class,()->business(2,data));
    }
    private com.pandora.backend.task.TaskChangeService changes(){var hierarchy=new com.pandora.backend.hierarchy.HierarchyService();org.springframework.test.util.ReflectionTestUtils.setField(hierarchy,"jdbcTemplate",db);org.springframework.test.util.ReflectionTestUtils.setField(hierarchy,"maxDepth",10);org.springframework.test.util.ReflectionTestUtils.setField(hierarchy,"cycleDetect",true);var service=new com.pandora.backend.task.TaskChangeService(db,new com.fasterxml.jackson.databind.ObjectMapper(),hierarchy,new com.pandora.backend.notification.NotificationService(){@Override public void detectNewTask(Long task,Long assignee,Long dispatcher){}},new com.pandora.backend.task.TaskTagService(db));service.setBusinessLinks(new CrmTaskLinks(db,access));return service;}
    @Test void pendingTaskAssociationsAppearOnlyAfterApprovalAndPermissionIsRechecked(){
        db.update("UPDATE users SET role='DEPT_HEAD' WHERE id=2");db.update("INSERT INTO user_hierarchy(superior_id,subordinate_id) VALUES(4,2)");long business=business(2,business(2,List.of(),List.of(3L)));var service=changes();
        var data=new HashMap<String,Object>(Map.of("name","待审核业务任务","content","准备客户接待","assigneeIds",List.of(2L),"businessIds",List.of(business)));
        var request=tx.execute(s->service.submit(2,"CREATE",null,data));assertEquals("PENDING",request.get("approvalStatus"));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_business_tasks",Integer.class));
        long requestId=((Number)request.get("requestId")).longValue();db.update("UPDATE crm_businesses SET owner_id=3 WHERE id=?",business);
        assertThrows(BusinessException.class,()->tx.execute(s->service.decide(4,requestId,true,null)));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM tasks",Integer.class));
        db.update("UPDATE crm_businesses SET owner_id=2 WHERE id=?",business);var approved=tx.execute(s->service.decide(4,requestId,true,null));assertEquals("APPROVED",approved.get("approvalStatus"));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_business_tasks",Integer.class));
    }
    @Test void taskContextAddsBusinessAfterApprovalAndDeduplicatesReadableCustomers() {
        db.update("UPDATE users SET role='DEPT_HEAD' WHERE id=2");
        db.update("INSERT INTO user_hierarchy(superior_id,subordinate_id) VALUES(4,2)");
        db.update("INSERT INTO tasks(id,name,status,assignee_id,dispatcher_id) VALUES(100,'原任务','IN_PROGRESS',2,2)");
        long customer = customer(2, "关联客户");
        long existing = business(2, business(2, List.of(customer), List.of(3L)));
        db.update("INSERT INTO crm_business_tasks(business_id,task_id) VALUES(?,100)", existing);
        var changes = changes();
        crm.setTaskChanges(changes);
        var input = business(2, List.of(customer), List.of());
        input.put("context_task_id", 100L);
        var saved = tx.execute(status -> crm.saveBusiness(2, null, input));
        var request = (Map<?,?>) ((List<?>) saved.get("task_submissions")).get(0);
        assertEquals("PENDING", request.get("approvalStatus"));
        assertEquals(1, crm.taskBusinesses(2, 100).size());
        tx.execute(status -> changes.decide(4, ((Number) request.get("requestId")).longValue(), true, null));
        assertEquals(2, crm.taskBusinesses(2, 100).size());
        assertEquals(List.of(customer), crm.taskCustomers(2, 100).stream().map(row -> row.get("id")).toList());
    }
    @Test void newCustomerTaskRevalidatesCustomerAndDispatchScopeAtApproval() {
        db.update("UPDATE users SET role='DEPT_HEAD' WHERE id=2");
        db.update("UPDATE users SET role='FOUNDER' WHERE id=3");
        db.update("INSERT INTO user_hierarchy(superior_id,subordinate_id) VALUES(4,2),(2,5)");
        long customer = customer(3,"批准后显示");
        var changes = changes();
        var draft = Map.<String,Object>of("name","场地准备","content","准备会场",
                "assigneeIds",List.of(5L),"customerId",customer);

        grant("CUSTOMER",customer,2,"READ");
        assertThrows(BusinessException.class, () -> tx.execute(s -> changes.submit(2,"CREATE",null,draft)));
        grant("CUSTOMER",customer,2,"EDIT");
        var request = tx.execute(s -> changes.submit(2,"CREATE",null,draft));
        long requestId = ((Number) request.get("requestId")).longValue();
        assertEquals("PENDING", request.get("approvalStatus"));
        assertTrue(((List<?>) crm.customer(2,customer).get("direct_tasks")).isEmpty());
        assertEquals(customer,CrmService.number(((Map<?,?>) changes.requests(4,false).get(0).get("payload")).get("customerId")));

        crm.revoke(1,db.queryForObject("""
                SELECT id FROM crm_grants WHERE user_id=2 AND resource_type='CUSTOMER'
                    AND resource_id=? AND permission='EDIT'
                """,Long.class,customer));
        assertThrows(BusinessException.class, () -> tx.execute(s -> changes.decide(4,requestId,true,null)));
        grant("CUSTOMER",customer,2,"EDIT");
        db.update("DELETE FROM user_hierarchy WHERE superior_id=2 AND subordinate_id=5");
        assertThrows(BusinessException.class, () -> tx.execute(s -> changes.decide(4,requestId,true,null)));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM tasks",Integer.class));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_customer_tasks",Integer.class));

        db.update("INSERT INTO user_hierarchy(superior_id,subordinate_id) VALUES(2,5)");
        var approved = tx.execute(s -> changes.decide(4,requestId,true,null));
        long task = ((Number) approved.get("id")).longValue();
        assertEquals(List.of(5L),new CrmTaskLinks(db,access).assignees(task));
        assertThrows(BusinessException.class, () -> tx.execute(s -> crm.saveCustomerTasks(2,customer,
                Map.of("task_ids",List.of(),"revision",0))));
        assertEquals(1,((List<?>) crm.customer(2,customer).get("direct_tasks")).size());
        assertTrue(crm.taskCustomers(5,task).isEmpty());
    }
    @Test void unrelatedTaskAssigneesAndReadOnlyBusinessGrantsCannotCreateLinks(){
        long business=business(2,business(2,List.of(),List.of(3L)));var links=new CrmTaskLinks(db,access);
        assertThrows(BusinessException.class,()->links.validateTaskSelection(2,List.of(business),List.of(5L)));
        grant("BUSINESS",business,5,"READ");assertThrows(BusinessException.class,()->links.validateTaskSelection(5,List.of(business),List.of(2L)));
        db.update("INSERT INTO tasks(id,name,assignee_id,dispatcher_id) VALUES(703,'他人任务',5,5)");assertThrows(BusinessException.class,()->links.validateBusinessTasks(2,List.of(703L),2,List.of(3L)));
    }
    @Test void grantSearchAndTargetSelectorDoNotConferBusinessReading(){
        long customer=customer(2,"企业资料");grant("CUSTOMER",customer,3,"READ");grant("CUSTOMER",customer,5,"CONTACT");
        assertEquals(1,crm.grants(1,"b","CUSTOMER","READ",3L).size());
        assertEquals(0,crm.grants(1,"b","CUSTOMER","EDIT",3L).size());
        assertEquals(1,crm.grants(1,Long.toString(customer),"CUSTOMER","CONTACT",5L).size());
        var targets=crm.grantTargets(1,"CUSTOMER","企业");assertEquals(1,targets.size());
        assertEquals(Set.of("id","name"),targets.get(0).keySet().stream().map(k->k.toLowerCase(Locale.ROOT)).collect(java.util.stream.Collectors.toSet()));
        assertEquals(true,crm.customer(1,customer).get("can_edit"));
        assertThrows(BusinessException.class,()->crm.customer(5,customer));
        assertThrows(BusinessException.class,()->crm.grantTargets(2,"CUSTOMER",""));
        assertThrows(BusinessException.class,()->crm.grants(2,"",null,null,null));
    }
    @Test void directoryReusesEmployeeNumberAndOrganizationRulesWithoutChangingStorage(){
        db.update("UPDATE users SET username='000020',department_id=1,team_id=1 WHERE id=4");
        var founder=access.people(2).stream().filter(p->((Number)p.get("id")).longValue()==4).findFirst().orElseThrow();
        assertEquals("000020",founder.get("employee_no"));assertNull(founder.get("department_id"));assertNull(founder.get("department_name"));assertNull(founder.get("team_id"));
        var person=(Map<?,?>)crm.employeeDetail(2,4).get("person");assertEquals(founder,person);
        assertEquals(1,db.queryForObject("SELECT department_id FROM users WHERE id=4",Integer.class));
        assertEquals(1,crm.employees(2,"000020",null,null,null).get("matched"));
        assertEquals(0,crm.employees(2,"000020",null,1L,null).get("matched"));
        assertEquals(1,crm.employees(2,"","FOUNDER",null,null).get("matched"));
        assertEquals(0,crm.employees(2,"","ADMIN",null,null).get("matched"));
    }
    @Test void directoryIsCompleteForApprovedActiveEmployeesAndDoesNotExposePrivateFields(){
        db.update("UPDATE users SET deleted=1 WHERE id=3");db.update("UPDATE users SET approval_status='PENDING' WHERE id=5");
        var directory=crm.employees(1,"",null,null,null);
        assertEquals(2,directory.get("total"));assertEquals(2,directory.get("matched"));
        for(var person:access.people(1))for(String field:List.of("phone","email","id_card","password_hash"))assertFalse(person.containsKey(field));
        assertTrue(((List<?>)crm.employeeDetail(1,2).get("profile")).isEmpty());
        assertTrue(((List<?>)crm.employeeDetail(1,2).get("contracts")).isEmpty());
    }
    @Test void directoryReflectsRelationshipChangesOnNextRequest(){
        db.update("UPDATE users SET department_id=1,team_id=1 WHERE id=2");
        assertEquals(1,crm.employees(2,"a",null,1L,1L).get("matched"));
        db.update("UPDATE users SET role='FOUNDER' WHERE id=2");
        assertEquals(0,crm.employees(2,"a",null,1L,1L).get("matched"));
        assertNull(((Map<?,?>)crm.employeeDetail(2,2).get("person")).get("team_name"));
    }
    Map<String,Object> customer(String name){return new LinkedHashMap<>(Map.of("name",name,"kind","ENTERPRISE","phone","13800000000","email",name+"@example.test"));}
    long customer(long actor,String name){var data=customer(name);data.put("phone",actor==2?"13800000000":"13900000000");return tx.execute(s->((Number)crm.saveCustomer(actor,null,data).get("id")).longValue());}
    Map<String,Object> business(long owner,List<Long> customers,List<Long> participants){return new LinkedHashMap<>(Map.of("name","参访服务","kind","商业参访","status","PLANNED","owner_id",owner,"customer_ids",customers,"participant_ids",participants));}
    long business(long actor,Map<String,Object> data){return tx.execute(s->((Number)crm.saveBusiness(actor,null,data).get("id")).longValue());}
    void grant(String type,long id,long user,String permission){tx.executeWithoutResult(s->crm.grant(1,Map.of("resource_type",type,"resource_id",id,"user_id",user,"permission",permission)));}
    @Test void additiveMigrationIsRepeatableAndPreservesPersonnelPasswordsAndHistoricalWork(){
        db.update("INSERT INTO tasks(id,name,status,assignee_id,dispatcher_id) VALUES(100,'旧任务','IN_PROGRESS',2,4)");
        migration.afterPropertiesSet();new ResourceDatabasePopulator(new FileSystemResource("src/main/resources/db/crm_v1.sql")).execute(db.getDataSource());
        assertEquals("keep-a",db.queryForObject("SELECT password_hash FROM users WHERE id=2",String.class));assertEquals("旧任务",db.queryForObject("SELECT name FROM tasks WHERE id=100",String.class));assertEquals(17,db.queryForObject("SELECT COUNT(*) FROM crm_migrations",Integer.class));
    }
    @Test void customerManagersReadContactsWhileEmployeesStillNeedScopedGrants(){
        long id=customer(2,"甲企业");
        for(long manager:List.of(1L,4L)){
            assertEquals(1,crm.customers(manager,"",null).size());
            assertEquals("13800000000",crm.customer(manager,id).get("phone"));
        }
        assertThrows(BusinessException.class,()->crm.customer(3,id));grant("CUSTOMER",id,3,"READ");
        assertFalse(crm.customer(3,id).containsKey("phone"));assertTrue(crm.customers(3,"13800000000",null).isEmpty());
        grant("CUSTOMER",id,3,"EDIT");assertEquals(true,crm.customer(3,id).get("can_manage"));assertFalse(crm.customer(3,id).containsKey("phone"));
        grant("CUSTOMER",id,3,"CONTACT");assertEquals(1,crm.customers(3,"13800000000",null).size());
    }
    @Test void directIdentifierAndCustomerLinkTamperingAreRejectedWithoutPartialBusiness(){
        long own=customer(2,"甲企业"),other=customer(3,"乙企业");
        assertThrows(BusinessException.class,()->business(2,business(2,List.of(own,other),List.of(3L))));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_businesses",Integer.class));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_business_customers",Integer.class));
    }
    @Test void multiCustomerAndEmployeeLinksRoundTripAndGrantRevocationTakesEffect(){
        long a=customer(2,"甲企业"),b=customer(3,"乙企业");grant("CUSTOMER",b,2,"READ");
        long business=business(2,business(2,List.of(a,b),List.of(3L,5L)));
        assertEquals(2,((List<?>)crm.business(2,business).get("customers")).size());
        assertEquals(List.of(b),crm.business(3,business).get("customer_ids"));
        assertTrue(((List<?>)crm.business(5,business).get("customers")).isEmpty());
        assertFalse(access.customer(5,a,false));
        grant("BUSINESS",business,4,"READ");assertEquals(1,crm.businesses(4,"",3L).size());long grantId=db.queryForObject("SELECT id FROM crm_grants WHERE resource_type='BUSINESS' AND user_id=4",Long.class);
        crm.revoke(1,grantId);assertThrows(BusinessException.class,()->crm.business(4,business));
    }
    @Test void duplicateContactRequiresExplicitIndependentRecordAndNeverMerges(){
        long first=customer(2,"同名");var data=customer("同名");
        assertThrows(BusinessException.class,()->tx.execute(s->crm.saveCustomer(2,null,data)));
        data.put("acknowledge_duplicate",true);long second=tx.execute(s->((Number)crm.saveCustomer(2,null,data).get("id")).longValue());assertNotEquals(first,second);
    }
    @Test void externalSourceIdentifierIsUniqueEvenWhenDuplicateContactAcknowledged(){
        var data=customer("外部客户");data.put("source","商城A");data.put("external_id","C-1");tx.execute(s->crm.saveCustomer(2,null,data));data.put("acknowledge_duplicate",true);
        assertThrows(BusinessException.class,()->tx.execute(s->crm.saveCustomer(2,null,data)));assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_customers",Integer.class));
    }
    @Test void staleRevisionCannotOverwriteNewChanges(){
        long id=customer(2,"甲企业");var data=customer("甲企业");data.put("revision",0);tx.execute(s->crm.saveCustomer(2,id,data));
        assertThrows(BusinessException.class,()->tx.execute(s->crm.saveCustomer(2,id,data)));assertEquals(1L,db.queryForObject("SELECT revision FROM crm_customers WHERE id=?",Long.class,id));
    }
    @Test void serviceMembershipAndEntitlementMustBelongToSameCustomerAndDoNotDeduct(){
        long id=customer(2,"甲企业");long membership=tx.execute(s->((Number)crm.addCustomerRecord(2,id,"memberships",Map.of("name","年卡","system_name","演出年卡","starts_on","2026-01-01","ends_on","2026-12-31")).get("id")).longValue());
        long entitlement=tx.execute(s->((Number)crm.addCustomerRecord(2,id,"entitlements",Map.of("membership_id",membership,"name","到店接待")).get("id")).longValue());
        long other=customer(3,"乙企业");grant("CUSTOMER",other,2,"EDIT");
        assertThrows(BusinessException.class,()->tx.execute(s->crm.addCustomerRecord(2,other,"services",Map.of("name","冒用资格","membership_id",membership,"occurred_on","2026-12-01","status","COMPLETED","quantity",1))));
        tx.execute(s->crm.addCustomerRecord(2,id,"services",Map.of("name","接待完成","membership_id",membership,"entitlement_id",entitlement,"occurred_on","2026-12-01","status","COMPLETED","quantity",2)));
        assertEquals(1,((List<?>)crm.customer(2,id).get("services")).size());assertEquals("年卡",db.queryForObject("SELECT name FROM crm_memberships WHERE id=?",String.class,membership));assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM notifications",Integer.class));
    }
    @Test void dateAndQuantityValidationRollBackEntireWrite(){
        long id=customer(2,"甲企业");assertThrows(BusinessException.class,()->tx.execute(s->crm.addCustomerRecord(2,id,"memberships",Map.of("name","会员","system_name","会员服务","starts_on","2027-01-01","ends_on","2026-01-01"))));
        assertThrows(BusinessException.class,()->tx.execute(s->crm.addCustomerRecord(2,id,"services",Map.of("name","服务","occurred_on","2026-12-01","status","COMPLETED","quantity",0))));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_memberships",Integer.class));
    }
    long contract(){grant("EMPLOYEE",2,1,"CONTRACT_EDIT");return tx.execute(s->((Number)crm.contract(1,null,Map.of("employee_id",2,"name","劳动合同","starts_on","2026-01-01","ends_on","2027-01-01")).get("id")).longValue());}
    @Test void legacyContractEditGrantsAllowReadOnly(){
        long contract=contract();
        assertTrue(crm.contracts(2).isEmpty());
        db.update("INSERT INTO crm_grants(resource_type,resource_id,user_id,permission,configured_by) VALUES('CONTRACT',?,2,'EDIT',1),('EMPLOYEE',2,3,'CONTRACT_EDIT',1)",contract);
        var form=Map.<String,Object>of("employee_id",2,"name","越权修改","revision",0);
        for(long actor : List.of(2L,3L)) {
            assertEquals(false,crm.contractDetail(actor,contract).get("can_edit"));
            assertEquals(false,crm.employeeDetail(actor,2).get("can_contract_create"));
            assertThrows(BusinessException.class,()->crm.contract(actor,contract,form));
            assertThrows(BusinessException.class,()->crm.contract(actor,null,form));
        }
        assertThrows(BusinessException.class,()->grant("CONTRACT",contract,2,"EDIT"));
        assertThrows(BusinessException.class,()->grant("EMPLOYEE",2,2,"CONTRACT_EDIT"));
    }
    @Test void attachmentCannotBeDownloadedByGuessingIdAndInvalidFilesAreRejected()throws Exception{
        long contract=contract();assertThrows(BusinessException.class,()->files.upload(1,contract,new MockMultipartFile("file","x.html","text/html","<script>bad</script>".getBytes())));
        var pdf=new MockMultipartFile("file","合同.pdf","application/pdf","%PDF-test".getBytes());
        var uploaded=files.upload(4,contract,pdf);long attachment=((Number)uploaded.get("id")).longValue();
        assertThrows(BusinessException.class,()->files.info(2,attachment));
        db.update("INSERT INTO crm_grants(resource_type,resource_id,user_id,permission,configured_by) VALUES('CONTRACT',?,3,'EDIT',1)",contract);
        assertThrows(BusinessException.class,()->files.upload(3,contract,pdf));
        assertEquals("%PDF-test",new String(files.resource(files.info(3,attachment)).getInputStream().readAllBytes()));
        assertEquals("%PDF-test",new String(files.resource(files.info(1,attachment)).getInputStream().readAllBytes()));
        try(var paths=Files.list(temporary)){assertEquals(1,paths.count());}
    }
    @Test void identityDescriptionNeverChangesOrganizationRoleAndOnlyScopedBusinessIsReturned(){
        grant("EMPLOYEE",2,3,"EDIT");tx.executeWithoutResult(s->crm.saveEmployee(3,2,Map.of("duties","客户接待","business_identity","资源合伙人")));
        assertEquals("EMPLOYEE",db.queryForObject("SELECT role FROM users WHERE id=2",String.class));assertThrows(BusinessException.class,()->crm.saveEmployee(2,2,Map.of("duties","越权修改")));
    }
    @Test void badGrantTypeAndNonAdministratorCannotEscalate(){
        assertThrows(BusinessException.class,()->crm.grant(2,Map.of("resource_type","EMPLOYEE","resource_id",2,"user_id",2,"permission","CONTRACT_EDIT")));
        assertThrows(BusinessException.class,()->crm.grant(1,Map.of("resource_type","BUSINESS","resource_id",99,"user_id",2,"permission","CONTACT")));
    }
    @Test void standaloneCustomerTaskApprovalIsIndependentOfFollowups(){
        db.update("UPDATE users SET role='DEPT_HEAD' WHERE id=2");
        db.update("INSERT INTO user_hierarchy(superior_id,subordinate_id) VALUES(4,2)");
        var tasks=changes();
        crm.setTaskChanges(tasks);
        long customer=customer(2,"申请流程");
        var payload=Map.<String,Object>of("occurred_at","2025-06-21T12:31","channel","微信沟通",
                "content","确认宴请需求","new_task",Map.of("name","预订场地","content","核对时间","assigneeIds",List.of(2L)));
        assertThrows(BusinessException.class,()->tx.execute(t->crm.follow(2,customer,null,payload)));
        var draft=new HashMap<String,Object>(Map.of("name","预订场地","content","核对时间",
                "assigneeIds",List.of(2L),"customerId",customer));
        var submission=tx.execute(t->tasks.submit(2,"CREATE",null,draft));
        long request=CrmService.number(submission.get("requestId"));
        var pending=crm.customer(2,customer);
        assertEquals(List.of(),pending.get("direct_tasks"));
        assertEquals(List.of(),pending.get("followups"));
        db.update("UPDATE crm_customers SET archived=1 WHERE id=?",customer);
        assertThrows(BusinessException.class,()->tx.execute(t->tasks.decide(4,request,true,null)));
        db.update("UPDATE crm_customers SET archived=0 WHERE id=?",customer);
        tx.execute(t->tasks.decide(4,request,true,null));
        var approved=crm.customer(2,customer);
        assertEquals(List.of(),approved.get("followups"));
        assertEquals(1,((List<?>)approved.get("direct_tasks")).size());
    }

    @Test void banquetUsageIsIndependentAuditedAndCorrectableWithoutLosingServiceHistory(){
        // Export scope follows assigned responsibility, independently of who created the archive.
        var profile=customer("宴请测试");
        profile.put("owner_id",2L);
        long customer=CrmService.number(tx.execute(s->crm.saveCustomer(4,null,profile)).get("id"));
        db.update("""
                INSERT INTO crm_mall_members(id,source,member_no,owner_id,customer_id,nickname,saved_amount)
                VALUES(99,'shop','B99',2,?,'独立昵称',3680)
                """,customer);
        db.update("INSERT INTO crm_orders(mall_member_id,source,external_id,order_amount,paid_amount) VALUES(99,'shop','B100',10000,10000)");
        assertEquals(1,crm.customers(2,"独立昵称","").size());
        assertTrue(crm.customers(3,"独立昵称","").isEmpty());
        assertNull(crm.customer(2,customer).get("banquet_used"));
        var use=Map.<String,Object>of("member_id",99,"revision",0,"used",true,"occurred_on","2025-01-01",
                "venue","宴会厅","guests",10,"notes","实际交付");
        assertThrows(BusinessException.class,()->tx.executeWithoutResult(s->crm.banquet(3,customer,use)));
        var invalid=new HashMap<>(use);
        invalid.put("guests",11);
        assertThrows(BusinessException.class,()->tx.executeWithoutResult(s->crm.banquet(2,customer,invalid)));
        invalid.put("guests",10);invalid.put("saved_amount",0);
        assertThrows(BusinessException.class,()->tx.executeWithoutResult(s->crm.banquet(2,customer,invalid)));
        tx.executeWithoutResult(s->crm.banquet(2,customer,use));
        assertEquals(true,crm.customer(2,customer).get("banquet_used"));
        assertThrows(BusinessException.class,()->tx.executeWithoutResult(s->crm.banquet(2,customer,use)));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_services WHERE guests=10 AND status='COMPLETED'",Integer.class));
        tx.executeWithoutResult(s->crm.banquet(2,customer,Map.of("member_id",99,"revision",1,"used",false)));
        assertEquals(false,crm.customer(2,customer).get("banquet_used"));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_services WHERE guests=10 AND status='CANCELLED'",Integer.class));
        assertEquals(3680,db.queryForObject("SELECT saved_amount FROM crm_mall_members WHERE id=99",Integer.class));
        assertEquals(10000,db.queryForObject("SELECT paid_amount FROM crm_orders WHERE mall_member_id=99",Integer.class));
        assertEquals("3680.00",crm.exportableOrders(2,"",null,null).rows().get(0).saved().toPlainString());
    }

    @Test void customerSavingsAndExcelOrdersRespectIndependentPermissions(){
        long customer=customer(2,"导入客户"),other=customer(3,"无关客户");
        db.update("INSERT INTO crm_mall_members(id,source,member_no,owner_id,customer_id,nickname,saved_amount) VALUES(81,'ADMIN_EXCEL','M1',2,?,'客户',0)",customer);
        db.update("INSERT INTO crm_orders(mall_member_id,source,external_id,recipient) VALUES(81,'ADMIN_EXCEL','O1','客户姓名')");
        db.update("INSERT INTO crm_orders(customer_id,source,external_id) VALUES(?,'ADMIN_EXCEL','O2'),(?,'ADMIN_EXCEL','O3')",customer,other);
        grant("CUSTOMER",customer,5,"READ");
        assertEquals(0,((Number)crm.customers(5,"",null).get(0).get("saved_amount")).intValue());
        assertTrue(((List<?>)crm.customer(5,customer).get("orders")).isEmpty());
        grant("CUSTOMER",customer,5,"ORDER");
        var orders=(List<?>)crm.customer(5,customer).get("orders");
        assertEquals(2,orders.size());assertFalse(orders.toString().contains("客户姓名"));
        assertTrue(orders.toString().contains("O1")&&orders.toString().contains("O2"));
        assertFalse(orders.toString().contains("O3"));
        grant("CUSTOMER",customer,5,"CONTACT");
        assertTrue(crm.customer(5,customer).get("orders").toString().contains("客户姓名"));
    }

    @Test void followDocumentsAreSeparateFromContractsAndCancellingKeepsHistory() throws Exception {
        long customer=customer(2,"文档跟进");
        var entry=new HashMap<String,Object>(Map.of("occurred_at","2025-10-01T11:00","channel","电话沟通",
                "content","原始记录","next_at","2025-10-03T10:00","next_action","核对人数"));
        long follow=CrmService.number(crm.follow(2,customer,null,entry).get("id"));
        byte[] pdg=new byte[64];pdg[0]='H';pdg[1]='H';
        var page=new MockMultipartFile("file","page.pdg","application/octet-stream",pdg);
        files.uploadFollow(2,follow,page);
        long contract=contract();
        assertThrows(BusinessException.class,()->files.upload(1,contract,page));
        assertThrows(BusinessException.class,()->files.uploadFollow(2,follow,new MockMultipartFile("file","fake.doc","application/msword","not word".getBytes())));
        entry.put("next_at","");entry.put("next_action","");entry.put("revision",0);
        tx.executeWithoutResult(s->crm.follow(2,customer,follow,entry));
        var detail=crm.customer(2,customer);
        assertTrue(((List<?>)detail.get("open_contacts")).isEmpty());
        assertTrue(detail.get("followups").toString().contains("原始记录"));
        assertTrue(detail.get("followups").toString().contains("page.pdg"));
        assertEquals("核对人数",crm.followHistory(2,customer,follow).get(0).get("next_action"));
    }

    @Test void onlyScopedAuthorsCanManageFollowupsAndFilesWhileColleaguesSeeTheHistory() throws Exception {
        long customer=customer(2,"协同跟进");
        long other=customer(3,"不同企业");
        tx.executeWithoutResult(t->crm.saveCustomerCollaborators(2,customer,Map.of("collaborator_ids",List.of(3),"revision",0)));
        long contact=CrmService.number(crm.addCustomerRecord(3,other,"contacts",Map.of("name","其他联系人")).get("id"));
        var entry=new HashMap<String,Object>(Map.of("occurred_at","2025-01-01T10:34","channel","微信沟通",
                "content","预约场地","next_at","2025-01-04T10:00","next_action","核对人数"));
        grant("CUSTOMER",customer,5,"READ");
        assertThrows(BusinessException.class,()->crm.follow(5,customer,null,entry));
        entry.put("contact_id",contact);
        assertThrows(BusinessException.class,()->crm.follow(2,customer,null,entry));
        entry.remove("contact_id");
        entry.put("author_id",2);
        assertThrows(BusinessException.class,()->crm.follow(3,customer,null,entry));
        entry.remove("author_id");
        long follow=CrmService.number(tx.execute(t->crm.follow(3,customer,null,entry)).get("id"));
        var file=new MockMultipartFile("file","沟通.pdf","application/pdf","%PDF-test".getBytes());
        long fid=CrmService.number(files.uploadFollow(3,follow,file).get("id"));
        assertThrows(BusinessException.class,()->files.uploadFollow(2,follow,file));
        assertNotNull(files.followInfo(1,fid));
        db.update("INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES(99,'outside','未授权人员','unused','EMPLOYEE','APPROVED')");
        assertThrows(BusinessException.class,()->files.followInfo(99,fid));
        assertEquals("%PDF-test",new String(files.resource(files.followInfo(2,fid)).getInputStream().readAllBytes()));
        entry.put("revision",0);entry.put("content","改为八位");entry.put("outcome","已参加活动");
        assertThrows(BusinessException.class,()->crm.follow(2,customer,follow,entry));
        tx.executeWithoutResult(t->crm.follow(3,customer,follow,entry));
        assertThrows(BusinessException.class,()->tx.executeWithoutResult(t->crm.follow(3,customer,follow,entry)));
        assertEquals("预约场地",crm.followHistory(2,customer,follow).get(0).get("content"));
        var earlier=Map.<String,Object>of("occurred_at","2024-12-31T11:10","channel","电话沟通","content","确认需求",
                "next_at","2025-01-03T10:00","next_action","发邀请");
        long second=CrmService.number(crm.follow(2,customer,null,earlier).get("id"));
        var detail=crm.customer(2,customer);
        assertEquals("2025-01-01T10:34",detail.get("last_follow"));
        assertEquals("2025-01-03T10:00",detail.get("next_follow"));
        assertEquals(2,((List<?>)detail.get("follow_summary")).size());
        var visit=Map.<String,Object>of("revision",0,"occurred_at","2025-01-03T10:25",
                "channel","电话沟通","content","已发邀请");
        assertThrows(BusinessException.class,()->tx.execute(s->crm.completeFollow(2,other,second,visit)));
        assertThrows(BusinessException.class,()->tx.execute(s->crm.completeFollow(3,customer,second,visit)));
        var badTime=new HashMap<>(visit);
        badTime.put("occurred_at","2024-12-01T10:25");
        assertThrows(BusinessException.class,()->tx.execute(s->crm.completeFollow(2,customer,second,badTime)));
        var callback=tx.execute(s->crm.completeFollow(2,customer,second,visit));
        var records=(List<?>)crm.customer(3,customer).get("followups");
        assertEquals(3,records.size());
        var first=(Map<?,?>)records.get(0);
        assertEquals(callback.get("id"),first.get("id"));
        assertEquals(second,first.get("plan_id"));
        assertEquals("已发邀请",first.get("content"));
        assertEquals("",first.get("outcome"));
        assertEquals(callback.get("id"),((Map<?,?>)records.get(2)).get("callback_id"));
        assertEquals("2025-01-03T10:25",crm.customer(2,customer).get("last_follow"));
        assertEquals("2025-01-04T10:00",crm.customer(2,customer).get("next_follow"));
        assertThrows(BusinessException.class,()->tx.executeWithoutResult(t->crm.completeFollow(2,customer,second,visit)));
        tx.executeWithoutResult(t->crm.saveCustomerCollaborators(2,customer,Map.of("collaborator_ids",List.of(),"revision",1)));
        assertThrows(BusinessException.class,()->files.followInfo(3,fid));
        assertThrows(BusinessException.class,()->crm.deleteFollow(3,customer,follow,1));
        assertThrows(BusinessException.class,()->crm.follow(3,customer,null,entry));
        assertTrue(crm.customer(2,customer).get("followups").toString().contains("改为八位"));
    }

    @Test void deletingOneFollowupHidesItsFilesAndReminderWithoutRemovingItsCallback() throws Exception {
        long customer=customer(2,"删除记录测试"),other=customer(3,"另一客户");
        var plan=Map.<String,Object>of("occurred_at","2025-01-01T09:00","channel","电话沟通",
                "content","联系","next_at","2025-01-02T10:00");
        long id=CrmService.number(crm.follow(2,customer,null,plan).get("id"));
        var pdf=new MockMultipartFile("file","记录.pdf","application/pdf","%PDF-test".getBytes());
        long fid=CrmService.number(files.uploadFollow(2,id,pdf).get("id"));
        assertThrows(BusinessException.class,()->crm.deleteFollow(2,other,id,0));
        tx.executeWithoutResult(x->crm.deleteFollow(2,customer,id,0));
        var empty=crm.customer(2,customer);
        assertNull(empty.get("next_follow"));
        assertTrue(((List<?>)empty.get("follow_summary")).isEmpty());
        assertTrue(crm.followHistory(2,customer,id).isEmpty());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_followup_history WHERE followup_id=?",Integer.class,id));
        assertThrows(BusinessException.class,()->files.followInfo(2,fid));
        assertThrows(BusinessException.class,()->files.uploadFollow(2,id,pdf));
        assertThrows(BusinessException.class,()->crm.deleteFollow(2,customer,id,1));
        var actual=Map.<String,Object>of("occurred_at","2025-01-02T10:05","channel","微信沟通","content","回访","revision",0);
        assertThrows(BusinessException.class,()->crm.completeFollow(2,customer,id,actual));
        assertThrows(BusinessException.class,()->crm.follow(2,customer,id,actual));
        long second=CrmService.number(crm.follow(2,customer,null,plan).get("id"));
        tx.executeWithoutResult(x->crm.completeFollow(2,customer,second,actual));
        tx.executeWithoutResult(x->crm.deleteFollow(2,customer,second,1));
        var records=(List<?>)crm.customer(2,customer).get("followups");
        assertEquals(1,records.size());
        var callback=(Map<?,?>)records.get(0);
        assertEquals(true,callback.get("is_callback"));
        assertNull(callback.get("plan_id"));
        assertEquals("回访",callback.get("content"));
    }

    @Test void customerTagsAreRetiredAndPrivatePreferencesRemainProtected(){
        var form=customer("客户档案");
        form.put("birthday","1999-12-01");
        form.put("wechat","hidden-value");form.put("preferences","私密偏好");
        long id=CrmService.number(crm.saveCustomer(2,null,form).get("id"));
        grant("CUSTOMER",id,3,"READ");
        var row=crm.customer(3,id);
        assertFalse(row.containsKey("tags"));
        assertFalse(row.toString().contains("hidden-value"));assertFalse(row.containsKey("preferences"));
        assertFalse(row.containsKey("birthday_calendar"));
        assertFalse(row.containsKey("birthday"));
        assertEquals("GREGORIAN",crm.customer(2,id).get("birthday_calendar"));
    }

    @Test void linkedMembersFollowCustomerScopeAndDoNotLeakThroughFormerMemberPermissions() {
        long customer=customer(2,"关联客户");
        db.update("INSERT INTO crm_mall_members(id,source,member_no,owner_id,notes,nickname) VALUES(81,'shop','M-81',2,'私密备注','可见昵称')");
        db.update("INSERT INTO crm_orders(mall_member_id,source,external_id,recipient,recipient_phone,recipient_address) VALUES(81,'shop','O-81','收货人','000111','真实地址')");
        grant("MALL_MEMBER",81,3,"ORDER");
        grant("MALL_MEMBER",81,3,"CONTACT");
        assertEquals(0,crm.exportableOrders(3,"",null,null).personCount());
        tx.executeWithoutResult(t->crm.linkMallMember(2,customer,Map.of("member_id",81,"revision",0,"member_revision",0)));
        tx.executeWithoutResult(t->crm.saveCustomerCollaborators(2,customer,Map.of("collaborator_ids",List.of(3L),"revision",1)));
        assertEquals(1,crm.exportableOrders(3,"",null,null).orderCount());
        assertTrue(((List<?>)crm.customer(3,customer).get("orders")).isEmpty());
        grant("CUSTOMER",customer,5,"READ");
        grant("CUSTOMER",customer,5,"ORDER");
        assertEquals(0,crm.exportableOrders(5,"",null,2L).personCount());
        grant("CUSTOMER",customer,3,"ORDER");
        var detail=crm.customer(3,customer);
        assertFalse(detail.get("mall_member").toString().contains("私密备注"));
        assertTrue(detail.get("mall_member").toString().contains("可见昵称"));
        assertFalse(detail.get("orders").toString().contains("收货人"));
        var row=crm.exportableOrders(3,"",null,null).rows().get(0);
        assertEquals("O-81",row.orderNumber());
        assertEquals("收货人",row.recipient());
        assertEquals("000111",row.recipientPhone());
        assertEquals("真实地址",row.recipientAddress());
        assertTrue(row.remarks().contains("私密备注"));
        assertEquals(row,crm.exportableOrders(4,"",null,null).rows().get(0));
        grant("CUSTOMER",customer,3,"CONTACT");
        assertEquals("收货人",crm.exportableOrders(3,"",null,null).rows().get(0).recipient());
        db.update("UPDATE crm_customers SET archived=1 WHERE id=?",customer);
        assertEquals(0,crm.exportableOrders(2,"",null,null).personCount());
        assertEquals(0,crm.exportableOrders(4,"",null,null).personCount());
    }

    @Test void orderFieldsRequireIndependentGrantAndNoFakeSynchronizationIsReported(){
        long id=customer(2,"甲企业");db.update("INSERT INTO crm_orders(customer_id,source,external_id,order_amount) VALUES(?,'shop','O-1',100)",id);
        assertTrue(((List<?>)crm.customer(2,id).get("orders")).isEmpty());grant("CUSTOMER",id,2,"ORDER");assertEquals(1,((List<?>)crm.customer(2,id).get("orders")).size());assertEquals("NOT_CONNECTED",crm.customer(2,id).get("order_connection"));
    }
    @Test void customerResponsibilityIsIndependentFromParticipationAndLegacyWrites(){
        long customer=customer(2,"甲企业"),business=business(2,business(2,List.of(customer),List.of(3L)));
        assertFalse(access.customer(3,customer,false));
        assertEquals(List.of(),crm.business(3,business).get("customer_ids"));
        assertThrows(BusinessException.class,()->tx.execute(s->crm.saveCustomerCollaborators(2,customer,Map.of("collaborator_ids",List.of(3L,3L),"revision",0))));
        tx.execute(s->crm.saveCustomerCollaborators(2,customer,Map.of("collaborator_ids",List.of(3L),"revision",0)));
        assertEquals(1,crm.filteredCustomers(3,"","ENTERPRISE",3L).size());
        assertFalse(crm.customer(3,customer).containsKey("phone"));
        var oldPayload=customer("甲企业");
        oldPayload.put("revision",1);
        tx.execute(s->crm.saveCustomer(2,customer,oldPayload));
        assertTrue(access.customer(3,customer,false));
        tx.execute(s->crm.saveCustomerCollaborators(2,customer,Map.of("collaborator_ids",List.of(),"revision",2)));
        assertFalse(access.customer(3,customer,false));
        assertTrue(access.business(3,business,false));
    }
    @Test void directTaskLinksRespectBothPermissionsAndKeepInvisibleLinks() {
        long customer = customer(2,"客户与任务");
        db.update("""
                INSERT INTO tasks(id,name,status,assignee_id,dispatcher_id) VALUES
                    (100,'共同工作','IN_PROGRESS',3,2),
                    (101,'主负责人可见','COMPLETED',2,2),
                    (102,'其他员工任务','IN_PROGRESS',5,5)
                """);
        tx.execute(s -> crm.saveCustomerCollaborators(2,customer,Map.of("collaborator_ids",List.of(3L),"revision",0)));
        assertThrows(BusinessException.class, () -> tx.execute(s -> crm.saveCustomerTasks(3,customer,
                Map.of("task_ids",List.of(100L),"revision",1))));
        assertThrows(BusinessException.class, () -> tx.execute(s -> crm.saveCustomerTasks(2,customer,
                Map.of("task_ids",List.of(100L,102L),"revision",1))));
        var saved = tx.execute(s -> crm.saveCustomerTasks(2,customer,
                Map.of("task_ids",List.of(100L,100L,101L),"revision",1)));
        assertEquals(2, ((List<?>) saved.get("direct_tasks")).size());
        assertEquals(1, ((List<?>) crm.customer(3,customer).get("direct_tasks")).size());
        assertEquals(1, crm.taskCustomers(3,100).size());
        assertThrows(BusinessException.class, () -> crm.taskCustomers(3,101));
        assertThrows(BusinessException.class, () -> tx.execute(s -> crm.saveCustomerTasks(2,customer,
                Map.of("task_ids",List.of(),"revision",1))));
        grant("CUSTOMER",customer,3,"EDIT");
        tx.execute(s -> crm.saveCustomerTasks(3,customer,Map.of("task_ids",List.of(),"revision",2)));
        assertEquals(List.of(101L), db.queryForList("SELECT task_id FROM crm_customer_tasks WHERE customer_id=?",
                Long.class,customer));
        assertEquals(3, db.queryForObject("SELECT assignee_id FROM tasks WHERE id=100",Integer.class));
        assertEquals("COMPLETED", db.queryForObject("SELECT status FROM tasks WHERE id=101",String.class));
    }
    @Test void failedTransactionLeavesNeitherWorkNorAudit(){
        int before=db.queryForObject("SELECT COUNT(*) FROM audit_logs",Integer.class);
        tx.executeWithoutResult(s->{crm.saveCustomer(2,null,customer("回滚"));s.setRollbackOnly();});
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_customers",Integer.class));assertEquals(before,db.queryForObject("SELECT COUNT(*) FROM audit_logs",Integer.class));
    }
    @Test void controllerFiltersAndDownloadsEnforceAuthenticationScope()throws Exception{
        long customer=customer(2,"甲企业");long contract=contract();var uploaded=files.upload(1,contract,new MockMultipartFile("file","file.pdf","application/pdf","%PDF-test".getBytes()));
        MockMvc http=MockMvcBuilders.standaloneSetup(new CrmController(crm,files,access)).setControllerAdvice(new GlobalExceptionHandler()).build();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(5L,null,List.of()));
        http.perform(get("/crm/customers").param("q","甲企业")).andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(0));
        http.perform(get("/crm/customers/"+customer)).andExpect(status().isForbidden());
        http.perform(get("/crm/attachments/"+uploaded.get("id"))).andExpect(status().isForbidden());
        http.perform(get("/crm/grants")).andExpect(status().isForbidden());
    }
    @Test void editingABusinessDoesNotDeleteTaskLinksTheEditorCannotRead(){
        long customer=customer(2,"甲企业");db.update("INSERT INTO tasks(id,name,status,assignee_id,dispatcher_id) VALUES(100,'私有任务','IN_PROGRESS',2,2)");
        var original=business(2,List.of(customer),List.of(3L));original.put("task_ids",List.of(100L));long business=business(2,original);
        grant("BUSINESS",business,3,"EDIT");assertTrue(((List<?>)crm.business(3,business).get("tasks")).isEmpty());
        var edit=business(2,List.of(),List.of(3L));edit.put("revision",0);edit.put("task_ids",List.of());tx.execute(s->crm.saveBusiness(3,business,edit));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_business_tasks WHERE business_id=? AND task_id=100",Integer.class,business));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_business_customers WHERE business_id=? AND customer_id=?",Integer.class,business,customer));
    }
    @Test void revokedContractPermissionAndDepartedAccountsCannotReadPrivateAttachments()throws Exception{
        long contract=contract();long attachment=((Number)files.upload(1,contract,new MockMultipartFile("file","private.pdf","application/pdf","%PDF-test".getBytes())).get("id")).longValue();
        grant("CONTRACT",contract,3,"READ");
        assertEquals(attachment,((Number)files.info(3,attachment).get("id")).longValue());
        long permission=db.queryForObject("SELECT id FROM crm_grants WHERE user_id=3 AND permission='READ'",Long.class);crm.revoke(1,permission);assertThrows(BusinessException.class,()->files.info(3,attachment));
        grant("CONTRACT",contract,3,"READ");db.update("UPDATE users SET deleted=1 WHERE id=3");assertThrows(BusinessException.class,()->files.info(3,attachment));
    }
    @Test void privateFileIsRemovedWhenDatabaseTransactionRollsBack()throws Exception{
        long contract=contract();tx.executeWithoutResult(s->{try{files.upload(1,contract,new MockMultipartFile("file","rollback.pdf","application/pdf","%PDF-test".getBytes()));s.setRollbackOnly();}catch(java.io.IOException error){throw new RuntimeException(error);}});
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_attachments",Integer.class));try(var paths=Files.list(temporary)){assertEquals(0,paths.count());}
    }
    @Test void employeeEditsUseRevisionChecksAndNeverSilentlyOverwriteAnotherEditor(){
        grant("EMPLOYEE",2,3,"EDIT");tx.executeWithoutResult(s->crm.saveEmployee(3,2,Map.of("duties","初始职责")));
        tx.executeWithoutResult(s->crm.saveEmployee(3,2,Map.of("duties","新职责","revision",0)));
        assertThrows(BusinessException.class,()->tx.executeWithoutResult(s->crm.saveEmployee(3,2,Map.of("duties","陈旧职责","revision",0))));
        assertEquals("新职责",db.queryForObject("SELECT duties FROM crm_employee_profiles WHERE user_id=2",String.class));
    }
    @Test void verifiedEmploymentDatesAndAgreementTermsAreStoredIndependently() {
        grant("EMPLOYEE", 2, 3, "EDIT");
        grant("EMPLOYEE", 2, 1, "CONTRACT_EDIT");
        tx.executeWithoutResult(status -> crm.saveEmployee(3, 2, Map.of(
                "hired_on", "2026-01-03", "left_on", "2026-11-20", "duties", "当前职责")));
        assertThrows(BusinessException.class, () -> tx.executeWithoutResult(status -> crm.saveEmployee(
                3, 2, Map.of("revision", 0, "left_on", "2026-01-02"))));
        long id = tx.execute(status -> ((Number) crm.contract(1, null, Map.of(
                "employee_id", 2, "name", "劳务协议", "signed_on", "2026-01-01",
                "starts_on", "2026-01-02", "duties", "原约定劳务")).get("id")).longValue());
        tx.executeWithoutResult(status -> crm.saveEmployee(3, 2, Map.of("revision", 0, "duties", "变更后职责")));
        var profile = (Map<?,?>) ((List<?>) crm.employeeDetail(3, 2).get("profile")).get(0);
        assertEquals("2026-01-03", profile.get("hired_on").toString());
        var contract = crm.contractDetail(4, id);
        assertEquals("劳务协议", contract.get("name"));
        assertEquals("2026-01-01", contract.get("signed_on").toString());
        assertEquals("2026-01-02", contract.get("starts_on").toString());
        assertNull(contract.get("ends_on"));
        assertEquals("原约定劳务", contract.get("duties"));
        assertThrows(BusinessException.class, () -> crm.contractDetail(2, id));
    }

    @Test void partiesAndCompensationAreScopedToContractDetailAndSurviveLegacyEdits() {
        long id=contract();
        var parties=Map.<String,Object>of("party_a_name","示例公司","party_a_representative","示例负责人",
                "party_b_name","签约姓名","party_b_gender","女","party_b_id_number","TEST-IDENTITY",
                "party_b_contact","TEST-CONTACT","party_b_address","测试街道一号","compensation","按周结算");
        var form=new LinkedHashMap<String,Object>(parties);
        form.putAll(Map.of("employee_id",2,"name","劳务协议","revision",0));
        tx.execute(status->crm.contract(1,id,form));
        tx.execute(status->crm.contract(4,id,Map.of("employee_id",2,"name","劳务协议校对","revision",1)));

        var detail=crm.contractDetail(4,id);
        parties.forEach((key,value)->assertEquals(value,detail.get(key),key));
        assertThrows(BusinessException.class,()->crm.contractDetail(2,id));
        assertThrows(BusinessException.class,()->tx.execute(status->crm.contract(1,id,form)));
        var summary=crm.contracts(4).get(0);
        assertTrue(Collections.disjoint(summary.keySet(),parties.keySet()));
        var personContracts=(List<?>)crm.employeeDetail(4,2).get("contracts");
        assertTrue(Collections.disjoint(((Map<?,?>)personContracts.get(0)).keySet(),parties.keySet()));
        assertEquals("员工甲",summary.get("employee_name"));
    }
    @Test void employeeServiceHistoryIsLimitedToRecorderAndCustomerScope(){
        long customer=customer(2,"甲企业"),business=business(2,business(2,List.of(customer),List.of(3L)));
        tx.execute(s->crm.addCustomerRecord(2,customer,"services",Map.of("name","服务交付","occurred_on","2026-12-01","status","COMPLETED","quantity",1)));
        assertTrue(((List<?>)crm.employeeDetail(3,2).get("services")).isEmpty());
        assertTrue(((List<?>)crm.employeeDetail(2,3).get("services")).isEmpty());
        grant("CUSTOMER",customer,3,"READ");
        assertEquals(1,((List<?>)crm.employeeDetail(3,2).get("services")).size());assertTrue(((List<?>)crm.employeeDetail(5,2).get("services")).isEmpty());
    }
    @Test void archivedParticipantsKeepTheirAuthorizedBusinessHistoryWithoutBecomingAssignable(){
        long customer=customer(2,"甲企业");business(2,business(2,List.of(customer),List.of(3L)));db.update("UPDATE users SET deleted=1 WHERE id=3");
        assertEquals(1,((List<?>)crm.employeeDetail(2,3).get("businesses")).size());assertTrue(access.people(2).stream().noneMatch(p->((Number)p.get("id")).longValue()==3));
        assertThrows(BusinessException.class,()->crm.employeeDetail(5,3));
    }
}

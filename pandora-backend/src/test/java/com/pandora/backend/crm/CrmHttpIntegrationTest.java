package com.pandora.backend.crm;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.http.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Actual embedded HTTP server, authentication filters, service proxies and additive migration. */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "spring.datasource.url=jdbc:h2:mem:crm-http;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.sql.init.mode=always","spring.sql.init.schema-locations=classpath:db/h2_schema.sql",
    "pandora.api-key.mode=off","pandora.permission.auto-init=false","pandora.crm.private-dir=target/crm-http-private",
    "logging.file.name=target/crm-http.log","spring.h2.console.enabled=false"
})
class CrmHttpIntegrationTest {
    @Autowired CrmService service;
    @Autowired TestRestTemplate http;@Autowired JdbcTemplate db;@Autowired BCryptPasswordEncoder encoder;
    @SuppressWarnings("unchecked") Map<String,Object> call(String token,HttpMethod method,String path,Map<String,Object> body,int status){
        HttpHeaders headers=new HttpHeaders();headers.setContentType(MediaType.APPLICATION_JSON);if(token!=null)headers.setBearerAuth(token);
        var response=http.exchange(path,method,new HttpEntity<>(body,headers),Map.class);
        assertEquals(status,response.getStatusCode().value(),path+" "+response.getBody());return response.getBody();
    }
    @SuppressWarnings("unchecked") Map<String,Object> data(Map<String,Object> response){return (Map<String,Object>)response.get("data");}
    long id(Map<String,Object> response){var row=data(response);return ((Number)(row.containsKey("id")?row.get("id"):row.get("ID"))).longValue();}
    String login(String name,String client){return data(call(null,HttpMethod.POST,"/auth/login",Map.of("username",name,"employeeNo",name,"password","CrmHttp123!","clientType",client),200)).get("token").toString();}
    @Test void completeAuthenticatedWorkflowNeverExposesPrivateDataByDefault(){
        String hash=encoder.encode("CrmHttp123!");
        db.update("INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES(900001,'crm-http-admin','验证管理员',?,'ADMIN','APPROVED'),(900002,'crm-http-owner','验证负责人',?,'EMPLOYEE','APPROVED'),(900003,'crm-http-guest','验证参与人',?,'EMPLOYEE','APPROVED')",hash,hash,hash);
        String admin=login("crm-http-admin","WEB"),owner=login("crm-http-owner","APP"),guest=login("crm-http-guest","APP");
        long membershipOption=id(call(admin,HttpMethod.POST,"/crm/membership-options/memberships",Map.of("system_name","服务会员","name","年度资格"),200));
        long entitlementOption=id(call(admin,HttpMethod.POST,"/crm/membership-options/entitlements",Map.of("membership_option_id",membershipOption,"name","预约服务"),200));
        call(owner,HttpMethod.POST,"/crm/membership-options/memberships",Map.of("system_name","越权","name","越权"),403);
        assertNotNull(data(call(owner,HttpMethod.GET,"/crm/membership-options",null,200)).get("memberships"));
        call(owner,HttpMethod.POST,"/crm/customers",Map.of("name","原子建档失败","kind","PERSON","membership_selections",List.of(Map.of("option_id",membershipOption,"entitlements",List.of(Map.of("option_id",999999))))),400);
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_customers WHERE name='原子建档失败'",Integer.class));
        long choiceCustomer=id(call(owner,HttpMethod.POST,"/crm/customers",Map.of("name","选择式建档","kind","PERSON","membership_selections",List.of(Map.of("option_id",membershipOption,"entitlements",List.of(Map.of("option_id",entitlementOption))))),200));
        call(guest,HttpMethod.PUT,"/crm/customers/"+choiceCustomer+"/membership-selections",Map.of("membership_selections",List.of()),403);
        assertTrue(org.springframework.aop.support.AopUtils.isAopProxy(service), "Exercise the real transactional service proxy");
        var adminMeta=data(call(admin,HttpMethod.GET,"/crm/meta",null,200));
        assertEquals(true,adminMeta.get("can_grant"));assertEquals(false,adminMeta.get("can_create"));
        var ownerMeta=data(call(owner,HttpMethod.GET,"/crm/meta",null,200));
        assertEquals(true,ownerMeta.get("can_create"));assertEquals(false,ownerMeta.get("can_grant"));
        assertNotNull(ownerMeta.get("people"));
        var directory=data(call(owner,HttpMethod.GET,"/crm/employees?q=crm-http-owner&role=EMPLOYEE",null,200));
        assertEquals(1,((Number)directory.get("matched")).intValue());
        assertTrue(((Number)directory.get("total")).intValue()>=2);
        long customer=id(call(owner,HttpMethod.POST,"/crm/customers",Map.of("name","隔离验证客户","kind","ENTERPRISE","phone","13800001111"),200));
        assertEquals(0,((List<?>)call(admin,HttpMethod.GET,"/crm/customers",null,200).get("data")).size());
        call(guest,HttpMethod.GET,"/crm/customers/"+customer,null,403);
        long business=id(call(owner,HttpMethod.POST,"/crm/businesses",Map.of("name","隔离参访","kind","商业参访","status","IN_PROGRESS","customer_ids",List.of(customer),"participant_ids",List.of(900003)),200));
        db.update("UPDATE users SET role='FOUNDER' WHERE id=900002");
        long draftBusiness=id(call(owner,HttpMethod.POST,"/crm/businesses",Map.of("name","创建时带任务","kind","商业参访","status","PLANNED","new_tasks",List.of(Map.of("name","同时创建","content","活动准备","assigneeIds",List.of(900002)))),200));
        assertEquals(1,((List<?>)data(call(owner,HttpMethod.GET,"/crm/businesses/"+draftBusiness,null,200)).get("tasks")).size());
        long linkedTask=id(call(owner,HttpMethod.POST,"/task",Map.of("name","业务接待准备","content","核对场地与参访安排","assigneeIds",List.of(900002),"businessIds",List.of(business)),200));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_business_tasks WHERE task_id=? AND business_id=?",Integer.class,linkedTask,business));
        assertEquals(1,((List<?>)call(owner,HttpMethod.GET,"/crm/tasks/"+linkedTask+"/businesses",null,200).get("data")).size());
        call(guest,HttpMethod.POST,"/task",Map.of("name","无编辑权关联","content","不得以参与身份改业务关系","assigneeIds",List.of(900003),"businessIds",List.of(business)),403);
        var visible=data(call(guest,HttpMethod.GET,"/crm/customers/"+customer,null,200));assertFalse(visible.containsKey("phone"));assertFalse(visible.containsKey("PHONE"));
        call(guest,HttpMethod.PUT,"/crm/customers/"+customer,Map.of("name","越权更新","kind","ENTERPRISE","revision",0),403);
        call(owner,HttpMethod.POST,"/crm/customers/"+customer+"/memberships",Map.of("name","演出资格","system_name","演出年卡","starts_on","2026-01-01","ends_on","2026-12-31"),200);
        call(owner,HttpMethod.POST,"/crm/customers/"+customer+"/services",Map.of("name","参访接待","business_id",business,"occurred_on","2026-12-01","status","COMPLETED","quantity",1),200);
        assertEquals(1,((List<?>)data(call(guest,HttpMethod.GET,"/crm/employees/900002",null,200)).get("services")).size());
        call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","EMPLOYEE","resource_id",900002,"user_id",900001,"permission","CONTRACT_EDIT"),200);
        long contract=id(call(admin,HttpMethod.POST,"/crm/contracts",Map.of("employee_id",900002,"name","隔离劳动合同","starts_on","2026-01-01","ends_on","2027-01-01"),200));
        assertEquals(false,data(call(owner,HttpMethod.GET,"/crm/contracts/"+contract,null,200)).get("can_edit"));
        call(guest,HttpMethod.GET,"/crm/contracts/"+contract,null,403);
        assertEquals(1,((List<?>)call(admin,HttpMethod.GET,"/crm/contracts",null,200).get("data")).size());
        assertEquals(hash,db.queryForObject("SELECT password_hash FROM users WHERE id=900002",String.class));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=1",Integer.class));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM notifications WHERE target_user_id IN(900001,900002,900003)",Integer.class));
    }
}

package com.pandora.backend.crm;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.http.*;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.util.LinkedMultiValueMap;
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
    @Test void contractExpiryFlowsThroughAuthenticatedWebAppAndInboxWithoutExtraReadGrants(){
        String hash=encoder.encode("CrmHttp123!");
        db.update("""
                INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES
                (910081,'expiry-admin','临期管理员',?,'ADMIN','APPROVED'),
                (910082,'expiry-founder','临期创始人',?,'FOUNDER','APPROVED'),
                (910083,'expiry-employee','临期员工',?,'EMPLOYEE','APPROVED'),
                (910084,'expiry-reader','合同读者',?,'EMPLOYEE','APPROVED')
                """,hash,hash,hash,hash);
        String admin=login("expiry-admin","WEB"),founder=login("expiry-founder","APP"),employee=login("expiry-employee","APP"),reader=login("expiry-reader","APP");
        call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","EMPLOYEE","resource_id",910083,"user_id",910081,"permission","CONTRACT_EDIT"),200);
        var end=java.time.LocalDate.now(ContractExpiry.ZONE).plusDays(12);
        long contract=id(call(admin,HttpMethod.POST,"/crm/contracts",Map.of("employee_id",910083,"name","双端合同验证","ends_on",end.toString()),200));
        call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","CONTRACT","resource_id",contract,"user_id",910084,"permission","READ"),200);
        assertEquals("EXPIRING",data(call(founder,HttpMethod.GET,"/crm/contracts/"+contract,null,200)).get("expiry_state"));
        var headers=new HttpHeaders();headers.setBearerAuth(admin);
        assertTrue(http.exchange("/crm/contracts",HttpMethod.GET,new HttpEntity<>(headers),Map.class).getHeaders().getCacheControl().contains("no-store"));
        call(employee,HttpMethod.GET,"/crm/contracts/"+contract,null,403);
        var notices=((List<Map<String,Object>>)call(employee,HttpMethod.GET,"/notification/list",null,200).get("data")).stream().map(r->{Map<String,Object> normalized=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);normalized.putAll(r);return normalized;}).toList();
        var notice=notices.stream().filter(r->"CONTRACT_EXPIRING".equals(r.getOrDefault("type",r.get("TYPE")))&&r.getOrDefault("contract_id",r.get("CONTRACT_ID")) instanceof Number contractId && contractId.longValue()==contract).findFirst().orElseThrow();
        assertEquals(end.toString(),notice.get("contract_due_on"));assertFalse(notice.containsKey("compensation"));
        assertTrue(((List<Map<String,Object>>)call(reader,HttpMethod.GET,"/notification/list",null,200).get("data")).stream().noneMatch(r->"CONTRACT_EXPIRING".equals(r.getOrDefault("type",r.get("TYPE")))));
        call(employee,HttpMethod.PUT,"/notification/preferences",Map.of("CONTRACT_EXPIRING",false),200);
        assertEquals(false,data(call(employee,HttpMethod.GET,"/notification/preferences",null,200)).get("CONTRACT_EXPIRING"));
        call(employee,HttpMethod.PUT,"/notification/"+notice.get("id")+"/read",Map.of(),200);
        call(founder,HttpMethod.PUT,"/crm/contracts/"+contract,Map.of("employee_id",910083,"name","创始人已延期","ends_on",end.plusMonths(3).toString(),"revision",0),200);
        assertEquals("ACTIVE",data(call(admin,HttpMethod.GET,"/crm/contracts/"+contract,null,200)).get("expiry_state"));
        assertTrue(((List<Map<String,Object>>)call(employee,HttpMethod.GET,"/notification/list",null,200).get("data")).stream().noneMatch(r->r.getOrDefault("contract_id",r.get("CONTRACT_ID")) instanceof Number contractId && contractId.longValue()==contract));
        call(admin,HttpMethod.PUT,"/crm/contracts/"+contract,Map.of("employee_id",910083,"name","过时覆盖","revision",0),409);
        var saved=data(call(founder,HttpMethod.GET,"/crm/contracts/"+contract,null,200));
        assertEquals("创始人已延期",saved.getOrDefault("name",saved.get("NAME")));
    }
    @Autowired CrmService service;
    @Autowired TestRestTemplate http;@Autowired JdbcTemplate db;@Autowired BCryptPasswordEncoder encoder;
    @SuppressWarnings("unchecked") Map<String,Object> call(String token,HttpMethod method,String path,Map<String,Object> body,int status){
        HttpHeaders headers=new HttpHeaders();headers.setContentType(MediaType.APPLICATION_JSON);if(token!=null)headers.setBearerAuth(token);
        var response=http.exchange(path,method,new HttpEntity<>(body,headers),Map.class);
        assertEquals(status,response.getStatusCode().value(),path+" "+response.getBody());return response.getBody();
    }
    @SuppressWarnings("unchecked") Map<String,Object> data(Map<String,Object> response){return (Map<String,Object>)response.get("data");}
    long id(Map<String,Object> response){var row=data(response);return ((Number)(row.containsKey("id")?row.get("id"):row.get("ID"))).longValue();}
    Object ownerName(Map<String,Object> detail) {
        return detail.getOrDefault("owner_name",detail.get("OWNER_NAME"));
    }
    @Test void onboardingArchivesPrivateContractAndRollsBackAnInvalidUpload() {
        String hash = encoder.encode("CrmHttp123!");
        db.update("""
                INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES
                  (900071,'crm-onboard-admin','录入管理员',?,'ADMIN','APPROVED'),
                  (900072,'crm-onboard-other','非录入员工',?,'EMPLOYEE','APPROVED')
                """, hash, hash);
        String admin = login("crm-onboard-admin", "WEB");
        String other = login("crm-onboard-other","APP");
        var account = Map.of("realName", "样例员工", "role", "FOUNDER", "password", "Test123456",
                "email", "crm-onboarding@example.test", "phone", "13800001234",
                "idCard", "110101199001010015", "birthday", "1990-01-01");
        var agreement = Map.of("name", "劳务协议", "signed_on", "2026-12-10",
                "starts_on", "2026-12-12", "ends_on", "2027-12-11", "compensation", "人民币 5000 元/月",
                "employee_id", 900072, "party_b_name", "误填姓名");
        byte[] original = "%PDF-1.7\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        assertEquals(HttpStatus.FORBIDDEN, onboard(other, account, agreement, original).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, onboard(admin, account, agreement, new byte[]{1, 2, 3}).getStatusCode());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM users WHERE email=?", Integer.class, account.get("email")));
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM crm_contracts WHERE compensation=?",
                Integer.class, agreement.get("compensation")));

        var result = onboard(admin, account, agreement, original);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        var created = data(result.getBody());
        long employee = ((Number) created.get("id")).longValue();
        long contract = ((Number) created.get("contractId")).longValue();
        var saved = new TreeMap<String, Object>(String.CASE_INSENSITIVE_ORDER);
        saved.putAll(data(call(admin, HttpMethod.GET, "/crm/contracts/" + contract, null, 200)));
        assertEquals(employee, ((Number) saved.get("employee_id")).longValue());
        assertEquals(account.get("realName"), saved.get("party_b_name"));
        assertEquals(account.get("idCard"), saved.get("party_b_id_number"));
        assertEquals(agreement.get("compensation"), saved.get("compensation"));
        assertEquals("2026-12-10", saved.get("signed_on"));
        assertEquals("2026-12-12", saved.get("starts_on"));
        var attachment = (Map<?, ?>) ((List<?>) saved.get("attachments")).get(0);
        String url = "/crm/attachments/" + (attachment.containsKey("id") ? attachment.get("id") : attachment.get("ID"));
        call(other, HttpMethod.GET, url, null, 403);
        var headers = new HttpHeaders();
        headers.setBearerAuth(admin);
        var archive = http.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), byte[].class);
        assertEquals(MediaType.APPLICATION_PDF, archive.getHeaders().getContentType());
        assertTrue(archive.getHeaders().getCacheControl().contains("no-store"));
        assertArrayEquals(original, archive.getBody());
    }

    @SuppressWarnings("rawtypes")
    private ResponseEntity<Map> onboard(String token, Map<String, ?> account, Map<String, ?> agreement, byte[] bytes) {
        var parts = new LinkedMultiValueMap<String, Object>();
        var json = new HttpHeaders();
        json.setContentType(MediaType.APPLICATION_JSON);
        parts.add("account", new HttpEntity<>(account, json));
        parts.add("contract", new HttpEntity<>(agreement, json));
        parts.add("file", new ByteArrayResource(bytes) {
            @Override public String getFilename() { return "agreement.pdf"; }
        });
        var headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        return http.postForEntity("/user/create-with-contract", new HttpEntity<>(parts, headers), Map.class);
    }
    @Test void administratorEditsDepartedEmployeeContractWithoutEmployeeProfileAccess() {
        String hash=encoder.encode("CrmHttp123!");
        db.update("""
                INSERT INTO users(id,username,real_name,password_hash,role,approval_status,deleted) VALUES
                  (900031,'crm-archive-admin','验证管理员',?,'ADMIN','APPROVED',0),
                  (900032,'crm-archived','已离职人员',?,'EMPLOYEE','APPROVED',1),
                  (900033,'crm-archive-other','其他员工',?,'EMPLOYEE','APPROVED',0)
                """,hash,hash,hash);
        db.update("INSERT INTO crm_employee_profiles(user_id,hired_on,left_on,duties) VALUES(900032,'2022-01-01','2026-12-01','授权范围内职责')");
        db.update("INSERT INTO crm_contracts(id,employee_id,name,party_b_id_number) VALUES(900031,900032,'留存合同','TEST-ID')");
        String admin=login("crm-archive-admin","WEB"),other=login("crm-archive-other","APP");
        assertFalse(((List<?>)call(admin,HttpMethod.GET,"/user/archived",null,200).get("data")).isEmpty());
        var archive=data(call(admin,HttpMethod.GET,"/crm/employees/900032",null,200));
        assertFalse((Boolean)archive.get("can_read_profile"));
        assertEquals(List.of(),archive.get("profile"));
        assertEquals(1,((List<?>)archive.get("contracts")).size());
        assertTrue(archive.get("archived_employment") instanceof Map<?,?>);
        assertEquals(true,data(call(admin,HttpMethod.GET,"/crm/contracts/900031",null,200)).get("can_edit"));
        call(admin,HttpMethod.PUT,"/crm/contracts/900031",
                Map.of("employee_id",900032,"name","更新留存合同","revision",0),200);
        call(other,HttpMethod.GET,"/crm/employees/900032",null,403);
    }
    String login(String name,String client){return data(call(null,HttpMethod.POST,"/auth/login",Map.of("username",name,"employeeNo",name,"password","CrmHttp123!","clientType",client),200)).get("token").toString();}
    @Test void orderExportIsDisabledForWebAndRetainsAppScope() throws Exception {
        String hash=encoder.encode("CrmHttp123!");
        db.update("""
                INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES
                  (900041,'crm-export-admin','导出授权员',?,'ADMIN','APPROVED'),
                  (900042,'crm-export-owner','导出负责人',?,'EMPLOYEE','APPROVED'),
                  (900043,'crm-export-other','另一负责人',?,'EMPLOYEE','APPROVED'),
                  (900044,'crm-export-founder','档案创始人',?,'FOUNDER','APPROVED')
                """,hash,hash,hash,hash);
        String admin=login("crm-export-admin","WEB"),owner=login("crm-export-owner","APP"),
                other=login("crm-export-other","APP"),founder=login("crm-export-founder","APP");
        long visible=id(call(admin,HttpMethod.POST,"/crm/customers",Map.of("owner_id",900042,"name","商城客户 & 示例","kind","ENTERPRISE",
                "phone","13800001112","address","客户档案地址"),200));
        long noOrderGrant=id(call(admin,HttpMethod.POST,"/crm/customers",Map.of("owner_id",900042,"name","只有客户权限","kind","ENTERPRISE"),200));
        long noCustomerAccess=id(call(admin,HttpMethod.POST,"/crm/customers",Map.of("owner_id",900043,"name","只有订单授权","kind","ENTERPRISE"),200));
        long noContactGrant=id(call(admin,HttpMethod.POST,"/crm/customers",Map.of("owner_id",900043,"name","客户资料但无联系方式权限",
                "kind","ENTERPRISE","phone","13900001113","address","private-address"),200));
        long personal=id(call(admin,HttpMethod.POST,"/crm/customers",Map.of("owner_id",900042,"name","个人商城客户","kind","PERSON"),200));
        db.update("""
                INSERT INTO crm_memberships(customer_id,system_name,name,ends_on,notes)
                  VALUES (?,'演出服务','年度会员','2027-11-30','优先预约')
                """,visible);
        db.update("""
                INSERT INTO crm_orders(customer_id,source,external_id,order_amount,paid_amount,status,synced_at)
                  VALUES (?,'shop','00000000000000000057',88.50,80.25,'已支付',CURRENT_TIMESTAMP),
                         (?,'shop','owned-without-grant',7,7,'已支付',CURRENT_TIMESTAMP),
                         (?,'shop','excluded-no-customer-access',8,8,'已支付',CURRENT_TIMESTAMP),
                         (?,'shop','personal-order',29.90,29.90,'已支付',CURRENT_TIMESTAMP)
                """,visible,noOrderGrant,noCustomerAccess,personal);
        db.update("UPDATE crm_orders SET recipient='家属',recipient_phone='0012345',recipient_address='实际收件地址' WHERE customer_id=?",visible);
        for (long customer : List.of(visible,noCustomerAccess,personal))
            call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","CUSTOMER","resource_id",customer,
                    "user_id",900042,"permission","ORDER"),200);
        for (String permission : List.of("READ","ORDER"))
            call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","CUSTOMER","resource_id",noContactGrant,
                    "user_id",900042,"permission",permission),200);
        var file=orderExport(owner,"?kind=ENTERPRISE&owner=900042");
        assertEquals("2",file.getHeaders().getFirst("X-Export-Row-Count"));
        assertEquals("2",file.getHeaders().getFirst("X-Export-Customer-Count"));
        assertEquals("2",file.getHeaders().getFirst("X-Export-Order-Count"));
        var allCustomers=orderExport(owner,"");
        assertEquals("3",allCustomers.getHeaders().getFirst("X-Export-Customer-Count"));
        assertEquals("3",allCustomers.getHeaders().getFirst("X-Export-Order-Count"));
        assertEquals("3",allCustomers.getHeaders().getFirst("X-Export-Row-Count"));
        assertTrue(file.getHeaders().getCacheControl().contains("no-store"));
        assertEquals(CrmOrderWorkbook.CONTENT_TYPE,file.getHeaders().getContentType().toString());
        String sheet=workbookPart(file.getBody(),"xl/worksheets/sheet1.xml");
        assertTrue(sheet.contains("商城客户 &amp; 示例"));
        assertFalse(sheet.contains("2027-11-30"));
        assertFalse(sheet.contains("演出服务·年度会员：优先预约"));
        assertFalse(sheet.contains("13800001112"));
        assertFalse(sheet.contains("客户档案地址"));
        assertTrue(sheet.contains("实际收件地址"));
        assertTrue(sheet.contains("0012345"));
        assertTrue(sheet.contains("家属"));
        assertTrue(sheet.contains("客户 &amp; 示例"));
        assertTrue(sheet.contains("只有客户权限"));
        assertFalse(sheet.contains("客户资料但无联系方式权限"));
        String allCustomerSheet=workbookPart(allCustomers.getBody(),"xl/worksheets/sheet1.xml");
        assertFalse(allCustomerSheet.contains("r=\"I2\""));
        assertTrue(allCustomerSheet.contains("r=\"T2\""));
        assertTrue(allCustomerSheet.contains("个人商城客户"));
        assertFalse(allCustomerSheet.contains("客户资料但无联系方式权限"));
        assertFalse(allCustomerSheet.contains("13900001113"));
        assertFalse(allCustomerSheet.contains("private-address"));
        assertFalse(allCustomerSheet.contains("只有订单授权"));
        var founderExport=orderExport(founder,"");
        call(admin,HttpMethod.GET,"/crm/orders/export",null,403);
        String founderSheet=workbookPart(founderExport.getBody(),"xl/worksheets/sheet1.xml");
        assertTrue(founderSheet.contains("只有订单授权"));
        assertTrue(founderSheet.contains("excluded-no-customer-access"));
        assertTrue(founderSheet.contains("实际收件地址"));
        assertTrue(sheet.contains("owned-without-grant"));
        assertTrue(founderSheet.contains("客户资料但无联系方式权限"));
        assertFalse(founderSheet.contains("13800001112"));
        var employeeResponsible=orderExport(owner,"?owner=900043");
        assertEquals("0",employeeResponsible.getHeaders().getFirst("X-Export-Customer-Count"));
        var founderResponsible=orderExport(founder,"?owner=900043");
        String founderResponsibleSheet=workbookPart(founderResponsible.getBody(),"xl/worksheets/sheet1.xml");
        assertTrue(founderResponsibleSheet.contains("只有订单授权"));
        assertTrue(founderResponsibleSheet.contains("客户资料但无联系方式权限"));
        assertTrue(sheet.contains("00000000000000000057"));
        assertTrue(sheet.contains("88.50"));
        assertTrue(sheet.contains("80.25"));
        assertTrue(sheet.contains("r=\"J"));
        assertTrue(sheet.contains("r=\"K"));
        assertTrue(sheet.contains("r=\"T3\""));
        assertFalse(sheet.contains("excluded"));
        assertFalse(sheet.contains("r=\"S2\""));
        var personalExport=orderExport(owner,"?kind=PERSON");
        assertEquals("1",personalExport.getHeaders().getFirst("X-Export-Row-Count"));
        assertTrue(workbookPart(personalExport.getBody(),"xl/sharedStrings.xml").contains("支付状态"));
        String personalSheet=workbookPart(personalExport.getBody(),"xl/worksheets/sheet1.xml");
        assertTrue(personalSheet.contains("个人商城客户"));
        assertFalse(personalSheet.contains("r=\"I2\""));
        assertTrue(personalSheet.contains("r=\"T2\""));
    }

    @Test void mallLinkIsExplicitAndWorkbookIncludesEachAuthorizedProfile() throws Exception {
        String hash=encoder.encode("CrmHttp123!");
        db.update("""
                INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES
                  (900081,'mall-admin','商城授权员',?,'ADMIN','APPROVED'),
                  (900082,'mall-owner','商城负责人',?,'EMPLOYEE','APPROVED'),
                  (900083,'mall-other','其他员工',?,'EMPLOYEE','APPROVED'),
                  (900084,'mall-founder','商城创始人',?,'FOUNDER','APPROVED')
                """,hash,hash,hash,hash);
        String admin=login("mall-admin","WEB"),owner=login("mall-owner","APP"),
                other=login("mall-other","APP"),founder=login("mall-founder","APP");
        String intake="/crm/mall-members";
        var order=new LinkedHashMap<String,Object>();
        order.put("external_id","00000000000000000081");
        order.put("recipient","家属李女士");
        order.put("recipient_phone","0018880001234");
        order.put("recipient_address","收件地址");
        order.put("transaction_no","000007");
        order.put("carrier","快递公司甲");
        order.put("tracking_no","001298");
        order.put("product_info","茶叶 & 茶具");
        order.put("order_amount",88.50);
        order.put("paid_amount",0);
        order.put("ordered_at","2026-12-01T09:15:00");
        order.put("status","已发货");
        order.put("payment_status","已结清");
        var snapshot=new LinkedHashMap<String,Object>();
        snapshot.put("source","mall-test");
        snapshot.put("member_no","00081");
        snapshot.put("owner_id",900082);
        snapshot.put("nickname","MOMO");
        snapshot.put("real_name","张悦");
        snapshot.put("notes","预约周末");
        snapshot.put("saved_amount",0);
        snapshot.put("ends_on","2027-08-01");
        snapshot.put("activity_count",3);
        snapshot.put("missed_count",0);
        snapshot.put("banquet_used",false);
        snapshot.put("orders",List.of(order,Map.of("external_id","000082","paid_amount",12.34)));
        call(owner,HttpMethod.PUT,intake,snapshot,403);
        long member=id(call(founder,HttpMethod.PUT,intake,snapshot,200));
        call(founder,HttpMethod.PUT,intake,snapshot,409);
        var duplicate=new LinkedHashMap<>(snapshot);
        duplicate.put("member_no","00083");
        call(founder,HttpMethod.PUT,intake,duplicate,409);
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_mall_members WHERE member_no='00083'",Integer.class));
        long second=id(call(founder,HttpMethod.PUT,intake,Map.of("source","mall-test","member_no","00082",
                "owner_id",900082,"nickname","小月","notes","张悦"),200));
        assertEquals("0",orderExport(owner,"").getHeaders().getFirst("X-Export-Mall-Only-Count"));
        var membersOnly=orderExport(founder,"?owner=900082");
        assertEquals("2",membersOnly.getHeaders().getFirst("X-Export-Mall-Only-Count"));
        assertEquals("0",membersOnly.getHeaders().getFirst("X-Export-Customer-Count"));
        assertEquals("2",membersOnly.getHeaders().getFirst("X-Export-Order-Count"));
        assertTrue(workbookPart(membersOnly.getBody(),"xl/worksheets/sheet1.xml").contains("家属李女士"));
        assertFalse(call(admin,HttpMethod.GET,"/crm/grant-targets?resource_type=MALL_MEMBER",null,200).toString().contains("MOMO"));
        for (String action:List.of("ORDER","CONTACT")) {
            call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","MALL_MEMBER","resource_id",member,
                    "user_id",900082,"permission",action),200);
            String xml=workbookPart(orderExport(owner,"").getBody(),"xl/worksheets/sheet1.xml");
            assertFalse(xml.contains("00000000000000000081"));
            assertFalse(xml.contains("家属李女士"));
        }
        long customerOnly=id(call(admin,HttpMethod.POST,"/crm/customers",Map.of("owner_id",900082,"name","刘青","kind","PERSON"),200));
        long customer=id(call(admin,HttpMethod.POST,"/crm/customers",Map.of("owner_id",900082,"name","张悦","kind","PERSON","notes","老客户"),200));
        String path="/crm/customers/"+customer;
        assertEquals(Map.of(),data(call(owner,HttpMethod.GET,path,null,200)).get("mall_member"));
        call(other,HttpMethod.GET,path+"/mall-candidates?q=MOMO",null,403);
        var matches=(List<?>)call(owner,HttpMethod.GET,path+"/mall-candidates?q=张悦",null,200).get("data");
        assertEquals(2,matches.size());
        assertTrue(matches.toString().contains("00081") && matches.toString().contains("00082"));
        String link=path+"/mall-member";
        var payload=Map.<String,Object>of("revision",0,"member_id",member,"member_revision",0);
        call(other,HttpMethod.PUT,link,payload,403);
        call(owner,HttpMethod.PUT,link,Map.of("revision",0,"member_id",member,"member_revision",1),409);
        call(owner,HttpMethod.PUT,link,payload,200);
        call(owner,HttpMethod.PUT,link,Map.of("revision",1,"member_id",second,"member_revision",0),409);
        call(owner,HttpMethod.PUT,"/crm/customers/"+customerOnly+"/mall-member",payload,409);
        var detail=data(call(owner,HttpMethod.GET,path,null,200));
        assertTrue(detail.get("mall_member").toString().contains("MOMO"));
        assertEquals(List.of(),detail.get("orders"));
        assertEquals("2",orderExport(owner,"").getHeaders().getFirst("X-Export-Order-Count"));
        assertEquals("0",orderExport(owner,"").getHeaders().getFirst("X-Export-Mall-Only-Count"));
        call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","CUSTOMER","resource_id",customer,
                "user_id",900082,"permission","ORDER"),200);
        assertEquals(2,((List<?>)data(call(owner,HttpMethod.GET,path,null,200)).get("orders")).size());
        var result=orderExport(founder,"?owner=900082");
        var headers=result.getHeaders();
        for(String state:List.of("Linked","Mall-Only","Customer-Only"))
            assertEquals("1",headers.getFirst("X-Export-"+state+"-Count"));
        assertEquals("3",headers.getFirst("X-Export-Person-Count"));
        assertEquals("2",headers.getFirst("X-Export-Order-Count"));
        assertEquals("4",headers.getFirst("X-Export-Row-Count"));
        String sheet=workbookPart(result.getBody(),"xl/worksheets/sheet1.xml");
        assertTrue(workbookPart(result.getBody(),"xl/sharedStrings.xml").contains("客户备注"));
        assertTrue(sheet.contains("A1:U5"));
        assertTrue(sheet.contains("关联状态"));
        assertTrue(sheet.contains("张悦；预约周末；老客户"));
        assertTrue(sheet.contains("2026-12-01 09:15:00"));
        assertTrue(sheet.contains("茶叶 &amp; 茶具"));
        assertTrue(sheet.contains("已结清"));
        assertTrue(sheet.contains("r=\"E3\" s=\"2\"><v>0.00</v>"));
        assertTrue(sheet.contains("r=\"G3\" s=\"2\"><v>0</v>"));
        assertFalse(sheet.contains("r=\"B4\""));
        assertTrue(sheet.contains("r=\"D4\" s=\"2\" t=\"inlineStr\"><is><t xml:space=\"preserve\">刘青"));
        assertTrue(sheet.contains("r=\"B5\" s=\"2\" t=\"inlineStr\"><is><t xml:space=\"preserve\">小月"));
        var empty=orderExport(other,"");
        assertEquals("0",empty.getHeaders().getFirst("X-Export-Person-Count"));
        assertTrue(workbookPart(empty.getBody(),"xl/worksheets/sheet1.xml").contains("A1:U1"));
        assertFalse(workbookPart(empty.getBody(),"xl/worksheets/sheet1.xml").contains("MOMO"));
        call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","MALL_MEMBER","resource_id",member,
                "user_id",900082,"permission","ORDER"),400);
        snapshot.put("revision",1);
        snapshot.put("saved_amount",129.25);
        snapshot.put("orders",List.of(order));
        call(owner,HttpMethod.PUT,intake,snapshot,403);
        assertEquals(2,data(call(founder,HttpMethod.PUT,intake,snapshot,200)).get("revision"));
        call(founder,HttpMethod.PUT,intake,snapshot,409);
        var updated=orderExport(owner,"");
        assertEquals("2",updated.getHeaders().getFirst("X-Export-Order-Count"));
        assertTrue(workbookPart(updated.getBody(),"xl/worksheets/sheet1.xml").contains("129.25"));
    }

    private ResponseEntity<byte[]> orderExport(String token,String filters) {
        var headers=new HttpHeaders();
        headers.setBearerAuth(token);
        var response=http.exchange("/crm/orders/export"+filters,HttpMethod.GET,new HttpEntity<>(headers),byte[].class);
        assertEquals(HttpStatus.OK,response.getStatusCode());
        return response;
    }

    private static String workbookPart(byte[] file,String path) throws Exception {
        try (var zip=new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(file))) {
            for (var entry=zip.getNextEntry(); entry!=null; entry=zip.getNextEntry()) {
                if (path.equals(entry.getName())) return new String(zip.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            }
        }
        throw new AssertionError("Missing "+path);
    }
    @Test void customerDetailSupportsTheFirstTaskLinkAndSecondaryOwner() {
        String hash=encoder.encode("CrmHttp123!");
        db.update("""
                INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES
                  (900021,'crm-legacy-owner','主负责人',?,'EMPLOYEE','APPROVED'),
                  (900022,'crm-secondary','次级负责人',?,'EMPLOYEE','APPROVED')
                """,hash,hash);
        String owner=login("crm-legacy-owner","APP"),secondary=login("crm-secondary","APP");
        long customer=id(call(owner,HttpMethod.POST,"/crm/customers",Map.of("name","档案验证","kind","PERSON"),200));
        String path="/crm/customers/"+customer;
        assertNull(ownerName(data(call(owner,HttpMethod.GET,path,null,200))));
        db.update("UPDATE crm_customers SET owner_id=900021 WHERE id=?",customer);
        var detail=data(call(owner,HttpMethod.GET,path,null,200));
        assertEquals("主负责人",ownerName(detail));
        assertEquals(true,detail.get("can_manage"));
        assertEquals(List.of(),detail.get("direct_tasks"));
        assertEquals(List.of(),detail.get("collaborator_ids"));

        db.update("UPDATE users SET real_name=' ' WHERE id=900021");
        assertEquals("crm-legacy-owner",ownerName(data(call(owner,HttpMethod.GET,path,null,200))));
        db.update("INSERT INTO tasks(id,name,assignee_id,dispatcher_id) VALUES(900021,'已有任务',900021,900021)");
        call(owner,HttpMethod.PUT,path+"/tasks",Map.of("revision",0,"task_ids",List.of(900021L)),200);
        call(owner,HttpMethod.PUT,path+"/tasks",Map.of("revision",0,"task_ids",List.of()),409);
        var updated=data(call(owner,HttpMethod.PUT,path+"/collaborators",
                Map.of("revision",1,"collaborator_ids",List.of(900022L)),200));
        assertEquals(1,((List<?>) updated.get("direct_tasks")).size());
        var secondaryView=data(call(secondary,HttpMethod.GET,path,null,200));
        assertEquals("crm-legacy-owner",ownerName(secondaryView));
        assertEquals(false,secondaryView.get("can_manage"));
        assertEquals(List.of(),secondaryView.get("direct_tasks"));
        call(secondary,HttpMethod.PUT,path+"/collaborators",Map.of("revision",2,"collaborator_ids",List.of()),403);
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="crm.realWorkbook",matches="true")
    void actualDecemberWorkbookLinksAndReplaysAgainstExistingProfiles() throws Exception {
        var workbook=java.nio.file.Path.of("../../客户档案与商城订单-20261217实测.xlsx");
        byte[] bytes=java.nio.file.Files.readAllBytes(workbook);
        var hash=encoder.encode("CrmHttp123!");
        db.update("INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES"+
                "(900098,'crm-sheet-admin','导入测试',?,'ADMIN','APPROVED'),(900099,'crm-sheet-owner','档案测试',?,'FOUNDER','APPROVED')",hash,hash);
        String admin=login("crm-sheet-admin","WEB"),reader=login("crm-sheet-owner","APP");
        // Expected identities and amounts are independent of the importer (scripts/demo/MallExportDemo).
        String[] names={"顾言秋","程书宁","许清禾","沈知远"};
        String[] nicknames={"秋日来信","橙子汽水","晚风有信","MOMO"};
        String[] amounts={"0.00","580.80","3260.00","1280.50"};
        var expected=List.of(Set.<String>of(),Set.of("DEMO-O202612170004"),Set.of("DEMO-O202612170003"),
                Set.of("DEMO-O202612170002","DEMO-O202612170001"));
        var customers=new ArrayList<Long>();
        for(String name:names)customers.add(id(call(reader,HttpMethod.POST,"/crm/customers",Map.of("name",name,"kind","PERSON"),200)));
        var headers=new HttpHeaders();headers.setBearerAuth(admin);headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        var parts=new LinkedMultiValueMap<String,Object>();
        parts.add("file",new ByteArrayResource(bytes){
            @Override public String getFilename(){return workbook.getFileName().toString();}
        });
        var appHeaders=new HttpHeaders();
        appHeaders.setBearerAuth(reader);
        appHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        assertEquals(HttpStatus.FORBIDDEN,http.exchange("/crm/mall-imports",HttpMethod.POST,
                new HttpEntity<>(parts,appHeaders),Map.class).getStatusCode());
        call(reader,HttpMethod.GET,"/crm/mall-imports",null,403);
        var batches=new HashSet<String>();
        for(int run=1;run<=3;run++){
            if(run==3){
                // Simulate the original, non-Excel member numbers and orders in the exporting installation.
                db.update("UPDATE crm_mall_members SET source='ORIGINAL_SHOP',member_no=CONCAT('M',id) WHERE source='ADMIN_EXCEL'");
                db.update("UPDATE crm_orders SET source='ORIGINAL_SHOP' WHERE source='ADMIN_EXCEL'");
            }
            var response=http.exchange("/crm/mall-imports",HttpMethod.POST,new HttpEntity<>(parts,headers),Map.class);
            assertEquals(HttpStatus.OK,response.getStatusCode(),"Import run "+run);
            var batch=data(response.getBody());
            assertEquals(18,batch.get("total_rows"));assertEquals(5,batch.get("linked_rows"));
            assertEquals(13,batch.get("review_rows"));assertEquals(5,batch.get("orders"));
            String batchId=batch.get("batch_id").toString();assertTrue(batches.add(batchId));
            var audit=(List<?>)call(admin,HttpMethod.GET,"/crm/mall-imports/"+batchId+"/rows",null,200).get("data");
            assertEquals(18,audit.size());
            for(int row=2;row<=19;row++){
                var item=insensitive((Map<?,?>)audit.get(row-2));
                assertEquals(row,((Number)item.get("row_number")).intValue());
                assertEquals(row<=6?"LINKED":"REVIEW",item.get("outcome"));
                if(row<=6)assertEquals(customers.get(Math.min(3,row-2)).longValue(),((Number)item.get("customer_id")).longValue());
                else assertNull(item.get("customer_id"));
            }
            for(int i=0;i<customers.size();i++){
                long customer=customers.get(i);
                String path="/crm/customers/"+customer;
                var detail=insensitive(data(call(reader,HttpMethod.GET,path,null,200)));
                assertEquals(true,detail.get("can_order"));
                assertEquals(true,detail.get("can_view_all_orders"));
                assertEquals(((List<?>)detail.get("orders")).size(),
                        ((List<?>)data(call(admin,HttpMethod.GET,path,null,200)).get("orders")).size());
                assertEquals(nicknames[i],detail.get("mall_nickname"));
                assertEquals(0,new java.math.BigDecimal(amounts[i]).compareTo(new java.math.BigDecimal(detail.get("saved_amount").toString())));
                var rows=(List<?>)detail.get("orders");
                var numbers=new HashSet<String>();
                for(var raw:rows){
                    var order=insensitive((Map<?,?>)raw);
                    assertTrue("ADMIN_EXCEL".equals(order.get("source"))||Boolean.TRUE.equals(order.get("excel_imported")));
                    assertTrue(numbers.add(order.get("external_id").toString()));
                    assertNotNull(order.get("paid_amount"));assertNotNull(order.get("product_info"));
                }
                assertEquals(expected.get(i),numbers);
            }
            assertEquals(5,db.queryForObject("SELECT COUNT(*) FROM crm_orders WHERE external_id LIKE 'DEMO-O20261217%'",Integer.class));
            assertEquals(5,db.queryForObject("SELECT COUNT(*) FROM crm_mall_members WHERE source IN ('ADMIN_EXCEL','ORIGINAL_SHOP')",Integer.class));
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_orders o JOIN crm_mall_members m ON m.id=o.mall_member_id WHERE o.external_id='DEMO-O202612170005' AND m.customer_id IS NULL",Integer.class));
            System.out.println("December workbook run "+run+" verified: 18 rows, 4 members linked, orders 0/1/1/2, 1 unlinked order, 12 customer-only rows");
        }
        var original=db.queryForObject("SELECT id FROM crm_mall_members WHERE customer_id=?",Long.class,customers.get(1));
        db.update("UPDATE crm_mall_members SET nickname='不同的原绑定' WHERE id=?",original);
        long duplicate=id(call(reader,HttpMethod.POST,"/crm/customers",Map.of("name",names[2],"kind","PERSON"),200));
        long late=id(call(reader,HttpMethod.POST,"/crm/customers",Map.of("name","夏初晴","kind","PERSON"),200));
        var response=http.exchange("/crm/mall-imports",HttpMethod.POST,new HttpEntity<>(parts,headers),Map.class);
        assertEquals(HttpStatus.OK,response.getStatusCode());
        var batch=data(response.getBody());
        var audit=(List<?>)call(admin,HttpMethod.GET,"/crm/mall-imports/"+batch.get("batch_id")+"/rows",null,200).get("data");
        for(int row:List.of(3,4)){
            var item=insensitive((Map<?,?>)audit.get(row-2));
            assertEquals("REVIEW",item.get("outcome"));assertNull(item.get("customer_id"));
        }
        assertEquals("不同的原绑定",db.queryForObject("SELECT nickname FROM crm_mall_members WHERE customer_id=? AND id=?",String.class,customers.get(1),original));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_mall_members WHERE customer_id=?",Integer.class,duplicate));
        assertEquals(late,((Number)insensitive((Map<?,?>)audit.get(17)).get("customer_id")).longValue());
        var lateOrders=(List<?>)data(call(reader,HttpMethod.GET,"/crm/customers/"+late,null,200)).get("orders");
        assertEquals(1,lateOrders.size());
        assertEquals("DEMO-O202612170005",insensitive((Map<?,?>)lateOrders.get(0)).get("external_id"));
        assertEquals(5,db.queryForObject("SELECT COUNT(*) FROM crm_orders WHERE external_id LIKE 'DEMO-O20261217%'",Integer.class));
        System.out.println("December workbook verified: inconsistent and ambiguous bindings held for review, late customer linked");
    }
    private static Map<String,Object> insensitive(Map<?,?> raw){
        var values=new TreeMap<String,Object>(String.CASE_INSENSITIVE_ORDER);
        raw.forEach((k,v)->values.put(k.toString(),v));
        return values;
    }

    private ResponseEntity<Map> followFiles(String token,String path,Map<String,Object> record,String secondName,byte[] bytes){
        var parts=new LinkedMultiValueMap<String,Object>();
        var json=new HttpHeaders();json.setContentType(MediaType.APPLICATION_JSON);
        parts.add("record",new HttpEntity<>(record,json));
        parts.add("file",new ByteArrayResource("%PDF-test".getBytes()){
            @Override public String getFilename(){return "note.pdf";}
        });
        parts.add("file",new ByteArrayResource(bytes){
            @Override public String getFilename(){return secondName;}
        });
        var headers=new HttpHeaders();headers.setBearerAuth(token);headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        return http.exchange(path,HttpMethod.POST,new HttpEntity<>(parts,headers),Map.class);
    }

    @Test void webAndAppMaintainEnterpriseContactsInPlace(){
        String hash=encoder.encode("CrmHttp123!");
        db.update("""
            INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES
            (902001,'contact-admin','测试管理员',?,'ADMIN','APPROVED'),
            (902002,'contact-app','测试创始人',?,'FOUNDER','APPROVED'),
            (902003,'contact-other','测试员工',?,'EMPLOYEE','APPROVED')
            """,hash,hash,hash);
        String admin=login("contact-admin","WEB"),app=login("contact-app","APP"),other=login("contact-other","APP");
        String base="/crm/customers";
        var first=Map.of("name","企业联系人甲","phone","13000000001");
        var customer=Map.<String,Object>of("kind","ENTERPRISE","name","联系人录入回归",
                "contacts",List.of(first,Map.of("name","乙","title","财务"),Map.of("name","  ")));
        var created=call(admin,HttpMethod.POST,base,customer,200);
        String path=base+"/"+id(created);
        var contacts=(List<?>)data(created).get("contacts");
        assertEquals(2,contacts.size());
        Object cid=insensitive((Map<?,?>)contacts.get(0)).get("id");
        var changes=Map.<String,Object>of("name","更新后的甲","phone","13000000002","title","经理","email","test@example.org","revision",0);
        String target=path+"/contacts/"+cid;
        call(app,HttpMethod.POST,path+"/followups",Map.of("channel","电话沟通","content","既有跟进","occurred_at","2025-10-03T11:00","contact_id",cid),200);
        call(other,HttpMethod.PUT,target,changes,403);
        call(app,HttpMethod.PUT,target,changes,200);
        call(admin,HttpMethod.PUT,target,changes,409);
        var detail=data(call(admin,HttpMethod.GET,path,null,200));
        var saved=(List<?>)detail.get("contacts");
        assertEquals(2,saved.size());
        var updated=insensitive((Map<?,?>)saved.get(0));
        assertEquals(cid,updated.get("id"));
        for(String field:List.of("name","phone","title","email"))assertEquals(changes.get(field),updated.get(field));
        assertEquals("更新后的甲",insensitive((Map<?,?>)((List<?>)detail.get("followups")).get(0)).get("contact_name"));
        String second=base+"/"+id(call(app,HttpMethod.POST,base,Map.of("name","第二家企业","kind","ENTERPRISE"),200));
        call(admin,HttpMethod.PUT,second+"/contacts/"+cid,changes,403);
        var add=call(app,HttpMethod.POST,second+"/contacts",Map.of("name","新增联系人"),200);
        call(admin,HttpMethod.PUT,second+"/contacts/"+id(add),changes,200);
        call(admin,HttpMethod.DELETE,second+"?revision=1",null,200);
        call(admin,HttpMethod.PUT,second+"/contacts/"+id(add),changes,403);
        call(admin,HttpMethod.POST,base,Map.of("name","无效企业回滚","kind","ENTERPRISE","contacts",List.of(first,Map.of("phone","13000000003"))),400);
        call(app,HttpMethod.POST,base,Map.of("name","无效企业回滚","kind","PERSON","contacts",List.of(first)),400);
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_customers WHERE name='无效企业回滚'",Integer.class));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_contacts WHERE name='企业联系人甲'",Integer.class));
    }

    @Test void customerManagersCanViewOrdersAndArchiveWithoutErasingHistory(){
        String hash=encoder.encode("CrmHttp123!");
        db.update("""
                INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES
                (901101,'manage-admin','管理员',?,'ADMIN','APPROVED'),
                (901102,'manage-founder','创始人',?,'FOUNDER','APPROVED'),
                (901103,'manage-owner','员工',?,'EMPLOYEE','APPROVED')
                """,hash,hash,hash);
        var admin=login("manage-admin","WEB");
        var founder=login("manage-founder","APP");
        var owner=login("manage-owner","APP");
        var profile=Map.<String,Object>of("name","可归档客户","kind","PERSON","owner_id",901103,"phone","13600111122",
                "birthday","1990-01-01","birthday_calendar","LUNAR");
        long customer=id(call(admin,HttpMethod.POST,"/crm/customers",profile,200));
        String path="/crm/customers/"+customer;
        db.update("INSERT INTO crm_orders(customer_id,source,external_id) VALUES(?,'shop','ALL-9011')",customer);
        var record=Map.<String,Object>of("occurred_at","2025-01-01T11:00","channel","电话沟通",
                "content","可选事项","next_at","2025-01-01T23:59");
        call(admin,HttpMethod.POST,path+"/followups",record,200);
        for(String manager:List.of(founder,admin)){
            var info=insensitive(data(call(manager,HttpMethod.GET,path,null,200)));
            assertEquals(true,info.get("can_delete"));
            assertEquals(1,((List<?>)info.get("orders")).size());
            assertEquals("1990-01-01",info.get("birthday"));
            assertEquals("LUNAR",info.get("birthday_calendar"));
        }
        assertTrue(((List<?>)data(call(owner,HttpMethod.GET,path,null,200)).get("orders")).isEmpty());
        call(owner,HttpMethod.DELETE,path+"?revision=0",null,403);
        call(founder,HttpMethod.DELETE,path+"?revision=7",null,409);
        call(founder,HttpMethod.DELETE,path+"?revision=0",null,200);
        call(admin,HttpMethod.DELETE,path+"?revision=0",null,409);
        for(String user:List.of(admin,founder,owner))call(user,HttpMethod.GET,path,null,403);
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_followups WHERE customer_id=?",Integer.class,customer));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_orders WHERE customer_id=?",Integer.class,customer));
        long second=id(call(admin,HttpMethod.POST,"/crm/customers",profile,200));
        call(admin,HttpMethod.DELETE,"/crm/customers/"+second+"?revision=0",null,200);
        assertTrue(((List<?>)call(admin,HttpMethod.GET,"/crm/customers?q=13600111122",null,200).get("data")).isEmpty());
    }

    @Test void callbackFilesRollbackTogetherAndNewReminderIsIndependent() throws Exception {
        db.update("INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES(900097,'crm-attach','回访人员',?,'FOUNDER','APPROVED')",encoder.encode("CrmHttp123!"));
        String token=login("crm-attach","APP");
        long customer=id(call(token,HttpMethod.POST,"/crm/customers",Map.of("name","回访附件","kind","PERSON"),200));
        String path="/crm/customers/"+customer;
        var entry=Map.<String,Object>of("occurred_at","2025-10-01T11:00","channel","电话沟通",
                "content","初次沟通","next_at","2025-10-03T10:00","next_action","核对人数");
        long plan=id(call(token,HttpMethod.POST,path+"/followups",entry,200));
        var actual=Map.<String,Object>of("revision",0,"occurred_at","2025-10-03T11:00","channel","微信沟通",
                "content","已确认","next_at","2025-10-05T09:00","next_action","再次确认");
        String files=path+"/followups/with-files";
        String complete=files+"?planId="+plan;
        assertEquals(HttpStatus.BAD_REQUEST,followFiles(token,complete,actual,"fake.docx","bad".getBytes()).getStatusCode());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_followups WHERE customer_id=?",Integer.class,customer));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_callback_links WHERE plan_id=?",Integer.class,plan));
        assertEquals("2025-10-03T10:00",data(call(token,HttpMethod.GET,path,null,200)).get("next_follow"));
        var buffer=new java.io.ByteArrayOutputStream();
        try(var zip=new java.util.zip.ZipOutputStream(buffer)){
            for(String name:List.of("[Content_Types].xml","word/document.xml")){
                zip.putNextEntry(new java.util.zip.ZipEntry(name));zip.write("<test/>".getBytes());zip.closeEntry();
            }
        }
        var result=followFiles(token,complete,actual,"visit.docx",buffer.toByteArray());
        assertEquals(HttpStatus.OK,result.getStatusCode(),String.valueOf(result.getBody()));
        long record=id(result.getBody());
        assertEquals(record,db.queryForObject("SELECT record_id FROM crm_callback_links WHERE plan_id=?",Long.class,plan));
        assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM crm_followup_files WHERE followup_id=?",Integer.class,record));
        assertEquals("2025-10-05T09:00",data(call(token,HttpMethod.GET,path,null,200)).get("next_follow"));
        assertEquals(HttpStatus.CONFLICT,followFiles(token,complete,actual,"visit.docx",buffer.toByteArray()).getStatusCode());
        var undated=new HashMap<>(actual);undated.remove("next_at");undated.remove("revision");
        var saved=followFiles(token,files,undated,"visit.docx",buffer.toByteArray());
        assertEquals(HttpStatus.OK,saved.getStatusCode());
        long newId=id(saved.getBody());
        assertNull(db.queryForObject("SELECT next_at FROM crm_followups WHERE id=?",java.sql.Timestamp.class,newId));
        undated.put("revision",0);undated.put("content","更新记录");
        assertEquals(HttpStatus.OK,followFiles(token,files+"?editId="+newId,undated,"visit.docx",buffer.toByteArray()).getStatusCode());
        assertEquals(4,db.queryForObject("SELECT COUNT(*) FROM crm_followup_files WHERE followup_id=?",Integer.class,newId));
    }

    @Test void archiveTimelineRejectsTaskLinksAndProtectsRecordDeletion() {
        String hash=encoder.encode("CrmHttp123!");
        db.update("""
                INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES
                  (900091,'crm-follow-founder','跟进创始人',?,'FOUNDER','APPROVED'),
                  (900092,'crm-follow-support','跟进员工',?,'EMPLOYEE','APPROVED')
                """,hash,hash);
        String founder=login("crm-follow-founder","APP"),support=login("crm-follow-support","APP");
        long customer=id(call(founder,HttpMethod.POST,"/crm/customers",Map.of("name","跟进档案","kind","PERSON",
                "collaborator_ids",List.of(900092L)),200));
        String path="/crm/customers/"+customer;
        var request=new HashMap<String,Object>(Map.of("occurred_at","2025-10-02T13:00","channel","微信沟通",
                "content","确认场地","next_at","2025-10-04T14:05","next_action","核实人数"));
        request.put("new_task",Map.of("name","未填正文"));
        call(founder,HttpMethod.POST,path+"/followups",request,400);
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM crm_followups WHERE customer_id=?",Integer.class,customer));
        request.put("new_task",Map.of("name","预订场地","content","安排座位","assigneeIds",List.of(900091L)));
        call(founder,HttpMethod.POST,path+"/followups",request,400);
        request.remove("new_task");
        request.put("task_id",123);
        call(founder,HttpMethod.POST,path+"/followups",request,400);
        request.remove("task_id");
        long follow=id(call(founder,HttpMethod.POST,path+"/followups",request,200));
        var detail=data(call(founder,HttpMethod.GET,path,null,200));
        assertEquals("2025-10-04T14:05",detail.get("next_follow"));
        assertTrue(((List<?>)detail.get("direct_tasks")).isEmpty());
        request.put("revision",0);request.put("content","确认参会人数");
        call(founder,HttpMethod.PUT,path+"/followups/"+follow,request,200);
        call(founder,HttpMethod.PUT,path+"/followups/"+follow,request,409);
        call(support,HttpMethod.PUT,path+"/followups/"+follow+"/complete",Map.of("revision",1),403);
        String finish=path+"/followups/"+follow+"/complete";
        call(founder,HttpMethod.PUT,finish,Map.of("revision",1),400);
        var actual=new HashMap<String,Object>(Map.of("revision",1,"occurred_at","2025-10-04T14:20",
                "channel","电话沟通","content","已电话确认八人到场","outcome","已确认安排"));
        actual.put("channel","无效方式");
        call(founder,HttpMethod.PUT,finish,actual,400);
        assertEquals("2025-10-04T14:05",data(call(founder,HttpMethod.GET,path,null,200)).get("next_follow"));
        actual.put("channel","电话沟通");
        actual.put("task_id",123);
        call(founder,HttpMethod.PUT,finish,actual,400);
        actual.remove("task_id");
        long callback=id(call(founder,HttpMethod.PUT,finish,actual,200));
        call(founder,HttpMethod.PUT,finish,actual,409);
        var peer=data(call(support,HttpMethod.GET,path,null,200));
        assertEquals("2025-10-04T14:20",peer.get("last_follow"));
        var records=(List<?>)peer.get("followups");
        assertEquals(2,records.size());
        assertTrue(records.get(0).toString().contains("已电话确认八人到场"));
        assertTrue(records.get(0).toString().contains("已确认安排"));
        assertTrue(records.get(1).toString().contains("确认参会人数"));
        assertEquals(callback,db.queryForObject("SELECT record_id FROM crm_callback_links WHERE plan_id=?",Long.class,follow));
        assertNull(data(call(founder,HttpMethod.GET,path,null,200)).get("next_follow"));
        assertEquals(2,((List<?>)call(support,HttpMethod.GET,path+"/followups/"+follow+"/history",null,200).get("data")).size());
        String visit=path+"/followups/"+callback;
        assertEquals(false,((Map<?,?>)records.get(0)).get("can_delete"));
        call(support,HttpMethod.DELETE,visit+"?revision=0",null,403);
        actual.put("revision",0);
        actual.put("content","回访修改");
        call(founder,HttpMethod.PUT,visit,actual,200);
        call(founder,HttpMethod.DELETE,visit+"?revision=0",null,409);
        request.put("revision",2);
        request.put("content","原跟进修改");
        request.put("next_at","2035-10-05T12:00");
        call(founder,HttpMethod.PUT,path+"/followups/"+follow,request,200);
        call(founder,HttpMethod.DELETE,visit+"?revision=1",null,200);
        var after=data(call(founder,HttpMethod.GET,path,null,200));
        assertNull(after.get("next_follow"));
        assertEquals("2025-10-02T13:00",after.get("last_follow"));
        var remaining=(List<?>)after.get("followups");
        assertEquals(1,remaining.size());
        var closed=insensitive((Map<?,?>)remaining.get(0));
        assertNull(closed.get("callback_id"));
        assertNotNull(closed.get("done_at"));
        assertEquals("2025-10-04T14:05",closed.get("next_at"));
        assertEquals("原跟进修改",closed.get("content"));
        assertEquals(true,closed.get("can_delete"));
        actual.put("revision",3);
        call(founder,HttpMethod.PUT,finish,actual,409);
        call(founder,HttpMethod.DELETE,path+"/followups/"+follow+"?revision=3",null,200);
        var empty=data(call(founder,HttpMethod.GET,path,null,200));
        assertTrue(((List<?>)empty.get("followups")).isEmpty());
        assertTrue(((List<?>)empty.get("direct_tasks")).isEmpty());
        assertNull(empty.get("last_channel"));
        assertNull(empty.get("last_follow"));
    }

    @Test void customerTaskCanBeDispatchedToAnotherEligibleEmployeeAndKeepsOrdinaryDraft() {
        String hash=encoder.encode("CrmHttp123!");
        db.update("""
                INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES
                  (900011,'crm-task-founder','客户主负责人',?,'FOUNDER','APPROVED'),
                  (900012,'crm-task-support','后勤员工',?,'EMPLOYEE','APPROVED')
                """,hash,hash);
        String founder=login("crm-task-founder","APP"),support=login("crm-task-support","APP");
        long customer=id(call(founder,HttpMethod.POST,"/crm/customers",Map.of("name","客户任务验证","kind","PERSON"),200));
        db.update("INSERT INTO drafts(user_id,draft_type,content) VALUES(900011,'TASK','{}')");

        var response=call(founder,HttpMethod.POST,"/task",
                Map.of("name","会场准备","content","安排座位","assigneeIds",List.of(900012L),"customerId",customer),200);
        long task=id(response);
        assertEquals("APPROVED",data(response).get("approvalStatus"));
        assertEquals(900012,db.queryForObject("SELECT assignee_id FROM tasks WHERE id=?",Integer.class,task));
        assertEquals(1,((List<?>) data(call(founder,HttpMethod.GET,"/crm/customers/"+customer,null,200))
                .get("direct_tasks")).size());
        assertTrue(((List<?>) call(support,HttpMethod.GET,"/crm/tasks/"+task+"/customers",null,200).get("data")).isEmpty());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM drafts WHERE user_id=900011 AND draft_type='TASK'",Integer.class));
    }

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
        long customer=id(call(owner,HttpMethod.POST,"/crm/customers",Map.of("name","隔离验证客户","kind","ENTERPRISE","phone","13800001114"),200));
        assertEquals(1,((List<?>)call(admin,HttpMethod.GET,"/crm/customers?q=13800001114",null,200).get("data")).size());
        call(guest,HttpMethod.GET,"/crm/customers/"+customer,null,403);
        long business=id(call(owner,HttpMethod.POST,"/crm/businesses",Map.of("name","隔离参访","kind","商业参访","status","IN_PROGRESS","customer_ids",List.of(customer),"participant_ids",List.of(900003)),200));
        db.update("UPDATE users SET role='FOUNDER' WHERE id=900002");
        long draftBusiness=id(call(owner,HttpMethod.POST,"/crm/businesses",Map.of("name","创建时带任务","kind","商业参访","status","PLANNED","new_tasks",List.of(Map.of("name","同时创建","content","活动准备","assigneeIds",List.of(900002)))),200));
        assertEquals(1,((List<?>)data(call(owner,HttpMethod.GET,"/crm/businesses/"+draftBusiness,null,200)).get("tasks")).size());
        long linkedTask=id(call(owner,HttpMethod.POST,"/task",Map.of("name","业务接待准备","content","核对场地与参访安排","assigneeIds",List.of(900002),"businessIds",List.of(business)),200));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_business_tasks WHERE task_id=? AND business_id=?",Integer.class,linkedTask,business));
        assertEquals(1,((List<?>)call(owner,HttpMethod.GET,"/crm/tasks/"+linkedTask+"/businesses",null,200).get("data")).size());
        var withTask=data(call(owner,HttpMethod.PUT,"/crm/customers/"+customer+"/tasks",
                Map.of("task_ids",List.of(linkedTask),"revision",0),200));
        assertEquals(1,((List<?>)withTask.get("direct_tasks")).size());
        assertEquals(1,((List<?>)call(owner,HttpMethod.GET,"/crm/tasks/"+linkedTask+"/customers",null,200).get("data")).size());
        call(guest,HttpMethod.PUT,"/crm/customers/"+customer+"/tasks",Map.of("task_ids",List.of(),"revision",1),403);
        call(guest,HttpMethod.POST,"/task",Map.of("name","无编辑权关联","content","不得以参与身份改业务关系","assigneeIds",List.of(900003),"businessIds",List.of(business)),403);
        call(guest,HttpMethod.GET,"/crm/customers/"+customer,null,403);
        assertTrue(((List<?>)data(call(guest,HttpMethod.GET,"/crm/businesses/"+business,null,200)).get("customers")).isEmpty());
        call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","CUSTOMER","resource_id",customer,"user_id",900003,"permission","READ"),200);
        var visible=data(call(guest,HttpMethod.GET,"/crm/customers/"+customer,null,200));assertFalse(visible.containsKey("phone"));assertFalse(visible.containsKey("PHONE"));
        call(guest,HttpMethod.PUT,"/crm/customers/"+customer,Map.of("name","越权更新","kind","ENTERPRISE","revision",0),403);
        call(owner,HttpMethod.POST,"/crm/customers/"+customer+"/memberships",Map.of("name","演出资格","system_name","演出年卡","starts_on","2026-01-01","ends_on","2026-12-31"),200);
        call(owner,HttpMethod.POST,"/crm/customers/"+customer+"/services",Map.of("name","参访接待","occurred_on","2026-12-01","status","COMPLETED","quantity",1),200);
        assertEquals(1,((List<?>)data(call(guest,HttpMethod.GET,"/crm/employees/900002",null,200)).get("services")).size());
        call(admin,HttpMethod.POST,"/crm/grants",Map.of("resource_type","EMPLOYEE","resource_id",900002,"user_id",900001,"permission","CONTRACT_EDIT"),200);
        long contract=id(call(admin,HttpMethod.POST,"/crm/contracts",Map.of("employee_id",900002,"name","隔离劳动合同","starts_on","2026-01-01","ends_on","2027-01-01"),200));
        assertEquals(true,data(call(owner,HttpMethod.GET,"/crm/contracts/"+contract,null,200)).get("can_edit"));
        call(guest,HttpMethod.GET,"/crm/contracts/"+contract,null,403);
        db.update("INSERT INTO crm_grants(resource_type,resource_id,user_id,permission,configured_by) VALUES('CONTRACT',?,900003,'EDIT',900001)",contract);
        assertEquals(false,data(call(guest,HttpMethod.GET,"/crm/contracts/"+contract,null,200)).get("can_edit"));
        call(guest,HttpMethod.PUT,"/crm/contracts/"+contract,
                Map.of("employee_id",900002,"name","越权修改","revision",0),403);
        call(owner,HttpMethod.PUT,"/crm/contracts/"+contract,
                Map.of("employee_id",900002,"name","创始人修改合同","revision",0),200);
        assertEquals(hash,db.queryForObject("SELECT password_hash FROM users WHERE id=900002",String.class));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_migrations WHERE version=1",Integer.class));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM notifications WHERE target_user_id IN(900001,900002,900003) AND is_active=1",Integer.class));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM notifications WHERE target_user_id=900003 AND type='CONTRACT_EXPIRING'",Integer.class));
    }
}

package com.pandora.backend.crm;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={
    "server.address=127.0.0.1","spring.datasource.url=jdbc:h2:mem:customer-browser;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.sql.init.mode=always","spring.sql.init.schema-locations=classpath:db/h2_schema.sql",
    "pandora.api-key.mode=off","pandora.permission.auto-init=false","pandora.crm.private-dir=target/customer-browser-files",
    "logging.file.name=target/customer-browser.log","spring.h2.console.enabled=false"
})
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="crm.browserWorkbook",matches="true")
class LocalCustomerBrowserTest {
 @LocalServerPort int port;
 @Autowired JdbcTemplate db;
 @Autowired BCryptPasswordEncoder encoder;
 @Autowired CrmService service;
 @Test void smoke() throws Exception {
    var password=UUID.randomUUID().toString();
    db.update("INSERT INTO users(id,username,real_name,password_hash,role,approval_status) VALUES(901001,'ui-admin','测试管理员',?,'ADMIN','APPROVED')",encoder.encode(password));
    for(String name:List.of("顾言秋","程书宁","许清禾","沈知远"))service.saveCustomer(901001,null,Map.of("kind","PERSON","name",name));
    var p=new ProcessBuilder("node","../pandora-web/scripts/customer-workbook-smoke.cjs",Integer.toString(port)).inheritIO();
    p.environment().put("TEST_LOGIN",password);
    assertEquals(0,p.start().waitFor());
    assertEquals(5,db.queryForObject("SELECT COUNT(*) FROM crm_orders",Integer.class));
    assertEquals(4,db.queryForObject("SELECT COUNT(*) FROM crm_mall_members WHERE customer_id IS NOT NULL",Integer.class));
    assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_customers WHERE archived=1",Integer.class));
    assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_followup_history WHERE revision=0 AND next_at IS NOT NULL AND COALESCE(next_action,'')=''",Integer.class));
    assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_followups WHERE next_action='核对签收情况' AND done_at IS NOT NULL",Integer.class));
    assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM crm_followups WHERE deleted_at IS NOT NULL",Integer.class));
    assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM crm_followups WHERE done_at IS NOT NULL",Integer.class));
    System.out.println("UI_E2E: DB verified");
 }
}

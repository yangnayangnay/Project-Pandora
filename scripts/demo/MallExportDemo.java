package com.pandora.backend.crm;

import java.math.BigDecimal;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;

/** Standalone operator tool, never on the application startup path. All identifiers are demonstration data. */
public final class MallExportDemo {
    private static final String SOURCE="DEMO_MALL_20261217";
    private static final String CUSTOMERS="CODEX_CRM_DEMO_20261201";
    private record Member(String number,String external,String name,String nick,String expiry,
                          String savings,int attempts,int missed,boolean banquet,String notes){}
    private static final List<Member> MEMBERS=List.of(
        new Member("DEMO-M01","000002","沈知远","MOMO","2027-01-08","1280.50",9,3,false,"周末收货"),
        new Member("DEMO-M02","000003","许清禾","晚风有信","2027-06-30","3260.00",12,4,true,"家人代收"),
        new Member("DEMO-M03","000005","程书宁","橙子汽水","2027-11-20","580.80",5,2,false,"发货前联系"),
        new Member("DEMO-M04","000006","顾言秋","秋日来信","2027-12-15","0.00",0,0,false,"新会员，暂无订单"),
        new Member("DEMO-M05",null,"夏初晴","小满同学","2027-08-09","920.00",7,2,true,"仅商城会员"));
    private record Order(int member,String recipient,String product,String total,String paid,String state,String time){}
    private static final List<Order> ORDERS=List.of(
        new Order(0,"沈知远","桂花乌龙礼盒 × 1","398.00","328.00","已完成","2026-11-26 10:18:00"),
        new Order(0,"沈知远","旅行茶具套装 × 1","268.00","228.00","已发货","2026-12-16 15:42:00"),
        new Order(1,"许女士","山茶油礼盒 × 2","596.00","496.00","已完成","2026-12-05 11:30:00"),
        new Order(2,"程书宁","手冲咖啡套装 × 1","299.00","259.20","已签收","2026-12-12 18:09:00"),
        new Order(4,"夏初晴","山野蜂蜜礼盒 × 1","188.00","168.00","已完成","2026-12-03 09:26:00"));
    private final JdbcTemplate db;
    private MallExportDemo(JdbcTemplate db){this.db=db;}
    private int count(String sql,Object... args){return db.queryForObject(sql,Integer.class,args);}
    private static void require(boolean condition,String message){
        if(!condition)throw new IllegalStateException(message);
    }
    private void seed(){
        require(count("SELECT COUNT(*) FROM crm_migrations WHERE version=10")==1,"Requires V10");
        long founder=db.queryForObject("SELECT MIN(id) FROM users WHERE role='FOUNDER' AND deleted=0 AND approval_status='APPROVED'",Long.class);
        List<Long> ids=new ArrayList<>();
        int created=0,orders=0;
        for(var m:MEMBERS){
            Long customer=null;
            long owner=founder;
            if(m.external()!=null){
                var row=db.queryForMap("""
                    SELECT id,owner_id,name FROM crm_customers
                    WHERE source=? AND external_id=? AND kind='PERSON' AND archived=0 FOR UPDATE
                    """,CUSTOMERS,m.external());
                require(m.name().equals(row.get("name")),"Demo customer identity changed");
                customer=((Number)row.get("id")).longValue();
                owner=((Number)row.get("owner_id")).longValue();
            }
            var existing=db.queryForList("SELECT id,customer_id,real_name FROM crm_mall_members WHERE source=? AND member_no=? FOR UPDATE",SOURCE,m.number());
            if(existing.isEmpty()){
                if(customer!=null)require(count("SELECT COUNT(*) FROM crm_mall_members WHERE customer_id=?",customer)==0,
                        "Existing link must not be replaced");
                db.update("""
                    INSERT INTO crm_mall_members(source,member_no,nickname,real_name,notes,ends_on,saved_amount,
                      activity_count,missed_count,banquet_used,owner_id,customer_id,revision)
                    VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)
                    """,SOURCE,m.number(),m.nick(),m.name(),"演示数据，"+m.notes(),java.sql.Date.valueOf(m.expiry()),
                        new BigDecimal(m.savings()),m.attempts(),m.missed(),m.banquet(),owner,customer,customer==null?0:1);
                if(customer!=null)db.update("UPDATE crm_customers SET revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE id=?",customer);
                created++;
            } else {
                var row=existing.get(0);
                require(Objects.equals(customer,row.get("customer_id"))&&m.name().equals(row.get("real_name")),
                        "Existing member identity changed");
            }
            ids.add(db.queryForObject("SELECT id FROM crm_mall_members WHERE source=? AND member_no=?",Long.class,SOURCE,m.number()));
        }
        int seq=0;
        for(var o:ORDERS){
            String suffix="20261217000"+(++seq),number="DEMO-O"+suffix;
            long member=ids.get(o.member());
            if(count("SELECT COUNT(*) FROM crm_orders WHERE source=? AND external_id=?",SOURCE,number)>0){
                require(count("SELECT COUNT(*) FROM crm_orders WHERE source=? AND external_id=? AND mall_member_id=? AND customer_id IS NULL",SOURCE,number,member)==1,
                        "Order identity changed");
                continue;
            }
            db.update("""
                INSERT INTO crm_orders(source,external_id,mall_member_id,recipient,recipient_phone,recipient_address,
                    transaction_no,carrier,tracking_no,product_info,order_amount,paid_amount,status,ordered_at,payment_status)
                VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """,SOURCE,number,member,o.recipient(),"1380000000"+seq,"示例市云杉区示例路"+seq+"号（演示地址）",
                    "DEMO-T"+suffix,"示例速递","DEMO-SF"+suffix,o.product(),new BigDecimal(o.total()),
                    new BigDecimal(o.paid()),o.state(),Timestamp.valueOf(o.time()),"已支付");
            orders++;
        }
        System.out.println("Prepared members="+created+" orders="+orders);
    }
    public static void main(String[] args)throws Exception{
        require(args.length==2&&Set.of("seed","check").contains(args[0]),"Use seed or check and a database file stem");
        Path stem=Path.of(args[1]).toAbsolutePath().normalize();
        require(Files.isRegularFile(Path.of(stem+".mv.db"))&&!stem.toString().contains(";"),"Missing database");
        var ds=new DriverManagerDataSource("jdbc:h2:"+stem+";MODE=MySQL;AUTO_SERVER=TRUE;IFEXISTS=TRUE",
                System.getenv().getOrDefault("DEMO_DB_USER","sa"),System.getenv().getOrDefault("DEMO_DB_PASSWORD",""));
        var db=new JdbcTemplate(ds);
        var demo=new MallExportDemo(db);
        var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
        if(args[0].equals("seed")){
            tx.executeWithoutResult(s->demo.seed());
        } else {
            var access=new CrmAccess(db);
            var crm=new CrmService(db,access);
            var founders=db.queryForList("SELECT id FROM users WHERE role='FOUNDER' AND deleted=0 AND approval_status='APPROVED'",Long.class);
            require(!founders.isEmpty(),"No founder");
            var all=crm.exportableOrders(founders.get(0),"",null,null);
            require(all.linkedCount()==4 && all.mallOnlyCount()==1 && all.customerOnlyCount()==12 &&
                    all.orderCount()==5 && all.rows().size()==18,"Unexpected demo export counts");
            require(demo.count("SELECT COUNT(*) FROM crm_customers WHERE archived=0 AND (source IS NULL OR source<>?)",CUSTOMERS)==0 &&
                    demo.count("SELECT COUNT(*) FROM crm_orders WHERE source<>?",SOURCE)==0,"Refuse non-demo workbook");
            for(long user:founders)require(all.equals(crm.exportableOrders(user,"",null,null)),"Founder scope differs");
            for(long user:db.queryForList("SELECT id FROM users WHERE role<>'FOUNDER' AND deleted=0 AND approval_status='APPROVED'",Long.class)){
                var own=crm.exportableOrders(user,"",null,null);
                int expected=demo.count("""
                    SELECT COUNT(*) FROM crm_customers c WHERE archived=0 AND (owner_id=? OR EXISTS
                    (SELECT 1 FROM crm_customer_collaborators x WHERE x.customer_id=c.id AND x.user_id=?))
                    """,user,user);
                require(own.customerCount()==expected&&own.mallOnlyCount()==0,"Non-founder scope mismatch");
                for(var row:own.rows())if(row.orderNumber()!=null)require(demo.count("""
                    SELECT COUNT(*) FROM crm_orders o JOIN crm_mall_members m ON m.id=o.mall_member_id
                    JOIN crm_customers c ON c.id=m.customer_id WHERE o.external_id=? AND (c.owner_id=? OR EXISTS
                    (SELECT 1 FROM crm_customer_collaborators x WHERE x.customer_id=c.id AND x.user_id=?))
                    """,row.orderNumber(),user,user)==1,"Out-of-scope order");
            }
            Files.write(Path.of("demo-export.xlsx"),CrmOrderWorkbook.write(all.rows()));
            System.out.println("Export verified, founders="+founders.size()+" linked=4 mallOnly=1 customerOnly=12 orders=5 rows=18");
        }
    }
}

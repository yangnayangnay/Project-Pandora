package com.pandora.backend.crm;

import com.pandora.backend.audit.AuditService;
import com.pandora.backend.common.BusinessException;
import com.pandora.backend.common.ErrorCode;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.*;

@Service
class CrmMallWorkbookImport {
    private final JdbcTemplate db;
    private final CrmAccess access;
    CrmMallWorkbookImport(JdbcTemplate db,CrmAccess access){this.db=db;this.access=access;}

    @Transactional
    Map<String,Object> upload(long actor,MultipartFile file) throws IOException {
        access.admin(actor);
        if(file==null||file.isEmpty()||file.getSize()>25L*1024*1024)throw CrmService.invalid("请选择不超过 25 MB 的商城 xlsx 文件");
        List<Map<String,String>> rows=parse(file.getBytes());
        String batch=UUID.randomUUID().toString();
        db.update("INSERT INTO crm_mall_import_batches(id,source_name,actor_id,total_rows) VALUES(?,?,?,?)",batch,Objects.toString(file.getOriginalFilename(),"商城导入.xlsx"),actor,rows.size());
        int linked=0,review=0,orders=0;
        for(var row:rows){
            int rowNo=Integer.parseInt(row.get("_row"));
            String nickname=trim(row.get("用户名称")),notes=trim(row.get("客户备注"));
            if(nickname.isEmpty()){
                db.update("INSERT INTO crm_mall_import_rows(batch_id,row_number,outcome,reason) VALUES(?,?,?,?)",batch,rowNo,"REVIEW","商城用户名称为空，未导入会员");
                review++;
                continue;
            }
            String realName=notes.split("[；;，,。]",2)[0].trim();
            if(realName.isEmpty())realName=nickname;
            Long customer=matchCustomer(nickname,realName);
            String external=trim(row.get("订单编号"));
            Long member=resolveMember(actor,customer,nickname,realName,external);
            if(member==null){
                db.update("""
                        INSERT INTO crm_mall_import_rows(batch_id,row_number,nickname,real_name,external_order_id,outcome,reason)
                        VALUES(?,?,?,?,?,'REVIEW','已有会员绑定不一致或匹配不唯一，未更改会员和订单')
                        """,batch,rowNo,nickname,realName,external);
                review++;
                continue;
            }
            BigDecimal returned=decimal(row.get("会员权益已省金额"));
            db.update("""
                    UPDATE crm_mall_members SET nickname=?,real_name=?,notes=CASE WHEN source='ADMIN_EXCEL' THEN ? ELSE notes END,
                        ends_on=?,saved_amount=?,activity_count=?,missed_count=?,revision=revision+1 WHERE id=?
                    """,
                    nickname,realName,notes,date(row.get("会员到期日")),returned,integer(row.get("活动参与次数")),integer(row.get("未中奖次数")),member);
            if(!external.isEmpty()){
                saveOrder(member,row,external);orders++;
            }
            String outcome=customer==null?"REVIEW":"LINKED";
            String reason=customer==null?"未找到唯一客户，或会员已关联其他客户":"按商城昵称和备注姓名匹配客户";
            db.update("INSERT INTO crm_mall_import_rows(batch_id,row_number,nickname,real_name,external_order_id,customer_id,outcome,reason,returned_amount) VALUES(?,?,?,?,?,?,?,?,?)",
                    batch,rowNo,nickname,realName,external.isEmpty()?null:external,customer,outcome,reason,returned);
            if(customer==null)review++;else linked++;
        }
        db.update("UPDATE crm_mall_import_batches SET linked_rows=?,review_rows=? WHERE id=?",linked,review,batch);
        new AuditService(db).record(actor,"mallWorkbookImport","MALL_IMPORT",0L,"导入商城工作簿","CRM_CHANGE","批次 "+batch+"，匹配 "+linked+" 行，待核对 "+review+" 行");
        return Map.of("batch_id",batch,"total_rows",rows.size(),"linked_rows",linked,"review_rows",review,"orders",orders);
    }

    List<Map<String,Object>> history(long actor){access.admin(actor);return db.queryForList("SELECT * FROM crm_mall_import_batches ORDER BY imported_at DESC");}
    List<Map<String,Object>> rows(long actor,String id){access.admin(actor);return db.queryForList("SELECT * FROM crm_mall_import_rows WHERE batch_id=? ORDER BY row_number",id);}

    private Long resolveMember(long actor,Long customer,String nickname,String realName,String external){
        String key=memberKey(nickname,realName);
        if(customer!=null)db.queryForObject("SELECT id FROM crm_customers WHERE id=? FOR UPDATE",Long.class,customer);
        var imported=db.queryForList("""
                SELECT id,customer_id FROM crm_mall_members WHERE source='ADMIN_EXCEL' AND member_no=? FOR UPDATE
                """,key);
        if(customer!=null){
            var bound=db.queryForList("""
                    SELECT id,nickname,real_name FROM crm_mall_members WHERE customer_id=? FOR UPDATE
                    """,customer);
            if(!bound.isEmpty()){
                var current=bound.get(0);
                long id=CrmService.number(current.get("id"));
                if(!imported.isEmpty()&&CrmService.number(imported.get(0).get("id"))!=id)return null;
                if(!nickname.equalsIgnoreCase(Objects.toString(current.get("nickname"),"").trim())||
                        !realName.equalsIgnoreCase(Objects.toString(current.get("real_name"),"").trim()))return null;
                return id;
            }
        }
        if(!imported.isEmpty()){
            if(imported.get(0).get("customer_id")!=null)return null;
            long id=CrmService.number(imported.get(0).get("id"));
            if(customer!=null)db.update("UPDATE crm_mall_members SET customer_id=? WHERE id=?",customer,id);
            return id;
        }
        if(db.queryForObject("""
                SELECT COUNT(*) FROM crm_mall_members WHERE customer_id IS NOT NULL
                  AND LOWER(TRIM(nickname))=LOWER(?) AND LOWER(TRIM(real_name))=LOWER(?)
                """,Integer.class,nickname,realName)>0)return null;
        // An unlinked member from another source needs its own matching order as additional evidence.
        if(!external.isEmpty()){
            var candidates=db.queryForList("""
                    SELECT m.id FROM crm_mall_members m JOIN crm_orders o ON o.mall_member_id=m.id
                    WHERE m.customer_id IS NULL AND o.customer_id IS NULL AND o.external_id=?
                      AND LOWER(TRIM(m.nickname))=LOWER(?) AND LOWER(TRIM(m.real_name))=LOWER(?) FOR UPDATE
                    """,Long.class,external,nickname,realName);
            if(candidates.size()>1)return null;
            if(!candidates.isEmpty()){
                long id=candidates.get(0);
                if(customer!=null)db.update("UPDATE crm_mall_members SET customer_id=? WHERE id=?",customer,id);
                return id;
            }
        }
        db.update("INSERT INTO crm_mall_members(source,member_no,owner_id,customer_id) VALUES('ADMIN_EXCEL',?,?,?)",key,actor,customer);
        return db.queryForObject("SELECT id FROM crm_mall_members WHERE source='ADMIN_EXCEL' AND member_no=?",Long.class,key);
    }

    private Long matchCustomer(String nickname,String realName){
        return db.query("""
                SELECT DISTINCT c.id FROM crm_customers c LEFT JOIN crm_contacts p ON p.customer_id=c.id
                WHERE c.archived=0 AND (LOWER(TRIM(c.name))=LOWER(?) OR LOWER(TRIM(c.name))=LOWER(?)
                    OR LOWER(TRIM(p.name))=LOWER(?) OR LOWER(TRIM(p.name))=LOWER(?))
                """,rs->{if(!rs.next())return null;long id=rs.getLong(1);if(rs.next())return null;return id;},nickname,realName,nickname,realName);
    }
    private void saveOrder(long member,Map<String,String> row,String external){
        var matches=db.queryForList("""
                SELECT o.source,o.mall_member_id,o.customer_id,m.customer_id AS bound_customer
                FROM crm_orders o LEFT JOIN crm_mall_members m ON m.id=o.mall_member_id
                WHERE o.external_id=? AND (o.source='ADMIN_EXCEL' OR o.mall_member_id=?) FOR UPDATE
                """,external,member);
        String source="ADMIN_EXCEL";
        if(matches.isEmpty()){
            db.update("INSERT INTO crm_orders(mall_member_id,source,external_id) VALUES(?,?,?)",member,source,external);
        }else{
            var existing=matches.get(0);
            if(matches.size()!=1||existing.get("mall_member_id")==null||CrmService.number(existing.get("mall_member_id"))!=member
                    ||existing.get("customer_id")!=null&&!Objects.equals(existing.get("customer_id"),existing.get("bound_customer")))
                throw new BusinessException(ErrorCode.CONFLICT,"订单编号重复或指向其他会员："+external);
            source=existing.get("source").toString();
        }
        db.update("""
                UPDATE crm_orders SET recipient=?,recipient_phone=?,recipient_address=?,transaction_no=?,carrier=?,tracking_no=?,
                  product_info=?,order_amount=?,paid_amount=?,status=?,ordered_at=?,payment_status=?,synced_at=CURRENT_TIMESTAMP
                WHERE source=? AND external_id=?
                """,trim(row.get("收货人")),trim(row.get("手机号")),trim(row.get("收货地址")),trim(row.get("交易单号")),
                trim(row.get("快递公司")),trim(row.get("快递单号")),trim(row.get("商品信息")),decimal(row.get("订单金额")),
                decimal(row.get("实付金额")),trim(row.get("订单状态")),dateTime(row.get("下单时间")),trim(row.get("支付状态")),source,external);
    }
    private static String memberKey(String nickname,String name){try{byte[] h=MessageDigest.getInstance("SHA-256").digest((nickname.trim().toLowerCase(Locale.ROOT)+"\n"+name.trim().toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8));return "N-"+HexFormat.of().formatHex(h);}catch(Exception ex){throw new IllegalStateException(ex);}}
    private static String trim(String v){return v==null?"":v.trim();}
    private static BigDecimal decimal(String v){try{return trim(v).isEmpty()?null:new BigDecimal(v.trim().replace(",",""));}catch(Exception e){throw CrmService.invalid("商城金额格式错误："+v);}}
    private static Integer integer(String v){try{return trim(v).isEmpty()?null:new BigDecimal(v.trim()).intValueExact();}catch(Exception e){throw CrmService.invalid("商城次数格式错误："+v);}}
    private static LocalDate date(String v){if(trim(v).isEmpty())return null;try{return LocalDate.parse(v.trim());}catch(Exception ex){try{return LocalDate.of(1899,12,30).plusDays((long)Double.parseDouble(v));}catch(Exception e){throw CrmService.invalid("商城日期格式错误："+v);}}}
    private static LocalDateTime dateTime(String v){if(trim(v).isEmpty())return null;try{return LocalDateTime.parse(v.trim().replace(' ','T'));}catch(Exception ex){try{return date(v).atStartOfDay();}catch(Exception e){throw CrmService.invalid("商城下单时间格式错误："+v);}}}
    private static List<Map<String,String>> parse(byte[] bytes) throws IOException {
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))){Map<String,byte[]> entries=new HashMap<>();long totalBytes=0;int entryCount=0;for(var e=zip.getNextEntry();e!=null;e=zip.getNextEntry()){if(e.isDirectory())continue;if(++entryCount>50)throw CrmService.invalid("工作簿条目过多");java.io.ByteArrayOutputStream bo=new java.io.ByteArrayOutputStream();byte[] buf=new byte[8192];int n;long entrySize=0;while((n=zip.read(buf))>0){entrySize+=n;totalBytes+=n;if(entrySize>20L*1024*1024||totalBytes>80L*1024*1024)throw CrmService.invalid("工作簿解压内容过大");bo.write(buf,0,n);}entries.put(e.getName(),bo.toByteArray());}
            byte[] sheet=entries.get("xl/worksheets/sheet1.xml");if(sheet==null)throw CrmService.invalid("工作簿缺少第一个工作表");
            var strings=new ArrayList<String>();if(entries.containsKey("xl/sharedStrings.xml")){Document d=xml(entries.get("xl/sharedStrings.xml"));NodeList list=d.getElementsByTagNameNS("*","si");for(int i=0;i<list.getLength();i++)strings.add(text((Element)list.item(i)));}
            Document d=xml(sheet);NodeList rowNodes=d.getElementsByTagNameNS("*","row");if(rowNodes.getLength()<1)throw CrmService.invalid("工作表为空");
            Map<Integer,String> headers=new HashMap<>();List<Map<String,String>> result=new ArrayList<>();
            for(int r=0;r<rowNodes.getLength();r++){Element row=(Element)rowNodes.item(r);int number=parseInt(row.getAttribute("r"),r+1);Map<Integer,String> cells=new HashMap<>();NodeList cellNodes=row.getElementsByTagNameNS("*","c");for(int c=0;c<cellNodes.getLength();c++){Element cell=(Element)cellNodes.item(c);int col=column(cell.getAttribute("r"));String value=cellValue(cell,strings);cells.put(col,value);}
                if(r==0){for(var cell:cells.entrySet())headers.put(cell.getKey(),cell.getValue());if(!headers.containsValue("用户名称")||!headers.containsValue("会员权益已省金额"))throw CrmService.invalid("工作簿缺少必需列：用户名称或会员权益已省金额");continue;}
                Map<String,String> mapped=new LinkedHashMap<>();mapped.put("_row",Integer.toString(number));for(var header:headers.entrySet())mapped.put(header.getValue(),cells.getOrDefault(header.getKey(),""));if(mapped.values().stream().anyMatch(v->!trim(v).isEmpty()))result.add(mapped);
            }return result;
        }catch(BusinessException ex){throw ex;}catch(Exception ex){throw new IOException("无法读取商城 xlsx 工作簿",ex);}
    }
    private static Document xml(byte[] b)throws Exception{var f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);return f.newDocumentBuilder().parse(new ByteArrayInputStream(b));}
    private static String cellValue(Element c,List<String> strings){String type=c.getAttribute("t");if("inlineStr".equals(type))return text(c);NodeList values=c.getElementsByTagNameNS("*","v");if(values.getLength()==0)return "";String v=values.item(0).getTextContent();if("s".equals(type))return strings.get(Integer.parseInt(v));return v;}
    private static String text(Element e){StringBuilder b=new StringBuilder();NodeList t=e.getElementsByTagNameNS("*","t");for(int i=0;i<t.getLength();i++)b.append(t.item(i).getTextContent());return b.toString();}
    private static int column(String ref){int n=0;for(char ch:ref.toCharArray()){if(!Character.isLetter(ch))break;n=n*26+Character.toUpperCase(ch)-'A'+1;}return n;}
    private static int parseInt(String value,int fallback){try{return Integer.parseInt(value);}catch(Exception e){return fallback;}}
}

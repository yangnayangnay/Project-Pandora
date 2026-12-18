package com.pandora.backend.crm;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import static com.pandora.backend.crm.CrmService.number;

/** Directory summaries are built only for already authorized customer IDs. */
final class CrmCustomerOverview {
    private final JdbcTemplate db;
    CrmCustomerOverview(JdbcTemplate db) {this.db=db;}

    void enrich(List<Map<String,Object>> records) {
        if(records.isEmpty())return;
        var byId=new HashMap<Long,Map<String,Object>>();
        var tags=new HashMap<Long,List<Map<String,Object>>>();
        var authors=new HashMap<Long,List<Map<String,Object>>>();
        var plans=new HashMap<Long,List<Map<String,Object>>>();
        for(var row:records) {
            long id=number(row.get("id"));
            byId.put(id,row);
            row.put("tags",tags.computeIfAbsent(id,k->new ArrayList<>()));
            row.put("follow_summary",authors.computeIfAbsent(id,k->new ArrayList<>()));
            row.put("open_contacts",plans.computeIfAbsent(id,k->new ArrayList<>()));
            CrmFollowUps.localTimes(row,"created_at");
        }
        var sql=new NamedParameterJdbcTemplate(db);
        var params=Map.of("ids",byId.keySet());
        for(var tag:sql.queryForList("""
                SELECT l.customer_id,t.id,t.name,t.enabled FROM crm_customer_tag_links l
                JOIN crm_customer_tags t ON t.id=l.tag_id WHERE l.customer_id IN (:ids) ORDER BY t.id
                """,params))tags.get(number(tag.get("customer_id"))).add(tag);
        for(var member:sql.queryForList("""
                SELECT customer_id,nickname,ends_on,banquet_used FROM crm_mall_members WHERE customer_id IN (:ids)
                """,params)){
            var row=byId.get(number(member.get("customer_id")));
            row.put("mall_linked",true);
            row.put("mall_nickname",member.get("nickname"));
            row.put("mall_expiry",member.get("ends_on"));
            row.put("banquet_used",member.get("banquet_used"));
        }
        for(var group:sql.queryForList("""
                SELECT f.customer_id,f.author_id,COALESCE(NULLIF(TRIM(u.real_name),''),u.username) AS author_name,
                    COUNT(*) AS follow_count,MAX(f.occurred_at) AS last_at,
                    SUM(CASE WHEN f.outcome='已续费' THEN 1 ELSE 0 END) AS renewals,
                    SUM(CASE WHEN f.outcome='已参加活动' THEN 1 ELSE 0 END) AS events
                FROM crm_followups f JOIN users u ON u.id=f.author_id WHERE f.customer_id IN (:ids)
                GROUP BY f.customer_id,f.author_id,u.real_name,u.username ORDER BY last_at DESC,f.author_id
                """,params)){
            CrmFollowUps.localTimes(group,"last_at");
            long id=number(group.get("customer_id"));
            authors.get(id).add(group);
            var row=byId.get(id);
            row.putIfAbsent("last_follow",group.get("last_at"));
        }
        for(var item:sql.queryForList("""
                SELECT customer_id,author_id,next_at FROM crm_followups
                WHERE customer_id IN (:ids) AND next_at IS NOT NULL AND done_at IS NULL ORDER BY next_at
                """,params)){
            CrmFollowUps.localTimes(item,"next_at");
            long id=number(item.get("customer_id"));
            plans.get(id).add(item);
            byId.get(id).putIfAbsent("next_follow",item.get("next_at"));
        }
        for(var last:sql.queryForList("""
                SELECT customer_id,channel FROM (
                    SELECT customer_id,channel,ROW_NUMBER() OVER(PARTITION BY customer_id ORDER BY occurred_at DESC,id DESC) AS pos
                    FROM crm_followups WHERE customer_id IN (:ids)
                ) ranked WHERE pos=1
                """,params))byId.get(number(last.get("customer_id"))).put("last_channel",last.get("channel"));
    }

    void assign(long customer,List<Long> ids) {
        var previous=db.queryForList("SELECT tag_id FROM crm_customer_tag_links WHERE customer_id=?",Long.class,customer);
        for(long id:ids)if(!previous.contains(id)&&db.queryForObject(
                "SELECT COUNT(*) FROM crm_customer_tags WHERE id=? AND enabled=1",Integer.class,id)!=1)
            throw CrmService.invalid("客户标签已停用或不存在，请刷新");
        db.update("DELETE FROM crm_customer_tag_links WHERE customer_id=?",customer);
        for(long id:ids)db.update("INSERT INTO crm_customer_tag_links(customer_id,tag_id) VALUES(?,?)",customer,id);
    }
}

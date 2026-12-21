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
        var authors=new HashMap<Long,List<Map<String,Object>>>();
        var plans=new HashMap<Long,List<Map<String,Object>>>();
        for(var row:records) {
            long id=number(row.get("id"));
            byId.put(id,row);
            row.put("follow_summary",authors.computeIfAbsent(id,k->new ArrayList<>()));
            row.put("open_contacts",plans.computeIfAbsent(id,k->new ArrayList<>()));
            CrmFollowUps.localTimes(row,"created_at");
        }
        var sql=new NamedParameterJdbcTemplate(db);
        var params=Map.of("ids",byId.keySet());
        for(var member:sql.queryForList("""
                SELECT customer_id,nickname,ends_on,banquet_used,saved_amount FROM crm_mall_members WHERE customer_id IN (:ids)
                """,params)){
            var row=byId.get(number(member.get("customer_id")));
            row.put("mall_linked",true);
            row.put("saved_amount",member.get("saved_amount"));
            row.put("mall_nickname",member.get("nickname"));
            row.put("mall_expiry",member.get("ends_on"));
            row.put("banquet_used",member.get("banquet_used"));
        }
        for(var group:sql.queryForList("""
                SELECT f.customer_id,f.author_id,COALESCE(NULLIF(TRIM(u.real_name),''),u.username) AS author_name,
                    COUNT(*) AS follow_count,MAX(f.occurred_at) AS last_at,
                    SUM(CASE WHEN f.outcome='已续费' THEN 1 ELSE 0 END) AS renewals,
                    SUM(CASE WHEN f.outcome='已参加活动' THEN 1 ELSE 0 END) AS events
                FROM crm_followups f JOIN users u ON u.id=f.author_id WHERE f.deleted_at IS NULL AND f.customer_id IN (:ids)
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
                WHERE deleted_at IS NULL AND customer_id IN (:ids) AND next_at IS NOT NULL AND done_at IS NULL ORDER BY next_at
                """,params)){
            CrmFollowUps.localTimes(item,"next_at");
            long id=number(item.get("customer_id"));
            plans.get(id).add(item);
            byId.get(id).putIfAbsent("next_follow",item.get("next_at"));
        }
        for(var last:sql.queryForList("""
                SELECT customer_id,channel FROM (
                    SELECT customer_id,channel,ROW_NUMBER() OVER(PARTITION BY customer_id ORDER BY occurred_at DESC,id DESC) AS pos
                    FROM crm_followups WHERE deleted_at IS NULL AND customer_id IN (:ids)
                ) ranked WHERE pos=1
                """,params))byId.get(number(last.get("customer_id"))).put("last_channel",last.get("channel"));
    }

}

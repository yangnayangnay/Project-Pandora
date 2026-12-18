package com.pandora.backend.crm;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** Two disjoint sets in one read snapshot. Export scope is independent of profile detail grants. */
final class CrmMallExport {
    private static final String FIELDS = """
            m.id AS member_id,m.nickname,m.real_name,m.ends_on,m.saved_amount,
            m.activity_count,m.missed_count,o.external_id,o.recipient,o.recipient_phone,o.recipient_address,
            o.transaction_no,o.carrier,o.tracking_no,o.product_info,o.order_amount,o.paid_amount,
            o.status,o.ordered_at,o.payment_status
            """;
    private static final String CUSTOMERS = """
            SELECT c.id AS customer_id,c.name,c.notes AS customer_notes,m.notes AS member_notes,
            """ + FIELDS + """
            FROM crm_customers c
            LEFT JOIN crm_mall_members m ON m.customer_id=c.id
            LEFT JOIN crm_orders o ON
                (o.customer_id=c.id OR (o.customer_id IS NULL AND o.mall_member_id=m.id))
            WHERE c.archived=0 AND (:founder OR c.owner_id=:actor OR EXISTS (
                SELECT 1 FROM crm_customer_collaborators x WHERE x.customer_id=c.id AND x.user_id=:actor))
              AND (:owner=0 OR c.owner_id=:owner OR EXISTS (
                SELECT 1 FROM crm_customer_collaborators x WHERE x.customer_id=c.id AND x.user_id=:owner))
              AND (:kind='' OR c.kind=:kind)
              AND (:q='' OR LOCATE(:q,LOWER(c.name))>0 OR LOCATE(:q,c.phone)>0 OR LOCATE(:q,LOWER(c.email))>0)
            ORDER BY c.updated_at DESC,c.id DESC,o.id DESC
            """;
    private static final String MEMBERS = """
            SELECT NULL AS customer_id,NULL AS name,NULL AS customer_notes,
                m.notes AS member_notes,
            """ + FIELDS + """
            FROM crm_mall_members m
            LEFT JOIN crm_orders o ON o.mall_member_id=m.id AND o.customer_id IS NULL
            WHERE m.customer_id IS NULL AND :founder AND (:owner=0 OR m.owner_id=:owner)
              AND (:q='' OR LOCATE(:q,LOWER(m.nickname))>0 OR LOCATE(:q,LOWER(m.real_name))>0
                   OR LOCATE(:q,LOWER(m.member_no))>0)
            ORDER BY m.id DESC,o.id DESC
            """;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final NamedParameterJdbcTemplate db;
    private final List<CrmOrderWorkbook.Row> rows = new ArrayList<>();
    private int linked, mallOnly, customerOnly, orders;

    CrmMallExport(JdbcTemplate db) {
        this.db = new NamedParameterJdbcTemplate(db);
    }

    CrmOrderWorkbook.Export collect(long actor,boolean founder,String query,String kind,Long owner) {
        var params = Map.of("actor",actor,"founder",founder,"owner",owner == null ? 0L : owner,
                "q",Objects.toString(query,"").trim().toLowerCase(Locale.ROOT),"kind",Objects.toString(kind,"").trim());
        db.query(CUSTOMERS,params,new Profiles(false));
        if (founder && (kind == null || kind.isBlank())) db.query(MEMBERS,params,new Profiles(true));
        return new CrmOrderWorkbook.Export(rows,linked,mallOnly,customerOnly,orders);
    }

    private final class Profiles implements RowCallbackHandler {
        private final boolean unlinked;
        private long previous = -1;

        Profiles(boolean unlinked) { this.unlinked = unlinked; }

        @Override public void processRow(ResultSet r) throws SQLException {
            long id = r.getLong(unlinked ? "member_id" : "customer_id");
            boolean hasMember = r.getObject("member_id") != null;
            if (id != previous) {
                if (unlinked) mallOnly++;
                else if (hasMember) linked++;
                else customerOnly++;
                previous = id;
            }
            var remarks = new LinkedHashSet<String>();
            for (String key : List.of("real_name","name","member_notes","customer_notes")) {
                String value = r.getString(key);
                if (value != null && !value.isBlank()) remarks.add(value.trim());
            }
            if (r.getString("external_id") != null) orders++;
            var time = r.getTimestamp("ordered_at");
            String status = r.getString("status");
            String payment = r.getString("payment_status");
            if (payment == null && status != null &&
                    Set.of("已支付","待支付","未支付","支付中","支付失败","部分支付","已退款").contains(status.trim()))
                payment = status.trim();
            rows.add(new CrmOrderWorkbook.Row(r.getString("nickname"),r.getString("ends_on"),
                    String.join("；",remarks),r.getBigDecimal("saved_amount"),r.getBigDecimal("activity_count"),
                    r.getBigDecimal("missed_count"),r.getString("external_id"),r.getString("recipient"),
                    r.getString("recipient_phone"),r.getString("recipient_address"),
                    r.getString("transaction_no"),r.getString("carrier"),r.getString("tracking_no"),r.getString("product_info"),
                    r.getBigDecimal("order_amount"),r.getBigDecimal("paid_amount"),status,
                    time == null ? null : TIME.format(time.toLocalDateTime()),payment,
                    unlinked ? "仅商城会员" : hasMember ? "已关联" : "仅客户档案"));
        }
    }
}

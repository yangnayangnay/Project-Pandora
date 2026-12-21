package com.pandora.backend.crm;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.pandora.backend.audit.AuditService;
import com.pandora.backend.common.BusinessException;
import com.pandora.backend.common.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

final class CrmMallMembers {
    private final JdbcTemplate db;
    private final CrmAccess access;

    CrmMallMembers(JdbcTemplate db, CrmAccess access) {
        this.db = db;
        this.access = access;
    }

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Member(@NotBlank @Size(max=64) String source, @NotBlank @Size(max=128) String memberNo,
                  @Size(max=120) String nickname, @Size(max=120) String realName, @Size(max=2000) String notes,
                  LocalDate endsOn, @PositiveOrZero @Digits(integer=14,fraction=2) BigDecimal savedAmount,
                  @PositiveOrZero Integer activityCount, @PositiveOrZero Integer missedCount,
                  Boolean banquetUsed, @Positive Long ownerId, @PositiveOrZero Long revision,
                  List<@NotNull @Valid Order> orders) {}

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    record Order(@NotBlank @Size(max=128) String externalId, @Size(max=120) String recipient,
                 @Size(max=32) String recipientPhone, @Size(max=300) String recipientAddress,
                 @Size(max=128) String transactionNo, @Size(max=120) String carrier,
                 @Size(max=128) String trackingNo, @Size(max=2000) String productInfo,
                 @Digits(integer=14,fraction=2) BigDecimal orderAmount,
                 @Digits(integer=14,fraction=2) BigDecimal paidAmount,
                 @Size(max=40) String status, LocalDateTime orderedAt, @Size(max=40) String paymentStatus) {}

    // Each intake supplies a member snapshot. Omitted orders remain in the local archive.
    Map<String, Long> register(long actor, Member input) {
        access.require(CrmAccess.customerManager(access.role(actor)));
        String source = input.source().trim();
        String number = input.memberNo().trim();
        var previous = db.queryForList("""
                SELECT id, customer_id, revision,banquet_used FROM crm_mall_members
                WHERE source=? AND member_no=? FOR UPDATE
                """, source, number);
        long owner = input.ownerId() == null ? actor : input.ownerId();
        access.creator(owner);
        long member;
        long revision;
        try {
            if (previous.isEmpty()) {
                if (input.revision() != null) throw conflict();
                var key = new GeneratedKeyHolder();
                db.update(connection -> {
                    var statement = connection.prepareStatement("""
                            INSERT INTO crm_mall_members(source,member_no,owner_id) VALUES(?,?,?)
                            """, new String[]{"id"});
                    statement.setString(1, source);
                    statement.setString(2, number);
                    statement.setLong(3, owner);
                    return statement;
                }, key);
                member = key.getKey().longValue();
                revision = 0;
            } else {
                var existing = previous.get(0);
                if (!Objects.equals(input.revision(), ((Number)existing.get("revision")).longValue())) throw conflict();
                member = ((Number)existing.get("id")).longValue();
                if (existing.get("customer_id") instanceof Number customer) {
                    access.require(access.customer(actor, customer.longValue(), true));
                    if(input.banquetUsed()!=null && existing.get("banquet_used")!=null &&
                            !Objects.equals(input.banquetUsed(),existing.get("banquet_used")))
                        throw CrmService.invalid("已关联会员请在客户档案核实并更正宴请状态");
                }
                revision = input.revision() + 1;
            }
            db.update("""
                    UPDATE crm_mall_members SET nickname=?,real_name=?,notes=?,ends_on=?,saved_amount=?,
                        activity_count=?,missed_count=?,banquet_used=COALESCE(?,banquet_used),owner_id=COALESCE(?,owner_id),revision=?
                    WHERE id=?
                    """, input.nickname(), input.realName(), input.notes(), input.endsOn(), input.savedAmount(),
                    input.activityCount(), input.missedCount(), input.banquetUsed(), input.ownerId(), revision, member);
            var orderNumbers = new HashSet<String>();
            if (input.orders() != null) {
                for (var order : input.orders()) {
                    if (!orderNumbers.add(order.externalId().trim())) throw CrmService.invalid("订单编号重复");
                    saveOrder(member, source, order);
                }
            }
        } catch (DuplicateKeyException duplicate) {
            throw conflict();
        }
        new AuditService(db).record(actor, "mallRegister", "MALL_MEMBER", member,
                "登记商城资料", "CRM_CHANGE", "登记商城会员 #" + member);
        return Map.of("id", member, "revision", revision);
    }

    private void saveOrder(long member, String source, Order order) {
        String externalId = order.externalId().trim();
        var records = db.queryForList("""
                SELECT mall_member_id FROM crm_orders WHERE source=? AND external_id=? FOR UPDATE
                """, Long.class, source, externalId);
        if (records.isEmpty()) {
            db.update("INSERT INTO crm_orders(mall_member_id,source,external_id) VALUES(?,?,?)",
                    member, source, externalId);
        } else if (!Objects.equals(records.get(0), member)) {
            throw new BusinessException(ErrorCode.CONFLICT, "同一来源的订单已登记在其他档案，请核对订单编号");
        }
        db.update("""
                UPDATE crm_orders SET recipient=?,recipient_phone=?,recipient_address=?,transaction_no=?,
                    carrier=?,tracking_no=?,product_info=?,order_amount=?,paid_amount=?,status=?,ordered_at=?,payment_status=?
                WHERE source=? AND external_id=? AND mall_member_id=?
                """, order.recipient(), order.recipientPhone(), order.recipientAddress(), order.transactionNo(),
                order.carrier(), order.trackingNo(), order.productInfo(), order.orderAmount(), order.paidAmount(),
                order.status(), order.orderedAt(), order.paymentStatus(), source, externalId, member);
    }

    void populate(long customer, Map<String,Object> detail) {
        var members = db.queryForList("""
                SELECT id,source,member_no,nickname,real_name,notes,ends_on,saved_amount,banquet_used,revision
                FROM crm_mall_members WHERE customer_id=?
                """, customer);
        if (!members.isEmpty() && !Boolean.TRUE.equals(detail.get("can_contact"))) members.get(0).remove("notes");
        detail.put("mall_member", members.isEmpty() ? Map.of() : members.get(0));
        if (!Boolean.TRUE.equals(detail.get("can_order"))) {
            detail.put("orders", List.of());
            return;
        }
        var orders = db.queryForList("""
                SELECT o.*,EXISTS(
                    SELECT 1 FROM crm_mall_import_rows r WHERE r.external_order_id=o.external_id
                      AND r.customer_id=m.customer_id AND r.outcome='LINKED'
                      AND LOWER(r.nickname)=LOWER(m.nickname) AND LOWER(r.real_name)=LOWER(m.real_name)
                ) AS excel_imported
                FROM crm_orders o LEFT JOIN crm_mall_members m ON m.id=o.mall_member_id
                WHERE o.customer_id=? OR (o.customer_id IS NULL AND m.customer_id=?) ORDER BY o.id DESC
                """, customer, customer);
        if (!Boolean.TRUE.equals(detail.get("can_contact"))) {
            for (var order : orders) {
                order.remove("recipient");
                order.remove("recipient_phone");
                order.remove("recipient_address");
            }
        }
        detail.put("orders", orders);
    }

    List<Map<String,Object>> candidates(long actor, long customer, String query) {
        access.require(access.customer(actor, customer, true));
        String term = query.trim().toLowerCase(Locale.ROOT);
        if (term.isEmpty()) return List.of();
        boolean founder = CrmAccess.customerManager(access.role(actor));
        return db.queryForList("""
                SELECT * FROM (
                    SELECT m.id,m.source,m.member_no,m.nickname,m.real_name,m.revision,
                           CASE WHEN m.owner_id=? OR g.id IS NOT NULL THEN m.notes END AS notes
                    FROM crm_mall_members m
                    LEFT JOIN crm_grants g ON g.resource_type='MALL_MEMBER' AND g.resource_id=m.id
                        AND g.user_id=? AND g.permission='CONTACT'
                    WHERE m.customer_id IS NULL AND (m.owner_id=? OR ?)
                ) candidates
                WHERE LOCATE(?,LOWER(member_no))>0 OR LOCATE(?,LOWER(nickname))>0 OR
                      LOCATE(?,LOWER(real_name))>0 OR LOCATE(?,LOWER(notes))>0
                ORDER BY CASE WHEN LOWER(member_no)=? THEN 0 ELSE 1 END, id LIMIT 50
                """, actor, actor, actor, founder, term, term, term, term, term);
    }

    void link(long actor, long customer, long member, long revision, long memberRevision) {
        var customers = db.queryForList("SELECT revision FROM crm_customers WHERE id=? AND archived=0 FOR UPDATE",
                Long.class, customer);
        access.require(!customers.isEmpty() && access.customer(actor, customer, true));
        if (customers.get(0) != revision) throw conflict();
        boolean founder = CrmAccess.customerManager(access.role(actor));
        try {
            int updated = db.update("""
                    UPDATE crm_mall_members SET customer_id=?,revision=revision+1
                    WHERE id=? AND customer_id IS NULL AND revision=? AND (owner_id=? OR ?)
                    """, customer, member, memberRevision, actor, founder);
            if (updated != 1) throw conflict();
        } catch (DuplicateKeyException duplicate) {
            throw conflict();
        }
        db.update("UPDATE crm_customers SET revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE id=?", customer);
        new AuditService(db).record(actor, "linkMallMember", "CUSTOMER", customer,
                "关联商城会员", "CRM_CHANGE", "关联商城会员 #" + member + " 至客户 #" + customer);
    }

    private static BusinessException conflict() {
        return new BusinessException(ErrorCode.CONFLICT, "客户或商城会员已变更，请刷新后核对关联");
    }
}

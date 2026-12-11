package com.pandora.backend.user;

import com.pandora.backend.audit.Auditable;
import com.pandora.backend.common.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/user")
@PreAuthorize("hasAnyRole('ADMIN','FOUNDER')")
public class PersonnelController {
    @org.springframework.beans.factory.annotation.Autowired
    private AccountDepartureService departureService;
    private final JdbcTemplate db;
    public PersonnelController(JdbcTemplate db) { this.db = db; }

    @GetMapping("/directory/options")
    public ApiResponse<Map<String, Object>> options() {
        return ApiResponse.success(Map.of(
                "departments", db.queryForList("SELECT id, name FROM departments WHERE deleted = 0 ORDER BY name"),
                "teams", db.queryForList("SELECT id, name, department_id FROM teams WHERE deleted = 0 ORDER BY name")));
    }

    @PostMapping("/departments")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    @Auditable(operationType = "DEPARTMENT_CREATE", targetType = "DEPARTMENT")
    public ApiResponse<Map<String, Object>> createDepartment(@RequestBody Map<String, Object> body) {
        String name = departmentName(body.get("name"));
        if (!db.queryForList("SELECT id FROM departments WHERE name=? AND deleted=0", Long.class, name).isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "部门名称已存在");
        }
        var key = new org.springframework.jdbc.support.GeneratedKeyHolder();
        db.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO departments(name) VALUES (?)", new String[]{"id"});
            statement.setString(1, name);
            return statement;
        }, key);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", Objects.requireNonNull(key.getKey()).longValue());
        result.put("name", name);
        return ApiResponse.success(result);
    }

    @PutMapping("/departments/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    @Auditable(operationType = "DEPARTMENT_UPDATE", targetType = "DEPARTMENT")
    public ApiResponse<Void> updateDepartment(@PathVariable long id, @RequestBody Map<String, Object> body) {
        String name = departmentName(body.get("name"));
        if (!db.queryForList("SELECT id FROM departments WHERE id=? AND deleted=0", Long.class, id).contains(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "部门不存在");
        }
        if (!db.queryForList("SELECT id FROM departments WHERE name=? AND id<>? AND deleted=0", Long.class, name, id).isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "部门名称已存在");
        }
        db.update("UPDATE departments SET name=?, updated_at=CURRENT_TIMESTAMP WHERE id=? AND deleted=0", name, id);
        return ApiResponse.success();
    }

    @DeleteMapping("/departments/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    @Auditable(operationType = "DEPARTMENT_DELETE", targetType = "DEPARTMENT")
    public ApiResponse<Void> deleteDepartment(@PathVariable long id) {
        if (db.queryForList("SELECT id FROM departments WHERE id=? AND deleted=0", Long.class, id).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "部门不存在");
        }
        if (!db.queryForList("SELECT id FROM users WHERE department_id=? AND role NOT IN ('ADMIN','FOUNDER') AND deleted=0", Long.class, id).isEmpty()
                || !db.queryForList("SELECT id FROM teams WHERE department_id=? AND deleted=0", Long.class, id).isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "部门仍有人员或团队，无法删除");
        }
        db.update("UPDATE departments SET deleted=1, updated_at=CURRENT_TIMESTAMP WHERE id=?", id);
        return ApiResponse.success();
    }

    private String departmentName(Object raw) {
        if (!(raw instanceof String value) || value.trim().isEmpty() || value.trim().length() > 128) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "部门名称长度应为1至128个字符");
        }
        return value.trim();
    }

    @PostMapping("/teams")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    @Auditable(operationType = "TEAM_CREATE", targetType = "TEAM")
    public ApiResponse<Map<String, Object>> createTeam(@RequestBody Map<String, Object> body) {
        String name = teamName(body.get("name"));
        Long departmentId = requiredDepartmentId(body.get("departmentId"));
        requireDepartment(departmentId);
        requireUniqueTeamName(name, departmentId, null);
        var key = new org.springframework.jdbc.support.GeneratedKeyHolder();
        db.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO teams(name,department_id) VALUES (?,?)", new String[]{"id"});
            statement.setString(1, name);
            statement.setLong(2, departmentId);
            return statement;
        }, key);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", Objects.requireNonNull(key.getKey()).longValue());
        result.put("name", name);
        result.put("department_id", departmentId);
        return ApiResponse.success(result);
    }

    @PutMapping("/teams/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    @Auditable(operationType = "TEAM_UPDATE", targetType = "TEAM")
    public ApiResponse<Void> updateTeam(@PathVariable long id, @RequestBody Map<String, Object> body) {
        String name = teamName(body.get("name"));
        Long departmentId = requiredDepartmentId(body.get("departmentId"));
        List<Map<String, Object>> rows = db.queryForList(
                "SELECT department_id FROM teams WHERE id=? AND deleted=0 FOR UPDATE", id);
        if (rows.isEmpty()) throw new BusinessException(ErrorCode.NOT_FOUND, "团队不存在");
        requireDepartment(departmentId);
        Long originalDepartment = rows.get(0).get("department_id") instanceof Number value
                ? value.longValue() : null;
        if (!Objects.equals(originalDepartment, departmentId)
                && !db.queryForList("SELECT id FROM users WHERE team_id=? AND role IN ('TEAM_LEADER','EMPLOYEE') AND deleted=0", Long.class, id).isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "团队仍有成员，不能直接更换所属部门");
        }
        requireUniqueTeamName(name, departmentId, id);
        db.update("UPDATE teams SET name=?,department_id=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND deleted=0",
                name, departmentId, id);
        return ApiResponse.success();
    }

    @DeleteMapping("/teams/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    @Auditable(operationType = "TEAM_DELETE", targetType = "TEAM")
    public ApiResponse<Void> deleteTeam(@PathVariable long id) {
        if (db.queryForList("SELECT id FROM teams WHERE id=? AND deleted=0", Long.class, id).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!db.queryForList("SELECT id FROM users WHERE team_id=? AND role IN ('TEAM_LEADER','EMPLOYEE') AND deleted=0", Long.class, id).isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "团队仍有成员，无法删除");
        }
        db.update("UPDATE teams SET deleted=1,updated_at=CURRENT_TIMESTAMP WHERE id=?", id);
        return ApiResponse.success();
    }

    private String teamName(Object raw) {
        if (!(raw instanceof String value) || value.trim().isEmpty() || value.trim().length() > 128) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "团队名称长度应为1至128个字符");
        }
        return value.trim();
    }

    private Long requiredDepartmentId(Object raw) {
        Long value = id(raw);
        if (value == null) throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择所属部门");
        return value;
    }

    private void requireDepartment(Long departmentId) {
        if (db.queryForList("SELECT id FROM departments WHERE id=? AND deleted=0", Long.class, departmentId).isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "所属部门不存在");
        }
    }

    private void requireUniqueTeamName(String name, Long departmentId, Long excludedId) {
        List<Long> matches = excludedId == null
                ? db.queryForList("SELECT id FROM teams WHERE name=? AND department_id=? AND deleted=0",
                    Long.class, name, departmentId)
                : db.queryForList("SELECT id FROM teams WHERE name=? AND department_id=? AND id<>? AND deleted=0",
                    Long.class, name, departmentId, excludedId);
        if (!matches.isEmpty()) throw new BusinessException(ErrorCode.BAD_REQUEST, "该部门已存在同名团队");
    }

    @GetMapping("/directory")
    public ApiResponse<List<Map<String, Object>>> directory() {
        var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        boolean administrator = authentication != null && !db.queryForList(
                "SELECT id FROM users WHERE id=? AND role='ADMIN' AND deleted=0", Long.class,
                authentication.getPrincipal()).isEmpty();
        List<Map<String, Object>> users = db.queryForList("SELECT u.id, u.username, u.real_name, u.role, u.email, u.phone, u.id_card, " +
                "u.birthday, u.department_id, u.team_id, u.avatar, u.approval_status, u.created_at, u.updated_at, " +
                "d.name AS department_name, t.name AS team_name FROM users u LEFT JOIN departments d ON d.id = u.department_id " +
                "LEFT JOIN teams t ON t.id = u.team_id WHERE u.deleted = 0 ORDER BY u.id");
        List<Map<String, Object>> relations = new OrganizationHierarchy(db).relations();
        if (!administrator) users.removeIf(user -> "ADMIN".equals(user.get("role")));
        for (Map<String, Object> user : users) {
            OrganizationRules.normalize(user);
            Object id = user.get("id");
            user.put("superiors", relations.stream().filter(r -> Objects.equals(r.get("subordinate_id"), id)).toList());
            user.put("subordinates", relations.stream().filter(r -> Objects.equals(r.get("superior_id"), id)).toList());
        }
        return ApiResponse.success(users);
    }

    @PostMapping("/{id}/departure")
    @PreAuthorize("hasRole('ADMIN')")
    @Auditable(operationType = "USER_DEPARTURE", targetType = "USER")
    public ApiResponse<Void> departure(Authentication auth, @PathVariable("id") long id, @RequestBody(required=false) Map<String,Object> body) {
        departureService.depart(((Number) auth.getPrincipal()).longValue(), id,body==null?Map.of():body);
        return ApiResponse.success();
    }
    @GetMapping("/{id}/departure-preview")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String,Object>> departurePreview(Authentication auth,@PathVariable("id") long id) {
        return ApiResponse.success(departureService.preview(((Number)auth.getPrincipal()).longValue(),id));
    }

    @PutMapping("/{id}/employment")
    // A restore always keeps the original account ID and work ownership.
    @Transactional
    @Auditable(operationType = "USER_EMPLOYMENT_UPDATE", targetType = "USER")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> employment(Authentication auth, @PathVariable long id, @RequestBody Map<String, Object> body) {
        String role = Objects.toString(body.get("role"), "");
        if (!OrganizationRules.isBusinessRole(role)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请选择有效职级");
        }
        if (!Set.of("role", "departmentId", "teamId", "superiorId").containsAll(body.keySet())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的人员调整字段");
        }
        List<Map<String, Object>> target = db.queryForList("SELECT role FROM users WHERE id = ? AND deleted = 0 FOR UPDATE", id);
        if (target.isEmpty()) throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        if ("ADMIN".equals(target.get(0).get("role"))) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "管理员账号不参与公司岗位调整");
        }
        Long department = OrganizationRules.hasDepartment(role) ? id(body.get("departmentId")) : null;
        Long team = OrganizationRules.hasTeam(role) ? id(body.get("teamId")) : null;
        // Older clients may still send superiorId; it cannot override the derived relationship.
        if (OrganizationRules.hasDepartment(role) && department == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "必须为人员分配部门");
        }
        if (OrganizationRules.hasTeam(role) && team == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "请为团队负责人或员工选择团队");
        }
        if (department != null && db.queryForList("SELECT id FROM departments WHERE id = ? AND deleted = 0", Long.class, department).isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "部门不存在");
        }
        if (team != null && db.queryForList("SELECT id FROM teams WHERE id = ? AND department_id = ? AND deleted = 0", Long.class, team, department).isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "团队与部门不匹配");
        }
        var relationships = new OrganizationHierarchy(db);
        var before = relationships.snapshot();
        db.update("UPDATE users SET role = ?, department_id = ?, team_id = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?", role, department, team, id);
        relationships.synchronize(before, id);
        return ApiResponse.success();
    }

    private Long id(Object value) {
        if (value == null || value.toString().isBlank()) return null;
        try { return Long.valueOf(value.toString()); }
        catch (NumberFormatException e) { throw new BusinessException(ErrorCode.BAD_REQUEST, "人员或组织编号格式错误"); }
    }

    @GetMapping("/archived")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<Map<String, Object>>> archived() {
        return ApiResponse.success(db.queryForList("SELECT u.id,u.username,u.real_name,u.role,u.department_id,u.team_id,u.updated_at, "
                + "d.name AS department_name,t.name AS team_name, "
                + "(SELECT COUNT(*) FROM tasks t WHERE t.assignee_id=u.id AND t.deleted=0) AS task_count, "
                + "(SELECT COUNT(*) FROM work_logs l WHERE l.user_id=u.id AND l.deleted=0) AS log_count "
                + "FROM users u LEFT JOIN departments d ON d.id=u.department_id LEFT JOIN teams t ON t.id=u.team_id "
                + "WHERE u.deleted=1 AND u.role<>'ADMIN' ORDER BY u.updated_at DESC,u.id"));
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    @Auditable(operationType = "USER_RESTORE", targetType = "USER")
    public ApiResponse<Void> restore(Authentication auth, @PathVariable long id, @RequestBody Map<String,Object> body) {
        var old=db.queryForList("SELECT id,role FROM users WHERE id=? AND deleted=1 FOR UPDATE",id);
        if(old.isEmpty()) throw new BusinessException(ErrorCode.USER_NOT_FOUND,"离职账号不存在或已经恢复");
        if("ADMIN".equals(old.get(0).get("role"))) throw new BusinessException(ErrorCode.FORBIDDEN);
        if(!db.queryForList("SELECT active.id FROM users active JOIN users old ON old.id=? "
                + "WHERE active.deleted=0 AND ((old.id_card IS NOT NULL AND old.id_card<>'' AND UPPER(active.id_card)=UPPER(old.id_card)) "
                + "OR (old.email IS NOT NULL AND old.email<>'' AND LOWER(active.email)=LOWER(old.email)))",Long.class,id).isEmpty())
            throw new BusinessException(ErrorCode.CONFLICT,"身份证或邮箱已被在职账号使用，请先核对账号归属");
        db.update("UPDATE users SET deleted=0,approval_status='APPROVED',updated_at=CURRENT_TIMESTAMP WHERE id=?",id);
        return employment(auth,id,body);
    }
}

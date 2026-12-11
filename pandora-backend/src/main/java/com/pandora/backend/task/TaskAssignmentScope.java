package com.pandora.backend.task;

import com.pandora.backend.hierarchy.HierarchyService;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

final class TaskAssignmentScope {
    private TaskAssignmentScope() {}

    static List<Long> candidateIds(long actor, String role, JdbcTemplate db, HierarchyService hierarchy) {
        if (TaskChangeService.exempt(role)) {
            return db.queryForList(
                    "SELECT id FROM users WHERE deleted=0 AND approval_status='APPROVED' AND role<>'ADMIN'",
                    Long.class);
        }
        if ("DEPT_HEAD".equals(role) || "TEAM_LEADER".equals(role)) {
            var ids = new LinkedHashSet<>(hierarchy.getSubordinateIds(actor));
            ids.add(actor);
            return new ArrayList<>(ids);
        }
        return List.of(actor);
    }
}

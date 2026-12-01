package com.pandora.backend.audit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;

/**
 * 审计切面——自动记录所有写操作（POST/PUT/DELETE/PATCH）的审计日志。
 * 使用 Spring AOP 实现，无需在业务代码中手动调用。
 * 被 Spring 容器自动注册。
 */
@Aspect
@Component
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);

    @Autowired
    private AuditService auditService;

    /**
     * 拦截所有 RestController 中的写操作方法。
     * 切点表达式：@RestController 类中的 @PostMapping/@PutMapping/@DeleteMapping/@PatchMapping 方法。
     *
     * @param joinPoint 连接点
     * @return 方法执行结果
     * @throws Throwable 方法执行异常
     */
    @Around("@within(org.springframework.web.bind.annotation.RestController) && " +
            "(@annotation(org.springframework.web.bind.annotation.PostMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.PutMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.DeleteMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.PatchMapping))")
    public Object auditWriteOperation(ProceedingJoinPoint joinPoint) throws Throwable {
        Object result = joinPoint.proceed();

        Object body=result instanceof org.springframework.http.ResponseEntity<?> response ? response.getBody() : result;
        if(result instanceof org.springframework.http.ResponseEntity<?> response && !response.getStatusCode().is2xxSuccessful()) return result;
        if(body instanceof com.pandora.backend.common.ApiResponse<?> response && response.getCode()!=200) return result;

        try {
            recordAuditLog(joinPoint);
        } catch (Exception e) {
            log.error("审计日志写入失败: {}", e.getMessage());
        }

        return result;
    }

    /**
     * 记录审计日志。
     * 包含：操作者ID、方法名、目标类型、目标ID、操作详情、操作类型、操作内容。
     * 敏感操作（密码相关）不记录详细参数。
     */
    private void recordAuditLog(ProceedingJoinPoint joinPoint) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Long)) return;

        Long operatorId = (Long) auth.getPrincipal();
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        String methodName = method.getName();

        Auditable auditable = method.getAnnotation(Auditable.class);
        String operationType = null;
        String targetType = "UNKNOWN";

        if (auditable != null) {
            operationType = auditable.operationType();
            targetType = auditable.targetType();
        }

        // These records are written with business details inside the account transaction.
        if ("USER_CREATE".equals(operationType) || "USER_DEPARTURE".equals(operationType)) return;
        if(method.getDeclaringClass().getPackageName().startsWith("com.pandora.backend.crm")) return; // CRM records sanitized transactional summaries itself.

        Long targetId = extractTargetId(method, joinPoint.getArgs());
        // 敏感操作：密码相关、登录、注册、创建用户
        boolean sensitive = methodName.toLowerCase(java.util.Locale.ROOT).contains("password")
                || methodName.equals("login") || methodName.equals("register") || methodName.equals("createUser");
        String operationContent = sensitive ? "账户安全操作（不记录密码）" : buildOperationContent(joinPoint.getArgs());
        String detail = sensitive ? "[REDACTED]" : Arrays.toString(joinPoint.getArgs());
        if (detail.length() > 500) detail = detail.substring(0, 500) + "...";

        auditService.record(operatorId, methodName, targetType, targetId, detail, operationType, operationContent);
    }

    /**
     * 从方法参数中提取目标ID。
     * 查找第一个 Long 或 Number 类型的参数。
     */
    private Long extractTargetId(Method method, Object[] args) {
        Parameter[] params = method.getParameters();
        for (int i = 0; i < params.length && i < args.length; i++) {
            Object arg = args[i];
            if (arg == null) continue;
            if (arg instanceof Long) return (Long) arg;
            if (arg instanceof Number) return ((Number) arg).longValue();
        }
        return null;
    }

    /**
     * 构建操作内容字符串。
     * 截断过长的参数。
     */
    private String buildOperationContent(Object[] args) {
        if (args == null || args.length == 0) return null;
        StringBuilder sb = new StringBuilder();
        for (Object arg : args) {
            if (arg == null) continue;
            if (sb.length() > 0) sb.append(", ");
            String str = arg.toString();
            if (str.length() > 200) str = str.substring(0, 200) + "...";
            sb.append(str);
        }
        return sb.length() == 0 ? null : sb.toString();
    }
}

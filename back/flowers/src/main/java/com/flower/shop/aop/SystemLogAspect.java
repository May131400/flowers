package com.flower.shop.aop;

import com.flower.shop.service.SystemLogService;
import com.flower.shop.utils.AuthUtil;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

@Aspect
@Component
public class SystemLogAspect {

    @Autowired
    private SystemLogService systemLogService;

    // 切入点：只记录重要操作，不包括订单模块
    @Pointcut("execution(* com.flower.shop.controller.admin.*.*(..)) && " +
            "(execution(* *..create*(..)) || " +
            " execution(* *..update*(..)) || " +
            " execution(* *..delete*(..)) || " +
            " execution(* *..save*(..)) || " +
            " execution(* *..login*(..)) || " +
            " execution(* *..logout*(..))) && " +
            "!execution(* com.flower.shop.controller.admin.AdminOrderController.*(..))")
    public void adminImportantOperations() {}

    // 成功时记录日志
    @AfterReturning(pointcut = "adminImportantOperations()", returning = "result")
    public void logSuccess(JoinPoint joinPoint, Object result) {
        try {
            String methodName = joinPoint.getSignature().getName();
            String className = joinPoint.getTarget().getClass().getSimpleName();
            HttpServletRequest request = getHttpServletRequest();
            HttpSession session = request != null ? request.getSession(false) : null;

            // 获取当前操作者
            String operator = "系统";
            if (session != null) {
                operator = AuthUtil.getCurrentOperator(session);
            }

            systemLogService.log("info",
                    "操作成功: " + className + "." + methodName,
                    getModuleFromClassName(className),
                    operator,
                    request);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 异常时记录日志
    @AfterThrowing(pointcut = "adminImportantOperations()", throwing = "error")
    public void logError(JoinPoint joinPoint, Throwable error) {
        try {
            String methodName = joinPoint.getSignature().getName();
            String className = joinPoint.getTarget().getClass().getSimpleName();
            HttpServletRequest request = getHttpServletRequest();
            HttpSession session = request != null ? request.getSession(false) : null;

            // 获取当前操作者
            String operator = "系统";
            if (session != null) {
                operator = AuthUtil.getCurrentOperator(session);
            }

            systemLogService.log("error",
                    "操作异常: " + className + "." + methodName + " - " + error.getMessage(),
                    getModuleFromClassName(className),
                    operator,
                    request);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 获取HTTP请求对象
     */
    private HttpServletRequest getHttpServletRequest() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            return attributes != null ? attributes.getRequest() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从类名获取模块名称
     */
    private String getModuleFromClassName(String className) {
        if (className.contains("UserController")) return "user";
        if (className.contains("FlowerController")) return "flower";
        if (className.contains("CategoryController")) return "category";
        if (className.contains("AnnouncementController")) return "announcement";
        if (className.contains("SystemController")) return "system";
        if (className.contains("SettingsController")) return "settings";
        if (className.contains("BackupController")) return "backup";
        if (className.contains("PaymentController")) return "payment";
        return "system";
    }
}
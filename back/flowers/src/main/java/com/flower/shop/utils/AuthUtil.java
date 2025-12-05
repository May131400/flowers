package com.flower.shop.utils;

import com.flower.shop.entity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.http.HttpSession;

public class AuthUtil {

    private static final Logger logger = LoggerFactory.getLogger(AuthUtil.class);

    /**
     * 检查管理员权限
     */
    public static boolean checkAdminPermission(HttpSession session) {
        User user = (User) session.getAttribute("user");
        logger.info("权限检查 - Session ID: {}, User: {}, Role: {}, Status: {}",
                session.getId(),
                user != null ? user.getUsername() : "null",
                user != null ? user.getRole() : "null",
                user != null ? user.getStatus() : "null");

        boolean hasPermission = user != null && "admin".equals(user.getRole()) && "active".equals(user.getStatus());
        logger.info("权限检查结果: {}", hasPermission);

        return hasPermission;
    }

    /**
     * 获取当前管理员用户
     */
    public static User getCurrentAdmin(HttpSession session) {
        return (User) session.getAttribute("user");
    }

    /**
     * 检查普通用户权限
     */
    public static boolean checkUserPermission(HttpSession session) {
        User user = (User) session.getAttribute("user");
        return user != null && "user".equals(user.getRole()) && "active".equals(user.getStatus());
    }

    /**
     * 获取当前操作者（简单版本）
     */
    public static String getCurrentOperator(HttpSession session) {
        if (session != null) {
            User user = (User) session.getAttribute("user");
            return user != null ? user.getUsername() : "system";
        }
        return "system";
    }
}
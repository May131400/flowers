package com.flower.shop.Interceptor;

import com.flower.shop.entity.User;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        
        // 拦截所有/admin开头的请求（排除/admin/login）
        if (uri.startsWith("/admin") && !uri.equals("/admin/login")) {
            HttpSession session = request.getSession(false);
            if (session == null) {
                response.sendRedirect("/admin/login?error=请先登录");
                return false;
            }
            
            User user = (User) session.getAttribute("user");
            if (user == null || !"admin".equals(user.getRole())) {
                response.sendRedirect("/admin/login?error=权限不足，请使用管理员账户登录");
                return false;
            }
            
            // 检查用户状态
            if ("disabled".equals(user.getStatus())) {
                session.invalidate();
                response.sendRedirect("/admin/login?error=您的账户已被禁用");
                return false;
            }
        }
        return true;
    }
}
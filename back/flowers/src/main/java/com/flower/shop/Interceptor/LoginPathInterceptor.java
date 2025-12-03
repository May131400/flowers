package com.flower.shop.Interceptor;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
public class LoginPathInterceptor implements HandlerInterceptor {
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        
        String requestURI = request.getRequestURI();
        
        // 如果访问的是 /user/login，重定向到 /login
        if ("/user/login".equals(requestURI)) {
            String queryString = request.getQueryString();
            String redirectUrl = "/login" + (queryString != null ? "?" + queryString : "");
            response.sendRedirect(redirectUrl);
            return false;
        }
        
        return true;
    }
}
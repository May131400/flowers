package com.flower.shop.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import javax.servlet.http.HttpServletRequest;

@Controller
public class LoginRedirectController {

    // 使用不同的路径避免冲突
    @GetMapping("/redirect/user/login")
    public String redirectUserLogin(HttpServletRequest request) {
        String queryString = request.getQueryString();
        return "redirect:/login" + (queryString != null ? "?" + queryString : "");
    }

    @GetMapping("/redirect/admin/login")
    public String redirectAdminLogin(HttpServletRequest request) {
        String queryString = request.getQueryString();
        return "redirect:/login?role=admin" + (queryString != null ? "&" + queryString : "");
    }
}
package com.flower.shop.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

//    @GetMapping("/")
//    public String index() {
//        return "redirect:/admin/page/dashboard";
//    }

    @GetMapping("/admin/page/dashboard")
    public String dashboard() {
        return "dashboard";
    }

    @GetMapping("/admin/page/user-management")
    public String userManagement() {
        return "user-management";
    }

    @GetMapping("/admin/page/flower-management")
    public String flowerManagement() {
        return "flower-management";
    }

    @GetMapping("/admin/page/order-management")
    public String orderManagement() {
        return "order-management";
    }

    @GetMapping("/admin/page/settings")
    public String settings() {
        return "system-settings"; // 确保这个HTML文件存在
    }
}
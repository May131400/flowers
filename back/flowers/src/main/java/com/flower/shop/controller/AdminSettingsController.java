package com.flower.shop.controller;

import com.flower.shop.entity.User;
import com.flower.shop.service.SystemSettingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class AdminSettingsController {

    private static final Logger logger = LoggerFactory.getLogger(AdminSettingsController.class);

    @Autowired
    private SystemSettingService systemSettingService;

    // 管理员权限检查
    private boolean checkAdminPermission(HttpSession session) {
        User user = (User) session.getAttribute("user");
        return user != null && "admin".equals(user.getRole()) && "active".equals(user.getStatus());
    }

    private User getCurrentAdmin(HttpSession session) {
        return (User) session.getAttribute("user");
    }

    // 系统设置页面
    @GetMapping("/settings")
    public String settings(HttpSession session, Model model) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        User admin = getCurrentAdmin(session);
        model.addAttribute("admin", admin);

        // 可以在这里加载系统设置数据
        // model.addAttribute("basicSettings", systemSettingService.getBasicSettings());

        return "admin/settings";
    }

    @PostMapping("/settings/basic")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> saveBasicSettings(@RequestBody Map<String, Object> settings, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            // 调用原来的系统设置服务
            systemSettingService.saveBasicSettings(settings);

            logger.info("管理员保存系统设置: {}", settings);
            result.put("success", true);
            result.put("message", "系统设置保存成功");
        } catch (Exception e) {
            logger.error("保存系统设置失败", e);
            result.put("success", false);
            result.put("message", "保存失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }
}
package com.flower.shop.controller;

import com.flower.shop.service.PasswordResetService;
import com.flower.shop.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

@Controller
public class PasswordResetController {

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private UserService userService;

    /**
     * 显示重置密码页面（一步式）
     */
    @GetMapping("/reset-password")
    public String resetPasswordPage(Model model) {
        return "reset-password";
    }

    /**
     * 处理一步式重置密码请求
     */
    @PostMapping("/reset-password")
    @ResponseBody
    public Map<String, Object> handleResetPassword(@RequestParam String usernameOrEmail,
                                                   @RequestParam String newPassword,
                                                   @RequestParam String confirmPassword,
                                                   HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            // 1. 验证密码
            if (newPassword == null || newPassword.trim().length() < 6) {
                result.put("success", false);
                result.put("message", "密码长度不能少于6位");
                return result;
            }

            if (!newPassword.equals(confirmPassword)) {
                result.put("success", false);
                result.put("message", "两次输入的密码不一致");
                return result;
            }

            // 2. 查找用户
            boolean userExists = passwordResetService.accountExists(usernameOrEmail);
            if (!userExists) {
                // 为了安全，即使不存在也返回相同消息
                result.put("success", true);
                result.put("message", "如果账号存在，密码重置已完成");
                result.put("redirect", "/login");
                return result;
            }

            // 3. 获取用户
            Map<String, Object> userResult = passwordResetService.findUserForReset(usernameOrEmail);
            if (!(Boolean) userResult.get("found")) {
                result.put("success", true);
                result.put("message", "如果账号存在，密码重置已完成");
                result.put("redirect", "/login");
                return result;
            }

            // 4. 重置密码
            Long userId = (Long) userResult.get("userId");
            String currentPassword = (String) userResult.get("currentPassword");

            userService.changePassword(userId, currentPassword, newPassword);

            // 5. 返回成功结果
            result.put("success", true);
            result.put("message", "密码重置成功");
            result.put("redirect", "/login?reset=success");

        } catch (Exception e) {
            result.put("success", true); // 为了安全，永远返回成功
            result.put("message", "操作已完成");
            result.put("redirect", "/login");
        }

        return result;
    }

    /**
     * 简化的忘记密码入口
     */
    @GetMapping("/forgot-password")
    public String forgotPassword() {
        return "redirect:/reset-password";
    }
}
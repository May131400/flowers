package com.flower.shop.controller;

import com.flower.shop.service.PasswordResetService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

@Controller
public class PasswordResetController {

    @Autowired
    private PasswordResetService passwordResetService;

    /**
     * 重置密码主页面（包含所有步骤）
     */
    @GetMapping("/reset-password")
    public String resetPasswordPage(Model model, HttpSession session) {
        // 清除之前的session
        session.removeAttribute("resetStep");
        session.removeAttribute("resetUserId");
        session.removeAttribute("resetUsername");
        session.removeAttribute("resetEmail");
        session.removeAttribute("resetCode");
        session.removeAttribute("resetCodeVerified");
        session.removeAttribute("codeSentTime");

        // 初始化步骤
        session.setAttribute("resetStep", 1);
        return "reset-password";
    }

    /**
     * 第一步：验证账号并发送验证码
     */
    @PostMapping("/reset-password/verify-account")
    @ResponseBody
    public Map<String, Object> verifyAccount(@RequestParam String usernameOrEmail,
                                             HttpSession session) {
        return passwordResetService.verifyAccountAndSendCode(usernameOrEmail, session);
    }

    /**
     * 第二步：验证邮箱验证码
     */
    @PostMapping("/reset-password/verify-code")
    @ResponseBody
    public Map<String, Object> verifyCode(@RequestParam String code,
                                          HttpSession session) {
        return passwordResetService.verifyResetCode(code, session);
    }

    /**
     * 第三步：重置密码
     */
    @PostMapping("/reset-password/do-reset")
    @ResponseBody
    public Map<String, Object> doResetPassword(@RequestParam String newPassword,
                                               @RequestParam String confirmPassword,
                                               HttpSession session) {
        return passwordResetService.resetPassword(newPassword, confirmPassword, session);
    }

    /**
     * 重新发送验证码
     */
    @PostMapping("/reset-password/resend-code")
    @ResponseBody
    public Map<String, Object> resendCode(HttpSession session) {
        return passwordResetService.resendVerificationCode(session);
    }

    /**
     * 取消重置流程（只有一个方法）
     */
    @GetMapping("/reset-password/cancel")
    public String cancelReset(HttpSession session) {
        session.invalidate(); // 清除所有session
        return "redirect:/login?cancel=success";
    }
}
package com.flower.shop.controller;

import com.flower.shop.entity.User;
import com.flower.shop.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

@Controller
public class LoginController {

    @Autowired
    private UserService userService;

    // 根路径直接重定向到登录页面
    @GetMapping("/")
    public String home() {
        return "redirect:/login";
    }

    // 统一登录页面 - 支持多个路径
    @GetMapping({"/login", "/user/login"})
    public String loginPage(@RequestParam(required = false) String error,
                            @RequestParam(required = false) String logout,
                            Model model) {
        if (error != null) {
            model.addAttribute("error", "用户名或密码错误");
        }
        if (logout != null) {
            model.addAttribute("logout", "您已成功退出登录");
        }
        return "login";
    }

    // 处理登录请求
    @PostMapping("/login")
    public String login(@RequestParam String username,
                        @RequestParam String password,
                        HttpSession session,
                        Model model) {
        User user = userService.findByUsername(username).orElse(null);

        if (user != null && user.getPassword().equals(password)) {
            // 检查用户状态
            if ("disabled".equals(user.getStatus())) {
                model.addAttribute("error", "你的账号已被锁定，请联系管理员");
                return "login";
            }

            session.setAttribute("user", user);
            session.setAttribute("currentUser", user);
            session.setAttribute("username", user.getUsername());
            session.setAttribute("role", user.getRole());

            if ("admin".equals(user.getRole())) {
                return "redirect:/admin/dashboard";
            } else {
                return "redirect:/flower/list";
            }
        } else {
            model.addAttribute("error", "用户名或密码错误");
            return "login";
        }
    }

    // 显示注册页面
    @GetMapping("/register")
    public String registerPage(Model model) {
        return "register";
    }

    // 处理注册请求 - 使用RedirectAttributes传递成功消息
    @PostMapping("/register")
    public String register(@RequestParam String username,
                           @RequestParam String password,
                           @RequestParam(required = false) String email,
                           @RequestParam(required = false) String phone,
                           Model model,
                           RedirectAttributes redirectAttributes) {
        try {
            // 前端验证：检查密码长度
            if (password.length() < 6) {
                model.addAttribute("error", "密码至少需要6位");
                model.addAttribute("username", username);
                model.addAttribute("email", email);
                model.addAttribute("phone", phone);
                return "register";
            }

            // 前端验证：检查用户名格式
            if (!username.matches("^[a-zA-Z0-9_]{3,20}$")) {
                model.addAttribute("error", "用户名只能包含字母、数字和下划线，长度3-20位");
                model.addAttribute("username", username);
                model.addAttribute("email", email);
                model.addAttribute("phone", phone);
                return "register";
            }

            User user = new User();
            user.setUsername(username);
            user.setPassword(password);
            user.setEmail(email);
            user.setPhone(phone);
            user.setRole("user");
            user.setStatus("active");

            User registeredUser = userService.register(user);

            // 使用RedirectAttributes添加闪存属性
            redirectAttributes.addFlashAttribute("success", "注册成功！请登录您的账户");

            // 重定向到登录页面
            return "redirect:/login";

        } catch (RuntimeException e) {
            String errorMsg = e.getMessage();
            if (errorMsg.contains("用户名") && errorMsg.contains("使用")) {
                errorMsg = "用户名 '" + username + "' 已被使用，请选择其他用户名";
            }
            model.addAttribute("error", errorMsg);
            model.addAttribute("username", username);
            model.addAttribute("email", email);
            model.addAttribute("phone", phone);
            return "register";
        } catch (Exception e) {
            model.addAttribute("error", "系统错误，注册失败，请稍后重试");
            model.addAttribute("username", username);
            model.addAttribute("email", email);
            model.addAttribute("phone", phone);
            return "register";
        }
    }

    // 检查用户名是否可用
    @GetMapping("/api/user/check-username")
    @ResponseBody
    public Map<String, Boolean> checkUsername(@RequestParam String username) {
        boolean available = !userService.findByUsername(username).isPresent();
        Map<String, Boolean> response = new HashMap<>();
        response.put("available", available);
        return response;
    }

    // 退出登录
    @GetMapping("/logout")
    public String logout(HttpSession session, RedirectAttributes redirectAttributes) {
        session.removeAttribute("user");
        session.removeAttribute("currentUser");
        session.removeAttribute("username");
        session.removeAttribute("role");
        session.invalidate();

        redirectAttributes.addFlashAttribute("logout", true);
        return "redirect:/login";
    }

    // 重定向路径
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
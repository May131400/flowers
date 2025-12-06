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

    // 根路径直接重定向到用户登录页面
    @GetMapping("/")
    public String home() {
        return "redirect:/login";
    }

    // ==================== 用户登录相关 ====================

    // 用户登录页面 - 只能登录普通用户
    @GetMapping({"/login", "/user/login"})
    public String userLoginPage(@RequestParam(required = false) String error,
                                @RequestParam(required = false) String logout,
                                Model model) {
        if (error != null) {
            model.addAttribute("error", "用户名或密码错误");
        }
        if (logout != null) {
            model.addAttribute("logout", "您已成功退出登录");
        }
        return "login";  // 返回用户登录模板
    }

    // 处理用户登录请求 - 只能登录普通用户
    @PostMapping("/login")
    public String userLogin(@RequestParam String username,
                            @RequestParam String password,
                            HttpSession session,
                            Model model,
                            RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(username).orElse(null);

        if (user != null && user.getPassword().equals(password)) {
            // 检查用户状态
            if ("disabled".equals(user.getStatus())) {
                model.addAttribute("error", "你的账号已被锁定，请联系管理员");
                return "login";
            }

            // 🔥 关键修改：用户入口只能登录普通用户
            if ("admin".equals(user.getRole())) {
                model.addAttribute("error", "管理员账户请从管理员入口登录");
                return "login";
            }

            session.setAttribute("user", user);
            session.setAttribute("currentUser", user);
            session.setAttribute("username", user.getUsername());
            session.setAttribute("role", user.getRole());

            // 普通用户重定向到用户页面
            return "redirect:/flower/list";
        } else {
            model.addAttribute("error", "用户名或密码错误");
            return "login";
        }
    }

    // 用户退出登录
    @GetMapping("/logout")
    public String userLogout(HttpSession session, RedirectAttributes redirectAttributes) {
        session.removeAttribute("user");
        session.removeAttribute("currentUser");
        session.removeAttribute("username");
        session.removeAttribute("role");
        session.invalidate();

        redirectAttributes.addFlashAttribute("logout", true);
        return "redirect:/login";
    }

    // ==================== 管理员登录相关 ====================

    // 管理员登录页面 - 只能登录管理员账户
    @GetMapping("/admin/login")
    public String adminLoginPage(@RequestParam(required = false) String error,
                                 @RequestParam(required = false) String logout,
                                 Model model) {
        if (error != null) {
            model.addAttribute("error", error);
        }
        if (logout != null) {
            model.addAttribute("logout", "您已成功退出登录");
        }
        return "admin-login";  // 返回管理员登录模板
    }

    // 处理管理员登录请求 - 只能登录管理员账户
    @PostMapping("/admin/login")
    public String adminLogin(@RequestParam String username,
                             @RequestParam String password,
                             HttpSession session,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        User user = userService.findByUsername(username).orElse(null);

        if (user != null && user.getPassword().equals(password)) {
            // 检查用户状态
            if ("disabled".equals(user.getStatus())) {
                model.addAttribute("error", "你的账号已被锁定");
                return "admin-login";
            }

            // 🔥 关键修改：管理员入口只能登录管理员
            if (!"admin".equals(user.getRole())) {
                model.addAttribute("error", "普通用户请从用户入口登录");
                return "admin-login";
            }

            session.setAttribute("user", user);
            session.setAttribute("currentUser", user);
            session.setAttribute("username", user.getUsername());
            session.setAttribute("role", user.getRole());

            return "redirect:/admin/dashboard";
        } else {
            model.addAttribute("error", "管理员用户名或密码错误");
            return "admin-login";
        }
    }

    // 管理员退出登录
    @GetMapping("/admin/logout")
    public String adminLogout(HttpSession session, RedirectAttributes redirectAttributes) {
        session.removeAttribute("user");
        session.removeAttribute("currentUser");
        session.removeAttribute("username");
        session.removeAttribute("role");
        session.invalidate();

        redirectAttributes.addFlashAttribute("logout", true);
        return "redirect:/admin/login";
    }

    // ==================== 用户注册相关 ====================

    // 显示注册页面
    @GetMapping("/register")
    public String registerPage(Model model) {
        return "register";
    }

    // 处理注册请求 - 注册的只能是普通用户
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
            user.setRole("user"); // 🔥 只能是普通用户角色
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

    // ==================== API接口 ====================

    // 检查用户名是否可用
    @GetMapping("/api/user/check-username")
    @ResponseBody
    public Map<String, Boolean> checkUsername(@RequestParam String username) {
        boolean available = !userService.findByUsername(username).isPresent();
        Map<String, Boolean> response = new HashMap<>();
        response.put("available", available);
        return response;
    }

    // ==================== 重定向辅助方法 ====================

    @GetMapping("/redirect/user/login")
    public String redirectUserLogin(HttpServletRequest request) {
        String queryString = request.getQueryString();
        return "redirect:/login" + (queryString != null ? "?" + queryString : "");
    }

    @GetMapping("/redirect/admin/login")
    public String redirectAdminLogin(HttpServletRequest request) {
        String queryString = request.getQueryString();
        return "redirect:/admin/login" + (queryString != null ? "?" + queryString : "");
    }
}
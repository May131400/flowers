package com.flower.shop.controller;

import com.flower.shop.entity.User;
import com.flower.shop.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;

@Controller
public class LoginController {

    @Autowired
    private UserService userService;

    // 根路径直接重定向到登录页面
    @GetMapping("/")
    public String home() {
        return "redirect:/login";
    }

    // 统一登录页面 - 修改这里
    @GetMapping("/login")
    public String loginPage(@RequestParam(required = false) String error,
                            @RequestParam(required = false) String logout,
                            @RequestParam(required = false) String success,
                            Model model) {
        if (error != null) {
            model.addAttribute("error", "用户名或密码错误");
        }
        if (logout != null) {
            model.addAttribute("logout", "您已成功退出登录");
        }
        if (success != null) {
            model.addAttribute("success", success);
        }
        return "login";
    }

    // 统一登录处理 - 根据数据库角色自动跳转 - 修改这里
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

            session.setAttribute("user", user);  // 注意这里改为 "user"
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

    // 注册页面
    @GetMapping("/register")
    public String registerPage(Model model) {
        return "register";
    }

    // 处理用户注册
    @PostMapping("/register")
    public String register(@RequestParam String username,
                           @RequestParam String password,
                           @RequestParam(required = false) String email,
                           @RequestParam(required = false) String phone,
                           Model model) {
        try {
            User user = new User();
            user.setUsername(username);
            user.setPassword(password);
            user.setEmail(email);
            user.setPhone(phone);
            user.setRole("user"); // 默认注册为普通用户
            user.setStatus("active"); // 默认启用状态

            User registeredUser = userService.register(user);

            // 注册成功后跳转到登录页面
            return "redirect:/login?success=注册成功，请登录";

        } catch (RuntimeException e) {
            model.addAttribute("error", e.getMessage());
            return "register";
        } catch (Exception e) {
            model.addAttribute("error", "注册失败，请重试");
            return "register";
        }
    }

    // 退出登录
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.removeAttribute("user");
        session.removeAttribute("currentUser");
        session.invalidate();
        return "redirect:/login?logout=true";
    }
}
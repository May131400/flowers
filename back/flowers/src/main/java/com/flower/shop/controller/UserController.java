package com.flower.shop.controller;

import com.flower.shop.dto.ChangePasswordRequest;
import com.flower.shop.dto.UserProfileUpdateRequest;
import com.flower.shop.entity.Address;
import com.flower.shop.entity.User;
import com.flower.shop.service.AddressService;
import com.flower.shop.service.OrderService;
import com.flower.shop.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/user")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private AddressService addressService;

    @Autowired
    private OrderService orderService;

    // 注册页面
    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    // 注册处理
    @PostMapping("/register")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> register(@RequestBody User user) {
        Map<String, Object> result = new HashMap<>();

        try {
            User registeredUser = userService.register(user);
            result.put("success", true);
            result.put("message", "注册成功");
            result.put("user", registeredUser);
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "注册失败，请重试");
        }

        return ResponseEntity.ok(result);
    }

    // 登录处理 - 返回JSON（用于AJAX登录）
    @PostMapping("/login")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> login(@RequestParam String username,
                                                     @RequestParam String password,
                                                     HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            User user = userService.login(username, password);
            if (user != null) {
                // 登录成功，将用户信息存入session
                session.setAttribute("user", user);
                result.put("success", true);
                result.put("message", "登录成功");
                result.put("user", user);
            } else {
                result.put("success", false);
                result.put("message", "用户名或密码错误");
            }
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "登录失败，请重试");
        }

        return ResponseEntity.ok(result);
    }

    // 页面登录处理 - 返回页面跳转（用于传统表单登录）
    @PostMapping("/login-page")
    public String loginPage(@RequestParam String username,
                            @RequestParam String password,
                            HttpSession session,
                            Model model) {
        try {
            User user = userService.login(username, password);
            if (user != null) {
                // 登录成功，将用户信息存入session
                session.setAttribute("user", user);
                return "redirect:/flower/list"; // 跳转到首页
            } else {
                model.addAttribute("error", "用户名或密码错误");
                return "login";
            }
        } catch (RuntimeException e) {
            model.addAttribute("error", e.getMessage());
            return "login";
        } catch (Exception e) {
            model.addAttribute("error", "登录失败，请重试");
            return "login";
        }
    }

    // 退出登录
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.removeAttribute("user");
        session.invalidate(); // 使session失效
        return "redirect:/user/login?logout=true";
    }

    // 个人中心页面
    @GetMapping("/profile")
    public String profilePage(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        // 获取用户统计信息
        Map<String, Object> userStats = userService.getUserStats(user.getId());
        model.addAttribute("user", user);
        model.addAttribute("userStats", userStats);

        // 获取地址信息 - 添加调试
        Address defaultAddress = addressService.getDefaultAddress(user.getId()).orElse(null);
        List<Address> otherAddresses = addressService.getOtherAddresses(user.getId());

        System.out.println("调试 - 默认地址: " + (defaultAddress != null ? defaultAddress.getRecipientName() : "null"));
        System.out.println("调试 - 其他地址数量: " + (otherAddresses != null ? otherAddresses.size() : 0));

        model.addAttribute("defaultAddress", defaultAddress);
        model.addAttribute("otherAddresses", otherAddresses != null ? otherAddresses : new ArrayList<>());

        return "user-profile";
    }

    // 更新个人信息 - 使用 DTO
    @PostMapping("/update-profile")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateProfile(@RequestBody UserProfileUpdateRequest request,
                                                             HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        User currentUser = (User) session.getAttribute("user");
        if (currentUser == null) {
            result.put("success", false);
            result.put("message", "请先登录");
            return ResponseEntity.ok(result);
        }

        try {
            // 使用新的 DTO 方法更新用户信息
            userService.updateUserProfile(currentUser.getUsername(), request);

            // 重新获取更新后的用户信息
            User updatedUser = userService.findByUsername(request.getUsername() != null ?
                            request.getUsername() : currentUser.getUsername())
                    .orElseThrow(() -> new RuntimeException("用户不存在"));

            // 更新session中的用户信息
            session.setAttribute("user", updatedUser);

            result.put("success", true);
            result.put("message", "个人信息更新成功");
            result.put("user", updatedUser);
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "更新失败，请重试");
        }

        return ResponseEntity.ok(result);
    }

    // 修改密码 - 使用参数方式
    @PostMapping("/change-password")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> changePassword(@RequestParam String currentPassword,
                                                              @RequestParam String newPassword,
                                                              @RequestParam String confirmPassword,
                                                              HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        User user = (User) session.getAttribute("user");
        if (user == null) {
            result.put("success", false);
            result.put("message", "请先登录");
            return ResponseEntity.ok(result);
        }

        try {
            // 添加调试信息
            System.out.println("修改密码调试信息:");
            System.out.println("当前密码: " + currentPassword);
            System.out.println("新密码: " + newPassword);
            System.out.println("确认密码: " + confirmPassword);
            System.out.println("是否相等: " + newPassword.equals(confirmPassword));

            // 验证确认密码
            if (!newPassword.equals(confirmPassword)) {
                throw new RuntimeException("新密码与确认密码不一致");
            }

            userService.changePassword(user.getId(), currentPassword, newPassword);
            result.put("success", true);
            result.put("message", "密码修改成功");
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "密码修改失败，请重试");
        }

        return ResponseEntity.ok(result);
    }

    // 上传头像 - 修复这个方法
    @PostMapping("/upload-avatar")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> uploadAvatar(@RequestParam("avatar") MultipartFile file,
                                                            HttpSession session) {
        System.out.println("=== Controller: 开始处理头像上传 ===");
        Map<String, Object> result = new HashMap<>();

        User user = (User) session.getAttribute("user");
        if (user == null) {
            result.put("success", false);
            result.put("message", "请先登录");
            return ResponseEntity.ok(result);
        }

        System.out.println("当前用户: " + user.getUsername() + " (ID: " + user.getId() + ")");
        System.out.println("上传文件: " + (file != null ? file.getOriginalFilename() : "null"));

        try {
            // 调用Service方法上传头像
            String avatarUrl = userService.updateAvatar(user.getUsername(), file);

            // 更新session中的用户信息
            User updatedUser = userService.findByUsername(user.getUsername())
                    .orElseThrow(() -> new RuntimeException("用户不存在"));
            session.setAttribute("user", updatedUser);

            System.out.println("头像上传成功，新URL: " + avatarUrl);
            System.out.println("session更新用户头像: " + updatedUser.getAvatar());

            result.put("success", true);
            result.put("message", "头像上传成功");
            result.put("avatarUrl", avatarUrl);
        } catch (RuntimeException e) {
            System.err.println("头像上传业务异常: " + e.getMessage());
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (Exception e) {
            System.err.println("头像上传系统异常: " + e.getMessage());
            e.printStackTrace();
            result.put("success", false);
            result.put("message", "头像上传失败，请重试");
        }

        System.out.println("=== Controller: 头像上传处理完成 ===");
        return ResponseEntity.ok(result);
    }

    // 检查用户名是否可用
    @GetMapping("/check-username")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> checkUsername(@RequestParam String username,
                                                             HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        User currentUser = (User) session.getAttribute("user");
        Long currentUserId = currentUser != null ? currentUser.getId() : null;

        boolean isAvailable = userService.isUsernameAvailable(username, currentUserId);
        result.put("success", true);
        result.put("available", isAvailable);
        result.put("message", isAvailable ? "用户名可用" : "用户名已存在");

        return ResponseEntity.ok(result);
    }

    // 获取用户统计信息
    @GetMapping("/stats")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getUserStats(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        User user = (User) session.getAttribute("user");
        if (user == null) {
            result.put("success", false);
            result.put("message", "请先登录");
            return ResponseEntity.ok(result);
        }

        try {
            Map<String, Object> stats = userService.getUserStats(user.getId());
            result.put("success", true);
            result.put("stats", stats);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "获取统计信息失败");
        }

        return ResponseEntity.ok(result);
    }
}
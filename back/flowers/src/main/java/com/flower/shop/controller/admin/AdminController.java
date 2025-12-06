package com.flower.shop.controller.admin;

import com.flower.shop.dto.DashboardStats;
import com.flower.shop.entity.Announcement;
import com.flower.shop.entity.User;
import com.flower.shop.service.AnnouncementService;
import com.flower.shop.service.FlowerService;
import com.flower.shop.service.OrderService;
import com.flower.shop.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private static final Logger logger = LoggerFactory.getLogger(AdminController.class);

    @Autowired
    private UserService userService;

    @Autowired
    private FlowerService flowerService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private AnnouncementService announcementService;

    // 时间格式化方法
    private String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) return "";
        return dateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    // 检查管理员权限
    private boolean checkAdminPermission(HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) return false;
        if ("disabled".equals(user.getStatus())) return false;
        // 🔥 严格检查：必须是admin角色
        return "admin".equals(user.getRole());
    }

    // ============ 管理员仪表盘和API ============

    // 管理员仪表盘页面（严格权限检查）
    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/admin/login";
        }

        // 🔥 严格检查：必须是admin角色
        if (!"admin".equals(user.getRole())) {
            // 不是管理员，重定向到用户登录页面
            return "redirect:/login";
        }

        if ("disabled".equals(user.getStatus())) {
            session.invalidate();
            return "redirect:/admin/login?error=您的账户已被禁用";
        }

        model.addAttribute("admin", user);

        DashboardStats stats = new DashboardStats();
        try {
            stats.setTotalUsers(userService.getTotalUsers());
            stats.setTodayRegistrations(userService.countTodayRegistrations());
            stats.setTotalFlowers(flowerService.getTotalFlowers());
            stats.setActiveFlowers(flowerService.countActiveFlowers());
            stats.setTotalOrders(orderService.getTotalOrders());
            stats.setTodayOrders(orderService.countTodayOrders());
            stats.setTotalRevenue(orderService.getTotalRevenue());
            stats.setTodayRevenue(orderService.getTodayRevenue());
        } catch (Exception e) {
            logger.error("获取统计数据失败", e);
        }

        model.addAttribute("stats", stats);
        return "admin/dashboard";
    }

    // 获取仪表盘统计数据API
    @GetMapping("/dashboard/stats")
    @ResponseBody
    public ResponseEntity<DashboardStats> getDashboardStats(HttpSession session) {
        if (!checkAdminPermission(session)) {
            return ResponseEntity.status(403).build();
        }

        DashboardStats stats = new DashboardStats();
        try {
            stats.setTotalUsers(userService.getTotalUsers());
            stats.setTodayRegistrations(userService.countTodayRegistrations());
            stats.setTotalFlowers(flowerService.getTotalFlowers());
            stats.setActiveFlowers(flowerService.getActiveFlowers());
            stats.setTotalOrders(orderService.getTotalOrders());
            stats.setTodayOrders(orderService.countTodayOrders());
            stats.setTotalRevenue(orderService.getTotalRevenue());
            stats.setTodayRevenue(orderService.getTodayRevenue());
        } catch (Exception e) {
            logger.error("获取仪表盘统计数据失败", e);
        }

        return ResponseEntity.ok(stats);
    }

    // 获取销售图表数据
    @GetMapping("/dashboard/sales-chart")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getSalesChartData(@RequestParam String period, HttpSession session) {
        if (!checkAdminPermission(session)) {
            return ResponseEntity.status(403).build();
        }

        try {
            Map<String, Object> chartData = orderService.getSalesChartData(period);
            return ResponseEntity.ok(chartData);
        } catch (Exception e) {
            logger.error("获取销售图表数据失败", e);
            return ResponseEntity.ok(Collections.emptyMap());
        }
    }

    // 获取商家公告
    @GetMapping("/dashboard/announcements")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getRecentAnnouncements(HttpSession session) {
        if (!checkAdminPermission(session)) {
            return ResponseEntity.status(403).build();
        }

        try {
            List<Announcement> announcements = announcementService.getRecentAnnouncements(10);

            List<Map<String, Object>> result = announcements.stream().map(announcement -> {
                Map<String, Object> announcementMap = new HashMap<>();
                announcementMap.put("id", announcement.getId());
                announcementMap.put("title", announcement.getTitle());
                announcementMap.put("content", announcement.getContent());
                announcementMap.put("publishTime", formatDateTime(announcement.getPublishTime()));
                announcementMap.put("publisher", announcement.getPublisher());
                announcementMap.put("priority", announcement.getPriority());
                announcementMap.put("status", announcement.getStatus());
                return announcementMap;
            }).collect(Collectors.toList());

            return ResponseEntity.ok(result);
        } catch (Exception e) {
            logger.error("获取公告失败", e);
            return ResponseEntity.ok(Collections.emptyList());
        }
    }
}
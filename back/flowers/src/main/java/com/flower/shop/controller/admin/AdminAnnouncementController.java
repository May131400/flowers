package com.flower.shop.controller.admin;

import com.flower.shop.entity.Announcement;
import com.flower.shop.entity.User;
import com.flower.shop.service.AnnouncementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/announcements")
public class AdminAnnouncementController {

    private static final Logger logger = LoggerFactory.getLogger(AdminAnnouncementController.class);

    @Autowired
    private AnnouncementService announcementService;

    // 检查管理员权限
    private boolean checkAdminPermission(HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return false;
        }

        // 检查用户状态
        if ("disabled".equals(user.getStatus())) {
            return false;
        }

        String userRole = user.getRole();
        if (userRole == null) {
            return false;
        }

        return userRole.toLowerCase().contains("admin");
    }

    // 获取当前管理员信息
    private User getCurrentAdmin(HttpSession session) {
        return (User) session.getAttribute("user");
    }

    // 公告管理页面
    @GetMapping
    public String announcementManagement(HttpSession session, Model model,
                                         @RequestParam(defaultValue = "1") int page,
                                         @RequestParam(defaultValue = "5") int size,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String keyword) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        User admin = getCurrentAdmin(session);
        model.addAttribute("admin", admin);

        try {
            Page<Announcement> announcementsPage;
            if (keyword != null && !keyword.trim().isEmpty()) {
                announcementsPage = announcementService.searchAnnouncements(keyword, page, size);
                model.addAttribute("searchKeyword", keyword);
            } else if (status != null && !status.trim().isEmpty()) {
                // 处理中文状态筛选
                String statusToSearch = convertStatusToDatabaseFormat(status);
                announcementsPage = announcementService.getAnnouncementsByStatusWithPagination(statusToSearch, page, size);
                model.addAttribute("selectedStatus", status);
            } else {
                announcementsPage = announcementService.getAnnouncementsWithPagination(page, size);
            }

            // 获取公告统计
            Map<String, Long> stats = announcementService.getAnnouncementStats();

            // 确保分页数据正确
            List<Announcement> announcements = announcementsPage.getContent();
            if (announcements == null) {
                announcements = new ArrayList<>();
            }

            model.addAttribute("announcements", announcements);
            model.addAttribute("currentPage", page);
            model.addAttribute("totalPages", Math.max(1, announcementsPage.getTotalPages())); // 确保至少1页
            model.addAttribute("totalItems", announcementsPage.getTotalElements());
            model.addAttribute("stats", stats != null ? stats : new HashMap<>());

            // 调试日志
            logger.info("分页信息 - 当前页: {}, 总页数: {}, 数据条数: {}",
                    page, announcementsPage.getTotalPages(), announcements.size());

        } catch (Exception e) {
            logger.error("获取公告列表失败", e);
            model.addAttribute("announcements", new ArrayList<>());
            model.addAttribute("stats", new HashMap<>());
            model.addAttribute("error", "获取公告列表失败");
        }

        return "admin/announcement-management";
    }

    // 创建公告页面
    @GetMapping("/create")
    public String createAnnouncementPage(HttpSession session, Model model) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        User admin = getCurrentAdmin(session);
        model.addAttribute("admin", admin);
        model.addAttribute("announcement", new Announcement());

        return "admin/announcement-form";
    }

    // 编辑公告页面
    @GetMapping("/{id}/edit")
    public String editAnnouncementPage(@PathVariable Long id, HttpSession session, Model model) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        User admin = getCurrentAdmin(session);
        model.addAttribute("admin", admin);

        try {
            Announcement announcement = announcementService.getAnnouncementById(id)
                    .orElseThrow(() -> new RuntimeException("公告不存在"));
            model.addAttribute("announcement", announcement);
        } catch (Exception e) {
            logger.error("获取公告失败", e);
            model.addAttribute("error", "获取公告失败");
            return "redirect:/admin/announcements";
        }

        return "admin/announcement-form";
    }

    // 公告详情页面
    @GetMapping("/{id}")
    public String announcementDetail(@PathVariable Long id, HttpSession session, Model model) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        User admin = getCurrentAdmin(session);
        model.addAttribute("admin", admin);

        try {
            Announcement announcement = announcementService.getAnnouncementById(id)
                    .orElseThrow(() -> new RuntimeException("公告不存在"));
            model.addAttribute("announcement", announcement);
        } catch (Exception e) {
            logger.error("获取公告详情失败", e);
            model.addAttribute("error", "获取公告详情失败");
            return "redirect:/admin/announcements";
        }

        return "admin/announcement-detail";
    }

    // 创建公告API
    @PostMapping
    @ResponseBody
    public ResponseEntity<Map<String, Object>> createAnnouncement(@RequestBody Announcement announcement,
                                                                  HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            User currentUser = getCurrentAdmin(session);
            announcement.setPublisher(currentUser.getUsername());

            // 处理状态字段，确保使用中文状态
            if (announcement.getStatus() != null) {
                String status = convertStatusToDatabaseFormat(announcement.getStatus());
                announcement.setStatus(status);
            } else {
                announcement.setStatus("已发布"); // 默认状态
            }

            Announcement createdAnnouncement = announcementService.createAnnouncement(announcement);
            result.put("success", true);
            result.put("message", "公告创建成功");
            result.put("announcement", createdAnnouncement);
        } catch (Exception e) {
            logger.error("创建公告失败", e);
            result.put("success", false);
            result.put("message", "创建公告失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 更新公告API
    @PutMapping("/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateAnnouncement(@PathVariable Long id,
                                                                  @RequestBody Announcement announcement,
                                                                  HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            // 处理状态字段，确保使用中文状态
            if (announcement.getStatus() != null) {
                String status = convertStatusToDatabaseFormat(announcement.getStatus());
                announcement.setStatus(status);
            }

            Announcement updatedAnnouncement = announcementService.updateAnnouncement(id, announcement);

            result.put("success", true);
            result.put("message", "公告更新成功");
            result.put("announcement", updatedAnnouncement);

        } catch (Exception e) {
            logger.error("更新公告失败", e);
            result.put("success", false);
            result.put("message", "更新公告失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 获取公告详情API
    @GetMapping("/{id}/detail")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getAnnouncementDetail(@PathVariable Long id, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Announcement announcement = announcementService.getAnnouncementById(id)
                    .orElseThrow(() -> new RuntimeException("公告不存在"));
            result.put("success", true);
            result.put("announcement", announcement);
        } catch (Exception e) {
            logger.error("获取公告详情失败", e);
            result.put("success", false);
            result.put("message", "获取公告详情失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 获取公告统计API
    @GetMapping("/stats")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getAnnouncementStats(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Map<String, Long> stats = announcementService.getAnnouncementStats();
            result.put("success", true);
            result.put("stats", stats);
        } catch (Exception e) {
            logger.error("获取公告统计失败", e);
            result.put("success", false);
            result.put("message", "获取公告统计失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 获取最近公告API（用于仪表盘）
    @GetMapping("/recent")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getRecentAnnouncements(HttpSession session,
                                                                      @RequestParam(defaultValue = "5") int limit) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            List<Announcement> announcements = announcementService.getRecentAnnouncements(limit);
            List<Map<String, Object>> announcementList = announcements.stream().map(announcement -> {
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

            result.put("success", true);
            result.put("announcements", announcementList);
        } catch (Exception e) {
            logger.error("获取最近公告失败", e);
            result.put("success", false);
            result.put("message", "获取最近公告失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 格式化日期时间方法
    private String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) return "";
        java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        return dateTime.format(formatter);
    }

    // 删除公告API
    @DeleteMapping("/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> deleteAnnouncement(@PathVariable Long id, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            announcementService.deleteAnnouncement(id);
            result.put("success", true);
            result.put("message", "公告删除成功");
        } catch (Exception e) {
            logger.error("删除公告失败", e);
            result.put("success", false);
            result.put("message", "删除公告失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 状态转换方法：将中文状态转换为数据库存储格式
    private String convertStatusToDatabaseFormat(String status) {
        if (status == null) {
            return "已发布";
        }

        switch (status) {
            case "草稿":
                return "草稿";
            case "已发布":
                return "已发布";
            case "已归档":
                return "已归档";
            default:
                return "已发布"; // 默认状态
        }
    }
}
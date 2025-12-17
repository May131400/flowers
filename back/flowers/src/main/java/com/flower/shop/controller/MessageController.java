package com.flower.shop.controller;

import com.flower.shop.dto.MessageDTO;
import com.flower.shop.dto.UnreadCountDTO;
import com.flower.shop.entity.Announcement;
import com.flower.shop.entity.User;
import com.flower.shop.repository.UserMessageReadRepository;
import com.flower.shop.service.AnnouncementService;
import com.flower.shop.service.MessageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/message")
public class MessageController {

    private static final Logger logger = LoggerFactory.getLogger(MessageController.class);

    @Autowired
    private MessageService messageService;

    @Autowired
    private HttpSession session;

    /**
     * 获取当前用户ID
     */
    private Long getCurrentUserId() {
        try {
            Object userObj = session.getAttribute("user");
            logger.info("Session中的用户对象: {}", userObj);

            if (userObj != null) {
                // 如果是User对象
                if (userObj instanceof com.flower.shop.entity.User) {
                    com.flower.shop.entity.User user = (com.flower.shop.entity.User) userObj;
                    logger.info("获取到用户ID: {}, 用户名: {}", user.getId(), user.getUsername());
                    return user.getId();
                }
                // 如果是Map类型（有些项目会把用户信息存为Map）
                else if (userObj instanceof Map) {
                    Map<?, ?> userMap = (Map<?, ?>) userObj;
                    Object idObj = userMap.get("id");
                    if (idObj != null) {
                        Long userId = Long.parseLong(idObj.toString());
                        logger.info("从Map获取用户ID: {}", userId);
                        return userId;
                    }
                }
            }

            logger.warn("用户未登录或session中没有用户信息");
            return null;

        } catch (Exception e) {
            logger.error("获取用户ID失败", e);
            return null;
        }
    }

    /**
     * 分页获取公告消息
     */
    @GetMapping("/announcements")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getAnnouncementMessages(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "7") int size) {

        Map<String, Object> result = new HashMap<>();

        try {
            Long userId = getCurrentUserId();

            if (userId == null) {
                result.put("success", false);
                result.put("message", "用户未登录");
                return ResponseEntity.ok(result);
            }

            // 修改：通过Service层调用，而不是直接使用Repository
            Map<String, Object> serviceResult = messageService.getPagedAnnouncements(userId, page, size);

            if (serviceResult.get("success") != null && (Boolean) serviceResult.get("success")) {
                return ResponseEntity.ok(serviceResult);
            } else {
                result.put("success", false);
                result.put("message", serviceResult.get("message") != null ?
                        serviceResult.get("message") : "获取消息失败");
            }

        } catch (Exception e) {
            logger.error("分页获取公告消息失败", e);
            result.put("success", false);
            result.put("message", "系统繁忙，请稍后重试");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 获取所有公告消息（不分页，用于小铃铛下拉菜单）
     */
    @GetMapping("/announcements/recent")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getRecentAnnouncements(
            @RequestParam(defaultValue = "5") int limit) {

        Map<String, Object> result = new HashMap<>();

        try {
            Long userId = getCurrentUserId();
            List<MessageDTO> messages = messageService.getAnnouncementMessages(userId, limit);

            // 计算未读数量
            long unreadCount = messages.stream()
                    .filter(message -> !message.getIsRead())
                    .count();

            result.put("success", true);
            result.put("messages", messages);
            result.put("unreadCount", unreadCount);

        } catch (Exception e) {
            logger.error("获取最近公告失败", e);
            result.put("success", false);
            result.put("message", "获取消息失败");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 标记消息为已读
     */
    @PostMapping("/{messageId}/read")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> markAsRead(
            @PathVariable Long messageId,
            @RequestParam(defaultValue = "announcement") String messageType) {

        Map<String, Object> result = new HashMap<>();

        try {
            // 通过Service层调用
            boolean success = messageService.markMessageAsRead(messageId, messageType);

            if (success) {
                result.put("success", true);
                result.put("message", "标记为已读成功");
            } else {
                result.put("success", false);
                result.put("message", "用户未登录或消息不存在");
            }

        } catch (Exception e) {
            logger.error("标记消息为已读失败", e);
            result.put("success", false);
            result.put("message", "标记失败");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 获取未读消息数量
     */
    @GetMapping("/unread-count")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getUnreadCount() {

        Map<String, Object> result = new HashMap<>();

        try {
            Long userId = getCurrentUserId();

            if (userId == null) {
                result.put("success", true);
                result.put("count", 0);
            } else {
                // 通过Service层调用
                UnreadCountDTO unreadCount = messageService.getUnreadCount(userId);
                result.put("success", true);
                result.put("count", unreadCount.getTotalUnread());
            }

        } catch (Exception e) {
            logger.error("获取未读消息数量失败", e);
            result.put("success", false);
            result.put("count", 0);
            result.put("message", "获取失败");
        }

        return ResponseEntity.ok(result);
    }


    /**
     * 标记所有公告为已读(一键已读)
     */
    @PostMapping("/mark-all-read")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> markAllAsRead() {
        Map<String, Object> result = new HashMap<>();

        try {
            Long userId = getCurrentUserId();
            logger.info("一键已读 - 当前用户ID: {}", userId);

            if (userId == null) {
                result.put("success", false);
                result.put("message", "请先登录");
                logger.warn("一键已读失败: 用户未登录");
                return ResponseEntity.ok(result);
            }

            // 调用Service层
            Map<String, Object> serviceResult = messageService.markAllAnnouncementsAsRead(userId);

            // 直接返回Service层的结果
            return ResponseEntity.ok(serviceResult);

        } catch (Exception e) {
            logger.error("标记所有公告为已读失败", e);
            result.put("success", false);
            result.put("message", "系统繁忙，请稍后重试");
            return ResponseEntity.ok(result);
        }
    }


    /**
     * 消息中心页面
     */
    @GetMapping("/center")
    public String messageCenter(@RequestParam(required = false) Long message,
                                org.springframework.ui.Model model) {

        try {
            Long userId = getCurrentUserId();

            if (userId == null) {
                return "redirect:/user/login?redirect=/message/center";
            }

            // 通过Service层获取所有消息
            List<MessageDTO> messages = messageService.getAllAnnouncementMessages(userId);
            model.addAttribute("messages", messages);

            // 如果有指定消息，标记为已读
            if (message != null) {
                messageService.markMessageAsRead(message, "announcement");
                model.addAttribute("highlightMessageId", message);
            }

            // 计算未读数量
            long unreadCount = messages.stream()
                    .filter(msg -> !msg.getIsRead())
                    .count();
            model.addAttribute("unreadCount", unreadCount);
            model.addAttribute("totalCount", messages.size());

        } catch (Exception e) {
            logger.error("加载消息中心失败", e);
            model.addAttribute("messages", java.util.Collections.emptyList());
            model.addAttribute("unreadCount", 0);
            model.addAttribute("totalCount", 0);
        }

        return "message-center";
    }


    /**
     * 获取消息阅读状态
     */
    @GetMapping("/{messageId}/status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getMessageStatus(
            @PathVariable Long messageId,
            @RequestParam(defaultValue = "announcement") String messageType) {
        Map<String, Object> result = new HashMap<>();

        try {
            com.flower.shop.dto.MessageStatusDTO status =
                    messageService.getMessageStatus(messageId, messageType);

            result.put("success", true);
            result.put("status", status);

        } catch (Exception e) {
            logger.error("获取消息状态失败: messageId={}, type={}", messageId, messageType, e);
            result.put("success", false);
            result.put("message", "获取状态失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 获取消息中心统计数据
     */
    @GetMapping("/center/stats")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getMessageCenterStats() {
        Map<String, Object> result = new HashMap<>();

        try {
            Long userId = getCurrentUserId();

            if (userId == null) {
                result.put("success", false);
                result.put("message", "用户未登录");
                return ResponseEntity.ok(result);
            }

            // 获取未读数量
            UnreadCountDTO unreadCount = messageService.getUnreadCount(userId);

            // 获取总消息数
            List<MessageDTO> messages = messageService.getAnnouncementMessages(userId, 100);

            result.put("success", true);
            result.put("unreadCount", unreadCount.getTotalUnread());
            result.put("totalCount", messages.size());

        } catch (Exception e) {
            logger.error("获取消息中心统计失败", e);
            result.put("success", false);
            result.put("message", "获取统计失败");
        }

        return ResponseEntity.ok(result);
    }

    private MessageDTO convertToMessageDTO(Announcement announcement) {
        MessageDTO dto = new MessageDTO();
        dto.setId(announcement.getId());
        dto.setTitle(announcement.getTitle());
        dto.setContent(announcement.getContent());
        dto.setPublishTime(announcement.getPublishTime());
        dto.setPriority(announcement.getPriority());
        dto.setMessageType("announcement");
        dto.setPublisher(announcement.getPublisher());

        // 内容预览
        if (announcement.getContent() != null && announcement.getContent().length() > 100) {
            dto.setContentPreview(announcement.getContent().substring(0, 100) + "...");
        } else {
            dto.setContentPreview(announcement.getContent());
        }

        return dto;
    }

}
package com.flower.shop.service;

import com.flower.shop.dto.MessageDTO;
import com.flower.shop.dto.MessageStatusDTO;
import com.flower.shop.dto.UnreadCountDTO;
import com.flower.shop.entity.Announcement;
import com.flower.shop.entity.User;
import com.flower.shop.entity.UserMessageRead;
import com.flower.shop.repository.AnnouncementRepository;
import com.flower.shop.repository.UserMessageReadRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class MessageService {

    private static final Logger logger = LoggerFactory.getLogger(MessageService.class);

    @Autowired
    private UserMessageReadRepository userMessageReadRepository;
    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private HttpSession httpSession;

    /**
     * 获取当前登录用户
     */
    private User getCurrentUser() {
        return (User) httpSession.getAttribute("user");
    }

    /**
     * 获取当前用户ID
     */
    private Long getCurrentUserId() {
        User user = getCurrentUser();
        return user != null ? user.getId() : null;
    }

    /**
     * 标记消息为已读
     */
    @Transactional
    public boolean markMessageAsRead(Long messageId, String messageType) {
        try {
            Long userId = getCurrentUserId();
            if (userId == null) {
                return false;
            }

            // 检查是否已存在记录
            Optional<UserMessageRead> existing = userMessageReadRepository
                    .findByUserIdAndMessageIdAndMessageType(userId, messageId, messageType);

            if (existing.isPresent()) {
                // 更新阅读时间
                UserMessageRead record = existing.get();
                record.setReadTime(LocalDateTime.now());
                userMessageReadRepository.save(record);
                logger.info("更新消息阅读时间: userId={}, messageId={}, type={}", userId, messageId, messageType);
            } else {
                // 创建新记录
                UserMessageRead record = new UserMessageRead(userId, messageId, messageType);
                userMessageReadRepository.save(record);
                logger.info("标记消息为已读: userId={}, messageId={}, type={}", userId, messageId, messageType);
            }

            return true;
        } catch (Exception e) {
            logger.error("标记消息为已读失败: messageId={}, type={}", messageId, messageType, e);
            return false;
        }
    }

    /**
     * 批量标记消息为已读（使用循环标记单个消息）
     */
    @Transactional
    public boolean batchMarkMessagesAsRead(List<Long> messageIds, String messageType) {
        try {
            Long userId = getCurrentUserId();
            if (userId == null || messageIds == null || messageIds.isEmpty()) {
                return false;
            }

            int successCount = 0;
            for (Long messageId : messageIds) {
                try {
                    if (!userMessageReadRepository.existsByUserIdAndMessageIdAndMessageType(userId, messageId, messageType)) {
                        UserMessageRead record = new UserMessageRead(userId, messageId, messageType);
                        userMessageReadRepository.save(record);
                        successCount++;
                    }
                } catch (Exception e) {
                    logger.warn("标记消息为已读失败: messageId={}", messageId, e);
                }
            }

            logger.info("批量标记消息为已读: userId={}, 成功数={}, 总数={}, type={}",
                    userId, successCount, messageIds.size(), messageType);
            return successCount > 0;
        } catch (Exception e) {
            logger.error("批量标记消息为已读失败: type={}", messageType, e);
            return false;
        }
    }

    /**
     * 获取公告消息列表（带阅读状态）
     */
    public List<MessageDTO> getAnnouncementMessages(Long userId, int limit) {
        try {
            // 修改：直接使用repository而不是service
            List<Announcement> announcements = announcementRepository
                    .findByStatusOrderByPriorityDescPublishTimeDesc("已发布");

            // 限制数量
            if (announcements.size() > limit) {
                announcements = announcements.subList(0, limit);
            }

            // 获取用户已读的消息ID
            List<Long> readMessageIds = new ArrayList<>();
            if (userId != null) {
                readMessageIds = userMessageReadRepository
                        .findReadMessageIdsByUserIdAndMessageType(userId, "announcement");
            }

            // 转换为MessageDTO
            List<MessageDTO> messages = new ArrayList<>();
            for (Announcement announcement : announcements) {
                MessageDTO message = convertToMessageDTO(announcement);
                message.setIsRead(readMessageIds.contains(announcement.getId()));
                messages.add(message);
            }

            return messages;
        } catch (Exception e) {
            logger.error("获取公告消息列表失败", e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取未读消息数量
     */
    public UnreadCountDTO getUnreadCount(Long userId) {
        UnreadCountDTO dto = new UnreadCountDTO(0, 0, 0, 0);

        try {
            if (userId == null) {
                return dto;
            }

            // 获取公告未读数量
            Long announcementUnread = userMessageReadRepository
                    .countUnreadAnnouncements(userId);

            dto.setAnnouncementUnread(announcementUnread != null ? announcementUnread.intValue() : 0);
            dto.setTotalUnread(dto.getAnnouncementUnread());

            // 可以扩展其他类型的消息
            // dto.setOrderUnread(getOrderUnreadCount(userId));
            // dto.setSystemUnread(getSystemUnreadCount(userId));

        } catch (Exception e) {
            logger.error("获取未读消息数量失败", e);
        }

        return dto;
    }

    /**
     * 获取单个消息的阅读状态
     */
    public MessageStatusDTO getMessageStatus(Long messageId, String messageType) {
        try {
            Long userId = getCurrentUserId();
            if (userId == null) {
                return new MessageStatusDTO(messageId, false, null);
            }

            Optional<UserMessageRead> record = userMessageReadRepository
                    .findByUserIdAndMessageIdAndMessageType(userId, messageId, messageType);

            if (record.isPresent()) {
                return new MessageStatusDTO(messageId, true, record.get().getReadTime());
            } else {
                return new MessageStatusDTO(messageId, false, null);
            }
        } catch (Exception e) {
            logger.error("获取消息状态失败: messageId={}, type={}", messageId, messageType, e);
            return new MessageStatusDTO(messageId, false, null);
        }
    }

    /**
     * 标记所有公告为已读
     */
    @Transactional
    public Map<String, Object> markAllAnnouncementsAsRead(Long userId) {
        Map<String, Object> result = new HashMap<>();

        try {
            if (userId == null) {
                logger.error("标记所有公告为已读失败: 用户ID为空");
                result.put("success", false);
                result.put("message", "用户未登录");
                return result;
            }

            logger.info("标记所有公告为已读 - 用户ID: {}", userId);

            // 修改：直接使用repository而不是service
            List<Announcement> announcements = announcementRepository
                    .findByStatusOrderByPriorityDescPublishTimeDesc("已发布");

            if (announcements.isEmpty()) {
                result.put("success", true);
                result.put("message", "当前没有公告消息");
                result.put("markedCount", 0);
                return result;
            }

            List<Long> allAnnouncementIds = announcements.stream()
                    .map(Announcement::getId)
                    .collect(Collectors.toList());

            // 获取用户已读的消息ID
            List<Long> readMessageIds = userMessageReadRepository
                    .findReadMessageIdsByUserIdAndMessageType(userId, "announcement");

            // 计算未读的公告ID
            List<Long> unreadMessageIds = allAnnouncementIds.stream()
                    .filter(id -> !readMessageIds.contains(id))
                    .collect(Collectors.toList());

            // 如果没有未读消息
            if (unreadMessageIds.isEmpty()) {
                result.put("success", true);
                result.put("message", "当前没有未读消息");
                result.put("markedCount", 0);
                return result;
            }

            // 标记未读的公告
            int successCount = 0;
            for (Long messageId : unreadMessageIds) {
                try {
                    // 检查是否已存在记录
                    if (!userMessageReadRepository.existsByUserIdAndMessageIdAndMessageType(userId, messageId, "announcement")) {
                        UserMessageRead record = new UserMessageRead(userId, messageId, "announcement");
                        userMessageReadRepository.save(record);
                        successCount++;
                    }
                } catch (Exception e) {
                    logger.warn("标记消息为已读失败: messageId={}", messageId, e);
                }
            }

            logger.info("标记所有公告为已读完成: userId={}, 成功数={}, 总数={}",
                    userId, successCount, unreadMessageIds.size());

            result.put("success", true);
            result.put("message", successCount > 0 ?
                    "已成功标记" + successCount + "条消息为已读" : "操作完成");
            result.put("markedCount", successCount);

        } catch (Exception e) {
            logger.error("标记所有公告为已读失败", e);
            result.put("success", false);
            result.put("message", "系统错误");
        }

        return result;
    }
    /**
     * 转换Announcement为MessageDTO
     */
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

        // 格式化时间
        dto.setFormattedTime(formatRelativeTime(announcement.getPublishTime()));

        return dto;
    }

    /**
     * 格式化相对时间
     */
    private String formatRelativeTime(LocalDateTime time) {
        if (time == null) return "";

        LocalDateTime now = LocalDateTime.now();
        long minutes = ChronoUnit.MINUTES.between(time, now);
        long hours = ChronoUnit.HOURS.between(time, now);
        long days = ChronoUnit.DAYS.between(time, now);

        if (minutes < 1) return "刚刚";
        if (minutes < 60) return minutes + "分钟前";
        if (hours < 24) return hours + "小时前";
        if (days < 7) return days + "天前";

        return time.toLocalDate().toString();
    }

    /**
     * 分页获取公告消息（带阅读状态）
     */
    public Map<String, Object> getAnnouncementMessagesWithPagination(Long userId, int page, int size) {
        Map<String, Object> result = new HashMap<>();

        try {
            if (userId == null) {
                result.put("success", false);
                result.put("message", "用户未登录");
                return result;
            }

            // 获取总条数
            long totalItems = announcementRepository.countByStatus("已发布");
            int totalPages = (int) Math.ceil((double) totalItems / size);

            // 创建分页参数
            Pageable pageable = PageRequest.of(page - 1, size,
                    Sort.by(Sort.Direction.DESC, "priority")
                            .and(Sort.by(Sort.Direction.DESC, "publishTime")));

            Page<Announcement> announcementPage = announcementRepository
                    .findByStatusOrderByPriorityDescPublishTimeDesc("已发布", pageable);

            // 获取用户已读的消息ID
            List<Long> readMessageIds = userMessageReadRepository
                    .findReadMessageIdsByUserIdAndMessageType(userId, "announcement");

            // 转换为DTO
            List<MessageDTO> messages = new ArrayList<>();
            for (Announcement announcement : announcementPage.getContent()) {
                MessageDTO message = convertToMessageDTO(announcement);
                message.setIsRead(readMessageIds.contains(announcement.getId()));
                messages.add(message);
            }

            // 计算未读数量
            long unreadCount = messages.stream()
                    .filter(message -> !message.getIsRead())
                    .count();

            result.put("success", true);
            result.put("messages", messages);
            result.put("totalItems", totalItems);
            result.put("totalPages", totalPages);
            result.put("currentPage", page);
            result.put("unreadCount", unreadCount);

        } catch (Exception e) {
            logger.error("分页获取公告消息失败", e);
            result.put("success", false);
            result.put("message", "获取消息失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 获取所有公告消息（不分页）
     */
    public List<MessageDTO> getAllAnnouncementMessages(Long userId) {
        try {
            if (userId == null) {
                return new ArrayList<>();
            }

            // 获取所有公告
            List<Announcement> announcements = announcementRepository.findByStatusOrderByPriorityDescPublishTimeDesc("已发布");

            // 获取用户已读的消息ID
            List<Long> readMessageIds = userMessageReadRepository
                    .findReadMessageIdsByUserIdAndMessageType(userId, "announcement");

            // 转换为DTO
            List<MessageDTO> messages = new ArrayList<>();
            for (Announcement announcement : announcements) {
                MessageDTO message = convertToMessageDTO(announcement);
                message.setIsRead(readMessageIds.contains(announcement.getId()));
                messages.add(message);
            }

            return messages;

        } catch (Exception e) {
            logger.error("获取所有公告消息失败", e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取分页公告消息
     */
    public Map<String, Object> getPagedAnnouncements(Long userId, int page, int size) {
        Map<String, Object> result = new HashMap<>();

        try {
            if (userId == null) {
                result.put("success", false);
                result.put("message", "用户未登录");
                return result;
            }

            Pageable pageable = PageRequest.of(page - 1, size,
                    Sort.by(Sort.Direction.DESC, "priority")
                            .and(Sort.by(Sort.Direction.DESC, "publishTime")));

            // 获取分页数据
            Page<Announcement> announcementPage = announcementRepository
                    .findByStatusOrderByPriorityDescPublishTimeDesc("已发布", pageable);

            // 获取用户已读的消息ID
            List<Long> readMessageIds = userMessageReadRepository
                    .findReadMessageIdsByUserIdAndMessageType(userId, "announcement");

            // 转换为DTO
            List<MessageDTO> messages = new ArrayList<>();
            for (Announcement announcement : announcementPage.getContent()) {
                MessageDTO message = convertToMessageDTO(announcement);
                message.setIsRead(readMessageIds.contains(announcement.getId()));
                messages.add(message);
            }

            result.put("success", true);
            result.put("messages", messages);
            result.put("totalItems", announcementPage.getTotalElements());
            result.put("totalPages", announcementPage.getTotalPages());
            result.put("currentPage", page);
            result.put("pageSize", size);

            // 计算当前页的未读数量
            long unreadCount = messages.stream()
                    .filter(message -> !message.getIsRead())
                    .count();
            result.put("unreadCount", unreadCount);

        } catch (Exception e) {
            logger.error("获取分页公告消息失败", e);
            result.put("success", false);
            result.put("message", "获取消息失败: " + e.getMessage());
        }

        return result;
    }


}
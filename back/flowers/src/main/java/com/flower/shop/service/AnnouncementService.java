package com.flower.shop.service;

import com.flower.shop.entity.Announcement;
import com.flower.shop.repository.AnnouncementRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class AnnouncementService {

    private static final Logger logger = LoggerFactory.getLogger(AnnouncementService.class);

    @Autowired
    private AnnouncementRepository announcementRepository;

    /**
     * 获取所有公告
     */
    public List<Announcement> getAllAnnouncements() {
        return announcementRepository.findAll(Sort.by(Sort.Direction.DESC, "priority")
                .and(Sort.by(Sort.Direction.DESC, "publishTime")));
    }

    /**
     * 分页获取公告
     */
    public Page<Announcement> getAnnouncementsWithPagination(int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Direction.DESC, "priority")
                        .and(Sort.by(Sort.Direction.DESC, "publishTime")));
        return announcementRepository.findAllByOrderByPriorityDescPublishTimeDesc(pageable);
    }

    /**
     * 根据状态获取公告
     */
    public List<Announcement> getAnnouncementsByStatus(String status) {
        return announcementRepository.findByStatusOrderByPriorityDescPublishTimeDesc(status);
    }

    /**
     * 分页获取指定状态的公告
     */
    public Page<Announcement> getAnnouncementsByStatusWithPagination(String status, int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size,
                Sort.by(Sort.Direction.DESC, "priority")
                        .and(Sort.by(Sort.Direction.DESC, "publishTime")));
        return announcementRepository.findByStatusOrderByPriorityDescPublishTimeDesc(status, pageable);
    }

    /**
     * 根据ID获取公告
     */
    public Optional<Announcement> getAnnouncementById(Long id) {
        return announcementRepository.findById(id);
    }

    /**
     * 创建公告
     */
    @Transactional
    public Announcement createAnnouncement(Announcement announcement) {
        announcement.setPublishTime(LocalDateTime.now());
        announcement.setUpdateTime(LocalDateTime.now());
        if (announcement.getStatus() == null) {
            announcement.setStatus("已发布"); // 默认状态改为中文
        }
        if (announcement.getPriority() == null) {
            announcement.setPriority(0);
        }
        return announcementRepository.save(announcement);
    }

    /**
     * 更新公告（通过ID）
     */
    @Transactional
    public Announcement updateAnnouncement(Long id, Announcement announcementDetails) {
        Announcement announcement = announcementRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("公告不存在，ID: " + id));

        announcement.setTitle(announcementDetails.getTitle());
        announcement.setContent(announcementDetails.getContent());
        if (announcementDetails.getPublisher() != null) {
            announcement.setPublisher(announcementDetails.getPublisher());
        }
        if (announcementDetails.getStatus() != null) {
            announcement.setStatus(announcementDetails.getStatus());
        }
        if (announcementDetails.getPriority() != null) {
            announcement.setPriority(announcementDetails.getPriority());
        }
        announcement.setUpdateTime(LocalDateTime.now());

        return announcementRepository.save(announcement);
    }

    /**
     * 搜索公告
     */
    public Page<Announcement> searchAnnouncements(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(page - 1, size);
        return announcementRepository.searchAnnouncements(keyword, pageable);
    }

    /**
     * 获取公告统计信息
     */
    public Map<String, Long> getAnnouncementStats() {
        Map<String, Long> stats = new HashMap<>();
        stats.put("total", announcementRepository.count());
        // 使用英文属性名，避免 Spring EL 解析问题
        stats.put("published", announcementRepository.countByStatus("已发布"));
        stats.put("draft", announcementRepository.countByStatus("草稿"));
        stats.put("archived", announcementRepository.countByStatus("已归档"));
        return stats;
    }

    /**
     * 获取所有已发布公告（用于前台展示）
     */
    public List<Announcement> getAllPublishedAnnouncements() {
        return announcementRepository.findByStatusOrderByPriorityDescPublishTimeDesc("已发布");
    }

    /**
     * 定时任务清理超过3天的公告
     */
    public int deleteAnnouncementsOlderThan(LocalDateTime dateTime) {
        try {
            return announcementRepository.deleteByPublishTimeBefore(dateTime);
        } catch (Exception e) {
            logger.error("删除过期公告失败", e);
            return 0;
        }
    }

    /**
     * 删除公告
     */
    @Transactional
    public void deleteAnnouncement(Long id) {
        if (!announcementRepository.existsById(id)) {
            throw new RuntimeException("公告不存在，ID: " + id);
        }
        announcementRepository.deleteById(id);
    }

    /**
     * 获取最近的公告
     */
    public List<Announcement> getRecentAnnouncements(int limit) {
        try {
            // 获取所有已发布公告，按发布时间倒序
            List<Announcement> allPublished = announcementRepository.findByStatusOrderByPriorityDescPublishTimeDesc("已发布");

            // 如果数量超过限制，只返回前limit条
            if (allPublished.size() > limit) {
                return allPublished.subList(0, limit);
            }
            return allPublished;
        } catch (Exception e) {
            logger.error("获取最近公告失败", e);
            return new ArrayList<>();
        }
    }
}
package com.flower.shop.task;

import com.flower.shop.service.AnnouncementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class AnnouncementCleanupTask {

    private static final Logger logger = LoggerFactory.getLogger(AnnouncementCleanupTask.class);

    @Autowired
    private AnnouncementService announcementService;

    // 每天凌晨3点执行清理（清理超过30天的公告）
    @Scheduled(cron = "0 0 3 * * ?")
    public void cleanupOldAnnouncements() {
        logger.info("开始清理超过30天的公告...");

        try {
            LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
            int deletedCount = announcementService.deleteAnnouncementsOlderThan(thirtyDaysAgo);

            logger.info("成功清理 {} 条超过30天的公告", deletedCount);
        } catch (Exception e) {
            logger.error("清理公告失败", e);
        }
    }
}
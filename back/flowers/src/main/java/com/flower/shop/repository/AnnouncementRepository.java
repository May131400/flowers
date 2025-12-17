package com.flower.shop.repository;

import com.flower.shop.entity.Announcement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {

    // 查找所有已发布公告按状态,并按优先级和发布时间排序
    List<Announcement> findByStatusOrderByPriorityDescPublishTimeDesc(String status);

    // 分页按状态查找
    Page<Announcement> findByStatusOrderByPriorityDescPublishTimeDesc(String status, Pageable pageable);

    // 分页查找所有并按优先级和发布时间排序
    @Query("SELECT a FROM Announcement a ORDER BY a.priority DESC, a.publishTime DESC")
    Page<Announcement> findAllByOrderByPriorityDescPublishTimeDesc(Pageable pageable);

    // 搜索公告
    @Query("SELECT a FROM Announcement a WHERE " +
            "LOWER(a.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(a.content) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
            "LOWER(a.publisher) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "ORDER BY a.priority DESC, a.publishTime DESC")
    Page<Announcement> searchAnnouncements(@Param("keyword") String keyword, Pageable pageable);

    // 查找最近公告
    @Query("SELECT a FROM Announcement a WHERE a.publishTime >= :startTime " +
            "ORDER BY a.priority DESC, a.publishTime DESC")
    List<Announcement> findRecentAnnouncements(@Param("startTime") LocalDateTime startTime, Pageable pageable);

    // 查找已发布的最近公告（用户可见）
    @Query("SELECT a FROM Announcement a WHERE a.publishTime >= :startTime AND a.status = 'published' " +
            "ORDER BY a.priority DESC, a.publishTime DESC")
    List<Announcement> findPublishedAnnouncements(@Param("startTime") LocalDateTime startTime, Pageable pageable);

    // 查找已发布的最近公告（用户可见）
    @Query("SELECT a FROM Announcement a WHERE a.publishTime >= :startTime AND a.status = 'published' " +
            "ORDER BY a.priority DESC, a.publishTime DESC")
    List<Announcement> findRecentPublishedAnnouncements(@Param("startTime") LocalDateTime startTime, Pageable pageable);

    // 定时任务删除过期的公告（3天）
    @Modifying
    @Query("DELETE FROM Announcement a WHERE a.publishTime < :dateTime")
    int deleteByPublishTimeBefore(@Param("dateTime") LocalDateTime dateTime);

    // 添加新的查询方法，支持中文状态
    @Query("SELECT a FROM Announcement a WHERE a.publishTime >= :startTime AND a.status = :status ORDER BY a.priority DESC, a.publishTime DESC")
    List<Announcement> findRecentPublishedAnnouncements(@Param("startTime") LocalDateTime startTime,
                                                        @Param("status") String status,
                                                        Pageable pageable);


    /**
     * 获取所有已发布公告
     */
    @Query("SELECT a FROM Announcement a WHERE a.status = '已发布' ORDER BY a.priority DESC, a.publishTime DESC")
    List<Announcement> findAllPublished();

    /**
     * 获取最近N条已发布公告
     */
    @Query("SELECT a FROM Announcement a WHERE a.status = '已发布' ORDER BY a.priority DESC, a.publishTime DESC")
    List<Announcement> findRecentPublished(@Param("limit") int limit, Pageable pageable);

    // 统计方法
    long countByStatus(String status);
}
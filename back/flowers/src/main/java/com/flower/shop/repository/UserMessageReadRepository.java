package com.flower.shop.repository;

import com.flower.shop.entity.UserMessageRead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserMessageReadRepository extends JpaRepository<UserMessageRead, Long> {

    /**
     * 根据用户ID、消息ID和消息类型查找阅读记录
     */
    Optional<UserMessageRead> findByUserIdAndMessageIdAndMessageType(
            Long userId, Long messageId, String messageType);

    /**
     * 查询用户是否已读某个消息
     */
    boolean existsByUserIdAndMessageIdAndMessageType(
            Long userId, Long messageId, String messageType);

    /**
     * 获取用户已读的消息ID列表
     */
    @Query("SELECT umr.messageId FROM UserMessageRead umr WHERE umr.userId = :userId AND umr.messageType = :messageType")
    List<Long> findReadMessageIdsByUserIdAndMessageType(
            @Param("userId") Long userId,
            @Param("messageType") String messageType);

    /**
     * 获取用户的未读消息数量
     */
    @Query("SELECT COUNT(DISTINCT a.id) FROM Announcement a WHERE a.status = '已发布' AND a.id NOT IN " +
            "(SELECT umr.messageId FROM UserMessageRead umr WHERE umr.userId = :userId AND umr.messageType = 'announcement')")
    Long countUnreadAnnouncements(@Param("userId") Long userId);

    /**
     * 标记消息为已读（如果不存在则创建）
     */
    @Modifying
    @Transactional
    @Query(value = "INSERT IGNORE INTO user_message_read (user_id, message_id, message_type, read_time, created_at) " +
            "VALUES (:userId, :messageId, :messageType, NOW(), NOW())", nativeQuery = true)
    int markAsRead(@Param("userId") Long userId,
                   @Param("messageId") Long messageId,
                   @Param("messageType") String messageType);

    /**
     * 删除用户的阅读记录
     */
    @Modifying
    @Transactional
    @Query("DELETE FROM UserMessageRead umr WHERE umr.userId = :userId AND umr.messageId = :messageId")
    void deleteByUserIdAndMessageId(@Param("userId") Long userId,
                                    @Param("messageId") Long messageId);

    /**
     * 获取用户最后阅读消息的时间
     */
    @Query("SELECT MAX(umr.readTime) FROM UserMessageRead umr WHERE umr.userId = :userId AND umr.messageType = :messageType")
    Optional<LocalDateTime> findLastReadTime(@Param("userId") Long userId,
                                             @Param("messageType") String messageType);
}
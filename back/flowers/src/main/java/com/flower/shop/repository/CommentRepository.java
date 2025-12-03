package com.flower.shop.repository;

import com.flower.shop.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    // 根据鲜花ID查找评论，按创建时间倒序排列
    List<Comment> findByFlowerIdOrderByCreateTimeDesc(Long flowerId);

    // 根据用户ID查找评论，按创建时间倒序排列
    List<Comment> findByUserIdOrderByCreateTimeDesc(Long userId);

    // 根据父评论ID查找回复，按创建时间正序排列
    List<Comment> findByParentIdOrderByCreateTimeAsc(Long parentId);

    // 根据鲜花ID查找主评论（不包括回复）
    List<Comment> findByFlowerIdAndParentIdIsNull(Long flowerId);

    // 统计鲜花的评论数量
    Long countByFlowerId(Long flowerId);

    // 统计用户的评论数量
    Long countByUserId(Long userId);

    // 检查用户是否已经评论过某个鲜花
    boolean existsByFlowerIdAndUserId(Long flowerId, Long userId);

    // 统计鲜花的平均评分（只计算有评分的主评论）
    @Query("SELECT AVG(c.rating) FROM Comment c WHERE c.flowerId = :flowerId AND c.parentId IS NULL AND c.rating IS NOT NULL")
    Double findAverageRatingByFlowerId(@Param("flowerId") Long flowerId);
}
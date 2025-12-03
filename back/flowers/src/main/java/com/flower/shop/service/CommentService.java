package com.flower.shop.service;

import com.flower.shop.entity.Comment;
import com.flower.shop.entity.User;
import com.flower.shop.repository.CommentRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class CommentService {

    private static final Logger logger = LoggerFactory.getLogger(CommentService.class);

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private UserService userService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 获取指定鲜花的评论总数（包括主评论和回复）
     */
    public long getTotalCommentCount(Long flowerId) {
        try {
            Long count = commentRepository.countByFlowerId(flowerId);
            return count != null ? count :  0L;
        } catch (Exception e) {
            logger.error("获取评论总数失败: flowerId={}", flowerId, e);
            return 0L;
        }
    }

    /**
     * 获取评论统计信息
     */
    public Map<String, Object> getCommentStats(Long flowerId) {
        Map<String, Object> stats = new HashMap<>();

        try {
            // 评论总数
            Long commentCount = getTotalCommentCount(flowerId);
            stats.put("commentCount", commentCount);

            // 平均评分（只计算有评分的评论）
            Double averageRating = getAverageRating(flowerId);
            stats.put("averageRating", averageRating);

            // 是否有评论
            boolean hasComments = commentCount > 0;
            stats.put("hasComments", hasComments);

            stats.put("success", true);

        } catch (Exception e) {
            logger.error("获取评论统计信息失败: flowerId={}", flowerId, e);
            stats.put("commentCount", 0L);
            stats.put("averageRating", 0.0);
            stats.put("hasComments", false);
            stats.put("success", false);
            stats.put("error", e.getMessage());
        }

        return stats;
    }

    /**
     * 添加评论
     */
    @Transactional
    public Comment addComment(Long userId, Long flowerId, String content, Integer rating) {
        logger.info("添加评论: userId={}, flowerId={}, rating={}", userId, flowerId, rating);

        // 参数验证
        if (content == null || content.trim().isEmpty()) {
            throw new RuntimeException("评论内容不能为空");
        }
        if (content.length() > 500) {
            throw new RuntimeException("评论内容不能超过500字");
        }
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new RuntimeException("评分必须在1-5之间");
        }

        // 获取用户信息
        User user = getUserByIdOrThrow(userId);

        // 创建评论
        Comment comment = new Comment();
        comment.setFlowerId(flowerId);
        comment.setUserId(userId);
        comment.setUserName(user.getUsername());
        comment.setContent(content.trim());
        comment.setRating(rating);
        comment.setCreateTime(LocalDateTime.now());
        comment.setLikeCount(0);
        comment.setDislikeCount(0);

        Comment savedComment = commentRepository.save(comment);
        logger.info("评论添加成功: commentId={}", savedComment.getId());
        return savedComment;
    }

    /**
     * 添加回复评论
     */
    @Transactional
    public Comment addReply(Long userId, Long flowerId, String content, Long parentId,
                            Long replyToUserId, String replyToUserName) {
        logger.info("添加回复: userId={}, flowerId={}, parentId={}", userId, flowerId, parentId);

        // 基本参数验证
        if (content == null || content.trim().isEmpty()) {
            throw new RuntimeException("回复内容不能为空");
        }
        if (content.length() > 500) {
            throw new RuntimeException("回复内容不能超过500字");
        }
        if (parentId == null) {
            throw new RuntimeException("父评论ID不能为空");
        }

        // 验证父评论是否存在
        Comment parentComment = commentRepository.findById(parentId)
                .orElseThrow(() -> new RuntimeException("父评论不存在"));

        // 获取用户信息
        User user = getUserByIdOrThrow(userId);

        // 创建回复评论
        Comment reply = new Comment();
        reply.setFlowerId(flowerId);
        reply.setUserId(userId);
        reply.setUserName(user.getUsername());
        reply.setContent(content.trim());
        reply.setParentId(parentId);
        reply.setReplyToUserId(replyToUserId);
        reply.setReplyToUserName(replyToUserName);
        reply.setRating(null); // 回复不需要评分
        reply.setCreateTime(LocalDateTime.now());
        reply.setLikeCount(0);
        reply.setDislikeCount(0);

        Comment savedReply = commentRepository.save(reply);
        logger.info("回复添加成功: replyId={}", savedReply.getId());
        return savedReply;
    }

    /**
     * 点赞评论
     */
    @Transactional
    public Map<String, Object> likeComment(Long commentId, Long userId) {
        Comment comment = getCommentByIdOrThrow(commentId);
        Map<String, Object> result = new HashMap<>();

        try {
            // 解析已点赞用户列表
            Set<Long> likedUsers = parseUserIds(comment.getLikedUsers());
            Set<Long> dislikedUsers = parseUserIds(comment.getDislikedUsers());

            if (likedUsers.contains(userId)) {
                // 已经点赞过，取消点赞
                likedUsers.remove(userId);
                comment.setLikeCount(comment.getLikeCount() != null ? comment.getLikeCount() - 1 : 0);
                result.put("action", "unlike");
                result.put("message", "取消点赞成功");
            } else {
                // 添加点赞
                likedUsers.add(userId);
                comment.setLikeCount(comment.getLikeCount() != null ? comment.getLikeCount() + 1 : 1);
                result.put("action", "like");
                result.put("message", "点赞成功");

                // 如果之前点踩过，取消点踩
                if (dislikedUsers.contains(userId)) {
                    dislikedUsers.remove(userId);
                    comment.setDislikeCount(comment.getDislikeCount() != null ? comment.getDislikeCount() - 1 : 0);
                }
            }

            // 更新用户列表
            comment.setLikedUsers(serializeUserIds(likedUsers));
            comment.setDislikedUsers(serializeUserIds(dislikedUsers));
            commentRepository.save(comment);

            result.put("success", true);
            result.put("likeCount", comment.getLikeCount() != null ? comment.getLikeCount() : 0);
            result.put("dislikeCount", comment.getDislikeCount() != null ? comment.getDislikeCount() : 0);

        } catch (Exception e) {
            logger.error("点赞操作失败", e);
            result.put("success", false);
            result.put("message", "操作失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 点踩评论
     */
    @Transactional
    public Map<String, Object> dislikeComment(Long commentId, Long userId) {
        Comment comment = getCommentByIdOrThrow(commentId);
        Map<String, Object> result = new HashMap<>();

        try {
            // 解析已点踩用户列表
            Set<Long> dislikedUsers = parseUserIds(comment.getDislikedUsers());
            Set<Long> likedUsers = parseUserIds(comment.getLikedUsers());

            if (dislikedUsers.contains(userId)) {
                // 已经点踩过，取消点踩
                dislikedUsers.remove(userId);
                comment.setDislikeCount(comment.getDislikeCount() != null ? comment.getDislikeCount() - 1 : 0);
                result.put("action", "undislike");
                result.put("message", "取消点踩成功");
            } else {
                // 添加点踩
                dislikedUsers.add(userId);
                comment.setDislikeCount(comment.getDislikeCount() != null ? comment.getDislikeCount() + 1 : 1);
                result.put("action", "dislike");
                result.put("message", "点踩成功");

                // 如果之前点赞过，取消点赞
                if (likedUsers.contains(userId)) {
                    likedUsers.remove(userId);
                    comment.setLikeCount(comment.getLikeCount() != null ? comment.getLikeCount() - 1 : 0);
                }
            }

            // 更新用户列表
            comment.setDislikedUsers(serializeUserIds(dislikedUsers));
            comment.setLikedUsers(serializeUserIds(likedUsers));
            commentRepository.save(comment);

            result.put("success", true);
            result.put("likeCount", comment.getLikeCount() != null ? comment.getLikeCount() : 0);
            result.put("dislikeCount", comment.getDislikeCount() != null ? comment.getDislikeCount() : 0);

        } catch (Exception e) {
            logger.error("点踩操作失败", e);
            result.put("success", false);
            result.put("message", "操作失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 获取鲜花的评论列表
     */
    public List<Comment> getCommentsByFlowerId(Long flowerId) {
        try {
            List<Comment> allComments = commentRepository.findByFlowerIdOrderByCreateTimeDesc(flowerId);
            return allComments != null ? allComments : Collections.emptyList();
        } catch (Exception e) {
            logger.error("获取评论列表失败: flowerId={}", flowerId, e);
            return Collections.emptyList();
        }
    }

    /**
     * 删除评论
     */
    @Transactional
    public boolean deleteComment(Long commentId, Long userId) {
        Comment comment = getCommentByIdOrThrow(commentId);

        // 验证权限：只能删除自己的评论
        if (!comment.getUserId().equals(userId)) {
            throw new RuntimeException("无权删除他人评论");
        }

        try {
            // 如果是主评论，同时删除所有回复
            if (comment.getParentId() == null) {
                List<Comment> replies = commentRepository.findByParentIdOrderByCreateTimeAsc(commentId);
                if (!replies.isEmpty()) {
                    commentRepository.deleteAll(replies);
                }
            }

            commentRepository.delete(comment);
            return true;
        } catch (Exception e) {
            logger.error("删除评论失败", e);
            throw new RuntimeException("删除评论失败: " + e.getMessage());
        }
    }

    /**
     * 获取评论数量
     */
    public int getCommentCountByFlowerId(Long flowerId) {
        try {
            Long count = commentRepository.countByFlowerId(flowerId);
            return count != null ? count.intValue() : 0;
        } catch (Exception e) {
            logger.error("获取评论数量失败: flowerId={}", flowerId, e);
            return 0;
        }
    }

    /**
     * 获取鲜花平均评分
     */
    public Double getAverageRating(Long flowerId) {
        try {
            Double avgRating = commentRepository.findAverageRatingByFlowerId(flowerId);
            if (avgRating == null) {
                return 0.0;
            }
            return Math.round(avgRating * 10.0) / 10.0;
        } catch (Exception e) {
            logger.error("获取平均评分失败: flowerId={}", flowerId, e);
            return 0.0;
        }
    }

    /**
     * 根据ID获取评论
     */
    private Comment getCommentByIdOrThrow(Long commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new RuntimeException("评论不存在，ID: " + commentId));
    }

    /**
     * 根据ID获取用户
     */
    private User getUserByIdOrThrow(Long userId) {
        return userService.getUserById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
    }

    /**
     * 解析用户ID列表
     */
    private Set<Long> parseUserIds(String usersJson) {
        try {
            if (usersJson == null || usersJson.trim().isEmpty() || "[]".equals(usersJson)) {
                return new HashSet<>();
            }
            return objectMapper.readValue(usersJson, new TypeReference<Set<Long>>() {});
        } catch (Exception e) {
            return new HashSet<>();
        }
    }

    /**
     * 序列化用户ID列表
     */
    private String serializeUserIds(Set<Long> userIds) {
        try {
            return objectMapper.writeValueAsString(userIds);
        } catch (Exception e) {
            return "[]";
        }
    }
}
package com.flower.shop.controller;

import com.flower.shop.entity.Comment;
import com.flower.shop.entity.User;
import com.flower.shop.repository.CommentRepository;
import com.flower.shop.service.CommentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

@Controller
@RequestMapping("/comment")
public class CommentController {

    private static final Logger logger = LoggerFactory.getLogger(CommentController.class);

    @Autowired
    private CommentService commentService;

    @Autowired
    private CommentRepository commentRepository;

    /**
     * 添加评论 - 表单提交
     */
    @PostMapping("/add")
    @ResponseBody
    public Map<String, Object> addComment(@RequestParam Long flowerId,
                                          @RequestParam(required = false) String content,
                                          @RequestParam(required = false, defaultValue = "0") Integer rating,
                                          HttpSession session) {
        Map<String, Object> result = new HashMap<>();
        try {
            User user = (User) session.getAttribute("user");
            if (user == null) {
                result.put("success", false);
                result.put("message", "请先登录");
                return result;
            }

            // 使用正确的方法名 addComment
            Comment comment = commentService.addComment(user.getId(), flowerId, content, rating);

            // 返回评论数据用于前端静态添加
            Map<String, Object> commentData = new HashMap<>();
            commentData.put("id", comment.getId());
            commentData.put("content", comment.getContent());
            commentData.put("userName", comment.getUserName());
            commentData.put("userId", comment.getUserId());
            commentData.put("rating", comment.getRating());
            commentData.put("createTime", comment.getCreateTime());

            result.put("success", true);
            result.put("message", "评论成功");
            result.put("comment", commentData);
            return result;

        } catch (Exception e) {
            logger.error("添加评论失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "评论失败: " + e.getMessage());
            return result;
        }
    }

    /**
     * 回复评论
     */
    @PostMapping("/reply")
    @ResponseBody
    public Map<String, Object> replyComment(@RequestParam Long flowerId,
                                            @RequestParam Long parentId,
                                            @RequestParam String content,
                                            @RequestParam Long replyToUserId,
                                            @RequestParam String replyToUserName,
                                            HttpSession session) {
        Map<String, Object> result = new HashMap<>();
        try {
            User user = (User) session.getAttribute("user");
            if (user == null) {
                result.put("success", false);
                result.put("message", "请先登录");
                return result;
            }

            // 使用正确的方法名 addReply
            Comment reply = commentService.addReply(user.getId(), flowerId, content, parentId, replyToUserId, replyToUserName);

            // 返回回复数据用于前端静态添加
            Map<String, Object> commentData = new HashMap<>();
            commentData.put("id", reply.getId());
            commentData.put("content", reply.getContent());
            commentData.put("userName", reply.getUserName());
            commentData.put("userId", reply.getUserId());
            commentData.put("replyToUserName", reply.getReplyToUserName());
            commentData.put("createTime", reply.getCreateTime());
            commentData.put("parentId", reply.getParentId());

            result.put("success", true);
            result.put("message", "回复成功");
            result.put("comment", commentData);
            return result;

        } catch (Exception e) {
            logger.error("回复评论失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "回复失败: " + e.getMessage());
            return result;
        }
    }

    /**
     * 删除评论
     */
    @PostMapping("/delete/{id}")
    @ResponseBody
    public Map<String, Object> deleteComment(@PathVariable Long id, HttpSession session) {
        Map<String, Object> result = new HashMap<>();
        try {
            User user = (User) session.getAttribute("user");
            if (user == null) {
                result.put("success", false);
                result.put("message", "请先登录");
                return result;
            }

            // 使用正确的方法名 deleteComment
            boolean deleteSuccess = commentService.deleteComment(id, user.getId());

            if (deleteSuccess) {
                result.put("success", true);
                result.put("message", "删除成功");
            } else {
                result.put("success", false);
                result.put("message", "删除失败");
            }
            return result;

        } catch (Exception e) {
            logger.error("删除评论失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", "删除失败: " + e.getMessage());
            return result;
        }
    }

    /**
     * 点赞评论
     */
    @PostMapping("/like/{commentId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> likeComment(@PathVariable Long commentId,
                                                           HttpSession session) {
        logger.info("收到点赞请求: commentId={}", commentId);
        Map<String, Object> result = new HashMap<>();

        User user = (User) session.getAttribute("user");
        if (user == null) {
            result.put("success", false);
            result.put("message", "请先登录");
            return ResponseEntity.ok(result);
        }

        try {
            Map<String, Object> likeResult = commentService.likeComment(commentId, user.getId());
            result.putAll(likeResult);
        } catch (Exception e) {
            logger.error("点赞失败", e);
            result.put("success", false);
            result.put("message", "点赞失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 点踩评论
     */
    @PostMapping("/dislike/{commentId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> dislikeComment(@PathVariable Long commentId,
                                                              HttpSession session) {
        logger.info("收到点踩请求: commentId={}", commentId);
        Map<String, Object> result = new HashMap<>();

        User user = (User) session.getAttribute("user");
        if (user == null) {
            result.put("success", false);
            result.put("message", "请先登录");
            return ResponseEntity.ok(result);
        }

        try {
            Map<String, Object> dislikeResult = commentService.dislikeComment(commentId, user.getId());
            result.putAll(dislikeResult);
        } catch (Exception e) {
            logger.error("点踩失败", e);
            result.put("success", false);
            result.put("message", "点踩失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 测试接口
     */
    @GetMapping("/test")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> testConnection() {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "评论服务连接正常");
        return ResponseEntity.ok(result);
    }
}
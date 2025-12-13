package com.flower.shop.controller;

import com.flower.shop.dto.ReviewRequest;
import com.flower.shop.entity.Order;
import com.flower.shop.entity.Review;
import com.flower.shop.entity.User;
import com.flower.shop.service.OrderService;
import com.flower.shop.service.ReviewService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.util.*;

@Controller
@RequestMapping("/review")
public class ReviewController {

    private static final Logger logger = LoggerFactory.getLogger(ReviewController.class);

    @Autowired
    private ReviewService reviewService;

    @Autowired
    private OrderService  orderService;

    /**
     * 显示创建评价页面
     */
    @GetMapping("/create/{orderId}")
    public String createReviewPage(@PathVariable Long orderId,
                                   HttpSession session,
                                   Model model) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/login";
        }

        // 获取订单信息
        Order order = orderService.getOrderById(orderId);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }

        // 验证权限
        if (!order.getUserId().equals(user.getId())) {
            throw new RuntimeException("无权评价此订单");
        }

        // 调试：打印订单状态
        logger.info("订单 {} 状态检查: {}, 用户: {}",
                orderId, order.getStatus(), user.getUsername());

        // 检查是否可以评价（支持中英文状态）
        String status = order.getStatus();
        boolean canReview = "已收货".equals(status) || "已完成".equals(status) ||
                "received".equalsIgnoreCase(status) || "completed".equalsIgnoreCase(status);

        if (!canReview) {
            logger.warn("订单 {} 状态 {} 无法评价", orderId, status);
            return "redirect:/order/detail/" + orderId;
        }

        // 检查是否已经评价过
        boolean hasReviewed = reviewService.hasUserReviewedOrder(user.getId(), orderId);
        if (hasReviewed) {
            return "redirect:/order/detail/" + orderId;
        }

        // 将订单信息添加到模型
        model.addAttribute("order", order);
        model.addAttribute("orderItems", order.getOrderItems());

        return "review-create";
    }


    /**
     * 提交评价
     */
    @PostMapping("/submit")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> submitReview(
            @ModelAttribute ReviewRequest request,
            @RequestParam(value = "images", required = false) List<MultipartFile> images,
            HttpSession session) {

        Map<String, Object> response = new HashMap<>();
        User user = (User) session.getAttribute("user");

        try {
            logger.info("收到评价提交请求 - 用户: {}, 订单ID: {}, 商品数量: {}",
                    user != null ? user.getUsername() : "unknown",
                    request.getOrderId(),
                    request.getItems() != null ? request.getItems().size() : 0);

            if (user == null) {
                response.put("success", false);
                response.put("message", "请先登录");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
            }

            // ★★★★ 查看订单状态 ★★★★
            try {
                Order order = orderService.getOrderById(request.getOrderId());
                logger.info("订单 {} 当前状态: {}, 用户ID: {}, 当前用户ID: {}",
                        order.getId(), order.getStatus(),
                        order.getUserId(), user.getId());
            } catch (Exception e) {
                logger.warn("获取订单信息失败: {}", e.getMessage());
            }

            // 验证请求数据
            if (request.getOrderId() == null) {
                response.put("success", false);
                response.put("message", "订单ID不能为空");
                return ResponseEntity.badRequest().body(response);
            }

            if (request.getItems() == null || request.getItems().isEmpty()) {
                response.put("success", false);
                response.put("message", "至少需要评价一个商品");
                return ResponseEntity.badRequest().body(response);
            }

            // 检查是否已经评价过
            boolean hasReviewed = reviewService.hasUserReviewedOrder(user.getId(), request.getOrderId());
            if (hasReviewed) {
                response.put("success", false);
                response.put("message", "您已经评价过该订单，无法重复评价");
                return ResponseEntity.badRequest().body(response);
            }

            // 处理图片上传
            List<String> imageUrls = new ArrayList<>();
            if (images != null && !images.isEmpty()) {
                try {
                    imageUrls = reviewService.uploadReviewImages(images);
                    logger.info("图片上传成功，获取到 {} 个图片URL", imageUrls.size());
                } catch (Exception e) {
                    logger.warn("图片上传失败: {}", e.getMessage());
                    // 图片上传失败不影响评价提交，继续处理
                }
            }

            // 为所有评价项分配相同的图片
            if (!imageUrls.isEmpty() && request.getItems() != null && !request.getItems().isEmpty()) {
                for (ReviewRequest.ReviewItem item : request.getItems()) {
                    // 检查图片是否重复
                    if (item.getImages() == null) {
                        item.setImages(new ArrayList<>());
                    }
                    for (String imageUrl : imageUrls) {
                        if (!item.getImages().contains(imageUrl)) {
                            item.getImages().add(imageUrl);
                        }
                    }
                }
                logger.info("将 {} 张图片分配给所有 {} 个商品",
                        imageUrls.size(), request.getItems().size());
            }

            // 提交评价
            reviewService.submitReview(user.getId(), request);

            response.put("success", true);
            response.put("message", "评价提交成功");
            response.put("orderId", request.getOrderId());

            logger.info("评价提交成功 - 用户: {}, 订单ID: {}", user.getUsername(), request.getOrderId());

            return ResponseEntity.ok(response);

        } catch (RuntimeException e) {
            // 捕获业务异常，返回友好的错误信息
            logger.warn("评价提交业务异常 - 用户: {}, 订单ID: {}, 错误: {}",
                    user != null ? user.getUsername() : "unknown",
                    request != null ? request.getOrderId() : "unknown",
                    e.getMessage());

            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        } catch (Exception e) {
            logger.error("提交评价失败 - 用户: {}, 订单ID: {}, 错误: {}",
                    user != null ? user.getUsername() : "unknown",
                    request != null ? request.getOrderId() : "unknown",
                    e.getMessage(), e);

            response.put("success", false);
            response.put("message", "评价提交失败，请稍后重试");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }


    /**
     * 获取订单评价
     */
    @GetMapping("/order/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getOrderReviews(
            @PathVariable Long orderId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            logger.info("用户 {} 获取订单评价，订单ID: {}", user.getUsername(), orderId);

            // 获取订单评价
            List<Review> reviews = reviewService.getReviewsByOrderId(orderId);

            // 验证用户权限 - 只能查看自己的订单评价
            if (!reviews.isEmpty()) {
                Review firstReview = reviews.get(0);
                if (!firstReview.getUser().getId().equals(user.getId())) {
                    Map<String, Object> response = new HashMap<>();
                    response.put("success", false);
                    response.put("message", "无权查看此订单的评价");
                    return ResponseEntity.status(403).body(response);
                }
            }

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("reviews", reviews);
            response.put("total", reviews.size());

            logger.info("成功获取订单 {} 的评价，共 {} 条", orderId, reviews.size());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("获取订单评价失败 - 用户: {}, 订单ID: {}, 错误: {}",
                    user != null ? user.getUsername() : "未知",
                    orderId, e.getMessage(), e);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取评价失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 获取用户的所有评价
     */
    @GetMapping("/user")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getUserReviews(HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            logger.info("用户 {} 获取所有评价", user.getUsername());

            List<Review> reviews = reviewService.getReviewsByUserId(user.getId());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("reviews", reviews);
            response.put("total", reviews.size());

            logger.info("成功获取用户 {} 的所有评价，共 {} 条", user.getUsername(), reviews.size());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("获取用户评价失败 - 用户: {}, 错误: {}",
                    user.getUsername(), e.getMessage(), e);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取评价失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 删除评价
     */
    @DeleteMapping("/{reviewId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> deleteReview(
            @PathVariable Long reviewId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            logger.info("用户 {} 删除评价，评价ID: {}", user.getUsername(), reviewId);

            // 删除评价
            reviewService.deleteReview(reviewId, user.getId());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "评价删除成功");

            logger.info("用户 {} 成功删除评价 {}", user.getUsername(), reviewId);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("删除评价失败 - 用户: {}, 评价ID: {}, 错误: {}",
                    user.getUsername(), reviewId, e.getMessage(), e);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "删除评价失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 更新评价
     */
    @PutMapping("/{reviewId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateReview(
            @PathVariable Long reviewId,
            @RequestBody ReviewRequest.ReviewItem updateData,
            HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            logger.info("用户 {} 更新评价，评价ID: {}", user.getUsername(), reviewId);

            // 更新评价
            reviewService.updateReview(reviewId, updateData);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "评价更新成功");

            logger.info("用户 {} 成功更新评价 {}", user.getUsername(), reviewId);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("更新评价失败 - 用户: {}, 评价ID: {}, 错误: {}",
                    user.getUsername(), reviewId, e.getMessage(), e);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "更新评价失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 检查订单是否已评价
     */
    @GetMapping("/check/{orderId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> checkOrderReviewed(
            @PathVariable Long orderId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            logger.info("用户 {} 检查订单是否已评价，订单ID: {}", user.getUsername(), orderId);

            boolean hasReviewed = reviewService.hasUserReviewedOrder(user.getId(), orderId);
            List<Review> reviews = reviewService.getReviewsByOrderId(orderId);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("hasReviewed", hasReviewed);
            response.put("reviews", reviews);
            response.put("reviewCount", reviews.size());

            logger.info("订单 {} 评价检查结果：已评价 - {}", orderId, hasReviewed);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            logger.error("检查订单评价失败 - 用户: {}, 订单ID: {}, 错误: {}",
                    user.getUsername(), orderId, e.getMessage(), e);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "检查评价失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }
}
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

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
    public String submitReview(
            @ModelAttribute ReviewRequest request,
            @RequestParam(value = "reviewImages", required = false) MultipartFile[] images,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        User user = (User) session.getAttribute("user");

        try {
            logger.info("收到评价提交请求 - 用户: {}, 订单ID: {}, 商品数量: {}",
                    user != null ? user.getUsername() : "unknown",
                    request.getOrderId(),
                    request.getItems() != null ? request.getItems().size() : 0);

            if (user == null) {
                redirectAttributes.addFlashAttribute("error", "请先登录");
                return "redirect:/login";
            }

            // 验证必要参数
            if (request.getOrderId() == null) {
                redirectAttributes.addFlashAttribute("error", "订单ID不能为空");
                return "redirect:/order/detail/" + (request.getOrderId() != null ? request.getOrderId() : "");
            }

            if (request.getItems() == null || request.getItems().isEmpty()) {
                redirectAttributes.addFlashAttribute("error", "至少需要评价一个商品");
                return "redirect:/order/detail/" + request.getOrderId();
            }

            // ★★★★ 修复：正确处理图片上传
            if (images != null && images.length > 0) {
                try {
                    List<String> imageUrls = reviewService.uploadReviewImages(Arrays.asList(images));
                    logger.info("图片上传成功，获取到 {} 个图片URL: {}", imageUrls.size(), imageUrls);

                    // ★★★★ 修复：将图片URL添加到每个评价项
                    for (ReviewRequest.ReviewItem item : request.getItems()) {
                        if (item.getImages() == null) {
                            item.setImages(new ArrayList<>());
                        }
                        // 每个商品使用相同的图片（或者你可以根据需求调整）
                        item.getImages().addAll(imageUrls);
                        logger.info("为商品 {} 添加 {} 张图片", item.getFlowerName(), imageUrls.size());
                    }
                } catch (Exception e) {
                    logger.error("图片上传失败", e);
                    // 图片上传失败时，可以不阻止评价提交，只是不包含图片
                    redirectAttributes.addFlashAttribute("warning", "图片上传失败，但评价已提交");
                }
            } else {
                logger.info("没有上传图片");
            }

            // 提交评价
            reviewService.submitReview(user.getId(), request);

            // 添加成功消息
            redirectAttributes.addFlashAttribute("success", "评价提交成功！");

            logger.info("评价提交成功 - 用户: {}, 订单ID: {}", user.getUsername(), request.getOrderId());

            // 重定向回订单详情页面
            return "redirect:/order/detail/" + request.getOrderId();

        } catch (RuntimeException e) {
            logger.error("评价提交业务异常", e);
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/order/detail/" + request.getOrderId();

        } catch (Exception e) {
            logger.error("提交评价失败", e);
            redirectAttributes.addFlashAttribute("error", "评价提交失败，请稍后重试");
            return "redirect:/order/detail/" + request.getOrderId();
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
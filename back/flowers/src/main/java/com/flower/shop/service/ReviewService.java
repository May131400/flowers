package com.flower.shop.service;

import com.flower.shop.dto.ReviewRequest;
import com.flower.shop.entity.Flower;
import com.flower.shop.entity.Order;
import com.flower.shop.entity.Review;
import com.flower.shop.entity.ReviewImage;
import com.flower.shop.entity.User;
import com.flower.shop.repository.OrderRepository;
import com.flower.shop.repository.ReviewImageRepository;
import com.flower.shop.repository.ReviewRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ReviewService {

    private static final Logger logger = LoggerFactory.getLogger(ReviewService.class);

    // 添加文件上传配置
    private final String UPLOAD_DIR = "uploads/reviews/";

    // 在构造函数中创建上传目录
    public ReviewService() {
        try {
            Path uploadPath = Paths.get(UPLOAD_DIR);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }
        } catch (IOException e) {
            logger.error("创建上传目录失败", e);
        }
    }

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ReviewImageRepository reviewImageRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private FlowerService flowerService;

    @Autowired
    private UserService userService;

    @Autowired
    private OrderValidationService orderValidationService;

    /**
     * 提交评价
     */
    @Transactional
    public void submitReview(Long userId, ReviewRequest request) {
        Long orderId = request.getOrderId();
        List<ReviewRequest.ReviewItem> reviewItems = request.getItems();

        logger.info("开始提交评价 - 用户ID: {}, 订单ID: {}, 评价项数量: {}",
                userId, orderId, reviewItems != null ? reviewItems.size() : 0);

        if (orderId == null) throw new RuntimeException("订单ID不能为空");
        if (reviewItems == null || reviewItems.isEmpty()) throw new RuntimeException("请至少评价一个商品");

        Optional<Order> orderOpt = orderRepository.findById(orderId);
        if (!orderOpt.isPresent()) throw new RuntimeException("订单不存在");

        Order order = orderOpt.get();
        if (!order.getUserId().equals(userId)) throw new RuntimeException("无权评价此订单");

        Optional<User> userOpt = userService.findById(userId);
        if (!userOpt.isPresent()) throw new RuntimeException("用户不存在");

        User user = userOpt.get();

        for (ReviewRequest.ReviewItem item : reviewItems) {
            logger.info("处理评价项 - 商品ID: {}, 商品名: {}, 评分: {}, 图片数量: {}",
                    item.getFlowerId(), item.getFlowerName(), item.getRating(),
                    item.getImages() != null ? item.getImages().size() : 0);

            if (item.getRating() == null || item.getRating() < 1 || item.getRating() > 5)
                throw new RuntimeException("请为每个商品选择1-5星的评分");
            if (item.getContent() == null || item.getContent().trim().isEmpty())
                throw new RuntimeException("请填写评价内容");

            Optional<Flower> flowerOpt = flowerService.findById(item.getFlowerId());
            if (!flowerOpt.isPresent()) throw new RuntimeException("商品不存在: " + item.getFlowerId());

            Flower flower = flowerOpt.get();

            Review review = new Review();
            review.setOrder(order);
            review.setFlower(flower);
            review.setUser(user);
            review.setFlowerName(item.getFlowerName());
            review.setRating(item.getRating());
            review.setContent(item.getContent().trim());
            review.setCreatedTime(LocalDateTime.now());
            review.setUpdatedTime(LocalDateTime.now());

            Review savedReview = reviewRepository.save(review);
            logger.info("评价保存成功 - 评价ID: {}", savedReview.getId());

            boolean hasImages = false;

            if (item.getImages() != null && !item.getImages().isEmpty()) {
                logger.info("开始保存评价图片 - 数量: {}", item.getImages().size());

                List<ReviewImage> reviewImages = new ArrayList<>();
                for (String imageUrl : item.getImages()) {
                    if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                        ReviewImage reviewImage = new ReviewImage();
                        reviewImage.setReview(savedReview);
                        reviewImage.setImageUrl(imageUrl.trim());
                        reviewImage.setCreatedTime(LocalDateTime.now());
                        reviewImages.add(reviewImage);
                    }
                }

                if (!reviewImages.isEmpty()) {
                    reviewImageRepository.saveAll(reviewImages);
                    savedReview.setReviewImages(reviewImages);
                    savedReview.setImages(item.getImages());
                    hasImages = true;
                    logger.info("保存评价图片成功 - 评价ID: {}, 图片数量: {}", savedReview.getId(), reviewImages.size());
                }
            }

            savedReview.setHasImages(hasImages);
            reviewRepository.save(savedReview);
            logger.info("用户 {} 为商品 {} 创建评价成功，包含图片: {}", userId, item.getFlowerId(), hasImages);
        }

        order.setStatus("已评价");
        order.setUpdatedTime(LocalDateTime.now());
        orderRepository.save(order);
        logger.info("更新订单 {} 状态为: 已评价", orderId);

        for (ReviewRequest.ReviewItem item : reviewItems) {
            // 修复：这里需要调用updateFlowerRating方法，参数是Long类型
            updateFlowerRating(item.getFlowerId());
        }

        logger.info("用户 {} 完成订单 {} 的所有评价，共 {} 个商品", userId, orderId, reviewItems.size());
    }

    /**
     * 上传评价图片
     */
    public List<String> uploadReviewImages(List<MultipartFile> images) {
        List<String> imageUrls = new ArrayList<>();

        for (MultipartFile image : images) {
            if (!image.isEmpty()) {
                try {
                    String originalFilename = image.getOriginalFilename();
                    String fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
                    String uniqueFilename = UUID.randomUUID().toString() + fileExtension;

                    Path filePath = Paths.get(UPLOAD_DIR, uniqueFilename);
                    Files.copy(image.getInputStream(), filePath);

                    String imageUrl = "/uploads/reviews/" + uniqueFilename;
                    imageUrls.add(imageUrl);

                    logger.info("图片上传成功: {} -> {}", originalFilename, imageUrl);

                } catch (IOException e) {
                    logger.error("图片上传失败: {}", image.getOriginalFilename(), e);
                    throw new RuntimeException("图片上传失败: " + e.getMessage());
                }
            }
        }

        return imageUrls;
    }

    /**
     * 获取订单的所有评价
     */
    public List<Review> getReviewsByOrderId(Long orderId) {
        List<Review> reviews = reviewRepository.findByOrderId(orderId);

        for (Review review : reviews) {
            List<ReviewImage> images = reviewImageRepository.findByReviewId(review.getId());
            review.setReviewImages(images);

            List<String> imageUrls = new ArrayList<>();
            for (ReviewImage image : images) {
                imageUrls.add(image.getImageUrl());
            }
            review.setImages(imageUrls);
        }

        return reviews;
    }

    /**
     * 检查用户是否已经评价过该订单
     */
    public boolean hasUserReviewedOrder(Long userId, Long orderId) {
        try {
            List<Review> reviews = reviewRepository.findByOrderId(orderId);
            return reviews.stream().anyMatch(review -> review.getUser().getId().equals(userId));
        } catch (Exception e) {
            logger.error("检查评价状态失败 - 用户: {}, 订单: {}", userId, orderId, e);
            return false;
        }
    }

    /**
     * 更新商品评分统计 - 新增一个重载方法接受Long参数
     */
    private void updateFlowerRating(Long flowerId) {
        try {
            Long reviewCount = reviewRepository.countByFlowerId(flowerId);
            Double avgRating = reviewRepository.getAverageRatingByFlowerId(flowerId);

            if (reviewCount > 0 && avgRating != null) {
                Flower flower = flowerService.findById(flowerId).orElse(null);
                if (flower != null) {
                    double roundedRating = Math.round(avgRating * 10.0) / 10.0;
                    flower.setAverageRating(roundedRating);
                    flower.setReviewCount(reviewCount.intValue());
                    flowerService.save(flower);
                    logger.info("更新商品 {} 评分成功: 平均分 {}, 评价数 {}", flowerId, roundedRating, reviewCount);
                }
            }
        } catch (Exception e) {
            logger.error("更新商品评分失败 - 商品ID: {}, 错误: {}", flowerId, e.getMessage(), e);
        }
    }

    /**
     * 保存评价图片
     */
    private void saveReviewImages(Review review, List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            logger.info("评价 {} 没有图片", review.getId());
            return;
        }

        List<ReviewImage> images = new ArrayList<>();

        for (String imageUrl : imageUrls) {
            if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                ReviewImage reviewImage = new ReviewImage();
                reviewImage.setReview(review);
                reviewImage.setImageUrl(imageUrl.trim());
                reviewImage.setCreatedTime(LocalDateTime.now());
                images.add(reviewImage);

                logger.info("创建评价图片记录 - URL: {}", imageUrl);
            }
        }

        if (!images.isEmpty()) {
            reviewImageRepository.saveAll(images);
            logger.info("保存评价图片成功 - 评价ID: {}, 图片数量: {}", review.getId(), images.size());
        } else {
            logger.info("没有有效的图片URL需要保存");
        }
    }

    /**
     * 创建单个商品的评价
     */
    @Transactional
    public Review createReview(Long orderId, Long flowerId, Long userId,
                               Integer rating, String content, List<String> images) {
        // 检查是否已经评价过该订单
        if (hasUserReviewedOrder(userId, orderId)) {
            throw new RuntimeException("您已经评价过该订单");
        }

        // 直接使用 orderRepository
        Optional<Order> orderOpt = orderRepository.findById(orderId);
        Optional<Flower> flowerOpt = flowerService.findById(flowerId);
        Optional<User> userOpt = userService.findById(userId);

        if (!orderOpt.isPresent() || !flowerOpt.isPresent() || !userOpt.isPresent()) {
            throw new RuntimeException("订单、商品或用户不存在");
        }

        Order order = orderOpt.get();
        Flower flower = flowerOpt.get();
        User user = userOpt.get();

        // 验证订单是否属于该用户
        if (!order.getUserId().equals(userId)) {
            throw new RuntimeException("无权评价此订单");
        }

        // 使用 OrderValidationService 验证订单状态
        if (!orderValidationService.canReviewOrder(order)) {
            throw new RuntimeException("只能评价已完成的订单");
        }

        // 创建评价实体
        Review review = new Review();
        review.setOrder(order);
        review.setFlower(flower);
        review.setUser(user);
        review.setFlowerName(flower.getName());
        review.setRating(rating);
        review.setContent(content);
        review.setHasImages(false);
        review.setCreatedTime(LocalDateTime.now());
        review.setUpdatedTime(LocalDateTime.now());

        Review savedReview = reviewRepository.save(review);

        // 处理图片
        if (images != null && !images.isEmpty()) {
            saveReviewImages(savedReview, images);
            savedReview.setHasImages(true);
            reviewRepository.save(savedReview);
        }

        updateFlowerRating(flowerId);

        logger.info("用户 {} 为商品 {} 创建单个评价成功", userId, flowerId);

        return savedReview;
    }


    /**
     * 检查用户是否评价过特定商品
     */
    public boolean hasUserReviewedFlower(Long userId, Long orderId, Long flowerId) {
        return reviewRepository.existsByUserIdAndOrderIdAndFlowerId(userId, orderId, flowerId);
    }

    /**
     * 根据ID获取评价
     */
    public Review getReviewById(Long reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new RuntimeException("评价不存在"));

        // ★★★★ 加载图片 ★★★★
        List<ReviewImage> images = reviewImageRepository.findByReviewId(reviewId);
        review.setReviewImages(images);

        // 提取图片URL到临时字段
        List<String> imageUrls = new ArrayList<>();
        for (ReviewImage image : images) {
            imageUrls.add(image.getImageUrl());
        }
        review.setImages(imageUrls);

        logger.info("评价 {} 加载了 {} 张图片", reviewId, imageUrls.size());

        return review;
    }

    /**
     * 获取商品的所有评价
     */
    public List<Review> getReviewsByFlowerId(Long flowerId) {
        List<Review> reviews = reviewRepository.findByFlowerId(flowerId);

        // 为每个评价加载图片
        for (Review review : reviews) {
            List<ReviewImage> images = reviewImageRepository.findByReviewId(review.getId());
            List<String> imageUrls = new ArrayList<>();
            for (ReviewImage image : images) {
                imageUrls.add(image.getImageUrl());
            }
            review.setImages(imageUrls);
        }

        return reviews;
    }

    /**
     * 获取用户的所有评价
     */
    public List<Review> getReviewsByUserId(Long userId) {
        List<Review> reviews = reviewRepository.findByUserId(userId);

        // 为每个评价加载图片
        for (Review review : reviews) {
            List<ReviewImage> images = reviewImageRepository.findByReviewId(review.getId());
            List<String> imageUrls = new ArrayList<>();
            for (ReviewImage image : images) {
                imageUrls.add(image.getImageUrl());
            }
            review.setImages(imageUrls);
        }

        return reviews;
    }

    /**
     * 删除评价
     */
    @Transactional
    public void deleteReview(Long reviewId) {
        Review review = getReviewById(reviewId);
        Long flowerId = review.getFlower().getId();

        // 先删除图片
        reviewImageRepository.deleteByReviewId(reviewId);

        // 再删除评价
        reviewRepository.delete(review);

        // 删除后更新商品评分
        updateFlowerRating(flowerId);

        logger.info("删除评价 {} 成功", reviewId);
    }

    /**
     * 删除评价（带用户验证）
     */
    @Transactional
    public void deleteReview(Long reviewId, Long userId) {
        Review review = getReviewById(reviewId);

        if (!review.getUser().getId().equals(userId)) {
            throw new RuntimeException("无权删除此评价");
        }

        Long flowerId = review.getFlower().getId();

        // 先删除图片
        reviewImageRepository.deleteByReviewId(reviewId);

        // 再删除评价
        reviewRepository.delete(review);

        // 更新商品评分
        updateFlowerRating(flowerId);

        logger.info("用户 {} 删除评价 {} 成功", userId, reviewId);
    }

    /**
     * 更新评价
     */
    @Transactional
    public void updateReview(Long reviewId, ReviewRequest.ReviewItem updateData) {
        Review review = getReviewById(reviewId);

        if (updateData.getRating() != null) {
            review.setRating(updateData.getRating());
        }
        if (updateData.getContent() != null) {
            review.setContent(updateData.getContent());
        }

        // 处理图片更新
        if (updateData.getImages() != null) {
            // 删除原有图片
            reviewImageRepository.deleteByReviewId(reviewId);

            // 保存新图片
            if (!updateData.getImages().isEmpty()) {
                saveReviewImages(review, updateData.getImages());
                review.setHasImages(true);
            } else {
                review.setHasImages(false);
            }
        }

        review.setUpdatedTime(LocalDateTime.now());
        reviewRepository.save(review);

        // 更新商品评分
        updateFlowerRating(review.getFlower().getId());

        logger.info("更新评价 {} 成功", reviewId);
    }

    public boolean canReviewOrder(Order order) {
        return orderValidationService.canReviewOrder(order);
    }

    /**
     * 提交整合评价
     */
    @Transactional
    public void submitIntegratedReview(Long userId, ReviewRequest request) {
        Long orderId = request.getOrderId();
        List<ReviewRequest.ReviewItem> reviewItems = request.getItems();

        logger.info("提交整合评价 - 用户ID: {}, 订单ID: {}, 评价项数量: {}",
                userId, orderId, reviewItems != null ? reviewItems.size() : 0);

        if (orderId == null) throw new RuntimeException("订单ID不能为空");
        if (reviewItems == null || reviewItems.isEmpty()) throw new RuntimeException("请至少评价一个商品");

        // 检查是否已经评价过
        if (hasUserReviewedOrder(userId, orderId)) {
            throw new RuntimeException("您已经评价过该订单");
        }

        Optional<Order> orderOpt = orderRepository.findById(orderId);
        if (!orderOpt.isPresent()) throw new RuntimeException("订单不存在");

        Order order = orderOpt.get();
        if (!order.getUserId().equals(userId)) throw new RuntimeException("无权评价此订单");

        Optional<User> userOpt = userService.findById(userId);
        if (!userOpt.isPresent()) throw new RuntimeException("用户不存在");

        User user = userOpt.get();

        // 检查订单状态是否可以评价
        if (!orderValidationService.canReviewOrder(order)) {
            throw new RuntimeException("只能评价已完成的订单");
        }

        // 获取第一个评价项的通用数据（评分、内容、图片）
        ReviewRequest.ReviewItem firstItem = reviewItems.get(0);
        Integer rating = firstItem.getRating();
        String content = firstItem.getContent();
        List<String> images = firstItem.getImages();

        if (rating == null || rating < 1 || rating > 5)
            throw new RuntimeException("请选择1-5星的评分");
        if (content == null || content.trim().isEmpty())
            throw new RuntimeException("请填写评价内容");

        // 为每个商品创建相同的评价
        for (ReviewRequest.ReviewItem item : reviewItems) {
            Optional<Flower> flowerOpt = flowerService.findById(item.getFlowerId());
            if (!flowerOpt.isPresent()) throw new RuntimeException("商品不存在: " + item.getFlowerId());

            Flower flower = flowerOpt.get();

            Review review = new Review();
            review.setOrder(order);
            review.setFlower(flower);
            review.setUser(user);
            review.setFlowerName(item.getFlowerName());
            review.setRating(rating); // 使用相同的评分
            review.setContent(content.trim()); // 使用相同的内容
            review.setCreatedTime(LocalDateTime.now());
            review.setUpdatedTime(LocalDateTime.now());

            Review savedReview = reviewRepository.save(review);
            logger.info("为商品 {} 创建评价成功 - 评价ID: {}", item.getFlowerId(), savedReview.getId());

            // 保存图片（所有商品共享相同的图片）
            if (images != null && !images.isEmpty()) {
                List<ReviewImage> reviewImages = new ArrayList<>();
                for (String imageUrl : images) {
                    if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                        ReviewImage reviewImage = new ReviewImage();
                        reviewImage.setReview(savedReview);
                        reviewImage.setImageUrl(imageUrl.trim());
                        reviewImage.setCreatedTime(LocalDateTime.now());
                        reviewImages.add(reviewImage);
                    }
                }

                if (!reviewImages.isEmpty()) {
                    reviewImageRepository.saveAll(reviewImages);
                    savedReview.setReviewImages(reviewImages);
                    savedReview.setImages(images);
                    savedReview.setHasImages(true);
                    logger.info("为评价 {} 保存 {} 张图片", savedReview.getId(), reviewImages.size());
                }
            }

            reviewRepository.save(savedReview);
        }

        // 更新订单状态
        order.setStatus("已评价");
        order.setUpdatedTime(LocalDateTime.now());
        orderRepository.save(order);
        logger.info("更新订单 {} 状态为: 已评价", orderId);

        // 更新每个商品的评分统计
        for (ReviewRequest.ReviewItem item : reviewItems) {
            updateFlowerRating(item.getFlowerId());
        }

        logger.info("用户 {} 完成订单 {} 的整合评价，共 {} 个商品", userId, orderId, reviewItems.size());
    }


}
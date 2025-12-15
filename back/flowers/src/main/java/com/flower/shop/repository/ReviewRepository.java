package com.flower.shop.repository;

import com.flower.shop.dto.ReviewRequest;
import com.flower.shop.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    // 基本查询方法
    List<Review> findByOrderId(Long orderId);

    List<Review> findByFlowerId(Long flowerId);

    List<Review> findByUserId(Long userId);

    // 存在性检查方法
    boolean existsByUserIdAndOrderId(Long userId, Long orderId);

    boolean existsByUserIdAndOrderIdAndFlowerId(Long userId, Long orderId, Long flowerId);

    // 自定义查询方法
    @Query("SELECT r FROM Review r WHERE r.order.id = :orderId AND r.flower.id = :flowerId")
    List<Review> findByOrderIdAndFlowerId(@Param("orderId") Long orderId, @Param("flowerId") Long flowerId);

    @Query("SELECT COUNT(r) FROM Review r WHERE r.flower.id = :flowerId")
    long countByFlowerId(@Param("flowerId") Long flowerId);

    @Query("SELECT AVG(r.rating) FROM Review r WHERE r.flower.id = :flowerId")
    Double getAverageRatingByFlowerId(@Param("flowerId") Long flowerId);

}
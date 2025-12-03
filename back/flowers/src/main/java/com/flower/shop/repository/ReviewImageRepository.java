package com.flower.shop.repository;

import com.flower.shop.entity.ReviewImage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReviewImageRepository extends JpaRepository<ReviewImage, Long> {

    List<ReviewImage> findByReviewId(Long reviewId);

    @Query("SELECT ri FROM ReviewImage ri WHERE ri.review.id IN :reviewIds")
    List<ReviewImage> findByReviewIds(@Param("reviewIds") List<Long> reviewIds);

    void deleteByReviewId(Long reviewId);
}
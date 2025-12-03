package com.flower.shop.entity;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reviews")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id")
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flower_id")
    private Flower flower;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "flower_name")
    private String flowerName;

    private Integer rating;

    @Column(columnDefinition = "TEXT")
    private String content;

    // 使用一对多关系存储图片
    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.LAZY, mappedBy = "review")
    private List<ReviewImage> reviewImages = new ArrayList<>();

    // 临时字段，用于前端显示图片URL
    @Transient
    private List<String> images = new ArrayList<>();

    @Column(name = "has_images")
    private Boolean hasImages = false;

    @Column(name = "created_time")
    private LocalDateTime createdTime;

    @Column(name = "updated_time")
    private LocalDateTime updatedTime;

    // 构造函数
    public Review() {}

    public Review(Order order, Flower flower, User user, Integer rating, String content) {
        this.order = order;
        this.flower = flower;
        this.user = user;
        this.rating = rating;
        this.content = content;
        this.createdTime = LocalDateTime.now();
        this.updatedTime = LocalDateTime.now();
    }

    // Getter和Setter方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }

    public Flower getFlower() { return flower; }
    public void setFlower(Flower flower) { this.flower = flower; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getFlowerName() { return flowerName; }
    public void setFlowerName(String flowerName) { this.flowerName = flowerName; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public List<ReviewImage> getReviewImages() { return reviewImages; }
    public void setReviewImages(List<ReviewImage> reviewImages) {
        this.reviewImages = reviewImages;
    }

    public List<String> getImages() { return images; }
    public void setImages(List<String> images) {
        this.images = images;
        this.hasImages = images != null && !images.isEmpty();
    }

    public Boolean getHasImages() { return hasImages; }
    public void setHasImages(Boolean hasImages) { this.hasImages = hasImages; }

    public LocalDateTime getCreatedTime() { return createdTime; }
    public void setCreatedTime(LocalDateTime createdTime) { this.createdTime = createdTime; }

    public LocalDateTime getUpdatedTime() { return updatedTime; }
    public void setUpdatedTime(LocalDateTime updatedTime) { this.updatedTime = updatedTime; }
}
package com.flower.shop.entity;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "reviews")
@Data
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

    @Setter
    @Getter
    @Transient  // 表示这个字段不持久化到数据库
    private boolean combinedDisplay = false;

    @Setter
    @Getter
    @Transient
    private int totalItems = 1;

    @OneToMany(cascade = CascadeType.ALL, fetch = FetchType.LAZY, mappedBy = "review")
    private List<ReviewImage> reviewImages = new ArrayList<>();

    @Transient
    private List<String> images = new ArrayList<>();

    @Column(name = "has_images")
    private Boolean hasImages = false;

    @Column(name = "created_time")
    private LocalDateTime createdTime;

    @Column(name = "updated_time")
    private LocalDateTime updatedTime;

}
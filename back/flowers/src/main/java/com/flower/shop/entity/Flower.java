package com.flower.shop.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Setter
@Getter
@Entity
@Table(name = "flowers")
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class Flower {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "category_id", nullable = false)
    @JsonIgnoreProperties({"flowers", "hibernateLazyInitializer", "handler"})
    private Category category;

    private Double price;

    @Column(name = "stock")
    private Long stock;

    @Column(name = "image_url")
    private String imageUrl;

    private String description;

    @Column(name = "created_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    @Column(name = "updated_time")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedTime;

    @Column(name = "average_rating")
    private Double averageRating;

    @Column(name = "review_count")
    private Integer reviewCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private FlowerStatus status;

    // 构造方法
    public Flower() {
        this.createdTime = LocalDateTime.now();
        this.updatedTime = LocalDateTime.now();
        this.status = FlowerStatus.AVAILABLE;
        this.stock = 0L;
        this.reviewCount = 0;
        this.averageRating = 0.0;
    }

    // 获取分类名称
    @Transient
    public String getCategoryName() {
        if (category != null && category.getName() != null) {
            return category.getName();
        }
        return "未分类";
    }

    // 获取分类ID
    @Transient
    public Integer getCategoryId() {
        if (category != null && category.getId() != null) {
            return category.getId();
        }
        return null;
    }

    public void setStatus(String status) {
        try {
            this.status = FlowerStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            try {
                this.status = FlowerStatus.fromDbValue(status);
            } catch (IllegalArgumentException e2) {
                this.status = FlowerStatus.AVAILABLE;
            }
        }
    }

    public void setStatus(FlowerStatus status) {
        this.status = status;
    }

    // 获取数据库存储值
    public String getStatusDbValue() {
        return this.status != null ? this.status.getDbValue() : FlowerStatus.AVAILABLE.getDbValue();
    }

    public Long getStockQuantity() {
        return this.stock;
    }

    @Override
    public String toString() {
        return "Flower{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", categoryName='" + getCategoryName() + '\'' +
                ", price=" + price +
                ", stock=" + stock +
                ", status=" + status +
                '}';
    }
}
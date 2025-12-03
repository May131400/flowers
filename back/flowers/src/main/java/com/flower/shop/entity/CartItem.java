package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Setter
@Getter
@Entity
@Table(name = "cart_items")
public class CartItem {
    // Getter 和 Setter 方法
    @Getter
    @Setter
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Getter
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Setter
    @Getter
    @Column(name = "flower_id", nullable = false)
    private Long flowerId;

    @Getter
    @Column(nullable = false)
    private Integer quantity;

    @Getter
    @Column(name = "unit_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Setter
    @Getter
    @Column(name = "total_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalPrice;

    @Setter
    @Getter
    @Column(name = "is_selected", nullable = false)
    private Boolean selected = true;

    @Setter
    @Getter
    @Column(name = "created_time", insertable = false, updatable = false)
    private LocalDateTime createdTime;

    @Setter
    @Getter
    @Column(name = "updated_time", insertable = false, updatable = false)
    private LocalDateTime updatedTime;

    // 关联的鲜花信息（非数据库字段）
    @Setter
    @Getter
    @Transient
    private String flowerName;

    @Setter
    @Getter
    @Transient
    private String imageUrl;

    @Setter
    @Getter
    @Transient
    private String category;

    @Setter
    @Transient
    private Long stock;

    // 构造函数
    public CartItem() {
        this.selected = true;
    }

    public CartItem(Long userId, Long flowerId, Integer quantity, BigDecimal unitPrice) {
        this();
        this.userId = userId;
        this.flowerId = flowerId;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalPrice = unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
        this.totalPrice = this.unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
        this.totalPrice = unitPrice.multiply(BigDecimal.valueOf(this.quantity));
    }

    public long getStock() {
        return stock;
    }
}
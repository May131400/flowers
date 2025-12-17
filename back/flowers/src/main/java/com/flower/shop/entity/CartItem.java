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
    private Integer quantity = 1; // 设置默认值

    @Getter
    @Column(name = "unit_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal unitPrice = BigDecimal.ZERO; // 设置默认值

    @Setter
    @Getter
    @Column(name = "total_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalPrice = BigDecimal.ZERO; // 设置默认值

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
        this.quantity = 1;
        this.unitPrice = BigDecimal.ZERO;
        this.totalPrice = BigDecimal.ZERO;
    }

    public CartItem(Long userId, Long flowerId, Integer quantity, BigDecimal unitPrice) {
        this();
        this.userId = userId;
        this.flowerId = flowerId;
        setQuantity(quantity); // 使用setter方法
        setUnitPrice(unitPrice); // 使用setter方法
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity != null ? quantity : 1;

        // 只有当unitPrice不为null时才计算totalPrice
        if (this.unitPrice != null) {
            this.totalPrice = this.unitPrice.multiply(BigDecimal.valueOf(this.quantity));
        } else {
            this.totalPrice = BigDecimal.ZERO;
        }
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice != null ? unitPrice : BigDecimal.ZERO;

        // 只有当quantity不为null时才计算totalPrice
        if (this.quantity != null) {
            this.totalPrice = this.unitPrice.multiply(BigDecimal.valueOf(this.quantity));
        } else {
            this.totalPrice = BigDecimal.ZERO;
        }
    }

    public long getStock() {
        return stock != null ? stock : 0L;
    }

    public void calculateTotalPrice() {
        if (this.unitPrice != null && this.quantity != null) {
            this.totalPrice = this.unitPrice.multiply(BigDecimal.valueOf(this.quantity));
        } else {
            this.totalPrice = BigDecimal.ZERO;
        }
    }
}
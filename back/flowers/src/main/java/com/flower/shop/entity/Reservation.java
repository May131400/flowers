package com.flower.shop.entity;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "reservations")
public class Reservation {
    @Setter
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Setter
    @Column(name = "flower_id", nullable = false)
    private Long flowerId;

    @Setter
    @Column(name = "reservation_id", unique = true)
    private String reservationId; // 预订ID字段

    @Setter
    @Column(name = "flower_name", nullable = false)
    private String flowerName;

    @Setter
    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Setter
    @Column(name = "unit_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Setter
    @Column(name = "total_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalPrice;

    @Setter
    @Column(name = "reservation_date", nullable = false)
    private LocalDate reservationDate;

    @Setter
    @Column(name = "reservation_time", nullable = false)
    private String reservationTime;

    @Setter
    @Column(name = "recipient_name", nullable = false)
    private String recipientName;

    @Setter
    @Column(name = "recipient_phone", nullable = false)
    private String recipientPhone;

    @Setter
    @Column(name = "province", nullable = false)
    private String province;

    @Setter
    @Column(name = "city", nullable = false)
    private String city;

    @Setter
    @Column(name = "district")
    private String district;

    @Setter
    @Column(name = "detail_address", nullable = false)
    private String detailAddress;

    @Setter
    @Column(name = "full_address", nullable = false)
    private String fullAddress;

    @Setter
    @Column(name = "note")
    private String note;

    // ✅ 修改：使用中文状态
    @Setter
    @Column(name = "status", nullable = false)
    private String status = "待处理";

    @Setter
    @Column(name = "order_id", nullable = true)
    private Long orderId;

    // 保持原有的关联关系
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", insertable = false, updatable = false)
    private Order order;

    @Setter
    @Column(name = "created_time")
    private LocalDateTime createdTime;

    @Setter
    @Column(name = "updated_time")
    private LocalDateTime updatedTime;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    // 构造函数
    public Reservation() {
        this.createdTime = LocalDateTime.now();
        this.updatedTime = LocalDateTime.now();
    }

    public void setOrder(Order order) {
        this.order = order;
        if (order != null) {
            this.orderId = order.getId();
        }
        this.updatedTime = LocalDateTime.now();
    }

    public String getOrderNumber() {
        return this.order != null ? this.order.getOrderNumber() : null;
    }

    public String getPreorderId() {
        return this.order != null ? this.order.getPreorderId() : null;
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedTime = LocalDateTime.now();
    }

    // 状态检查方法
    public boolean isPending() {
        return "待处理".equals(status);
    }

    public boolean isConfirmed() {
        return "已确认".equals(status);
    }

    public boolean isShipped() {
        return "已发货".equals(status);
    }

    public boolean isCompleted() {
        return "已完成".equals(status);
    }

    public boolean isCancelled() {
        return "已取消".equals(status);
    }
}
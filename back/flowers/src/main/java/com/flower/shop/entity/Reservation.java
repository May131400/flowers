package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Setter
@Getter
@Entity
@Table(name = "reservations")
public class Reservation {
    @Setter
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "flower_id", nullable = false)
    private Long flowerId;

    @Column(name = "reservation_id", unique = true)
    private String reservationId; // 预订ID字段

    @Column(name = "flower_name", nullable = false)
    private String flowerName;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal unitPrice;

    @Column(name = "total_price", precision = 10, scale = 2, nullable = false)
    private BigDecimal totalPrice;

    @Column(name = "reservation_date", nullable = false)
    private LocalDate reservationDate;

    @Column(name = "reservation_time", nullable = false)
    private String reservationTime;

    @Column(name = "recipient_name", nullable = false)
    private String recipientName;

    @Column(name = "recipient_phone", nullable = false)
    private String recipientPhone;

    @Column(name = "province", nullable = false)
    private String province;

    @Column(name = "city", nullable = false)
    private String city;

    @Column(name = "district")
    private String district;

    @Column(name = "detail_address", nullable = false)
    private String detailAddress;

    @Column(name = "full_address", nullable = false)
    private String fullAddress;

    @Column(name = "note")
    private String note;

    @Column(name = "status", nullable = false)
    private String status = "pending";

    @Column(name = "order_id", nullable = true)
    private Long orderId;

    // 保持原有的关联关系
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", insertable = false, updatable = false)
    private Order order;

    @Column(name = "created_time")
    private LocalDateTime createdTime;

    @Column(name = "updated_time")
    private LocalDateTime updatedTime;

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
}
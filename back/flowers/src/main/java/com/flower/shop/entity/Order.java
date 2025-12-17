package com.flower.shop.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date; // 添加这个导入
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Setter
@Getter
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number")
    private String orderNumber;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "preorder_id", length = 100)
    private String preorderId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    @JsonIgnore
    private User user;

    @Column(name = "total_amount")
    private BigDecimal totalAmount;

    private String status; // 存储中文状态，如："已收货"

    @Column(name = "payment_method")
    private String paymentMethod;

    @Column(name = "payment_status")
    private String paymentStatus;

    @Column(name = "shipping_address")
    private String shippingAddress;

    @Column(name = "recipient_name")
    private String recipientName;

    @Column(name = "recipient_phone")
    private String recipientPhone;

    private String note;

    @Column(name = "has_reviewed")
    private Boolean hasReviewed = false;

    // 取消相关字段
    @Column(name = "cancel_reason")
    @JsonProperty("cancelReason")
    private String cancelReason;

    @Column(name = "cancelled_by")
    @JsonProperty("cancelledBy")
    private String cancelledBy;

    @Column(name = "cancelled_time")
    @JsonProperty("cancelledTime")
    private LocalDateTime cancelledTime;

    private LocalDateTime shippedTime;
    private LocalDateTime receivedTime;

    @Column(name = "delivery_time")
    private String deliveryTime;

    @Column(name = "created_time")
    private LocalDateTime createdTime;

    @Column(name = "updated_time")
    private LocalDateTime updatedTime;

    @Column(name = "shipping_number")
    private String shippingNumber;

    @Column(name = "shipping_company")
    private String shippingCompany;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<OrderItem> orderItems = new ArrayList<>();

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY)
    @JsonIgnore
    private List<Review> reviews = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JsonIgnore
    private List<Reservation> reservations = new ArrayList<>();

    public Order() {
        this.createdTime = LocalDateTime.now();
        this.updatedTime = LocalDateTime.now();
    }

    public List<OrderItem> getUniqueItems() {
        return this.orderItems.stream()
                .collect(Collectors.toMap(
                        OrderItem::getFlowerId,
                        item -> item,
                        (existing, replacement) -> existing
                ))
                .values()
                .stream()
                .collect(Collectors.toList());
    }

    public boolean isReservationOrder() {
        return this.preorderId != null && !this.preorderId.isEmpty();
    }

    // 状态检查方法（使用中文）
    public boolean isPending() {
        return "待支付".equals(status);
    }

    public boolean isPaid() {
        return "已支付".equals(status);
    }

    public boolean isShipped() {
        return "已发货".equals(status);
    }

    public boolean isReceived() {
        return "已收货".equals(status);
    }

    public boolean isCompleted() {
        return "已完成".equals(status);
    }

    public boolean isCancelled() {
        return "已取消".equals(status);
    }

    public String getCancelNote() {
        return this.note;
    }

    /**
     * 设置更新时间（使用LocalDateTime）
     */
    public void setUpdateTime(LocalDateTime updateTime) {
        this.updatedTime = updateTime;
    }

    /**
     * 设置更新时间（兼容Java Date类型）
     */
    public void setUpdateTime(Date updateTime) {
        if (updateTime != null) {
            this.updatedTime = updateTime.toInstant()
                    .atZone(ZoneId.systemDefault())
                    .toLocalDateTime();
        }
    }

}
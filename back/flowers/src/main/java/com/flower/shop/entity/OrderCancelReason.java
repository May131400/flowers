// OrderCancelReason.java
package com.flower.shop.entity;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.time.LocalDateTime;

@Setter
@Getter
@Entity
@Table(name = "order_cancel_reasons")
public class OrderCancelReason {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "reason", nullable = false, length = 100)
    private String reason;

    @Column(name = "reason_name", length = 100)
    private String reasonName;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "cancelled_by", length = 50)
    private String cancelledBy = "user"; // user, admin, system

    @Column(name = "created_time")
    private LocalDateTime createdTime = LocalDateTime.now();

    // 构造函数
    public OrderCancelReason() {}

    public OrderCancelReason(Long orderId, Long userId, String reason, String reasonName, String details) {
        this.orderId = orderId;
        this.userId = userId;
        this.reason = reason;
        this.reasonName = reasonName;
        this.details = details;
    }

}
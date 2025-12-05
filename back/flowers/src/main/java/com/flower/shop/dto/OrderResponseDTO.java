package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Setter
@Getter
public class OrderResponseDTO {
    private Long id;
    private String orderNumber;
    private Long userId;
    private String preorderId;
    private BigDecimal totalAmount;
    private String status;
    private String paymentMethod;
    private String paymentStatus;
    private String shippingAddress;
    private String recipientName;
    private String recipientPhone;
    private String note;

    // 新增取消相关字段
    private String cancelReason;
    private String cancelledBy;
    private LocalDateTime cancelledTime;

    private String deliveryTime;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;
    private String shippingNumber;
    private String shippingCompany;
    private List<OrderItemDTO> orderItems;

    // 构造函数
    public OrderResponseDTO() {}

    // 可以添加一个完整的构造函数
    public OrderResponseDTO(Long id, String orderNumber, Long userId, String preorderId,
                            BigDecimal totalAmount, String status, String paymentMethod,
                            String paymentStatus, String shippingAddress, String recipientName,
                            String recipientPhone, String note, String cancelReason,
                            String cancelledBy, LocalDateTime cancelledTime, String deliveryTime,
                            LocalDateTime createdTime, LocalDateTime updatedTime,
                            String shippingNumber, String shippingCompany) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.userId = userId;
        this.preorderId = preorderId;
        this.totalAmount = totalAmount;
        this.status = status;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = paymentStatus;
        this.shippingAddress = shippingAddress;
        this.recipientName = recipientName;
        this.recipientPhone = recipientPhone;
        this.note = note;
        this.cancelReason = cancelReason;
        this.cancelledBy = cancelledBy;
        this.cancelledTime = cancelledTime;
        this.deliveryTime = deliveryTime;
        this.createdTime = createdTime;
        this.updatedTime = updatedTime;
        this.shippingNumber = shippingNumber;
        this.shippingCompany = shippingCompany;
    }
}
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
    private String deliveryTime;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;
    private String shippingNumber;
    private String shippingCompany;
    private List<OrderItemDTO> orderItems;

    // 构造函数、getter、setter
    public OrderResponseDTO() {}

}
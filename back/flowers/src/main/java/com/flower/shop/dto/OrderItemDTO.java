package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
public class OrderItemDTO {
    private Long id;
    private Long orderId;
    private Long flowerId;
    private String flowerName;
    private String flowerImage;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalPrice;

    // 构造函数、getter、setter
    public OrderItemDTO() {}

}
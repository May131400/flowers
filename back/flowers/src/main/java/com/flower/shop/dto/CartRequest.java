package com.flower.shop.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
public class CartRequest {
    private Long flowerId;  // 确保是 Long 类型
    private Integer quantity;
    private BigDecimal unitPrice;

    // 默认构造函数
    public CartRequest() {}

}
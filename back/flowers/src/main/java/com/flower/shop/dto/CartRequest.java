package com.flower.shop.dto;

import java.math.BigDecimal;

public class CartRequest {
    private Long flowerId;  // 确保是 Long 类型
    private Integer quantity;
    private BigDecimal unitPrice;

    // 默认构造函数
    public CartRequest() {}

    // Getter 和 Setter 方法
    public Long getFlowerId() { return flowerId; }
    public void setFlowerId(Long flowerId) { this.flowerId = flowerId; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }

    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
}
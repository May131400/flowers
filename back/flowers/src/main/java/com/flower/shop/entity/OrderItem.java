package com.flower.shop.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.math.BigDecimal;

@Setter
@Getter
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id")
    private Long orderId;

    // 修复：添加 Order 关联，并添加 @JsonIgnore 防止循环引用
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", insertable = false, updatable = false)
    @JsonIgnore  // 添加这个注解解决循环引用问题
    private Order order;

    @Column(name = "flower_id")
    private Long flowerId;

    @Column(name = "flower_name")
    private String flowerName;

    @Column(name = "flower_image")
    private String flowerImage;

    private Integer quantity;

    @Column(name = "unit_price")
    private BigDecimal unitPrice;

    @Column(name = "total_price")
    private BigDecimal totalPrice;

    // 构造函数
    public OrderItem() {}

    public OrderItem(Long orderId, Long flowerId, String flowerName, String flowerImage,
                     Integer quantity, BigDecimal unitPrice) {
        this.orderId = orderId;
        this.flowerId = flowerId;
        this.flowerName = flowerName;
        this.flowerImage = flowerImage;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalPrice = unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

}
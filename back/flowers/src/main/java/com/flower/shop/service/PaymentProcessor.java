// PaymentProcessor.java
package com.flower.shop.service;

import com.flower.shop.entity.Order;
import com.flower.shop.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Service
public class PaymentProcessor {
    
    @Autowired
    private OrderRepository orderRepository;
    
    @Autowired
    private SystemSettingService systemSettingService;
    
    private static final Logger logger = LoggerFactory.getLogger(PaymentProcessor.class);
    
    /**
     * 处理支付
     */
    public Map<String, Object> processPayment(Long orderId, String paymentMethod, Long userId) {
        try {
            // 1. 获取订单
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new RuntimeException("订单不存在"));
            
            // 2. 验证权限
            if (!order.getUserId().equals(userId)) {
                throw new RuntimeException("无权操作此订单");
            }
            
            // 3. 验证订单状态
            if (!"待支付".equals(order.getStatus())) {
                throw new RuntimeException("订单当前状态无法支付，状态：" + order.getStatus());
            }
            
            // 4. 处理支付
            return handlePayment(order, paymentMethod);
            
        } catch (Exception e) {
            logger.error("支付处理失败: {}", e.getMessage(), e);
            throw new RuntimeException("支付失败: " + e.getMessage());
        }
    }
    
    /**
     * 处理支付逻辑
     */
    private Map<String, Object> handlePayment(Order order, String paymentMethod) {
        // 简化处理：模拟支付成功
        logger.info("处理支付 - 订单号: {}, 方式: {}", order.getOrderNumber(), paymentMethod);
        
        // 更新订单状态
        order.setStatus("已支付");
        order.setPaymentMethod(getPaymentMethodName(paymentMethod));
        order.setPaymentStatus("已支付");
        order.setUpdatedTime(LocalDateTime.now());
        
        orderRepository.save(order);
        
        // 返回结果
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "支付成功");
        result.put("orderId", order.getId());
        result.put("orderNumber", order.getOrderNumber());
        result.put("status", order.getStatus());
        result.put("paymentMethod", order.getPaymentMethod());
        
        return result;
    }
    
    /**
     * 获取支付方式名称
     */
    private String getPaymentMethodName(String paymentMethod) {
        if (paymentMethod == null) return "未知";
        
        switch (paymentMethod.toLowerCase()) {
            case "wechat":
            case "wechatpay":
                return "微信支付";
            case "alipay":
                return "支付宝";
            case "bank":
            case "bankcard":
                return "银行卡支付";
            case "cod":
                return "货到付款";
            case "qcoin":
            case "qqcoin":
                return "Q币支付";
            default:
                return paymentMethod;
        }
    }
}
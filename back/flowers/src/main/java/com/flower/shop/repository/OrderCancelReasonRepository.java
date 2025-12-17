// OrderCancelReasonRepository.java
package com.flower.shop.repository;

import com.flower.shop.entity.OrderCancelReason;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderCancelReasonRepository extends JpaRepository<OrderCancelReason, Long> {

    // 根据订单ID查找取消原因
    Optional<OrderCancelReason> findByOrderId(Long orderId);

    // 根据用户ID查找取消原因列表
    List<OrderCancelReason> findByUserId(Long userId);

    // 根据用户ID和订单ID查找
    Optional<OrderCancelReason> findByUserIdAndOrderId(Long userId, Long orderId);

    // 统计用户的取消订单数量
    @Query("SELECT COUNT(ocr) FROM OrderCancelReason ocr WHERE ocr.userId = :userId")
    Long countByUserId(@Param("userId") Long userId);

    // 根据订单ID列表查找取消原因
    List<OrderCancelReason> findByOrderIdIn(List<Long> orderIds);

    // 新增方法（返回列表）
    @Query("SELECT o FROM OrderCancelReason o WHERE o.orderId = :orderId")
    List<OrderCancelReason> findAllByOrderId(@Param("orderId") Long orderId);

    // 删除方法
    @Modifying
    @Query("DELETE FROM OrderCancelReason o WHERE o.orderId = :orderId")
    void deleteByOrderId(@Param("orderId") Long orderId);

}
package com.flower.shop.repository;

import com.flower.shop.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    // 基本查询方法
    List<CartItem> findByUserId(Long userId);
    Optional<CartItem> findByUserIdAndFlowerId(Long userId, Long flowerId);
    List<CartItem> findByUserIdAndSelected(Long userId, Boolean selected);

    // 删除方法
    void deleteByUserIdAndFlowerId(Long userId, Long flowerId);

    @Modifying
    @Query("DELETE FROM CartItem c WHERE c.userId = :userId AND c.flowerId IN :flowerIds")
    void deleteByUserIdAndFlowerIdIn(@Param("userId") Long userId, @Param("flowerIds") List<Long> flowerIds);

    // 统计方法
    @Query("SELECT COALESCE(SUM(c.quantity), 0) FROM CartItem c WHERE c.userId = :userId")
    Integer sumQuantityByUserId(@Param("userId") Long userId);

    // 添加缺失的方法 - countTotalItemsByUserId
    @Query("SELECT COALESCE(SUM(c.quantity), 0) FROM CartItem c WHERE c.userId = :userId")
    Integer countTotalItemsByUserId(@Param("userId") Long userId);

    // 统计用户选中的购物车商品数量
    @Query("SELECT COALESCE(SUM(c.quantity), 0) FROM CartItem c WHERE c.userId = :userId AND c.selected = true")
    Integer countSelectedItemsByUserId(@Param("userId") Long userId);

    // 计算选中商品总金额
    @Query("SELECT COALESCE(SUM(c.totalPrice), 0) FROM CartItem c WHERE c.userId = :userId AND c.selected = true")
    BigDecimal sumSelectedTotalPriceByUserId(@Param("userId") Long userId);

    // 清空用户购物车
    @Modifying
    @Query("DELETE FROM CartItem c WHERE c.userId = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
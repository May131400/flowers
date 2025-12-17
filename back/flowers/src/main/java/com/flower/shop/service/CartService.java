package com.flower.shop.service;

import com.flower.shop.entity.CartItem;
import com.flower.shop.entity.Flower;
import com.flower.shop.repository.CartItemRepository;
import com.flower.shop.repository.FlowerRepository;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class CartService {

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private FlowerRepository flowerRepository;

    // 获取用户购物车所有商品
    public List<CartItem> getCartItems(Long userId) {
        List<CartItem> cartItems = cartItemRepository.findByUserId(userId);

        // 填充鲜花信息
        return cartItems.stream().map(cartItem -> {
            Flower flower = flowerRepository.findById(cartItem.getFlowerId()).orElse(null);
            if (flower != null) {
                cartItem.setFlowerName(flower.getName());
                cartItem.setImageUrl(flower.getImageUrl());
                // 修改这里：使用 getCategoryName() 而不是 getCategory()
                cartItem.setCategory(flower.getCategoryName());
                cartItem.setStock(flower.getStock());
            }
            return cartItem;
        }).collect(Collectors.toList());
    }

    // 添加商品到购物车
    @Transactional
    public void addToCart(Long userId, Long flowerId, Integer quantity) {
        System.out.println("Service: 用户 " + userId + " 添加商品 " + flowerId + " 数量 " + quantity);

        // 检查鲜花是否存在且库存充足
        Flower flower = flowerRepository.findById(flowerId)
                .orElseThrow(() -> {
                    System.out.println("商品不存在: " + flowerId);
                    return new RuntimeException("商品不存在");
                });

        System.out.println("找到商品: " + flower.getName() + ", 库存: " + flower.getStock());

        if (flower.getStock() <= 0) {
            throw new RuntimeException("商品已售罄");
        }

        if (quantity > flower.getStock()) {
            throw new RuntimeException("库存不足，当前库存：" + flower.getStock());
        }

        // 检查购物车是否已有该商品
        Optional<CartItem> existingItem = cartItemRepository.findByUserIdAndFlowerId(userId, flowerId);

        if (existingItem.isPresent()) {
            // 更新数量
            CartItem cartItem = existingItem.get();
            int newQuantity = cartItem.getQuantity() + quantity;
            System.out.println("更新现有商品数量: " + newQuantity);

            if (newQuantity > flower.getStock()) {
                throw new RuntimeException("库存不足，当前库存：" + flower.getStock());
            }
            cartItem.setQuantity(newQuantity);
            cartItemRepository.save(cartItem);
        } else {
            // 新增购物车项
            System.out.println("创建新的购物车项");
            CartItem newItem = new CartItem(userId, flowerId, quantity, BigDecimal.valueOf(flower.getPrice()));
            cartItemRepository.save(newItem);
        }

        System.out.println("添加购物车成功");
    }

    // 更新购物车商品数量
    @Transactional
    public void updateQuantity(Long userId, Long flowerId, Integer quantity) {
        if (quantity <= 0) {
            throw new RuntimeException("数量必须大于0");
        }

        CartItem cartItem = cartItemRepository.findByUserIdAndFlowerId(userId, flowerId)
                .orElseThrow(() -> new RuntimeException("购物车商品不存在"));

        // 检查库存
        Flower flower = flowerRepository.findById(flowerId)
                .orElseThrow(() -> new RuntimeException("商品不存在"));

        if (quantity > flower.getStock()) {
            throw new RuntimeException("库存不足，当前库存：" + flower.getStock());
        }

        cartItem.setQuantity(quantity);
        cartItemRepository.save(cartItem);
    }

    // 删除购物车商品
    @Transactional
    public void removeItem(Long userId, Long flowerId) {
        cartItemRepository.deleteByUserIdAndFlowerId(userId, flowerId);
    }

    // 删除选中的购物车商品
    @Transactional
    public void removeSelectedItems(Long userId, List<Long> flowerIds) {
        if (flowerIds != null && !flowerIds.isEmpty()) {
            cartItemRepository.deleteByUserIdAndFlowerIdIn(userId, flowerIds);
        }
    }

    // 获取购物车统计信息
    public CartSummary getCartSummary(Long userId) {
        Integer totalCount = cartItemRepository.countTotalItemsByUserId(userId);
        Integer selectedCount = cartItemRepository.countSelectedItemsByUserId(userId);
        BigDecimal selectedTotalAmount = cartItemRepository.sumSelectedTotalPriceByUserId(userId);

        if (totalCount == null) totalCount = 0;
        if (selectedCount == null) selectedCount = 0;
        if (selectedTotalAmount == null) selectedTotalAmount = BigDecimal.ZERO;

        return new CartSummary(totalCount, selectedCount, selectedTotalAmount);
    }

    // 获取选中的购物车商品
    public List<CartItem> getSelectedCartItems(Long userId) {
        List<CartItem> cartItems = cartItemRepository.findByUserIdAndSelected(userId, true);

        // 填充鲜花信息
        return cartItems.stream().map(cartItem -> {
            Flower flower = flowerRepository.findById(cartItem.getFlowerId()).orElse(null);
            if (flower != null) {
                cartItem.setFlowerName(flower.getName());
                cartItem.setImageUrl(flower.getImageUrl());
                // 修改这里：使用 getCategoryName() 而不是 getCategory()
                cartItem.setCategory(flower.getCategoryName());
                cartItem.setStock(flower.getStock());
            }
            return cartItem;
        }).collect(Collectors.toList());
    }

    // 清空购物车
    @Transactional
    public void clearCart(Long userId) {
        cartItemRepository.deleteByUserId(userId);
    }

    // 购物车统计信息类
    @Getter
    public static class CartSummary {
        // Getter 方法
        private Integer totalCount;
        private Integer selectedCount;
        private BigDecimal selectedTotalAmount;

        public CartSummary(Integer totalCount, Integer selectedCount, BigDecimal selectedTotalAmount) {
            this.totalCount = totalCount;
            this.selectedCount = selectedCount;
            this.selectedTotalAmount = selectedTotalAmount;
        }

    }


    // 根据商品ID列表获取购物车商品
    public List<CartItem> getCartItemsByFlowerIds(Long userId, List<Long> flowerIds) {
        List<CartItem> cartItems = cartItemRepository.findByUserIdAndFlowerIdIn(userId, flowerIds);

        // 填充鲜花信息
        return cartItems.stream().map(cartItem -> {
            Flower flower = flowerRepository.findById(cartItem.getFlowerId()).orElse(null);
            if (flower != null) {
                cartItem.setFlowerName(flower.getName());
                cartItem.setImageUrl(flower.getImageUrl());
                cartItem.setCategory(flower.getCategoryName());
                cartItem.setStock(flower.getStock());
            }
            return cartItem;
        }).collect(Collectors.toList());
    }

    // 检查库存
    public boolean checkStock(List<Long> flowerIds) {
        for (Long flowerId : flowerIds) {
            Flower flower = flowerRepository.findById(flowerId).orElse(null);
            if (flower == null || flower.getStock() <= 0) {
                return false;
            }
        }
        return true;
    }

    // 获取指定商品的购物车项
    public CartItem getCartItemByFlowerId(Long userId, Long flowerId) {
        Optional<CartItem> cartItemOpt = cartItemRepository.findByUserIdAndFlowerId(userId, flowerId);
        if (cartItemOpt.isPresent()) {
            CartItem cartItem = cartItemOpt.get();
            // 填充鲜花信息
            Flower flower = flowerRepository.findById(flowerId).orElse(null);
            if (flower != null) {
                cartItem.setFlowerName(flower.getName());
                cartItem.setImageUrl(flower.getImageUrl());
                cartItem.setCategory(flower.getCategoryName());
                cartItem.setStock(flower.getStock());
            }
            return cartItem;
        }
        return null;
    }

    /**
     * 获取购物车商品总数量
     */
    public int getCartTotalCount(Long userId) {
        try {
            // 直接使用已有的统计方法
            Integer count = cartItemRepository.countTotalItemsByUserId(userId);
            return count != null ? count : 0;
        } catch (Exception e) {
            System.out.println("获取购物车总数量失败: " + e.getMessage());
            return 0;
        }
    }
}
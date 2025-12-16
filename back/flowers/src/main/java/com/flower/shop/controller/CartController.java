package com.flower.shop.controller;

import com.flower.shop.dto.CartRequest;
import com.flower.shop.entity.CartItem;
import com.flower.shop.entity.Flower;
import com.flower.shop.entity.User;
import com.flower.shop.repository.FlowerRepository;
import com.flower.shop.service.CartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/cart")
public class CartController {

    @Autowired
    private CartService cartService;

    @GetMapping
    public String cartPage(Model model, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            return "redirect:/user/login";
        }

        Long userId = user.getId();
        List<CartItem> cartItems = cartService.getCartItems(userId);
        CartService.CartSummary summary = cartService.getCartSummary(userId);

        model.addAttribute("cartItems", cartItems);
        model.addAttribute("cartTotalCount", summary.getTotalCount());
        model.addAttribute("selectedCount", summary.getSelectedCount());
        model.addAttribute("selectedTotalAmount", summary.getSelectedTotalAmount());

        return "cart";
    }

    @PostMapping("/add")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> addToCart(@RequestBody CartRequest request, HttpSession session) {
        System.out.println("=== 收到加入购物车请求 ===");
        System.out.println("请求体: " + request);
        System.out.println("商品ID: " + request.getFlowerId());
        System.out.println("数量: " + request.getQuantity());

        User user = (User) session.getAttribute("user");
        System.out.println("Session 中的用户: " + (user != null ? user.getUsername() : "null"));

        if (user == null) {
            System.out.println("=== 用户未登录，返回401 ===");
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        System.out.println("用户ID: " + user.getId());
        System.out.println("用户名: " + user.getUsername());

        try {
            Long userId = user.getId();
            cartService.addToCart(userId, request.getFlowerId(), request.getQuantity());

            System.out.println("=== 添加购物车成功 ===");
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "添加成功");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            System.out.println("=== 添加购物车异常 ===");
            e.printStackTrace();

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }
    @PostMapping("/update")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateQuantity(@RequestBody CartRequest request, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long userId = user.getId();
            cartService.updateQuantity(userId, request.getFlowerId(), request.getQuantity());
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "更新成功");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    @PostMapping("/remove/{flowerId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> removeItem(@PathVariable Long flowerId, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long userId = user.getId();
            cartService.removeItem(userId, flowerId);
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "删除成功");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    @PostMapping("/remove-selected")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> removeSelected(@RequestBody List<Long> flowerIds, HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            Long userId = user.getId();
            cartService.removeSelectedItems(userId, flowerIds);
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "删除成功");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    @GetMapping("/count")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getCartCount(HttpSession session) {
        User user = (User) session.getAttribute("user");
        System.out.println("=== 获取购物车数量 ===");
        System.out.println("用户信息: " + (user != null ? user.getUsername() : "未登录"));

        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("count", 0);
            return ResponseEntity.ok(response);
        }

        try {
            Long userId = user.getId();
            Integer count = cartService.getCartSummary(userId).getTotalCount();
            System.out.println("购物车数量: " + count);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("count", count);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            System.out.println("获取购物车数量异常: " + e.getMessage());
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("count", 0);
            return ResponseEntity.ok(response);
        }
    }

    @GetMapping("/selected-items")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getSelectedCartItems(HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "请先登录");
            return ResponseEntity.status(401).body(response);
        }

        try {
            List<CartItem> selectedItems = cartService.getSelectedCartItems(user.getId());
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("items", selectedItems);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }


}
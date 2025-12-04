package com.flower.shop.controller;

import com.flower.shop.entity.Category;
import com.flower.shop.entity.User;
import com.flower.shop.service.CategoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class CategoryController {

    private static final Logger logger = LoggerFactory.getLogger(CategoryController.class);

    @Autowired
    private CategoryService categoryService;

    // 检查管理员权限
    private boolean checkAdminPermission(HttpSession session) {
        User user = (User) session.getAttribute("user");
        if (user == null) return false;
        if ("disabled".equals(user.getStatus())) return false;
        String userRole = user.getRole();
        return userRole != null && userRole.toLowerCase().contains("admin");
    }

    // 获取分类列表 - 为前端提供JSON数据
    @GetMapping("/categories/list")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getCategoriesList(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            // 获取所有启用的分类
            List<Category> categories = categoryService.getActiveCategories();
            
            // 转换为前端需要的格式
            List<Map<String, Object>> categoryList = categories.stream().map(category -> {
                Map<String, Object> categoryMap = new HashMap<>();
                categoryMap.put("id", category.getId());
                categoryMap.put("name", category.getName());
                categoryMap.put("description", category.getDescription());
                categoryMap.put("sortOrder", category.getSortOrder());
                categoryMap.put("isActive", category.getIsActive());
                return categoryMap;
            }).collect(java.util.stream.Collectors.toList());

            result.put("success", true);
            result.put("categories", categoryList);
            logger.info("返回分类列表，共{}个分类", categoryList.size());
            
        } catch (Exception e) {
            logger.error("获取分类列表失败", e);
            result.put("success", false);
            result.put("message", "获取分类列表失败");
        }

        return ResponseEntity.ok(result);
    }

    // 添加分类
    @PostMapping("/categories")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> addCategory(
            @RequestParam String name,
            @RequestParam(required = false) String description,
            @RequestParam(required = false, defaultValue = "0") Integer sortOrder,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            // 验证参数
            if (name == null || name.trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "分类名称不能为空");
                return ResponseEntity.ok(result);
            }

            // 检查分类是否已存在
            if (categoryService.getCategoryByName(name.trim()).isPresent()) {
                result.put("success", false);
                result.put("message", "分类名称已存在");
                return ResponseEntity.ok(result);
            }

            // 创建分类
            Category category = new Category();
            category.setName(name.trim());
            category.setDescription(description);
            category.setSortOrder(sortOrder != null ? sortOrder : 0);
            category.setIsActive(true);
            category.setCreatedAt(LocalDateTime.now());
            category.setUpdatedAt(LocalDateTime.now());

            Category savedCategory = categoryService.saveCategory(category);
            
            result.put("success", true);
            result.put("message", "分类添加成功");
            result.put("category", savedCategory);
            logger.info("添加分类成功：{}", savedCategory.getName());
            
        } catch (Exception e) {
            logger.error("添加分类失败", e);
            result.put("success", false);
            result.put("message", "添加分类失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 更新分类
    @PutMapping("/categories/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateCategory(
            @PathVariable Integer id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) Integer sortOrder,
            @RequestParam(required = false) Boolean isActive,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            java.util.Optional<Category> categoryOptional = categoryService.getCategoryById(id);
            if (!categoryOptional.isPresent()) {
                result.put("success", false);
                result.put("message", "分类不存在");
                return ResponseEntity.status(404).body(result);
            }

            Category category = categoryOptional.get();

            // 更新字段
            if (name != null && !name.trim().isEmpty()) {
                category.setName(name.trim());
            }
            if (description != null) {
                category.setDescription(description);
            }
            if (sortOrder != null) {
                category.setSortOrder(sortOrder);
            }
            if (isActive != null) {
                category.setIsActive(isActive);
            }
            category.setUpdatedAt(LocalDateTime.now());

            Category updatedCategory = categoryService.saveCategory(category);
            
            result.put("success", true);
            result.put("message", "分类更新成功");
            result.put("category", updatedCategory);
            
        } catch (Exception e) {
            logger.error("更新分类失败", e);
            result.put("success", false);
            result.put("message", "更新分类失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 删除分类
    @DeleteMapping("/categories/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> deleteCategory(@PathVariable Integer id, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            // 检查是否有鲜花关联此分类
            Integer flowerCount = categoryService.getFlowerCountByCategoryId(id);
            if (flowerCount > 0) {
                result.put("success", false);
                result.put("message", "该分类下有" + flowerCount + "个鲜花，无法删除");
                return ResponseEntity.ok(result);
            }

            categoryService.deleteCategory(id);
            result.put("success", true);
            result.put("message", "分类删除成功");
            
        } catch (Exception e) {
            logger.error("删除分类失败", e);
            result.put("success", false);
            result.put("message", "删除分类失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 获取分类统计信息
    @GetMapping("/categories/stats")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getCategoryStats(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Map<Integer, Integer> categoryCounts = categoryService.getFlowerCountsByCategory();
            List<Category> allCategories = categoryService.getAllCategories();

            // 构建统计信息
            List<Map<String, Object>> stats = allCategories.stream().map(category -> {
                Map<String, Object> stat = new HashMap<>();
                stat.put("id", category.getId());
                stat.put("name", category.getName());
                stat.put("flowerCount", categoryCounts.getOrDefault(category.getId(), 0));
                stat.put("isActive", category.getIsActive());
                return stat;
            }).collect(java.util.stream.Collectors.toList());

            result.put("success", true);
            result.put("stats", stats);
            
        } catch (Exception e) {
            logger.error("获取分类统计失败", e);
            result.put("success", false);
            result.put("message", "获取分类统计失败");
        }

        return ResponseEntity.ok(result);
    }
}
package com.flower.shop.controller;

import com.flower.shop.entity.Category;
import com.flower.shop.entity.User;
import com.flower.shop.service.CategoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.*;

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

    // ============ 页面路由方法 ============

    /**
     * 分类管理页面
     */
    @GetMapping("/categories")
    public String categoriesPage(HttpSession session, Model model) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login"; // 如果没有权限，重定向到登录页
        }

        try {
            // 获取分类统计数据
            List<Category> allCategories = categoryService.getAllCategories();
            long totalCategories = allCategories.size();
            long activeCategories = allCategories.stream()
                    .filter(c -> c.getIsActive() != null && c.getIsActive())
                    .count();
            long inactiveCategories = totalCategories - activeCategories;

            // 获取每个分类的鲜花数量
            Map<Integer, Integer> flowerCounts = categoryService.getFlowerCountsByCategory();
            long totalFlowers = flowerCounts.values().stream()
                    .mapToInt(Integer::intValue)
                    .sum();

            // 添加到模型
            model.addAttribute("totalCategories", totalCategories);
            model.addAttribute("activeCategories", activeCategories);
            model.addAttribute("inactiveCategories", inactiveCategories);
            model.addAttribute("totalFlowersInCategories", totalFlowers);

            logger.info("加载分类管理页面，分类总数: {}", totalCategories);

        } catch (Exception e) {
            logger.error("加载分类管理页面时发生错误", e);
            model.addAttribute("totalCategories", 0);
            model.addAttribute("activeCategories", 0);
            model.addAttribute("inactiveCategories", 0);
            model.addAttribute("totalFlowersInCategories", 0);
        }

        // 修改为返回正确的视图名称
        return "admin/category-management"; // 注意：这里改为category-management
    }

    // ============ REST API 方法 ============

    // 获取所有分类列表（API）- 保持原有代码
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
            logger.info("开始获取全部分类列表");
            List<Category> categories = categoryService.getAllCategories();
            logger.info("获取到分类数量: {}", categories.size());

            // 转换为前端需要的格式
            List<Map<String, Object>> categoryList = new ArrayList<>();
            for (Category category : categories) {
                Map<String, Object> categoryMap = new HashMap<>();
                categoryMap.put("id", category.getId());
                categoryMap.put("name", category.getName());
                categoryMap.put("description", category.getDescription());
                categoryMap.put("sortOrder", category.getSortOrder() != null ? category.getSortOrder() : 0);
                categoryMap.put("isActive", category.getIsActive() != null ? category.getIsActive() : true);

                // 修复这里：从Category实体获取真实的isFeatured值
                categoryMap.put("isFeatured", category.getIsFeatured() != null ? category.getIsFeatured() : false);

                // 获取该分类下的鲜花数量
                Integer flowerCount = categoryService.getFlowerCountByCategoryId(category.getId());
                categoryMap.put("flowerCount", flowerCount != null ? flowerCount : 0);

                categoryList.add(categoryMap);
            }

            result.put("success", true);
            result.put("categories", categoryList);
            logger.info("返回分类列表，共{}个分类", categoryList.size());

        } catch (Exception e) {
            logger.error("获取分类列表失败", e);
            result.put("success", false);
            result.put("message", "获取分类列表失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 修改添加分类方法，使其接收JSON数据
    @PostMapping("/categories")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> addCategory(
            @RequestBody Map<String, Object> categoryData,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            String name = (String) categoryData.get("name");
            Object descriptionObj = categoryData.get("description");
            Object sortOrderObj = categoryData.get("sortOrder");
            Object isActiveObj = categoryData.get("isActive");
            Object isFeaturedObj = categoryData.get("isFeatured");

            String description = descriptionObj != null ? descriptionObj.toString() : "";
            Integer sortOrder = sortOrderObj instanceof Number ? ((Number) sortOrderObj).intValue() : 0;
            Boolean isActive = isActiveObj instanceof Boolean ? (Boolean) isActiveObj : true;
            Boolean isFeatured = isFeaturedObj instanceof Boolean ? (Boolean) isFeaturedObj : false;

            logger.info("添加分类请求 - 名称: {}, 描述: {}, 排序: {}, 状态: {}, 推荐: {}",
                    name, description, sortOrder, isActive, isFeatured); // 更新日志

            // 验证参数
            if (name == null || name.trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "分类名称不能为空");
                return ResponseEntity.ok(result);
            }

            name = name.trim();

            // 检查分类是否已存在
            if (categoryService.getCategoryByName(name).isPresent()) {
                result.put("success", false);
                result.put("message", "分类名称已存在");
                return ResponseEntity.ok(result);
            }

            // 创建分类
            Category category = new Category();
            category.setName(name);
            category.setDescription(description);
            category.setSortOrder(sortOrder);
            category.setIsActive(isActive);
            category.setIsFeatured(isFeatured);
            category.setCreatedAt(LocalDateTime.now());
            category.setUpdatedAt(LocalDateTime.now());

            Category savedCategory = categoryService.saveCategory(category);

            result.put("success", true);
            result.put("message", "分类添加成功");
            result.put("category", savedCategory);
            logger.info("添加分类成功：ID={}, 名称={}", savedCategory.getId(), savedCategory.getName());

        } catch (Exception e) {
            logger.error("添加分类失败", e);
            result.put("success", false);
            result.put("message", "添加分类失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 更新分类方法
    @PutMapping("/categories/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateCategory(
            @PathVariable Integer id,
            @RequestBody Map<String, Object> categoryData,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Optional<Category> categoryOptional = categoryService.getCategoryById(id);
            if (!categoryOptional.isPresent()) {
                result.put("success", false);
                result.put("message", "分类不存在");
                return ResponseEntity.status(404).body(result);
            }

            Category category = categoryOptional.get();
            String name = (String) categoryData.get("name");
            Object descriptionObj = categoryData.get("description");
            Object sortOrderObj = categoryData.get("sortOrder");
            Object isActiveObj = categoryData.get("isActive");
            Object isFeaturedObj = categoryData.get("isFeatured");

            String description = descriptionObj != null ? descriptionObj.toString() : "";
            Integer sortOrder = null;
            if (sortOrderObj instanceof Number) {
                sortOrder = ((Number) sortOrderObj).intValue();
            } else if (sortOrderObj instanceof String) {
                try {
                    sortOrder = Integer.parseInt((String) sortOrderObj);
                } catch (NumberFormatException e) {
                    // 忽略转换错误
                }
            }

            Boolean isActive = null;
            if (isActiveObj instanceof Boolean) {
                isActive = (Boolean) isActiveObj;
            } else if (isActiveObj instanceof String) {
                isActive = Boolean.parseBoolean((String) isActiveObj);
            } else if (isActiveObj instanceof Number) {
                isActive = ((Number) isActiveObj).intValue() != 0;
            }

            Boolean isFeatured = null;
            if (isFeaturedObj instanceof Boolean) {
                isFeatured = (Boolean) isFeaturedObj;
            } else if (isFeaturedObj instanceof String) {
                isFeatured = Boolean.parseBoolean((String) isFeaturedObj);
            } else if (isFeaturedObj instanceof Number) {
                isFeatured = ((Number) isFeaturedObj).intValue() != 0;
            }

            logger.info("更新分类，ID: {}, 新名称: {}, 新描述: {}, 新排序: {}, 新状态: {}, 新推荐: {}",
                    id, name, description, sortOrder, isActive, isFeatured); // 更新日志

            // 更新字段
            if (name != null && !name.trim().isEmpty()) {
                String newName = name.trim();
                // 检查新名称是否与其他分类冲突
                Optional<Category> duplicateCategory = categoryService.getCategoryByName(newName);
                if (duplicateCategory.isPresent() && !duplicateCategory.get().getId().equals(id)) {
                    result.put("success", false);
                    result.put("message", "分类名称已存在");
                    return ResponseEntity.ok(result);
                }
                category.setName(newName);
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

            if (isFeatured != null) {
                category.setIsFeatured(isFeatured);
            }

            category.setUpdatedAt(LocalDateTime.now());

            Category updatedCategory = categoryService.saveCategory(category);

            result.put("success", true);
            result.put("message", "分类更新成功");
            result.put("category", updatedCategory);
            logger.info("分类更新成功，ID: {}", id);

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
            // 检查分类是否存在
            Optional<Category> categoryOptional = categoryService.getCategoryById(id);
            if (!categoryOptional.isPresent()) {
                result.put("success", false);
                result.put("message", "分类不存在");
                return ResponseEntity.status(404).body(result);
            }

            Category category = categoryOptional.get();
            logger.info("尝试删除分类，ID: {}, 名称: {}", id, category.getName());

            // 检查是否有鲜花关联此分类
            Integer flowerCount = categoryService.getFlowerCountByCategoryId(id);
            if (flowerCount > 0) {
                result.put("success", false);
                result.put("message", "该分类下有" + flowerCount + "个鲜花，无法删除");
                result.put("flowerCount", flowerCount);
                return ResponseEntity.ok(result);
            }

            categoryService.deleteCategory(id);
            result.put("success", true);
            result.put("message", "分类删除成功");
            logger.info("分类删除成功，ID: {}, 名称: {}", id, category.getName());

        } catch (Exception e) {
            logger.error("删除分类失败，ID: {}", id, e);
            result.put("success", false);
            result.put("message", "删除分类失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 获取启用的分类（用于下拉菜单）
    @GetMapping("/categories/active")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getActiveCategoriesOnly(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            List<Category> categories = categoryService.getActiveCategories();

            List<Map<String, Object>> categoryList = new ArrayList<>();
            for (Category category : categories) {
                Map<String, Object> categoryMap = new HashMap<>();
                categoryMap.put("id", category.getId());
                categoryMap.put("name", category.getName());
                categoryList.add(categoryMap);
            }

            result.put("success", true);
            result.put("categories", categoryList);
            logger.info("返回启用分类列表，共{}个分类", categoryList.size());

        } catch (Exception e) {
            logger.error("获取启用分类失败", e);
            result.put("success", false);
            result.put("message", "获取启用分类失败");
        }

        return ResponseEntity.ok(result);
    }

    // 批量更新分类状态
    @PostMapping("/categories/batch-status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> batchUpdateCategoryStatus(
            @RequestBody Map<String, Object> requestData,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            @SuppressWarnings("unchecked")
            List<Integer> categoryIds = (List<Integer>) requestData.get("categoryIds");
            Boolean isActive = (Boolean) requestData.get("isActive");

            if (categoryIds == null || categoryIds.isEmpty()) {
                result.put("success", false);
                result.put("message", "未选择分类");
                return ResponseEntity.ok(result);
            }

            if (isActive == null) {
                result.put("success", false);
                result.put("message", "状态参数缺失");
                return ResponseEntity.ok(result);
            }

            logger.info("批量更新分类状态，分类数量: {}, 新状态: {}", categoryIds.size(), isActive);

            int successCount = 0;
            int failCount = 0;

            for (Integer id : categoryIds) {
                try {
                    Optional<Category> categoryOptional = categoryService.getCategoryById(id);
                    if (categoryOptional.isPresent()) {
                        Category category = categoryOptional.get();
                        category.setIsActive(isActive);
                        category.setUpdatedAt(LocalDateTime.now());
                        categoryService.saveCategory(category);
                        successCount++;
                    } else {
                        failCount++;
                    }
                } catch (Exception e) {
                    logger.warn("更新分类状态失败，ID: {}", id, e);
                    failCount++;
                }
            }

            result.put("success", true);
            result.put("message", String.format("成功更新 %d 个分类，失败 %d 个", successCount, failCount));
            result.put("successCount", successCount);
            result.put("failCount", failCount);
            logger.info("批量更新分类状态完成，成功: {}, 失败: {}", successCount, failCount);

        } catch (Exception e) {
            logger.error("批量更新分类状态失败", e);
            result.put("success", false);
            result.put("message", "批量更新失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 批量删除分类
    @PostMapping("/categories/batch-delete")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> batchDeleteCategories(
            @RequestBody Map<String, Object> requestData,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            @SuppressWarnings("unchecked")
            List<Integer> categoryIds = (List<Integer>) requestData.get("categoryIds");

            if (categoryIds == null || categoryIds.isEmpty()) {
                result.put("success", false);
                result.put("message", "未选择分类");
                return ResponseEntity.ok(result);
            }

            logger.info("批量删除分类，分类数量: {}", categoryIds.size());

            int successCount = 0;
            int failCount = 0;
            List<String> failMessages = new ArrayList<>();

            for (Integer id : categoryIds) {
                try {
                    Optional<Category> categoryOptional = categoryService.getCategoryById(id);
                    if (!categoryOptional.isPresent()) {
                        failCount++;
                        failMessages.add("分类不存在，ID: " + id);
                        continue;
                    }

                    Category category = categoryOptional.get();

                    // 检查是否有鲜花关联此分类
                    Integer flowerCount = categoryService.getFlowerCountByCategoryId(id);
                    if (flowerCount > 0) {
                        failCount++;
                        failMessages.add("分类 '" + category.getName() + "' 下有 " + flowerCount + " 个鲜花，无法删除");
                        continue;
                    }

                    categoryService.deleteCategory(id);
                    successCount++;
                    logger.info("删除分类成功，ID: {}, 名称: {}", id, category.getName());

                } catch (Exception e) {
                    logger.warn("删除分类失败，ID: {}", id, e);
                    failCount++;
                    failMessages.add("删除分类失败，ID: " + id);
                }
            }

            result.put("success", true);
            result.put("message", String.format("成功删除 %d 个分类，失败 %d 个", successCount, failCount));
            result.put("successCount", successCount);
            result.put("failCount", failCount);
            if (!failMessages.isEmpty()) {
                result.put("failMessages", failMessages);
            }
            logger.info("批量删除分类完成，成功: {}, 失败: {}", successCount, failCount);

        } catch (Exception e) {
            logger.error("批量删除分类失败", e);
            result.put("success", false);
            result.put("message", "批量删除失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }
}
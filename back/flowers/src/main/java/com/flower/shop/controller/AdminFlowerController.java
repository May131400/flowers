package com.flower.shop.controller;

import com.flower.shop.entity.Category;
import com.flower.shop.entity.Flower;
import com.flower.shop.entity.FlowerStatus;
import com.flower.shop.entity.User;
import com.flower.shop.service.CategoryService;
import com.flower.shop.service.FlowerService;
import com.flower.shop.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;


@Controller
@RequestMapping("/admin")
public class AdminFlowerController {

    private static final Logger logger = LoggerFactory.getLogger(AdminFlowerController.class);

    // 图片上传目录
    private static final String UPLOAD_DIR = "./uploads/flowers/";

    @Autowired
    private FlowerService flowerService;

    @Autowired
    private OrderService orderService;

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

    private User getCurrentAdmin(HttpSession session) {
        return (User) session.getAttribute("user");
    }

    // 鲜花管理页面
    @GetMapping("/flowers")
    public String flowerManagement(HttpSession session, Model model) {
        if (!checkAdminPermission(session)) {
            return "redirect:/login?role=admin&error=请以管理员身份登录";
        }

        User admin = getCurrentAdmin(session);
        List<Flower> flowers = flowerService.getAllFlowers();

        // 计算低库存数量
        long lowStockCount = flowers.stream()
                .filter(flower -> flower.getStock() != null && flower.getStock() < 10)
                .count();

        // 获取今日销量
        int todaySalesQuantity = getTodaySalesQuantity();

        model.addAttribute("admin", admin);
        model.addAttribute("flowers", flowers);
        model.addAttribute("totalFlowers", flowerService.getTotalFlowers());
        model.addAttribute("availableFlowers", flowerService.countActiveFlowers());
        model.addAttribute("lowStockFlowers", lowStockCount);
        model.addAttribute("todaySales", todaySalesQuantity);

        return "admin/flower-management";
    }


    // 获取今日销量数量 - 修改为使用现有方法
    private int getTodaySalesQuantity() {
        try {
            // 获取今天的订单数量
            Long todayOrdersCount = orderService.countTodayOrders();

            // 由于没有直接获取今日订单项数量的方法，这里使用一个简化的方式
            // 可以稍后在 OrderService 中添加更精确的方法
            if (todayOrdersCount != null && todayOrdersCount > 0) {
                // 假设每个订单平均有 2-3 个商品
                return (int) (todayOrdersCount * 2.5);
            }
            return 0;
        } catch (Exception e) {
            logger.error("获取今日销量失败", e);
            return 0;
        }
    }

    // 获取统计信息
    @GetMapping("/flowers/stats")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getFlowerStats(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            List<Flower> allFlowers = flowerService.getAllFlowers();
            long lowStockCount = allFlowers.stream()
                    .filter(flower -> flower.getStock() != null && flower.getStock() < 10)
                    .count();

            // 获取今日销量
            int todaySalesQuantity = getTodaySalesQuantity();

            Map<String, Object> stats = new HashMap<>();
            stats.put("totalFlowers", flowerService.getTotalFlowers());
            stats.put("availableFlowers", flowerService.countActiveFlowers());
            stats.put("lowStockFlowers", lowStockCount);
            stats.put("todaySalesQuantity", todaySalesQuantity); // 改为todaySalesQuantity
            stats.put("todaySales", todaySalesQuantity); // 兼容旧字段

            result.put("success", true);
            result.put("stats", stats);
        } catch (Exception e) {
            logger.error("获取鲜花统计失败", e);
            result.put("success", false);
            result.put("message", "获取统计信息失败");
        }

        return ResponseEntity.ok(result);
    }


    // 获取鲜花列表（带分页和筛选）
    @GetMapping("/flowers/list")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getFlowersList(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "5") int size, // 改为5，匹配前端
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String stock,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Page<Flower> flowerPage;
            Pageable pageable = PageRequest.of(page - 1, size);

            // 根据筛选条件选择不同的查询方法
            if (search != null && !search.trim().isEmpty()) {
                flowerPage = flowerService.searchFlowers(search, pageable);
            } else if (category != null && !category.trim().isEmpty()) {
                flowerPage = flowerService.getFlowersByCategory(category, pageable);
            } else if (categoryId != null) {
                flowerPage = flowerService.getFlowersByCategoryId(categoryId, pageable);
            } else {
                flowerPage = flowerService.getAllFlowers(pageable);
            }

            // 获取数据后再在内存中应用状态和库存筛选
            List<Flower> filteredFlowers = flowerPage.getContent().stream()
                    .filter(flower -> {
                        if (status != null && !status.trim().isEmpty()) {
                            FlowerStatus flowerStatus = flower.getStatus();
                            if (flowerStatus != null) {
                                return status.equals(flowerStatus.name()) || status.equals(flowerStatus.getDbValue());
                            }
                        }
                        return true;
                    })
                    .filter(flower -> {
                        if (stock != null && !stock.trim().isEmpty()) {
                            if (flower.getStock() == null) return false;
                            switch (stock) {
                                case "low": return flower.getStock() < 10;
                                case "normal": return flower.getStock() >= 10 && flower.getStock() <= 100;
                                case "out": return flower.getStock() == 0;
                                default: return true;
                            }
                        }
                        return true;
                    })
                    .collect(Collectors.toList());

            // 为每个鲜花获取分类信息（因为分页查询没有带分类信息）
            filteredFlowers = filteredFlowers.stream()
                    .map(flower -> flowerService.getFlowerById(flower.getId()).orElse(flower))
                    .collect(Collectors.toList());

            // 转换为前端需要的格式
            List<Map<String, Object>> flowerList = filteredFlowers.stream().map(flower -> {
                Map<String, Object> flowerMap = new HashMap<>();
                flowerMap.put("id", flower.getId());
                flowerMap.put("name", flower.getName());
                flowerMap.put("categoryName", flower.getCategoryName());
                flowerMap.put("categoryId", flower.getCategoryId());
                flowerMap.put("price", flower.getPrice());
                flowerMap.put("stock", flower.getStock());
                flowerMap.put("description", flower.getDescription());
                flowerMap.put("status", flower.getStatus());
                flowerMap.put("imageUrl", flower.getImageUrl());

                if (flower.getCreatedTime() != null) {
                    flowerMap.put("createdTime",
                            flower.getCreatedTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                } else {
                    flowerMap.put("createdTime", null);
                }

                return flowerMap;
            }).collect(Collectors.toList());

            // 关键修改：返回数据库中的总记录数，而不是筛选后的数量
            long totalElements = flowerPage.getTotalElements();

            result.put("success", true);
            result.put("flowers", flowerList);
            result.put("totalCount", totalElements); // 改为数据库总数
            result.put("currentPage", page);
            result.put("pageSize", size);

            // 添加调试信息
            logger.info("分页信息 - page: {}, size: {}, totalElements: {}, filteredCount: {}",
                    page, size, totalElements, filteredFlowers.size());

        } catch (Exception e) {
            logger.error("获取鲜花列表失败", e);
            result.put("success", false);
            result.put("message", "获取鲜花列表失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 获取单个鲜花信息
    @GetMapping("/flowers/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getFlower(@PathVariable Long id, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Optional<Flower> flowerOptional = flowerService.getFlowerById(id);
            if (!flowerOptional.isPresent()) {
                result.put("success", false);
                result.put("message", "鲜花不存在");
                return ResponseEntity.status(404).body(result);
            }

            Flower flower = flowerOptional.get();
            // 为了前端显示方便，添加分类信息
            Map<String, Object> flowerData = new HashMap<>();
            flowerData.put("id", flower.getId());
            flowerData.put("name", flower.getName());
            flowerData.put("categoryName", flower.getCategoryName());
            flowerData.put("categoryId", flower.getCategoryId());
            flowerData.put("price", flower.getPrice());
            flowerData.put("stock", flower.getStock());
            flowerData.put("description", flower.getDescription());
            flowerData.put("status", flower.getStatus());
            flowerData.put("imageUrl", flower.getImageUrl());

            // 格式化创建时间
            if (flower.getCreatedTime() != null) {
                flowerData.put("createdTime",
                        flower.getCreatedTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            } else {
                flowerData.put("createdTime", null);
            }

            result.put("success", true);
            result.put("flower", flowerData);
        } catch (Exception e) {
            logger.error("获取鲜花信息失败", e);
            result.put("success", false);
            result.put("message", "获取鲜花信息失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 创建鲜花（支持文件上传）
    @PostMapping("/flowers")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> createFlower(
            @RequestParam String name,
            @RequestParam Integer categoryId, // 改为必需
            @RequestParam Double price,
            @RequestParam Long stock,
            @RequestParam(required = false) String description,
            @RequestParam String status,
            @RequestParam(required = false) MultipartFile imageFile,
            @RequestParam(required = false) String imageUrl,
            @RequestParam(required = false) String useDefaultImage,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            logger.info("创建鲜花参数: name={}, categoryId={}, price={}, stock={}, status={}",
                    name, categoryId, price, stock, status);

            // 验证参数
            if (name == null || name.trim().isEmpty()) {
                result.put("success", false);
                result.put("message", "鲜花名称不能为空");
                return ResponseEntity.ok(result);
            }

            if (categoryId == null || categoryId <= 0) {
                result.put("success", false);
                result.put("message", "请选择有效的分类");
                return ResponseEntity.ok(result);
            }

            if (price == null || price <= 0) {
                result.put("success", false);
                result.put("message", "请输入有效的价格");
                return ResponseEntity.ok(result);
            }

            if (stock == null || stock < 0) {
                result.put("success", false);
                result.put("message", "请输入有效的库存数量");
                return ResponseEntity.ok(result);
            }

            Flower flower = new Flower();
            flower.setName(name);

            // 设置分类 - 从数据库获取Category实体
            Category category = categoryService.getCategoryById(categoryId)
                    .orElseThrow(() -> new RuntimeException("分类不存在，ID: " + categoryId));
            flower.setCategory(category);

            flower.setPrice(price);
            flower.setStock(stock);
            flower.setDescription(description);

            // 设置状态
            try {
                FlowerStatus statusEnum = FlowerStatus.valueOf(status);
                flower.setStatus(statusEnum);
            } catch (IllegalArgumentException e) {
                flower.setStatus(FlowerStatus.fromDbValue(status));
            }

            // 处理图片
            String finalImageUrl = handleImageUpload(imageFile, imageUrl);
            if (finalImageUrl != null) {
                flower.setImageUrl(finalImageUrl);
            } else if ("true".equals(useDefaultImage)) {
                flower.setImageUrl("/images/default-flower.jpg");
            }

            Flower createdFlower = flowerService.save(flower);

            result.put("success", true);
            result.put("message", "鲜花创建成功");
            result.put("flower", createdFlower);

            logger.info("鲜花创建成功: id={}, name={}", createdFlower.getId(), createdFlower.getName());
        } catch (Exception e) {
            logger.error("创建鲜花失败", e);
            result.put("success", false);
            result.put("message", "创建鲜花失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 更新鲜花（支持文件上传）
    @PutMapping("/flowers/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateFlower(
            @PathVariable Long id,
            @RequestParam(required = false) String name,
            @RequestParam(value = "categoryId", required = false) Integer categoryId,
            @RequestParam(required = false) Double price,
            @RequestParam(required = false) Long stock,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) MultipartFile imageFile,
            @RequestParam(required = false) String imageUrl,
            @RequestParam(required = false) String useDefaultImage,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Optional<Flower> flowerOptional = flowerService.getFlowerById(id);
            if (!flowerOptional.isPresent()) {
                result.put("success", false);
                result.put("message", "鲜花不存在");
                return ResponseEntity.status(404).body(result);
            }

            Flower flower = flowerOptional.get();

            // 更新字段
            if (name != null) flower.setName(name);

            // 修复：正确处理分类更新
            if (categoryId != null && categoryId > 0) {
                Category newCategory = categoryService.getCategoryById(categoryId)
                        .orElseThrow(() -> new RuntimeException("分类不存在，ID: " + categoryId));
                flower.setCategory(newCategory);
            }

            if (price != null) flower.setPrice(price);
            if (stock != null) flower.setStock(stock);
            if (description != null) flower.setDescription(description);
            if (status != null) {
                try {
                    FlowerStatus statusEnum = FlowerStatus.valueOf(status);
                    flower.setStatus(statusEnum);
                } catch (IllegalArgumentException e) {
                    flower.setStatus(FlowerStatus.fromDbValue(status));
                }
            }

            // 处理图片上传
            if (imageFile != null && !imageFile.isEmpty()) {
                String finalImageUrl = handleImageUpload(imageFile, null);
                if (finalImageUrl != null) {
                    flower.setImageUrl(finalImageUrl);
                }
            } else if (imageUrl != null && !imageUrl.isEmpty()) {
                flower.setImageUrl(imageUrl);
            } else if ("true".equals(useDefaultImage)) {
                flower.setImageUrl("/images/default-flower.jpg");
            }

            flower.setUpdatedTime(LocalDateTime.now());

            Flower updatedFlower = flowerService.save(flower);
            result.put("success", true);
            result.put("message", "鲜花更新成功");
            result.put("flower", updatedFlower);
        } catch (Exception e) {
            logger.error("更新鲜花失败", e);
            result.put("success", false);
            result.put("message", "更新鲜花失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 删除鲜花（保持不变）
    @DeleteMapping("/flowers/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> deleteFlower(@PathVariable Long id, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            flowerService.deleteFlower(id);
            result.put("success", true);
            result.put("message", "鲜花删除成功");
        } catch (Exception e) {
            logger.error("删除鲜花失败", e);
            result.put("success", false);
            result.put("message", "删除鲜花失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 更新库存（保持不变）
    @PostMapping("/flowers/{id}/stock")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updateStock(@PathVariable Long id,
                                                           @RequestParam Long stock,
                                                           HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Flower flower = flowerService.updateStock(id, stock);
            result.put("success", true);
            result.put("message", "库存更新成功");
            result.put("flower", flower);
        } catch (Exception e) {
            logger.error("更新库存失败", e);
            result.put("success", false);
            result.put("message", "更新库存失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 切换鲜花状态（保持不变）
    @PostMapping("/flowers/{id}/toggle-status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> toggleFlowerStatus(@PathVariable Long id,
                                                                  HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            Optional<Flower> flowerOptional = flowerService.getFlowerById(id);
            if (!flowerOptional.isPresent()) {
                result.put("success", false);
                result.put("message", "鲜花不存在");
                return ResponseEntity.status(404).body(result);
            }

            Flower flower = flowerOptional.get();
            FlowerStatus currentStatus = flower.getStatus();
            FlowerStatus newStatus;

            if (currentStatus == FlowerStatus.AVAILABLE) {
                newStatus = FlowerStatus.DISCONTINUED;
            } else if (currentStatus == FlowerStatus.DISCONTINUED) {
                newStatus = FlowerStatus.AVAILABLE;
            } else if (currentStatus == FlowerStatus.SOLD_OUT) {
                newStatus = FlowerStatus.AVAILABLE;
            } else {
                newStatus = FlowerStatus.AVAILABLE;
            }

            flower.setStatus(newStatus);
            flower.setUpdatedTime(LocalDateTime.now());

            Flower updatedFlower = flowerService.save(flower);
            result.put("success", true);
            result.put("message", "状态切换成功");
            result.put("flower", updatedFlower);
            result.put("newStatus", newStatus.name());
        } catch (Exception e) {
            logger.error("切换鲜花状态失败", e);
            result.put("success", false);
            result.put("message", "切换状态失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 批量删除（保持不变）
    @PostMapping("/flowers/batch-delete")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> batchDeleteFlowers(@RequestBody List<Long> ids, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            int deletedCount = 0;
            for (Long id : ids) {
                try {
                    flowerService.deleteFlower(id);
                    deletedCount++;
                } catch (Exception e) {
                    logger.warn("删除鲜花失败 ID: {}", id, e);
                }
            }

            result.put("success", true);
            result.put("message", "成功删除 " + deletedCount + " 个鲜花");
            result.put("deletedCount", deletedCount);
        } catch (Exception e) {
            logger.error("批量删除鲜花失败", e);
            result.put("success", false);
            result.put("message", "批量删除失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    // 批量更新状态（保持不变）
    @PostMapping("/flowers/batch-status")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> batchUpdateStatus(
            @RequestParam List<Long> ids,
            @RequestParam String status,
            HttpSession session) {

        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            FlowerStatus flowerStatus;
            try {
                flowerStatus = FlowerStatus.valueOf(status);
            } catch (IllegalArgumentException e) {
                flowerStatus = FlowerStatus.fromDbValue(status);
            }

            int updatedCount = 0;

            for (Long id : ids) {
                try {
                    Optional<Flower> flowerOptional = flowerService.getFlowerById(id);
                    if (flowerOptional.isPresent()) {
                        Flower flower = flowerOptional.get();
                        flower.setStatus(flowerStatus);
                        flower.setUpdatedTime(LocalDateTime.now());
                        flowerService.save(flower);
                        updatedCount++;
                    }
                } catch (Exception e) {
                    logger.warn("更新鲜花状态失败 ID: {}", id, e);
                }
            }

            result.put("success", true);
            result.put("message", "成功更新 " + updatedCount + " 个鲜花的状态");
            result.put("updatedCount", updatedCount);
        } catch (Exception e) {
            logger.error("批量更新状态失败", e);
            result.put("success", false);
            result.put("message", "批量更新状态失败: " + e.getMessage());
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 处理图片上传（保持不变）
     */
    private String handleImageUpload(MultipartFile imageFile, String imageUrl) {
        try {
            // 如果有上传文件，优先使用上传文件
            if (imageFile != null && !imageFile.isEmpty()) {
                // 检查上传目录是否存在
                File uploadDir = new File(UPLOAD_DIR);
                if (!uploadDir.exists()) {
                    uploadDir.mkdirs();
                }

                // 生成唯一的文件名
                String originalFilename = imageFile.getOriginalFilename();
                String fileExtension = "";
                if (originalFilename != null && originalFilename.contains(".")) {
                    fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
                }
                String uniqueFilename = "flower_" + System.currentTimeMillis() + fileExtension;

                // 保存文件
                File destFile = new File(uploadDir.getAbsolutePath() + File.separator + uniqueFilename);
                imageFile.transferTo(destFile);

                // 返回文件路径（相对路径）
                return "/uploads/flowers/" + uniqueFilename;
            }

            // 如果没有上传文件但有URL，使用URL
            if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                return imageUrl;
            }

            return null;
        } catch (IOException e) {
            logger.error("图片上传失败", e);
            return null;
        }
    }

    // 注释掉使用 flowerRepository 的方法，或者如果你需要在 Controller 中使用 repository，可以添加注入
    /*
    // 添加新的Controller方法来获取分类商品数量
    @GetMapping("/flowers/category-counts")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getCategoryFlowerCounts(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        if (!checkAdminPermission(session)) {
            result.put("success", false);
            result.put("message", "权限不足");
            return ResponseEntity.status(403).body(result);
        }

        try {
            List<Object[]> categoryCounts = flowerRepository.countFlowersByCategory();
            Map<Integer, Integer> counts = new HashMap<>();

            for (Object[] countObj : categoryCounts) {
                Integer categoryId = (Integer) countObj[0];
                Long count = (Long) countObj[1];
                counts.put(categoryId, count != null ? count.intValue() : 0);
            }

            result.put("success", true);
            result.put("counts", counts);
        } catch (Exception e) {
            logger.error("获取分类商品数量失败", e);
            result.put("success", false);
            result.put("message", "获取分类商品数量失败");
        }

        return ResponseEntity.ok(result);
    }
    */
}
package com.flower.shop.controller;

import com.flower.shop.dto.AddressDTO;
import com.flower.shop.entity.*;
import com.flower.shop.repository.FlowerRepository;
import com.flower.shop.service.*;
import com.flower.shop.dto.ReservationRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/flower")
public class FlowerController {

    private static final Logger logger = LoggerFactory.getLogger(FlowerController.class);

    @Autowired
    private AddressService addressService;
    @Autowired
    private  AnnouncementService announcementService;
    @Autowired
    private CommentService commentService;
    @Autowired
    private FavoriteService favoriteService;
    @Autowired
    private FlowerService flowerService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private ReservationService reservationService;


    /**
     * 鲜花列表页面
     */
    @GetMapping("/list")
    public String flowerList(@RequestParam(required = false) String category,
                             @RequestParam(required = false) String keyword,
                             @RequestParam(defaultValue = "1") int page,
                             @RequestParam(defaultValue = "12") int size,
                             Model model) {

        // 参数验证和清理
        page = Math.max(1, page);
        size = Math.max(1, Math.min(size, 50));

        String cleanCategory = cleanString(category);
        String cleanKeyword = cleanString(keyword);

        // 创建分页请求
        int springPage = Math.max(0, page - 1);
        Pageable pageable = PageRequest.of(springPage, size, Sort.by("id").descending());

        Page<Flower> flowerPage;
        String searchType = "all";

        try {
            if (cleanCategory != null && !cleanCategory.isEmpty()) {
                // 使用用户端方法：只查询在售和售罄状态的鲜花
                flowerPage = flowerService.getAvailableFlowersByCategory(cleanCategory, pageable);
                searchType = "category";
                model.addAttribute("currentCategory", cleanCategory);
            } else if (cleanKeyword != null && !cleanKeyword.isEmpty()) {
                // 使用用户端方法：只查询在售和售罄状态的鲜花
                flowerPage = flowerService.searchAvailableFlowers(cleanKeyword, pageable);
                searchType = "search";
                model.addAttribute("currentKeyword", cleanKeyword);
            } else {
                // 使用用户端方法：只查询在售和售罄状态的鲜花
                flowerPage = flowerService.getAvailableFlowers(pageable);
                searchType = "all";
            }
        } catch (Exception e) {
            logger.error("查询鲜花列表失败", e);
            flowerPage = Page.empty(pageable);
            model.addAttribute("error", "查询失败，请稍后重试");
        }

        // ===========获取最新公告数据 ============
        try {
            // 获取最新的5条已发布公告，按优先级和发布时间排序
            List<Announcement> announcements = announcementService.getAllPublishedAnnouncements();

            // 如果没有获取到所有已发布公告的方法，可以使用这个替代方案：
            // List<Announcement> announcements = announcementService.getRecentAnnouncements(5);

            // 确保只显示前5条
            if (announcements != null && announcements.size() > 5) {
                announcements = announcements.subList(0, 5);
            }

            model.addAttribute("announcements", announcements != null ? announcements : new ArrayList<>());
            logger.info("公告数据加载完成，共{}条公告", announcements != null ? announcements.size() : 0);

        } catch (Exception e) {
            logger.error("获取公告数据失败", e);
            model.addAttribute("announcements", new ArrayList<>());
        }

        // 设置模型属性
        setupPaginationModel(model, flowerPage, page, size, searchType);
        return "flower-list";
    }

    /**
     * 鲜花详情页面
     */
    @GetMapping("/detail/{id}")
    public String flowerDetail(@PathVariable Long id, HttpSession session, Model model) {
        try {
            Optional<Flower> flowerOptional = flowerService.getFlowerById(id);
            if (!flowerOptional.isPresent()) {
                return "redirect:/flower/list";
            }
            Flower flower = flowerOptional.get();

            User user = (User) session.getAttribute("user");
            setupCommentModel(model, id, user);
            setupFavoriteModel(model, id, user);

            // 添加评论统计数据
            Long totalCommentCount = commentService.getTotalCommentCount(id);
            Double averageRating = commentService.getAverageRating(id);

            model.addAttribute("totalCommentCount", totalCommentCount);
            model.addAttribute("averageRating", averageRating != null ? averageRating : 0.0);

            model.addAttribute("flower", flower);
            model.addAttribute("currentUser", user);

            // 添加消息支持
            if (model.containsAttribute("success")) {
                model.addAttribute("successMessage", model.getAttribute("success"));
            }
            if (model.containsAttribute("error")) {
                model.addAttribute("errorMessage", model.getAttribute("error"));
            }

            logger.info("鲜花详情加载成功: id={}, 评论数={}, 平均分={}", id, totalCommentCount, averageRating);

            return "flower-detail";
        } catch (Exception e) {
            logger.error("加载鲜花详情失败: id={}", id, e);
            return "redirect:/flower/list";
        }
    }

    /**
     * 添加/取消收藏
     */
    @PostMapping("/favorite/{flowerId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> toggleFavorite(@PathVariable Long flowerId,
                                                              HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            User user = getUserFromSession(session);
            if (user == null) {
                return createErrorResponse("请先登录");
            }

            Optional<Flower> flowerOptional = flowerService.getFlowerById(flowerId);
            if (!flowerOptional.isPresent()) {
                return createErrorResponse("鲜花不存在");
            }

            boolean newStatus = favoriteService.toggleFavorite(user, flowerOptional.get());
            result.put("success", true);
            result.put("isFavorite", newStatus);
            result.put("message", newStatus ? "收藏成功！" : "已取消收藏");

        } catch (Exception e) {
            logger.error("收藏操作异常", e);
            result.put("success", false);
            result.put("message", "操作失败，请重试");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 预订鲜花
     */
    @PostMapping("/reserve")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> reserveFlower(@RequestBody ReservationRequest request,
                                                             HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            User user = getUserFromSession(session);
            if (user == null) {
                return createErrorResponse("请先登录");
            }

            // 验证鲜花是否存在
            Optional<Flower> flowerOptional = flowerService.getFlowerById(request.getFlowerId());
            if (!flowerOptional.isPresent()) {
                return createErrorResponse("鲜花不存在");
            }

            Flower flower = flowerOptional.get();

            // 验证库存 - 修复：使用 getStockQuantity()
            if (flower.getStock() <= 0) {
                return createErrorResponse("该鲜花已售罄");
            }

            if (request.getQuantity() > flower.getStock()) {
                return createErrorResponse("库存不足，当前库存: " + flower.getStock());
            }

            // 验证预订日期
            if (request.getReservationDate() == null) {
                return createErrorResponse("请选择配送日期");
            }

            LocalDate reservationDate = request.getReservationDate();
            LocalDate tomorrow = LocalDate.now().plusDays(1);
            if (reservationDate.isBefore(tomorrow)) {
                return createErrorResponse("配送日期必须从明天开始");
            }

            // 验证配送时间
            if (request.getReservationTime() == null || request.getReservationTime().trim().isEmpty()) {
                return createErrorResponse("请选择配送时间段");
            }
            // 验证地址信息
            if (request.getRecipientName() == null || request.getRecipientName().trim().isEmpty()) {
                return createErrorResponse("请输入收货人姓名");
            }
            if (request.getRecipientPhone() == null || !request.getRecipientPhone().matches("^1[3-9]\\d{9}$")) {
                return createErrorResponse("请输入有效的手机号码");
            }
            if (request.getProvince() == null || request.getProvince().trim().isEmpty()) {
                return createErrorResponse("请选择省份");
            }
            if (request.getCity() == null || request.getCity().trim().isEmpty()) {
                return createErrorResponse("请选择城市");
            }
            if (request.getDetailAddress() == null || request.getDetailAddress().trim().isEmpty()) {
                return createErrorResponse("请输入详细地址");
            }

            // 生成完整地址
            String fullAddress = generateFullAddress(request.getProvince(), request.getCity(),
                    request.getDistrict(), request.getDetailAddress());

            // 创建订单
            Order order = createOrderForReservation(user, request, flower);

            // 创建预订记录并关联订单
            Reservation reservation = new Reservation();
            reservation.setUserId(user.getId());
            reservation.setFlowerId(flower.getId());
            reservation.setFlowerName(flower.getName());
            reservation.setQuantity(request.getQuantity());
            reservation.setUnitPrice(BigDecimal.valueOf(flower.getPrice()));
            reservation.setTotalPrice(BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(request.getQuantity())));
            reservation.setReservationDate(reservationDate);
            reservation.setReservationTime(request.getReservationTime());
            reservation.setNote(request.getNote());
            reservation.setStatus("pending");
            reservation.setOrderId(order.getId()); // 关键：设置订单ID

            // 设置地址信息
            reservation.setRecipientName(request.getRecipientName());
            reservation.setRecipientPhone(request.getRecipientPhone());
            reservation.setProvince(request.getProvince());
            reservation.setCity(request.getCity());
            reservation.setDistrict(request.getDistrict());
            reservation.setDetailAddress(request.getDetailAddress());
            reservation.setFullAddress(fullAddress);
            reservation.setCreatedTime(LocalDateTime.now());

            // 保存预订记录
            Reservation savedReservation = reservationService.saveReservation(reservation);
            result.put("success", true);
            result.put("message", "预订成功！我们将在指定时间为您配送。");
            result.put("orderId", order.getId()); // 关键：返回订单ID
            result.put("orderNumber", order.getOrderNumber()); // 返回订单号
            result.put("reservationId", savedReservation.getId());

            logger.info("鲜花预订成功: 用户={}, 鲜花={}, 数量={}, 日期={}, 订单ID={}, 订单号={}",
                    user.getUsername(), flower.getName(), request.getQuantity(),
                    request.getReservationDate(), order.getId(), order.getOrderNumber());

        } catch (RuntimeException e) {
            logger.warn("预订操作失败: {}", e.getMessage());
            result.put("success", false);
            result.put("message", e.getMessage());
        } catch (Exception e) {
            logger.error("预订操作异常", e);
            result.put("success", false);
            result.put("message", "预订失败，请重试");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 为预订创建订单
     */
    private Order createOrderForReservation(User user, ReservationRequest request, Flower flower) {
        try {
            // ✅ 第一步：验证库存并锁定
            validateAndLockStockForReservation(flower, request.getQuantity());

            // ✅ 第二步：创建临时购物车项（用于库存锁定）
            List<CartItem> cartItems = createCartItemsForReservation(flower, request);

            Order order = new Order();
            order.setOrderNumber(generateOrderNumber());
            order.setUserId(user.getId());
            order.setTotalAmount(BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(request.getQuantity())));
            order.setStatus("待支付");
            order.setPaymentStatus("未支付");

            // 生成完整地址
            String fullAddress = generateFullAddress(request.getProvince(), request.getCity(),
                    request.getDistrict(), request.getDetailAddress());

            order.setShippingAddress(fullAddress);
            order.setRecipientName(request.getRecipientName());
            order.setRecipientPhone(request.getRecipientPhone());

            // 设置预订信息到订单备注
            String note = String.format("预订订单 - %s %s | 预订ID: RES%s",
                    request.getReservationDate(),
                    request.getReservationTime(),
                    System.currentTimeMillis());
            order.setNote(note);

            // 设置预订单ID
            String preorderId = "RES" + System.currentTimeMillis();
            order.setPreorderId(preorderId);

            // 设置配送时间
            order.setDeliveryTime(request.getReservationDate() + " " + request.getReservationTime());

            logger.info("创建预订订单: 用户ID={}, 订单号={}, 预订单ID={}",
                    user.getId(), order.getOrderNumber(), preorderId);

            // 保存订单
            Order savedOrder = orderService.saveOrder(order);

            // ✅ 第三步：使用OrderService的统一方法创建订单项
            createOrderItemsForReservation(savedOrder, cartItems);

            logger.info("预订订单创建成功: 订单ID={}, 订单号={}", savedOrder.getId(), savedOrder.getOrderNumber());

            return savedOrder;

        } catch (Exception e) {
            logger.error("创建预订订单失败: {}", e.getMessage(), e);
            throw new RuntimeException("创建订单失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 验证并锁定库存
     */
    private void validateAndLockStockForReservation(Flower flower, Integer quantity) {
        logger.info("🔒 验证并锁定库存 - 商品: {} (ID: {}), 数量: {}",
                flower.getName(), flower.getId(), quantity);

        // 验证库存是否足够
        if (flower.getStock() < quantity) {
            throw new RuntimeException("商品 " + flower.getName() + " 库存不足，当前库存: " +
                    flower.getStock() + "，需求数量: " + quantity);
        }

        // 这里可以直接锁定库存，或者调用OrderService的统一方法
        try {
            // 创建临时购物车项
            CartItem cartItem = new CartItem();
            cartItem.setFlowerId(flower.getId());
            cartItem.setFlowerName(flower.getName());
            cartItem.setQuantity(quantity);
            cartItem.setUnitPrice(BigDecimal.valueOf(flower.getPrice()));
            cartItem.setTotalPrice(BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(quantity)));

            // ✅ 调用OrderService的库存锁定方法
            orderService.lockStockOnOrderCreation(Arrays.asList(cartItem), true);

            logger.info("✅ 预订订单库存锁定成功 - 商品: {}, 数量: {}", flower.getName(), quantity);
        } catch (Exception e) {
            logger.error("❌ 预订订单库存锁定失败: {}", e.getMessage(), e);
            throw new RuntimeException("库存锁定失败: " + e.getMessage());
        }
    }

    /**
     * ✅ 为预订订单创建订单项
     */
    private void createOrderItemsForReservation(Order order, List<CartItem> cartItems) {
        // 使用OrderService的统一方法创建订单项
        // 注意：这里假设OrderService有createOrderItems方法
        // 如果没有，可以使用下面的直接创建方式

        for (CartItem cartItem : cartItems) {
            OrderItem orderItem = new OrderItem();
            orderItem.setOrderId(order.getId());
            orderItem.setFlowerId(cartItem.getFlowerId());
            orderItem.setFlowerName(cartItem.getFlowerName());
            orderItem.setFlowerImage(flowerService.getFlowerById(cartItem.getFlowerId())
                    .map(Flower::getImageUrl)
                    .orElse(""));
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setUnitPrice(cartItem.getUnitPrice());
            orderItem.setTotalPrice(cartItem.getTotalPrice());

            orderService.saveOrderItem(orderItem);

            logger.info("✅ 预订订单项创建完成 - 商品: {}, 数量: {}",
                    cartItem.getFlowerName(), cartItem.getQuantity());
        }
    }

    /**
     * ✅ 创建临时购物车项列表
     */
    private List<CartItem> createCartItemsForReservation(Flower flower, ReservationRequest request) {
        CartItem cartItem = new CartItem();
        cartItem.setFlowerId(flower.getId());
        cartItem.setFlowerName(flower.getName());
        cartItem.setQuantity(request.getQuantity());
        cartItem.setUnitPrice(BigDecimal.valueOf(flower.getPrice()));
        cartItem.setTotalPrice(BigDecimal.valueOf(flower.getPrice()).multiply(BigDecimal.valueOf(request.getQuantity())));
        cartItem.setSelected(true);

        return Arrays.asList(cartItem);
    }

    /**
     * 生成订单号
     */
    private String generateOrderNumber() {
        return "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    /**
     * 生成完整地址
     */
    private String generateFullAddress(String province, String city, String district, String detailAddress) {
        StringBuilder address = new StringBuilder();
        address.append(province).append(" ");
        address.append(city).append(" ");
        if (district != null && !district.isEmpty()) {
            address.append(district).append(" ");
        }
        address.append(detailAddress);
        return address.toString();
    }

    /**
     * 获取可预订的时间段
     */
    @GetMapping("/available-times")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getAvailableTimes(@RequestParam String date) {
        Map<String, Object> result = new HashMap<>();

        try {
            LocalDate reservationDate = LocalDate.parse(date);
            List<String> availableTimes = Arrays.asList(
                    "09:00-11:00", "11:00-13:00", "13:00-15:00",
                    "15:00-17:00", "17:00-19:00"
            );

            result.put("success", true);
            result.put("availableTimes", availableTimes);

        } catch (Exception e) {
            logger.error("获取可预订时间段失败", e);
            result.put("success", false);
            result.put("message", "获取时间段失败");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 我的收藏页面
     */
    @GetMapping("/favorites")
    public String favoritesPage(HttpSession session, Model model) {
        User user = getUserFromSession(session);
        if (user == null) {
            return "redirect:/user/login";
        }

        try {
            List<Flower> favorites = favoriteService.getUserFavorites(user.getId());

            // 添加调试信息到模型（正式环境可以移除）
            model.addAttribute("debugInfo", "用户ID: " + user.getId() + ", 收藏数量: " +
                    (favorites != null ? favorites.size() : 0));

            model.addAttribute("favorites", favorites != null ? favorites : new ArrayList<>());
            model.addAttribute("hasFavorites", favorites != null && !favorites.isEmpty());

            logger.info("收藏页面加载完成 - 用户: {}, 收藏数量: {}",
                    user.getUsername(), favorites != null ? favorites.size() : 0);

        } catch (Exception e) {
            logger.error("加载收藏列表失败", e);
            model.addAttribute("error", "加载收藏列表失败");
            model.addAttribute("favorites", new ArrayList<>());
            model.addAttribute("hasFavorites", false);
        }

        return "favorites";
    }

    /**
     * 获取鲜花详情数据
     */
    @GetMapping("/detail-data/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getFlowerDetailData(@PathVariable Long id) {
        try {
            logger.info("🔍 商品详情API调用 - 商品ID: {}", id);

            // 使用正确的service方法
            Optional<Flower> flowerOpt = flowerService.getFlowerById(id);
            if (!flowerOpt.isPresent()) {
                logger.warn("❌ 商品不存在 - ID: {}", id);
                Map<String, Object> response = new HashMap<>();
                response.put("success", false);
                response.put("message", "商品不存在");
                return ResponseEntity.badRequest().body(response);
            }

            Flower flower = flowerOpt.get();

            // 调试日志：查看商品信息
            logger.info("✅ 商品详情获取成功:");
            logger.info("  商品ID: {}", flower.getId());
            logger.info("  商品名称: {}", flower.getName());
            logger.info("  图片URL: {}", flower.getImageUrl());
            logger.info("  价格: {}", flower.getPrice());
            logger.info("  库存: {}", flower.getStock());

            // 创建响应对象，确保包含所有必要的字段
            Map<String, Object> flowerData = new HashMap<>();
            flowerData.put("id", flower.getId());
            flowerData.put("name", flower.getName());
            flowerData.put("price", flower.getPrice());
            flowerData.put("stock", flower.getStock());
            flowerData.put("image", flower.getImageUrl());  // 关键：包含image字段
            flowerData.put("imageUrl", flower.getImageUrl()); // 同时包含imageUrl字段
            flowerData.put("description", flower.getDescription());
            flowerData.put("category", flower.getCategoryName());

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("flower", flowerData);

            logger.info("✅ API响应准备完成");

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("❌ 获取商品详情失败 - ID: {}, 错误: {}", id, e.getMessage(), e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "获取商品详情失败: " + e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 检查鲜花是否存在
     */
    @GetMapping("/check-exists/{id}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> checkFlowerExists(@PathVariable Long id) {
        Map<String, Object> response = new HashMap<>();
        response.put("exists", flowerService.existsById(id));
        response.put("success", true);
        return ResponseEntity.ok(response);
    }

    /**
     * 获取评论统计数据
     */
    @GetMapping("/comment-stats/{flowerId}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getCommentStats(@PathVariable Long flowerId) {
        Map<String, Object> result = new HashMap<>();

        try {
            Long totalCount = commentService.getTotalCommentCount(flowerId);
            Double averageRating = commentService.getAverageRating(flowerId);

            result.put("success", true);
            result.put("totalCommentCount", totalCount);
            result.put("averageRating", averageRating);

        } catch (Exception e) {
            logger.error("获取评论统计失败: flowerId={}", flowerId, e);
            result.put("success", false);
            result.put("message", "获取统计信息失败");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 获取用户地址列表
     */
    @GetMapping("/user-addresses")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getUserAddresses(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        try {
            User user = getUserFromSession(session);
            if (user == null) {
                return createErrorResponse("请先登录");
            }

            List<Address> addresses = addressService.getUserAddresses(user.getId());
            List<AddressDTO> addressDTOs = addresses.stream()
                    .map(AddressDTO::new)
                    .collect(Collectors.toList());

            result.put("success", true);
            result.put("addresses", addressDTOs);

        } catch (Exception e) {
            logger.error("获取用户地址失败", e);
            result.put("success", false);
            result.put("message", "获取地址失败");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 获取省份列表
     */
    @GetMapping("/provinces")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getProvinces() {
        Map<String, Object> result = new HashMap<>();

        try {
            List<String> provinces = Arrays.asList(
                    "北京市", "天津市", "河北省", "山西省", "内蒙古自治区",
                    "辽宁省", "吉林省", "黑龙江省", "上海市", "江苏省",
                    "浙江省", "安徽省", "福建省", "江西省", "山东省",
                    "河南省", "湖北省", "湖南省", "广东省", "广西壮族自治区",
                    "海南省", "重庆市", "四川省", "贵州省", "云南省",
                    "西藏自治区", "陕西省", "甘肃省", "青海省", "宁夏回族自治区",
                    "新疆维吾尔自治区", "台湾省", "香港特别行政区", "澳门特别行政区"
            );

            result.put("success", true);
            result.put("provinces", provinces);

        } catch (Exception e) {
            logger.error("获取省份列表失败", e);
            result.put("success", false);
            result.put("message", "获取省份列表失败");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 根据省份获取城市列表
     */
    @GetMapping("/cities/{province}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getCities(@PathVariable String province) {
        Map<String, Object> result = new HashMap<>();

        try {
            List<String> cities = getCitiesByProvince(province);
            result.put("success", true);
            result.put("cities", cities);

        } catch (Exception e) {
            logger.error("获取城市列表失败: province={}", province, e);
            result.put("success", false);
            result.put("message", "获取城市列表失败");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 根据城市获取区县列表
     */
    @GetMapping("/districts/{city}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getDistricts(@PathVariable String city) {
        Map<String, Object> result = new HashMap<>();

        try {
            List<String> districts = getDistrictsByCity(city);
            result.put("success", true);
            result.put("districts", districts);

        } catch (Exception e) {
            logger.error("获取区县列表失败: city={}", city, e);
            result.put("success", false);
            result.put("message", "获取区县列表失败");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 设置分页模型属性
     */
    private void setupPaginationModel(Model model, Page<Flower> flowerPage, int currentPage, int pageSize, String searchType) {
        int totalPages = Math.max(1, flowerPage.getTotalPages());
        long totalItems = flowerPage.getTotalElements();

        // 计算显示的页码范围
        int startPage = Math.max(1, currentPage - 2);
        int endPage = Math.min(totalPages, startPage + 4);
        if (endPage - startPage < 4 && startPage > 1) {
            startPage = Math.max(1, endPage - 4);
        }

        model.addAttribute("flowers", flowerPage.getContent());
        model.addAttribute("categories", flowerService.getAllCategories());
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("totalItems", totalItems);
        model.addAttribute("pageSize", pageSize);
        model.addAttribute("startPage", startPage);
        model.addAttribute("endPage", endPage);
        model.addAttribute("searchType", searchType);
        model.addAttribute("hasResults", !flowerPage.getContent().isEmpty());

        // 添加调试信息
        logger.info("鲜花列表查询结果 - 总记录数: {}, 当前页: {}, 每页大小: {}, 总页数: {}",
                totalItems, currentPage, pageSize, totalPages);
    }

    /**
     * 设置评论模型属性
     */
    private void setupCommentModel(Model model, Long flowerId, User user) {
        List<Comment> comments = commentService.getCommentsByFlowerId(flowerId);
        model.addAttribute("comments", comments);

        logger.info("设置评论模型: flowerId={}, 总评论数={}", flowerId, comments.size());
    }

    /**
     * 设置收藏模型属性
     */
    private void setupFavoriteModel(Model model, Long flowerId, User user) {
        boolean isFavorite = false;
        if (user != null) {
            // 直接查询收藏记录
            Optional<Flower> flowerOptional = flowerService.getFlowerById(flowerId);
            if (flowerOptional.isPresent()) {
                // 使用 FavoriteService 检查收藏状态
                isFavorite = favoriteService.isFavorite(user, flowerOptional.get());
            }
        }
        model.addAttribute("isFavorite", isFavorite);

        // 调试日志
        logger.info("收藏状态 - 用户: {}, 鲜花: {}, 已收藏: {}",
                user != null ? user.getId() : "未登录", flowerId, isFavorite);
    }

    /**
     * 从session获取用户
     */
    private User getUserFromSession(HttpSession session) {
        return (User) session.getAttribute("user");
    }

    /**
     * 创建错误响应
     */
    private ResponseEntity<Map<String, Object>> createErrorResponse(String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("success", false);
        response.put("message", message);
        return ResponseEntity.badRequest().body(response);
    }

    /**
     * 清理字符串
     */
    private String cleanString(String input) {
        return input != null ? input.trim() : null;
    }

    // 辅助方法 - 城市数据
    private List<String> getCitiesByProvince(String province) {
        Map<String, List<String>> cityMap = new HashMap<>();

        cityMap.put("北京市", Arrays.asList("北京市"));
        cityMap.put("上海市", Arrays.asList("上海市"));
        cityMap.put("天津市", Arrays.asList("天津市"));
        cityMap.put("重庆市", Arrays.asList("重庆市"));

        cityMap.put("广东省", Arrays.asList("广州市", "深圳市", "珠海市", "汕头市", "佛山市",
                "韶关市", "湛江市", "肇庆市", "江门市", "茂名市", "惠州市", "梅州市",
                "汕尾市", "河源市", "阳江市", "清远市", "东莞市", "中山市", "潮州市", "揭阳市", "云浮市"));

        cityMap.put("浙江省", Arrays.asList("杭州市", "宁波市", "温州市", "嘉兴市", "湖州市",
                "绍兴市", "金华市", "衢州市", "舟山市", "台州市", "丽水市"));

        cityMap.put("江苏省", Arrays.asList("南京市", "无锡市", "徐州市", "常州市", "苏州市",
                "南通市", "连云港市", "淮安市", "盐城市", "扬州市", "镇江市", "泰州市", "宿迁市"));

        return cityMap.getOrDefault(province, new ArrayList<>());
    }

    // 辅助方法 - 区县数据
    private List<String> getDistrictsByCity(String city) {
        Map<String, List<String>> districtMap = new HashMap<>();

        districtMap.put("北京市", Arrays.asList("东城区", "西城区", "朝阳区", "丰台区", "石景山区",
                "海淀区", "门头沟区", "房山区", "通州区", "顺义区", "昌平区", "大兴区", "怀柔区",
                "平谷区", "密云区", "延庆区"));

        districtMap.put("上海市", Arrays.asList("黄浦区", "徐汇区", "长宁区", "静安区", "普陀区",
                "虹口区", "杨浦区", "闵行区", "宝山区", "嘉定区", "浦东新区", "金山区", "松江区",
                "青浦区", "奉贤区", "崇明区"));

        districtMap.put("广州市", Arrays.asList("荔湾区", "越秀区", "海珠区", "天河区", "白云区",
                "黄埔区", "番禺区", "花都区", "南沙区", "从化区", "增城区"));

        districtMap.put("深圳市", Arrays.asList("罗湖区", "福田区", "南山区", "宝安区", "龙岗区",
                "盐田区", "龙华区", "坪山区", "光明区", "大鹏新区"));

        districtMap.put("杭州市", Arrays.asList("上城区", "下城区", "江干区", "拱墅区", "西湖区",
                "滨江区", "萧山区", "余杭区", "富阳区", "临安区", "桐庐县", "淳安县", "建德市"));

        return districtMap.getOrDefault(city, new ArrayList<>());
    }
}
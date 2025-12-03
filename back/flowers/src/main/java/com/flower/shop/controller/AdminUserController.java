    package com.flower.shop.controller;
    
    import com.flower.shop.entity.User;
    import com.flower.shop.service.UserService;
    import com.flower.shop.service.RegionService;
    import org.slf4j.Logger;
    import org.slf4j.LoggerFactory;
    import org.springframework.beans.factory.annotation.Autowired;
    import org.springframework.core.io.Resource;
    import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
    import org.springframework.core.io.support.ResourcePatternResolver;
    import org.springframework.data.domain.Page;
    import org.springframework.data.domain.PageRequest;
    import org.springframework.data.domain.Pageable;
    import org.springframework.data.domain.Sort;
    import org.springframework.http.ResponseEntity;
    import org.springframework.stereotype.Controller;
    import org.springframework.ui.Model;
    import org.springframework.web.bind.annotation.*;
    import org.springframework.web.multipart.MultipartFile;
    
    import javax.imageio.ImageIO;
    import javax.servlet.http.HttpServletResponse;
    import javax.servlet.http.HttpSession;
    import java.awt.*;
    import java.awt.image.BufferedImage;
    import java.io.ByteArrayInputStream;
    import java.io.File;
    import java.io.IOException;
    import java.io.InputStream;
    import java.nio.file.Files;
    import java.nio.file.StandardCopyOption;
    import java.time.LocalDateTime;
    import java.util.*;
    import java.util.List;
    
    @Controller
    @RequestMapping("/admin")
    public class AdminUserController {
    
        private static final Logger logger = LoggerFactory.getLogger(AdminUserController.class);
    
        @Autowired
        private UserService userService;
    
        @Autowired
        private RegionService regionService;
    
        // 添加资源解析器
        private final ResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();
    
        private static final String SUPER_ADMIN_USERNAME = "admin";
    
        // 在类中添加常量
        private static final String AVATAR_BASE_DIR = "avatars/";
        private static final String AVATAR_ACCESS_PATH = "/" + AVATAR_BASE_DIR;
        private static final String AVATAR_STORAGE_PATH = "src/main/resources/static/" + AVATAR_BASE_DIR;
    
        // 检查管理员权限
        private boolean checkAdminPermission(HttpSession session) {
            User user = (User) session.getAttribute("user");
            if (user == null) return false;
            if ("disabled".equals(user.getStatus())) return false;
            String userRole = user.getRole();
            return userRole != null && userRole.toLowerCase().contains("admin");
        }
    
        // 获取当前管理员信息
        private User getCurrentAdmin(HttpSession session) {
            return (User) session.getAttribute("user");
        }
    
        // ========== 新增：获取avatars文件夹中的头像文件列表 ==========
        /**
         * 获取avatars文件夹中的所有图片文件
         */
        @GetMapping("/avatars/list")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> getAvatarList(HttpSession session) {
            Map<String, Object> result = new HashMap<>();
    
            if (!checkAdminPermission(session)) {
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }
    
            try {
                logger.info("开始获取avatars文件夹中的头像文件列表");
    
                // 支持的图片格式
                Set<String> supportedFormats = new HashSet<>(Arrays.asList(
                        ".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp", ".svg"
                ));
    
                List<Map<String, Object>> avatarFiles = new ArrayList<>();
    
                // 🔥 修改：只查找 avatars 目录，而不是 uploads/avatars
                String[] possiblePaths = {
                        "classpath:static/avatars/*",
                        "file:src/main/resources/static/avatars/*"
                };
    
                for (String path : possiblePaths) {
                    try {
                        Resource[] resources = resourceResolver.getResources(path);
                        logger.info("在路径 {} 找到 {} 个资源", path, resources.length);
    
                        for (Resource resource : resources) {
                            if (resource.exists() && resource.isReadable()) {
                                String filename = resource.getFilename();
                                if (filename != null) {
                                    String lowerFilename = filename.toLowerCase();
                                    // 检查文件扩展名
                                    boolean isImage = supportedFormats.stream()
                                            .anyMatch(lowerFilename::endsWith);
    
                                    if (isImage) {
                                        Map<String, Object> fileInfo = new HashMap<>();
                                        fileInfo.put("filename", filename);
                                        fileInfo.put("path", "/avatars/" + filename);  // 🔥 统一使用 /avatars/
                                        fileInfo.put("size", resource.contentLength());
    
                                        // 检查是否已存在同名文件
                                        boolean exists = avatarFiles.stream()
                                                .anyMatch(f -> f.get("filename").equals(filename));
    
                                        if (!exists) {
                                            avatarFiles.add(fileInfo);
                                            logger.debug("找到头像文件: {}", filename);
                                        }
                                    }
                                }
                            }
                        }
                    } catch (Exception e) {
                        logger.debug("在路径 {} 查找头像文件失败: {}", path, e.getMessage());
                    }
                }
    
                // 按文件名排序
                avatarFiles.sort(Comparator.comparing(f -> (String) f.get("filename")));
    
                logger.info("成功获取 {} 个头像文件", avatarFiles.size());
    
                result.put("success", true);
                result.put("files", avatarFiles);
                result.put("count", avatarFiles.size());
                return ResponseEntity.ok(result);
    
            } catch (Exception e) {
                logger.error("获取头像列表失败", e);
                result.put("success", false);
                result.put("message", "获取头像列表失败: " + e.getMessage());
                return ResponseEntity.badRequest().body(result);
            }
        }
    
        /**
         * 检查特定头像文件是否存在
         */
        @GetMapping("/avatars/check/{filename}")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> checkAvatarExists(@PathVariable String filename, HttpSession session) {
            Map<String, Object> result = new HashMap<>();
    
            if (!checkAdminPermission(session)) {
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }
    
            try {
                boolean exists = false;
                String foundPath = "";
    
                // 尝试在多个路径查找文件
                String[] possiblePaths = {
                        "classpath:static/avatars/" + filename,
                        "file:src/main/resources/static/avatars/" + filename
                };
    
                for (String path : possiblePaths) {
                    try {
                        Resource resource = resourceResolver.getResource(path);
                        if (resource.exists() && resource.isReadable()) {
                            exists = true;
                            foundPath = "/avatars/" + filename;  // 🔥 统一使用 /avatars/
                            logger.info("找到头像文件: {} -> {}", filename, path);
                            break;
                        }
                    } catch (Exception e) {
                        logger.debug("在路径 {} 查找头像文件失败: {}", path, e.getMessage());
                    }
                }
    
                result.put("success", true);
                result.put("exists", exists);
                result.put("path", foundPath);
                return ResponseEntity.ok(result);
    
            } catch (Exception e) {
                logger.error("检查头像文件存在性失败", e);
                result.put("success", false);
                result.put("message", "检查文件失败");
                return ResponseEntity.badRequest().body(result);
            }
        }
    
        // ========== 以下是原有的所有方法，保持不变 ==========
    
        // 用户管理页面 - 统一的分页方法
        @GetMapping("/users")
        public String userManagement(HttpSession session, Model model,
                                     @RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "5") int size,
                                     @RequestParam(required = false) String keyword,
                                     @RequestParam(required = false) String role,
                                     @RequestParam(required = false) String status,
                                     @RequestParam(required = false) String sort) {
            if (!checkAdminPermission(session)) {
                return "redirect:/login?role=admin&error=请以管理员身份登录";
            }
    
            User currentUser = getCurrentAdmin(session);
    
            try {
                // 添加排序日志
                logger.info("用户列表查询 - 页码: {}, 每页大小: {}, 关键词: {}, 角色: {}, 状态: {}, 排序: {}",
                        page, size, keyword, role, status, sort);
    
                // 创建分页请求，根据排序参数设置排序方式
                Sort sortOrder;
                if (sort != null) {
                    switch (sort) {
                        case "createdTime_asc":
                            sortOrder = Sort.by(Sort.Direction.ASC, "createdTime");
                            logger.info("使用排序: 注册时间升序");
                            break;
                        case "username_asc":
                            sortOrder = Sort.by(Sort.Direction.ASC, "username");
                            logger.info("使用排序: 用户名升序");
                            break;
                        case "username_desc":
                            sortOrder = Sort.by(Sort.Direction.DESC, "username");
                            logger.info("使用排序: 用户名降序");
                            break;
                        case "updatedTime_asc":
                            sortOrder = Sort.by(Sort.Direction.ASC, "updatedTime");
                            logger.info("使用排序: 更新时间升序");
                            break;
                        case "updatedTime_desc":
                            sortOrder = Sort.by(Sort.Direction.DESC, "updatedTime");
                            logger.info("使用排序: 更新时间降序");
                            break;
                        default:
                            sortOrder = Sort.by(Sort.Direction.DESC, "createdTime");
                            logger.info("使用默认排序: 注册时间降序");
                            break;
                    }
                } else {
                    sortOrder = Sort.by(Sort.Direction.DESC, "createdTime");
                    logger.info("使用默认排序: 注册时间降序");
                }
    
                Pageable pageable = PageRequest.of(page - 1, size, sortOrder);
    
                // 获取分页数据
                Page<User> userPage;
                if (keyword != null && !keyword.trim().isEmpty() ||
                        role != null && !role.trim().isEmpty() ||
                        status != null && !status.trim().isEmpty()) {
    
                    logger.info("执行条件搜索 - 关键词: {}, 角色: {}, 状态: {}", keyword, role, status);
    
                    // 搜索条件下的分页
                    List<User> filteredUsers = userService.searchUsers(
                            keyword != null ? keyword.trim() : null,
                            role != null ? role.trim() : null,
                            status != null ? status.trim() : null
                    );
    
                    // 手动排序
                    if (sort != null) {
                        filteredUsers = applyManualSorting(filteredUsers, sort);
                        logger.info("手动排序完成，结果数量: {}", filteredUsers.size());
                    }
    
                    // 手动分页逻辑
                    int start = (int) pageable.getOffset();
                    int end = Math.min((start + pageable.getPageSize()), filteredUsers.size());
                    List<User> pageContent = start < filteredUsers.size() ?
                            filteredUsers.subList(start, Math.min(end, filteredUsers.size())) :
                            new ArrayList<>();
    
                    userPage = new org.springframework.data.domain.PageImpl<>(
                            pageContent, pageable, filteredUsers.size()
                    );
    
                    logger.info("条件搜索完成 - 总记录数: {}, 当前页记录数: {}", filteredUsers.size(), pageContent.size());
                } else {
                    // 使用Repository的分页查询
                    userPage = userService.getUsersWithPagination(pageable);
                    logger.info("普通分页查询完成 - 总记录数: {}, 当前页记录数: {}",
                            userPage.getTotalElements(), userPage.getContent().size());
                }
    
                // 统计信息 - 直接从数据库获取
                long totalUsers = userService.getTotalUsers();
                long adminUsers = userService.countByRole("admin");
                long todayRegistrations = userService.countTodayRegistrations();
                long activeUsers = userService.countByStatus("active");
    
                model.addAttribute("admin", currentUser);
                model.addAttribute("users", userPage.getContent());
                model.addAttribute("currentPage", page);
                model.addAttribute("totalPages", userPage.getTotalPages());
                model.addAttribute("totalElements", userPage.getTotalElements());
                model.addAttribute("totalUsers", totalUsers);
                model.addAttribute("adminUsers", adminUsers);
                model.addAttribute("todayRegistrations", todayRegistrations);
                model.addAttribute("activeUsers", activeUsers);
                model.addAttribute("searchKeyword", keyword);
                model.addAttribute("searchRole", role);
                model.addAttribute("searchStatus", status);
                model.addAttribute("pageSize", size);
                model.addAttribute("sort", sort);
    
                // 添加分页信息用于Thymeleaf渲染
                model.addAttribute("hasPrevious", userPage.hasPrevious());
                model.addAttribute("hasNext", userPage.hasNext());
                model.addAttribute("isFirst", userPage.isFirst());
                model.addAttribute("isLast", userPage.isLast());
    
                logger.info("页面数据准备完成");
    
            } catch (Exception e) {
                logger.error("获取用户列表失败", e);
                // 设置默认值
                model.addAttribute("admin", currentUser);
                model.addAttribute("users", new ArrayList<>());
                model.addAttribute("currentPage", 1);
                model.addAttribute("totalPages", 0);
                model.addAttribute("totalElements", 0);
                model.addAttribute("totalUsers", 0);
                model.addAttribute("adminUsers", 0);
                model.addAttribute("todayRegistrations", 0);
                model.addAttribute("activeUsers", 0);
                model.addAttribute("error", "获取用户列表失败，请稍后重试");
            }
    
            return "admin/user-management";
        }
    
        // 添加手动排序方法
        private List<User> applyManualSorting(List<User> users, String sort) {
            if (users == null || users.isEmpty()) {
                return users;
            }
    
            List<User> sortedUsers = new ArrayList<>(users);
    
            switch (sort) {
                case "createdTime_asc":
                    sortedUsers.sort(Comparator.comparing(User::getCreatedTime));
                    break;
                case "createdTime_desc":
                    sortedUsers.sort(Comparator.comparing(User::getCreatedTime).reversed());
                    break;
                case "username_asc":
                    sortedUsers.sort(Comparator.comparing(User::getUsername,
                            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
                    break;
                case "username_desc":
                    sortedUsers.sort(Comparator.comparing(User::getUsername,
                            Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)).reversed());
                    break;
                case "updatedTime_asc":
                    sortedUsers.sort(Comparator.comparing(User::getUpdatedTime,
                            Comparator.nullsLast(Comparator.naturalOrder())));
                    break;
                case "updatedTime_desc":
                    sortedUsers.sort(Comparator.comparing(User::getUpdatedTime,
                            Comparator.nullsLast(Comparator.naturalOrder())).reversed());
                    break;
            }
    
            return sortedUsers;
        }
    
        // 用户搜索API
        @GetMapping("/users/search")
        @ResponseBody
        public ResponseEntity<List<User>> searchUsers(@RequestParam(required = false) String keyword,
                                                      @RequestParam(required = false) String role,
                                                      @RequestParam(required = false) String status,
                                                      HttpSession session) {
            if (!checkAdminPermission(session)) {
                return ResponseEntity.status(403).build();
            }
    
            try {
                List<User> users = userService.searchUsers(keyword, role, status);
                return ResponseEntity.ok(users);
            } catch (Exception e) {
                logger.error("搜索用户失败", e);
                return ResponseEntity.status(500).build();
            }
        }
    
        // 获取单个用户信息
        @GetMapping("/users/{id}")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> getUser(@PathVariable Long id, HttpSession session) {
            if (!checkAdminPermission(session)) {
                return ResponseEntity.status(403).build();
            }
    
            try {
                Optional<User> userOptional = userService.getUserById(id);
                if (!userOptional.isPresent()) {
                    return ResponseEntity.notFound().build();
                }
    
                User user = userOptional.get();
    
                // 添加密码调试日志
                logger.info("用户密码调试 - 用户ID: {}, 用户名: {}, 密码存在: {}, 密码长度: {}",
                        id, user.getUsername(),
                        user.getPassword() != null,
                        user.getPassword() != null ? user.getPassword().length() : 0);
    
                if (user.getPassword() != null) {
                    logger.info("密码内容: {}", user.getPassword());
                }
    
                // 获取地区代码映射
                Map<String, String> regionCodes = regionService.convertRegionNamesToCodes(
                        user.getProvince(), user.getCity(), user.getDistrict());
    
                Map<String, Object> result = new HashMap<>();
                result.put("id", user.getId());
                result.put("username", user.getUsername());
                result.put("email", user.getEmail());
                result.put("phone", user.getPhone());
                result.put("address", user.getAddress());
                result.put("avatar", user.getAvatar());
                result.put("role", user.getRole());
                result.put("status", user.getStatus());
                result.put("createdTime", user.getCreatedTime());
                result.put("updatedTime", user.getUpdatedTime());
    
                // 🔥 关键：确保密码字段正确返回
                result.put("password", user.getPassword());
    
                // 地区信息
                result.put("province", user.getProvince());
                result.put("city", user.getCity());
                result.put("district", user.getDistrict());
                result.put("provinceCode", regionCodes.get("provinceCode"));
                result.put("cityCode", regionCodes.get("cityCode"));
                result.put("districtCode", regionCodes.get("districtCode"));
    
                return ResponseEntity.ok(result);
            } catch (Exception e) {
                logger.error("获取用户信息失败", e);
                return ResponseEntity.status(500).build();
            }
        }
    
        // 创建用户
        @PostMapping("/users")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> createUser(@RequestBody User user, HttpSession session) {
            Map<String, Object> result = new HashMap<>();
    
            if (!checkAdminPermission(session)) {
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }
    
            try {
                // 直接使用头像路径，不进行任何转换
                if (user.getAvatar() == null || user.getAvatar().trim().isEmpty()) {
                    user.setAvatar("/images/default-avatar.jpg"); // 🔥
                }
                logger.info("创建用户 - 头像路径: {}", user.getAvatar());
    
                if (user.getRole() == null) user.setRole("user");
                if (user.getStatus() == null) user.setStatus("active");
                user.setCreatedTime(LocalDateTime.now());
                user.setUpdatedTime(LocalDateTime.now());
    
                User createdUser = userService.register(user);
                result.put("success", true);
                result.put("message", "用户创建成功");
                result.put("user", createdUser);
            } catch (Exception e) {
                logger.error("创建用户失败", e);
                result.put("success", false);
                result.put("message", "创建用户失败: " + e.getMessage());
            }
    
            return ResponseEntity.ok(result);
        }
    
        // 更新用户
        @PutMapping("/users/{id}")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> updateUser(@PathVariable Long id,
                                                              @RequestBody Map<String, Object> userData, // 🔥 改为 Map 接收
                                                              HttpSession session) {
            Map<String, Object> result = new HashMap<>();
    
            if (!checkAdminPermission(session)) {
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }
    
            try {
                logger.info("========== 开始更新用户信息 ==========");
                logger.info("用户ID: {}", id);
                logger.info("接收到的完整请求数据: {}", userData);
    
                // 🔥 关键：检查是否有 avatar 字段
                boolean hasAvatarField = userData.containsKey("avatar");
                String avatarValue = (String) userData.get("avatar");
                logger.info("是否有 avatar 字段: {}", hasAvatarField);
                logger.info("avatar 字段值: {}", avatarValue);
    
                // 打印所有字段以进行调试
                userData.forEach((key, value) -> {
                    logger.info("字段 {}: {}", key, value);
                });
    
                Optional<User> existingUserOptional = userService.getUserById(id);
                if (!existingUserOptional.isPresent()) {
                    logger.error("用户不存在: ID={}", id);
                    result.put("success", false);
                    result.put("message", "用户不存在");
                    return ResponseEntity.ok(result);
                }
    
                User existingUser = existingUserOptional.get();
                User currentUser = getCurrentAdmin(session);
    
                logger.info("找到的用户: ID={}, 用户名={}, 当前头像={}",
                        existingUser.getId(), existingUser.getUsername(), existingUser.getAvatar());
    
                // 权限检查
                if (SUPER_ADMIN_USERNAME.equals(existingUser.getUsername()) &&
                        !SUPER_ADMIN_USERNAME.equals(currentUser.getUsername())) {
                    result.put("success", false);
                    result.put("message", "只有超级管理员可以修改自己的信息");
                    return ResponseEntity.ok(result);
                }
    
                // 检查是否有权创建/修改管理员
                String newRole = (String) userData.get("role");
                if ("admin".equals(newRole) && !SUPER_ADMIN_USERNAME.equals(currentUser.getUsername())) {
                    result.put("success", false);
                    result.put("message", "只有超级管理员可以创建或修改管理员账户");
                    return ResponseEntity.ok(result);
                }
    
                // 🔥 关键：确保 avatar 字段被正确处理
                if (userData.containsKey("avatar")) {
                    String newAvatar = (String) userData.get("avatar");
                    logger.info("设置新的头像路径: {}", newAvatar);
    
                    // 标准化头像路径
                    if (newAvatar != null && !newAvatar.trim().isEmpty()) {
                        // 确保路径以 /avatars/ 开头
                        if (!newAvatar.startsWith("/avatars/")) {
                            // 如果是相对路径或uploads路径，转换为标准路径
                            if (newAvatar.startsWith("avatars/")) {
                                newAvatar = "/" + newAvatar;
                            } else if (newAvatar.startsWith("/uploads/avatars/")) {
                                newAvatar = newAvatar.replace("/uploads/avatars/", "/avatars/");
                            } else if (newAvatar.startsWith("uploads/avatars/")) {
                                newAvatar = "/avatars/" + newAvatar.substring("uploads/avatars/".length());
                            } else if (!newAvatar.startsWith("/")) {
                                newAvatar = "/avatars/" + newAvatar;
                            }
                            logger.info("标准化后的头像路径: {}", newAvatar);
                        }
                        existingUser.setAvatar(newAvatar);
                    } else {
                        // 如果头像为空，设置为默认头像
                        existingUser.setAvatar("/avatars/1.jpg");
                        logger.info("头像为空，设置为默认头像: /avatars/1.jpg");
                    }
                } else {
                    logger.warn("请求中没有包含 avatar 字段，保留原头像: {}", existingUser.getAvatar());
                }
    
                // 更新其他字段
                if (userData.get("username") != null) {
                    existingUser.setUsername((String) userData.get("username"));
                    logger.info("更新用户名: {}", userData.get("username"));
                }
    
                if (userData.get("email") != null) {
                    existingUser.setEmail((String) userData.get("email"));
                    logger.info("更新邮箱: {}", userData.get("email"));
                }
    
                if (userData.get("phone") != null) {
                    existingUser.setPhone((String) userData.get("phone"));
                    logger.info("更新电话: {}", userData.get("phone"));
                }
    
                if (userData.get("province") != null) {
                    existingUser.setProvince((String) userData.get("province"));
                    logger.info("更新省份: {}", userData.get("province"));
                }
    
                if (userData.get("city") != null) {
                    existingUser.setCity((String) userData.get("city"));
                    logger.info("更新城市: {}", userData.get("city"));
                }
    
                if (userData.get("district") != null) {
                    existingUser.setDistrict((String) userData.get("district"));
                    logger.info("更新区县: {}", userData.get("district"));
                }
    
                if (userData.get("address") != null) {
                    existingUser.setAddress((String) userData.get("address"));
                    logger.info("更新详细地址: {}", userData.get("address"));
                }
    
                if (userData.get("role") != null) {
                    existingUser.setRole((String) userData.get("role"));
                    logger.info("更新角色: {}", userData.get("role"));
                }
    
                if (userData.get("status") != null) {
                    existingUser.setStatus((String) userData.get("status"));
                    logger.info("更新状态: {}", userData.get("status"));
                }
    
                // 更新密码（如果有）
                if (userData.get("password") != null && !((String) userData.get("password")).trim().isEmpty()) {
                    existingUser.setPassword((String) userData.get("password"));
                    logger.info("更新密码: {}", ((String) userData.get("password")).substring(0, Math.min(3, ((String) userData.get("password")).length())) + "***");
                }
    
                // 设置更新时间
                existingUser.setUpdatedTime(LocalDateTime.now());
    
                // 执行更新
                User updatedUser = userService.updateUserInfo(existingUser);
    
                logger.info("========== 更新完成 ==========");
                logger.info("更新后的用户ID: {}", updatedUser.getId());
                logger.info("更新后的用户名: {}", updatedUser.getUsername());
                logger.info("更新后的头像: {}", updatedUser.getAvatar());
                logger.info("更新后的角色: {}", updatedUser.getRole());
                logger.info("更新后的状态: {}", updatedUser.getStatus());
    
                result.put("success", true);
                result.put("message", "用户更新成功");
                result.put("user", updatedUser);
                return ResponseEntity.ok(result);
    
            } catch (Exception e) {
                logger.error("更新用户失败", e);
                result.put("success", false);
                result.put("message", "更新用户失败: " + e.getMessage());
                return ResponseEntity.ok(result);
            }
        }
    
        // 更新用户状态
        @PutMapping("/users/{id}/status")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> updateUserStatus(@PathVariable Long id,
                                                                    @RequestBody Map<String, String> statusData,
                                                                    HttpSession session) {
            Map<String, Object> result = new HashMap<>();
    
            if (!checkAdminPermission(session)) {
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }
    
            try {
                Optional<User> userOptional = userService.getUserById(id);
                if (!userOptional.isPresent()) {
                    result.put("success", false);
                    result.put("message", "用户不存在");
                    return ResponseEntity.ok(result);
                }
    
                User targetUser = userOptional.get();
                User currentUser = getCurrentAdmin(session);
    
                if (targetUser.getId().equals(currentUser.getId())) {
                    result.put("success", false);
                    result.put("message", "不能禁用自己的账户");
                    return ResponseEntity.ok(result);
                }
    
                if (SUPER_ADMIN_USERNAME.equals(targetUser.getUsername())) {
                    result.put("success", false);
                    result.put("message", "不能禁用超级管理员账户");
                    return ResponseEntity.ok(result);
                }
    
                String newStatus = statusData.get("status");
                if (newStatus != null && ("active".equals(newStatus) || "disabled".equals(newStatus))) {
                    targetUser.setStatus(newStatus);
                    targetUser.setUpdatedTime(LocalDateTime.now());
                    userService.updateUserInfo(targetUser);
    
                    result.put("success", true);
                    result.put("message", "用户状态更新成功");
                    result.put("status", newStatus);
                } else {
                    result.put("success", false);
                    result.put("message", "无效的状态值");
                }
            } catch (Exception e) {
                logger.error("更新用户状态失败", e);
                result.put("success", false);
                result.put("message", "更新用户状态失败: " + e.getMessage());
            }
    
            return ResponseEntity.ok(result);
        }
    
        // 删除用户
        @DeleteMapping("/users/{id}")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> deleteUser(@PathVariable Long id, HttpSession session) {
            Map<String, Object> result = new HashMap<>();
    
            if (!checkAdminPermission(session)) {
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }
    
            try {
                User currentUser = getCurrentAdmin(session);
                Optional<User> targetUserOptional = userService.getUserById(id);
    
                if (!targetUserOptional.isPresent()) {
                    result.put("success", false);
                    result.put("message", "用户不存在");
                    return ResponseEntity.ok(result);
                }
    
                User targetUser = targetUserOptional.get();
    
                if (targetUser.getId().equals(currentUser.getId())) {
                    result.put("success", false);
                    result.put("message", "不能删除自己的账户");
                    return ResponseEntity.ok(result);
                }
    
                if (SUPER_ADMIN_USERNAME.equals(targetUser.getUsername())) {
                    result.put("success", false);
                    result.put("message", "不能删除超级管理员账户");
                    return ResponseEntity.ok(result);
                }
    
                if ("admin".equals(targetUser.getRole()) && !SUPER_ADMIN_USERNAME.equals(currentUser.getUsername())) {
                    result.put("success", false);
                    result.put("message", "只有超级管理员可以删除其他管理员账户");
                    return ResponseEntity.ok(result);
                }
    
                userService.deleteUser(id);
                result.put("success", true);
                result.put("message", "用户删除成功");
            } catch (Exception e) {
                logger.error("删除用户失败", e);
                result.put("success", false);
                result.put("message", "删除用户失败: " + e.getMessage());
            }
    
            return ResponseEntity.ok(result);
        }
    
        // 导出用户
        @GetMapping("/users/export")
        public void exportUsers(HttpServletResponse response, HttpSession session) throws IOException {
            if (!checkAdminPermission(session)) {
                response.sendError(403, "权限不足");
                return;
            }
    
            List<User> users = userService.getAllUsers();
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment; filename=users.xlsx");
            // Excel导出逻辑
        }
    
        // 用户列表API - 支持分页
        @GetMapping("/users/list")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> getUsersList(
                @RequestParam(defaultValue = "1") int page,
                @RequestParam(defaultValue = "5") int size,
                @RequestParam(required = false) String keyword,
                @RequestParam(required = false) String role,
                @RequestParam(required = false) String status,
                HttpSession session) {
    
            if (!checkAdminPermission(session)) {
                return ResponseEntity.status(403).build();
            }
    
            Map<String, Object> result = new HashMap<>();
            try {
                Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdTime"));
                Page<User> userPage;
    
                if (keyword != null && !keyword.trim().isEmpty() ||
                        role != null && !role.trim().isEmpty() ||
                        status != null && !status.trim().isEmpty()) {
    
                    List<User> filteredUsers = userService.searchUsers(
                            keyword != null ? keyword.trim() : null,
                            role != null ? role.trim() : null,
                            status != null ? status.trim() : null
                    );
    
                    int start = (int) pageable.getOffset();
                    int end = Math.min((start + pageable.getPageSize()), filteredUsers.size());
                    List<User> pageContent = start < filteredUsers.size() ?
                            filteredUsers.subList(start, Math.min(end, filteredUsers.size())) :
                            new ArrayList<>();
    
                    userPage = new org.springframework.data.domain.PageImpl<>(
                            pageContent, pageable, filteredUsers.size()
                    );
                } else {
                    userPage = userService.getUsersWithPagination(pageable);
                }
    
                result.put("success", true);
                result.put("users", userPage.getContent());  // 🔥 关键：确保字段名为 "users"
                result.put("totalCount", userPage.getTotalElements());
                result.put("totalPages", userPage.getTotalPages());
                result.put("currentPage", page);
                result.put("pageSize", size);
    
            } catch (Exception e) {
                logger.error("获取用户列表API失败", e);
                result.put("success", false);
                result.put("message", "获取用户列表失败");
            }
    
            return ResponseEntity.ok(result);
        }
    
        // 统计信息API
        @GetMapping("/users/stats")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> getUserStats(HttpSession session) {
            if (!checkAdminPermission(session)) {
                return ResponseEntity.status(403).build();
            }
    
            Map<String, Object> result = new HashMap<>();
            try {
                long totalUsers = userService.getTotalUsers();
                long adminUsers = userService.countByRole("admin");
                long todayRegistrations = userService.countTodayRegistrations();
                long activeUsers = userService.countByStatus("active");
    
                Map<String, Object> stats = new HashMap<>();
                stats.put("totalUsers", totalUsers);
                stats.put("adminUsers", adminUsers);
                stats.put("todayRegistrations", todayRegistrations);
                stats.put("activeUsers", activeUsers);
    
                result.put("success", true);
                result.put("stats", stats);
    
            } catch (Exception e) {
                logger.error("获取用户统计失败", e);
                result.put("success", false);
                result.put("message", "获取统计信息失败");
            }
    
            return ResponseEntity.ok(result);
        }
    
        /**
         * 获取省份列表
         */
        @GetMapping("/region/provinces")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> getProvinces(HttpSession session) {
            Map<String, Object> result = new HashMap<>();
    
            if (!checkAdminPermission(session)) {
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }
    
            try {
                List<Map<String, String>> provinces = regionService.getProvinces();
                result.put("success", true);
                result.put("data", provinces);
                return ResponseEntity.ok(result);
            } catch (Exception e) {
                logger.error("获取省份数据失败", e);
                result.put("success", false);
                result.put("message", "获取省份数据失败");
                return ResponseEntity.badRequest().body(result);
            }
        }
    
        /**
         * 根据省份获取城市列表
         */
        @GetMapping("/region/cities/{provinceCode}")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> getCities(@PathVariable String provinceCode, HttpSession session) {
            Map<String, Object> result = new HashMap<>();
    
            if (!checkAdminPermission(session)) {
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }
    
            try {
                List<Map<String, String>> cities = regionService.getCities(provinceCode);
                result.put("success", true);
                result.put("data", cities);
                return ResponseEntity.ok(result);
            } catch (Exception e) {
                logger.error("获取城市数据失败", e);
                result.put("success", false);
                result.put("message", "获取城市数据失败");
                return ResponseEntity.badRequest().body(result);
            }
        }
    
        /**
         * 根据城市获取区县列表
         */
        @GetMapping("/region/districts/{cityCode}")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> getDistricts(@PathVariable String cityCode, HttpSession session) {
            Map<String, Object> result = new HashMap<>();
    
            if (!checkAdminPermission(session)) {
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }
    
            try {
                List<Map<String, String>> districts = regionService.getDistricts(cityCode);
                result.put("success", true);
                result.put("data", districts);
                return ResponseEntity.ok(result);
            } catch (Exception e) {
                logger.error("获取区县数据失败", e);
                result.put("success", false);
                result.put("message", "获取区县数据失败");
                return ResponseEntity.badRequest().body(result);
            }
        }
    
        /**
         * 上传头像文件
         */
        @PostMapping("/upload/avatar")
        @ResponseBody
        public ResponseEntity<Map<String, Object>> uploadAvatar(
                @RequestParam("avatar") MultipartFile file,
                @RequestParam(value = "userId", required = false) String userId,
                @RequestParam(value = "targetFilename", required = false) String targetFilename,
                HttpSession session) {

            Map<String, Object> result = new HashMap<>();

            logger.info("=== 开始上传头像 ===");

            if (!checkAdminPermission(session)) {
                logger.error("权限不足");
                result.put("success", false);
                result.put("message", "权限不足");
                return ResponseEntity.status(403).body(result);
            }

            try {
                // 文件验证
                if (file.isEmpty()) {
                    logger.error("文件为空");
                    result.put("success", false);
                    result.put("message", "请选择要上传的文件");
                    return ResponseEntity.badRequest().body(result);
                }

                // 🔥 关键：确定多个可能的存储路径
                String[] possiblePaths = {
                        System.getProperty("user.dir") + "/src/main/resources/static/avatars/",
                        System.getProperty("user.dir") + "/avatars/",
                        "src/main/resources/static/avatars/"
                };

                File dest = null;
                String savePath = null;

                // 尝试每个路径
                for (String path : possiblePaths) {
                    File directory = new File(path);
                    if (!directory.exists()) {
                        directory.mkdirs();
                    }

                    // 生成唯一文件名
                    String originalName = file.getOriginalFilename();
                    if (originalName == null || originalName.trim().isEmpty()) {
                        originalName = "avatar.jpg";
                    }

                    // 清理文件名
                    String cleanName = originalName.replaceAll("[^a-zA-Z0-9._-]", "_");
                    if (!cleanName.contains(".")) {
                        cleanName += ".jpg";
                    }

                    String nameWithoutExt = cleanName.contains(".") ?
                            cleanName.substring(0, cleanName.lastIndexOf(".")) : cleanName;
                    String ext = cleanName.contains(".") ?
                            cleanName.substring(cleanName.lastIndexOf(".")) : ".jpg";

                    // 简单命名：用户名 + 时间戳
                    String finalFilename = nameWithoutExt + "_" + System.currentTimeMillis() + ext;

                    // 尝试保存
                    dest = new File(directory, finalFilename);
                    savePath = path;

                    try {
                        // 保存文件
                        file.transferTo(dest);

                        // 验证文件是否保存成功
                        if (dest.exists() && dest.length() > 0) {
                            logger.info("✅ 文件保存成功: {}", dest.getAbsolutePath());
                            logger.info("✅ 文件大小: {} bytes", dest.length());

                            // 构建访问路径
                            String accessPath = "/avatars/" + finalFilename;

                            result.put("success", true);
                            result.put("message", "头像上传成功");
                            result.put("filePath", accessPath);
                            result.put("filename", finalFilename);
                            result.put("absolutePath", dest.getAbsolutePath());

                            // 🔥 关键：尝试复制文件到所有可能的目录
                            for (String otherPath : possiblePaths) {
                                if (!otherPath.equals(path)) {
                                    File otherDir = new File(otherPath);
                                    if (!otherDir.exists()) {
                                        otherDir.mkdirs();
                                    }
                                    File otherDest = new File(otherDir, finalFilename);
                                    Files.copy(dest.toPath(), otherDest.toPath(), StandardCopyOption.REPLACE_EXISTING);
                                    logger.info("复制到: {}", otherDest.getAbsolutePath());
                                }
                            }

                            return ResponseEntity.ok(result);
                        }
                    } catch (Exception e) {
                        logger.warn("保存到路径 {} 失败: {}", path, e.getMessage());
                        continue; // 尝试下一个路径
                    }
                }

                // 如果所有路径都失败
                logger.error("所有保存路径都失败");
                result.put("success", false);
                result.put("message", "保存文件失败，请检查目录权限");
                return ResponseEntity.badRequest().body(result);

            } catch (Exception e) {
                logger.error("上传头像失败", e);
                result.put("success", false);
                result.put("message", "上传失败: " + e.getMessage());
                return ResponseEntity.badRequest().body(result);
            }
        }

    }
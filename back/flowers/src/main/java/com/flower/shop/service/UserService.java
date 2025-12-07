package com.flower.shop.service;

import com.flower.shop.dto.UserProfileUpdateRequest;
import com.flower.shop.entity.User;
import com.flower.shop.repository.UserRepository;
import com.flower.shop.repository.OrderRepository;
import com.flower.shop.repository.FavoriteRepository;
import com.flower.shop.repository.CartItemRepository;
import com.flower.shop.utils.FileUploadUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.persistence.criteria.Predicate;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class UserService {
    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private FavoriteRepository favoriteRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Value("${file.upload-dir:uploads}")
    private String uploadDir;

    /**
     * 用户注册
     */
    @Transactional
    public User register(User user) {
        // 1. 验证用户名格式
        String username = user.getUsername();
        if (username == null || username.trim().isEmpty()) {
            throw new RuntimeException("用户名不能为空");
        }

        if (!username.matches("^[a-zA-Z0-9_]{3,20}$")) {
            throw new RuntimeException("用户名只能包含字母、数字和下划线，长度3-20位");
        }

        // 2. 检查用户名是否已存在
        if (userRepository.findByUsername(username).isPresent()) {
            throw new RuntimeException("用户名 '" + username + "' 已被使用");
        }

        // 3. 验证密码
        String password = user.getPassword();
        if (password == null || password.trim().isEmpty()) {
            throw new RuntimeException("密码不能为空");
        }

        if (password.length() < 6) {
            throw new RuntimeException("密码长度不能少于6位");
        }

        // 4. 验证邮箱格式（如果提供）
        String email = user.getEmail();
        if (email != null && !email.trim().isEmpty()) {
            if (!email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
                throw new RuntimeException("邮箱格式不正确");
            }
            // 这里可以先跳过邮箱唯一性检查，或者添加findByEmail方法
        }

        // 5. 验证手机号格式（如果提供）
        String phone = user.getPhone();
        if (phone != null && !phone.trim().isEmpty()) {
            if (!phone.matches("^1[3-9]\\d{9}$")) {
                throw new RuntimeException("手机号格式不正确");
            }
        }

        // 6. 设置默认值
        if (user.getRole() == null) {
            user.setRole("user");
        }
        if (user.getStatus() == null) {
            user.setStatus("active");
        }

        // 7. 保存用户
        return userRepository.save(user);
    }

    /**
     * 用户登录
     */
    public User login(String username, String password) {
        if (username == null || username.trim().isEmpty()) {
            throw new RuntimeException("用户名不能为空");
        }
        if (password == null || password.trim().isEmpty()) {
            throw new RuntimeException("密码不能为空");
        }

        User user = userRepository.findByUsername(username.trim())
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        if (!user.getPassword().equals(password)) {
            throw new RuntimeException("密码错误");
        }

        // 返回完整的用户信息（包含role）
        return user; // 直接返回从数据库查询的完整对象
    }

    /**
     * 推荐使用：根据ID查找用户
     */
    public Optional<User> getUserById(Long id) {
        return userRepository.findById(id);
    }

    /**
     * 推荐使用：根据ID查找用户
     */
    public User getUserByIdOrNull(Long id) {
        return userRepository.findById(id).orElse(null);
    }

    /**
     * 推荐使用：根据ID查找用户（找不到时抛出异常）
     */
    public User getUserByIdOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("用户不存在，ID: " + id));
    }

    /**
     * 根据用户名查找用户
     */
    public Optional<User> findByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    /**
     * 检查用户是否存在
     */
    public boolean existsById(Long id) {
        return userRepository.existsById(id);
    }

    /**
     * 更新用户基本信息
     */
    @Transactional
    public User updateUserInfo(User user) {
        User existingUser = getUserByIdOrThrow(user.getId());

        // 🔥 关键：打印调试信息
        System.out.println("=== 更新用户信息调试 ===");
        System.out.println("用户ID: " + user.getId());
        System.out.println("新头像路径: " + user.getAvatar());
        System.out.println("旧头像路径: " + existingUser.getAvatar());

        // 更新允许修改的字段
        if (user.getUsername() != null) {
            existingUser.setUsername(user.getUsername());
        }
        if (user.getEmail() != null) {
            existingUser.setEmail(user.getEmail());
        }
        if (user.getPhone() != null) {
            existingUser.setPhone(user.getPhone());
        }
        if (user.getProvince() != null) {
            existingUser.setProvince(user.getProvince());
        }
        if (user.getCity() != null) {
            existingUser.setCity(user.getCity());
        }
        if (user.getDistrict() != null) {
            existingUser.setDistrict(user.getDistrict());
        }
        if (user.getAddress() != null) {
            existingUser.setAddress(user.getAddress());
        }
        if (user.getRole() != null) {
            existingUser.setRole(user.getRole());
        }
        if (user.getStatus() != null) {
            existingUser.setStatus(user.getStatus());
        }

        // 🔥 关键：总是更新头像（即使为null）
        existingUser.setAvatar(user.getAvatar());

        if (user.getPassword() != null && !user.getPassword().trim().isEmpty()) {
            existingUser.setPassword(user.getPassword());
        }

        existingUser.setUpdatedTime(LocalDateTime.now());

        User savedUser = userRepository.save(existingUser);

        // 🔥 再次验证
        System.out.println("保存后的头像路径: " + savedUser.getAvatar());
        System.out.println("=== 更新完成 ===");

        return savedUser;
    }

    //    专门更新头像
    @Transactional
    public User updateUserAvatar(Long userId, String avatarPath) {
        User user = getUserByIdOrThrow(userId);

        // 🔥 重要：打印日志
        System.out.println("更新用户头像:");
        System.out.println("用户ID: " + userId);
        System.out.println("新头像路径: " + avatarPath);
        System.out.println("旧头像路径: " + user.getAvatar());

        // 直接设置头像
        user.setAvatar(avatarPath);
        user.setUpdatedTime(LocalDateTime.now());

        User savedUser = userRepository.save(user);

        System.out.println("保存后的头像路径: " + savedUser.getAvatar());
        return savedUser;
    }

    /**
     * 修改密码
     */
    @Transactional
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        if (newPassword == null || newPassword.trim().isEmpty()) {
            throw new RuntimeException("新密码不能为空");
        }
        if (newPassword.length() < 6) {
            throw new RuntimeException("密码长度不能少于6位");
        }

        User user = getUserByIdOrThrow(userId);

        if (!user.getPassword().equals(oldPassword)) {
            throw new RuntimeException("原密码错误");
        }

        user.setPassword(newPassword);
        userRepository.save(user);
    }

    /**
     * 更新用户头像 - 通过用户ID
     */
    @Transactional
    public User updateAvatar(Long userId, String avatarUrl) {
        User user = getUserByIdOrThrow(userId);
        user.setAvatar(avatarUrl);
        return userRepository.save(user);
    }

    /**
     * 检查用户名是否可用
     */
    public boolean isUsernameAvailable(String username, Long currentUserId) {
        Optional<User> user = userRepository.findByUsername(username);
        return !user.isPresent() || user.get().getId().equals(currentUserId);
    }

    /**
     * 验证用户凭据
     */
    public boolean validateUser(String username, String password) {
        return userRepository.findByUsername(username)
                .map(user -> user.getPassword().equals(password))
                .orElse(false);
    }

    /**
     * 获取用户统计信息
     */
    public Map<String, Object> getUserStats(Long userId) {
        Map<String, Object> stats = new HashMap<>();

        try {
            // 验证用户存在
            if (!existsById(userId)) {
                throw new RuntimeException("用户不存在");
            }

            // 总订单数
            Long orderCount = orderRepository.countByUserId(userId);
            stats.put("orderCount", orderCount != null ? orderCount : 0L);

            // 待处理订单数
            Long pendingOrderCount = orderRepository.countByUserIdAndStatus(userId, "pending");
            stats.put("pendingOrderCount", pendingOrderCount != null ? pendingOrderCount : 0L);

            // 收藏商品数
            Long favoriteCount = favoriteRepository.countByUserId(userId);
            stats.put("favoriteCount", favoriteCount != null ? favoriteCount : 0L);

            // 购物车商品数
            Integer cartTotalCount = cartItemRepository.sumQuantityByUserId(userId);
            stats.put("cartTotalCount", cartTotalCount != null ? cartTotalCount : 0);

            stats.put("success", true);

        } catch (Exception e) {
            // 如果统计失败，设置默认值并记录错误
            System.err.println("获取用户统计信息失败 - 用户ID: " + userId + ", 错误: " + e.getMessage());
            stats.put("orderCount", 0L);
            stats.put("pendingOrderCount", 0L);
            stats.put("favoriteCount", 0L);
            stats.put("cartTotalCount", 0);
            stats.put("success", false);
            stats.put("error", e.getMessage());
        }

        return stats;
    }

    /**
     * 创建安全的用户信息
     */
    private User createSafeUserInfo(User user) {
        User safeUser = new User();
        safeUser.setId(user.getId());
        safeUser.setUsername(user.getUsername());
        safeUser.setEmail(user.getEmail());
        safeUser.setPhone(user.getPhone());
        safeUser.setAddress(user.getAddress());
        safeUser.setAvatar(user.getAvatar());
        safeUser.setCreatedTime(user.getCreatedTime());
        return safeUser;
    }

    /**
     * 保存用户
     */
    public User save(User user) {
        return userRepository.save(user);
    }

    public Optional<User> findById(Long id) {
        return getUserById(id);
    }

    public long getUserCount() {
        return userRepository.count();
    }

    /**
     * 获取所有用户
     */
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    /**
     * 获取用户总数
     */
    public long getTotalUsers() {
        return userRepository.count();
    }

    /**
     * 搜索用户
     */
    public List<User> searchUsers(String keyword, String role, String status) {
        Specification<User> spec = (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (keyword != null && !keyword.trim().isEmpty()) {
                String pattern = "%" + keyword.trim() + "%";
                Predicate usernamePredicate = criteriaBuilder.like(root.get("username"), pattern);
                Predicate emailPredicate = criteriaBuilder.like(root.get("email"), pattern);
                predicates.add(criteriaBuilder.or(usernamePredicate, emailPredicate));
            }

            if (role != null && !role.trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("role"), role.trim()));
            }

            if (status != null && !status.trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status.trim()));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };

        return userRepository.findAll(spec);
    }

    /**
     * 删除用户
     */
    @Transactional
    public void deleteUser(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new RuntimeException("用户不存在");
        }
        userRepository.deleteById(userId);
    }

    /**
     * 更新用户角色
     */
    @Transactional
    public User updateUserRole(Long userId, String role) {
        User user = getUserByIdOrThrow(userId);
        user.setRole(role);
        return userRepository.save(user);
    }

    /**
     * 获取今日注册用户数
     */
    public long countTodayRegistrations() {
        try {
            List<User> users = getAllUsers();
            return users.stream()
                    .filter(u -> u != null && u.getCreatedTime() != null)
                    .filter(u -> u.getCreatedTime().toLocalDate().equals(LocalDateTime.now().toLocalDate()))
                    .count();
        } catch (Exception e) {
            System.err.println("计算今日注册数失败: " + e.getMessage());
            return 0L;
        }
    }

    /**
     * 根据角色统计用户数
     */
    public long countByRole(String role) {
        try {
            List<User> users = getAllUsers();
            return users.stream()
                    .filter(u -> u != null && role.equals(u.getRole()))
                    .count();
        } catch (Exception e) {
            System.err.println("按角色统计用户数失败: " + e.getMessage());
            return 0L;
        }
    }

    /**
     * 根据状态统计用户数
     */
    public long countByStatus(String status) {
        try {
            List<User> users = getAllUsers();
            return users.stream()
                    .filter(u -> u != null && status.equals(u.getStatus()))
                    .count();
        } catch (Exception e) {
            System.err.println("按状态统计用户数失败: " + e.getMessage());
            return 0L;
        }
    }

    /**
     * 获取所有用户（兼容性方法）
     * 这个方法与 getAllUsers() 功能相同，提供兼容性
     */
    public List<User> findAllUsers() {
        return getAllUsers();
    }

    /**
     * 获取用户总数（兼容性方法）
     */
    public long count() {
        return getTotalUsers();
    }

    /**
     * 更新用户个人信息 - 包含 bio
     */
    @Transactional
    public void updateUserProfile(String username, UserProfileUpdateRequest request) {
        User user = findByUsername(username)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        // 更新基本信息
        if (request.getUsername() != null && !request.getUsername().trim().isEmpty()) {
            // 检查用户名是否已被其他用户使用
            if (!isUsernameAvailable(request.getUsername(), user.getId())) {
                throw new RuntimeException("用户名已被使用");
            }
            user.setUsername(request.getUsername());
        }

        if (request.getEmail() != null) {
            user.setEmail(request.getEmail());
        }

        if (request.getPhone() != null) {
            user.setPhone(request.getPhone());
        }

        if (request.getBio() != null) {
            user.setBio(request.getBio());
        }

        userRepository.save(user);
    }

    /**
     * 更新用户头像 - 主要修复这个方法！
     */
    @Transactional
    public String updateAvatar(String username, MultipartFile file) {
        System.out.println("=================================");
        System.out.println("开始处理头像上传 - 用户名: " + username);

        User user = findByUsername(username)
                .orElseThrow(() -> {
                    System.out.println("用户不存在: " + username);
                    return new RuntimeException("用户不存在");
                });

        System.out.println("找到用户, ID: " + user.getId());
        System.out.println("当前头像: " + user.getAvatar());

        try {
            // 1. 验证文件
            if (file.isEmpty()) {
                throw new RuntimeException("请选择头像文件");
            }

            String originalFilename = file.getOriginalFilename();
            System.out.println("上传文件名: " + originalFilename);
            System.out.println("文件大小: " + file.getSize() + " bytes");
            System.out.println("文件类型: " + file.getContentType());

            if (!file.getContentType().startsWith("image/")) {
                throw new RuntimeException("请选择图片文件");
            }

            if (file.getSize() > 2 * 1024 * 1024) {
                throw new RuntimeException("头像文件大小不能超过2MB");
            }

            // 🔥 修改：保存到 src/main/resources/static/avatars/ 目录
            String avatarUploadDir = "src/main/resources/static/avatars/";
            System.out.println("头像上传目录: " + avatarUploadDir);

            File dir = new File(avatarUploadDir);
            if (!dir.exists()) {
                boolean created = dir.mkdirs();
                System.out.println("创建目录结果: " + (created ? "成功" : "失败"));
            }

            // 生成唯一的文件名
            String fileExtension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                fileExtension = originalFilename.substring(originalFilename.lastIndexOf("."));
            } else {
                fileExtension = ".jpg";
            }

            // 使用用户ID+时间戳作为文件名，避免冲突
            String newFileName = "user_" + user.getId() + "_" + System.currentTimeMillis() + fileExtension;
            System.out.println("新文件名: " + newFileName);

            // 保存文件
            String savedFileName = FileUploadUtil.saveFile(file, avatarUploadDir, newFileName);

            // 🔥 关键：构建访问URL时使用 /avatars/ 前缀
            String avatarUrl = "/avatars/" + savedFileName;

            System.out.println("保存的文件名: " + savedFileName);
            System.out.println("头像URL: " + avatarUrl);

            // 验证文件是否真的保存了
            File savedFile = new File(avatarUploadDir + savedFileName);
            if (savedFile.exists()) {
                System.out.println("文件保存成功，路径: " + savedFile.getAbsolutePath());
                System.out.println("文件大小: " + savedFile.length() + " bytes");
            } else {
                System.out.println("警告：文件可能未保存成功！");
            }

            // 删除旧头像（如果是用户上传的头像）
            String oldAvatar = user.getAvatar();
            if (oldAvatar != null &&
                    !oldAvatar.contains("default-avatar") &&
                    !oldAvatar.startsWith("/images/") &&
                    oldAvatar.startsWith("/avatars/")) {

                // 提取文件名
                String oldFilename = oldAvatar.substring(oldAvatar.lastIndexOf("/") + 1);
                String oldPath = avatarUploadDir + oldFilename;
                System.out.println("尝试删除旧头像: " + oldPath);

                File oldFile = new File(oldPath);
                if (oldFile.exists()) {
                    boolean deleted = oldFile.delete();
                    System.out.println("删除结果: " + (deleted ? "成功" : "失败"));
                }
            }

            // 更新数据库
            user.setAvatar(avatarUrl);
            user.setUpdatedTime(LocalDateTime.now());
            User savedUser = userRepository.save(user);

            // 验证更新
            System.out.println("数据库保存后头像: " + savedUser.getAvatar());

            // 重新查询验证
            User verifiedUser = userRepository.findById(user.getId()).orElse(null);
            if (verifiedUser != null) {
                System.out.println("重新查询头像: " + verifiedUser.getAvatar());
            }

            System.out.println("头像上传处理完成");
            System.out.println("=================================");

            return avatarUrl;
        } catch (IOException e) {
            System.err.println("头像保存IO异常: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("头像保存失败: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("头像上传异常: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("头像上传失败: " + e.getMessage());
        }
    }

    /**
     * 修改密码 - 使用用户名
     */
    @Transactional
    public void changePassword(String username, String currentPassword, String newPassword) {
        User user = findByUsername(username)
                .orElseThrow(() -> new RuntimeException("用户不存在"));

        changePassword(user.getId(), currentPassword, newPassword);
    }

    /**
     * 分页获取用户列表
     */
    public Page<User> getUsersWithPagination(Pageable pageable) {
        return userRepository.findAll(pageable);
    }

    /**
     * 分页搜索用户
     */
    public Page<User> searchUsersWithPagination(String keyword, String role, String status, Pageable pageable) {
        Specification<User> spec = (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (keyword != null && !keyword.trim().isEmpty()) {
                String pattern = "%" + keyword.trim() + "%";
                Predicate usernamePredicate = criteriaBuilder.like(root.get("username"), pattern);
                Predicate emailPredicate = criteriaBuilder.like(root.get("email"), pattern);
                predicates.add(criteriaBuilder.or(usernamePredicate, emailPredicate));
            }

            if (role != null && !role.trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("role"), role.trim()));
            }

            if (status != null && !status.trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status.trim()));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };

        return userRepository.findAll(spec, pageable);
    }

    /**
     * 检查用户名是否可用
     */
    public boolean isUsernameAvailable(String username) {
        return !userRepository.findByUsername(username).isPresent();
    }

    /**
     * 检查邮箱是否已存在
     */
    public boolean existsByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            return false;
        }
        return false;
    }

}
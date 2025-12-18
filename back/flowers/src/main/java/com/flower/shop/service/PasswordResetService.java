package com.flower.shop.service;

import com.flower.shop.entity.User;
import com.flower.shop.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class PasswordResetService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    /**
     * 查找用户用于重置密码
     */
    public Map<String, Object> findUserForReset(String usernameOrEmail) {
        Map<String, Object> result = new HashMap<>();

        Optional<User> userOpt = userRepository.findByUsername(usernameOrEmail);
        if (!userOpt.isPresent()) {
            userOpt = userRepository.findByEmail(usernameOrEmail);
        }

        if (!userOpt.isPresent()) {
            result.put("found", false);
            return result;
        }

        User user = userOpt.get();
        result.put("found", true);
        result.put("userId", user.getId());
        result.put("username", user.getUsername());
        result.put("currentPassword", user.getPassword());

        return result;
    }

    /**
     * 直接重置密码
     */
    @Transactional
    public boolean directResetPassword(String usernameOrEmail, String newPassword) {
        Optional<User> userOpt = userRepository.findByUsername(usernameOrEmail);
        if (!userOpt.isPresent()) {
            userOpt = userRepository.findByEmail(usernameOrEmail);
        }

        if (!userOpt.isPresent()) {
            return false; // 用户不存在
        }

        User user = userOpt.get();

        try {
            userService.changePassword(user.getId(), user.getPassword(), newPassword);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 检查账户是否存在
     */
    public boolean accountExists(String usernameOrEmail) {
        return userRepository.findByUsername(usernameOrEmail).isPresent() ||
                userRepository.findByEmail(usernameOrEmail).isPresent();
    }
}
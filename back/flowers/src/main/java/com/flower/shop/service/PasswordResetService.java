package com.flower.shop.service;

import com.flower.shop.entity.EmailVerificationCode;
import com.flower.shop.entity.User;
import com.flower.shop.repository.EmailVerificationCodeRepository;
import com.flower.shop.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class PasswordResetService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailVerificationCodeRepository emailCodeRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;

    /**
     * 第一步：验证账号并发送验证码
     */
    @Transactional
    public Map<String, Object> verifyAccountAndSendCode(String usernameOrEmail, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        System.out.println("=== 验证账号调试 ===");
        System.out.println("输入: " + usernameOrEmail);

        // 查找用户
        Optional<User> userOpt = userRepository.findByUsername(usernameOrEmail);
        if (!userOpt.isPresent()) {
            userOpt = userRepository.findByEmail(usernameOrEmail);
        }

        if (!userOpt.isPresent()) {
            // 为了安全，即使不存在也返回成功
            result.put("success", true);
            result.put("message", "如果账号存在，验证码将发送到您的邮箱");
            result.put("hasUser", false);
            result.put("nextStep", 1); // 保持在第一步
            return result;
        }

        User user = userOpt.get();
        System.out.println("找到用户: " + user.getUsername() + ", 邮箱: " + user.getEmail());

        // 检查是否有邮箱
        if (user.getEmail() == null || user.getEmail().trim().isEmpty()) {
            result.put("success", false);
            result.put("message", "该账号未绑定邮箱，请联系管理员");
            result.put("hasUser", true);
            result.put("nextStep", 1);
            return result;
        }

        String userEmail = user.getEmail();

        // 清除该邮箱所有现有验证码
        emailCodeRepository.invalidateAllCodes(userEmail, "reset_password");

        // 创建新验证码
        EmailVerificationCode code = new EmailVerificationCode(userEmail, "reset_password");
        emailCodeRepository.save(code);

        // 发送验证码到邮箱
        boolean emailSent = sendVerificationEmail(userEmail, code.getCode(), user.getUsername());

        if (emailSent) {
            // 存储用户信息到session
            session.setAttribute("resetUserId", user.getId());
            session.setAttribute("resetUsername", user.getUsername());
            session.setAttribute("resetEmail", userEmail);
            session.setAttribute("resetCode", code.getCode()); // 存储用于验证
            session.setAttribute("resetStep", 2); // 进入第二步
            session.setAttribute("codeSentTime", LocalDateTime.now());

            result.put("success", true);
            result.put("message", "验证码已发送到您的邮箱：" + maskEmail(userEmail));
            result.put("emailMasked", maskEmail(userEmail));
            result.put("nextStep", 2); // 跳转到第二步
            result.put("username", user.getUsername());
        } else {
            // 邮件发送失败
            result.put("success", false);
            result.put("message", "邮件发送失败，请检查邮箱或联系管理员");
            result.put("nextStep", 1);
        }

        System.out.println("验证结果: " + result);
        return result;
    }

    /**
     * 第二步：验证邮箱验证码
     */
    @Transactional
    public Map<String, Object> verifyResetCode(String code, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        System.out.println("=== 验证验证码调试 ===");
        System.out.println("输入验证码: " + code);

        // 从session获取信息
        Long userId = (Long) session.getAttribute("resetUserId");
        String userEmail = (String) session.getAttribute("resetEmail");
        String storedCode = (String) session.getAttribute("resetCode");

        System.out.println("session用户ID: " + userId);
        System.out.println("session邮箱: " + userEmail);
        System.out.println("存储的验证码: " + storedCode);

        if (userId == null || userEmail == null || storedCode == null) {
            result.put("success", false);
            result.put("message", "会话已过期，请重新开始");
            result.put("nextStep", 1);
            return result;
        }

        // 验证验证码
        if (!storedCode.equals(code.trim())) {
            result.put("success", false);
            result.put("message", "验证码错误，请重新输入");
            result.put("nextStep", 2);
            return result;
        }

        // 标记验证码为已验证
        session.setAttribute("resetCodeVerified", true);
        session.setAttribute("resetStep", 3); // 进入第三步

        result.put("success", true);
        result.put("message", "验证成功！请设置新密码");
        result.put("nextStep", 3);
        result.put("username", session.getAttribute("resetUsername"));

        System.out.println("验证码验证成功");
        return result;
    }

    /**
     * 第三步：重置密码
     */
    @Transactional
    public Map<String, Object> resetPassword(String newPassword, String confirmPassword, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        System.out.println("=== 重置密码调试 ===");

        // 检查是否已验证
        Boolean codeVerified = (Boolean) session.getAttribute("resetCodeVerified");
        Long userId = (Long) session.getAttribute("resetUserId");

        if (codeVerified == null || !codeVerified || userId == null) {
            result.put("success", false);
            result.put("message", "请先完成身份验证");
            result.put("nextStep", 1);
            return result;
        }

        // 验证密码
        if (newPassword == null || newPassword.trim().length() < 6) {
            result.put("success", false);
            result.put("message", "密码长度不能少于6位");
            result.put("nextStep", 3);
            return result;
        }

        if (!newPassword.equals(confirmPassword)) {
            result.put("success", false);
            result.put("message", "两次输入的密码不一致");
            result.put("nextStep", 3);
            return result;
        }

        // 查找用户
        Optional<User> userOpt = userRepository.findById(userId);
        if (!userOpt.isPresent()) {
            result.put("success", false);
            result.put("message", "用户不存在");
            result.put("nextStep", 1);
            return result;
        }

        User user = userOpt.get();

        try {
            // 更新密码
            userService.changePassword(user.getId(), user.getPassword(), newPassword);

            // 清除session
            session.invalidate();

            result.put("success", true);
            result.put("message", "密码重置成功！");
            result.put("redirect", "/login?reset=success");

        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "重置失败：" + e.getMessage());
            result.put("nextStep", 3);
        }

        return result;
    }

    /**
     * 重新发送验证码
     */
    @Transactional
    public Map<String, Object> resendVerificationCode(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        String userEmail = (String) session.getAttribute("resetEmail");
        String username = (String) session.getAttribute("resetUsername");

        if (userEmail == null || username == null) {
            result.put("success", false);
            result.put("message", "会话已过期，请重新开始");
            return result;
        }

        // 创建新验证码
        emailCodeRepository.invalidateAllCodes(userEmail, "reset_password");
        EmailVerificationCode newCode = new EmailVerificationCode(userEmail, "reset_password");
        emailCodeRepository.save(newCode);

        // 发送新验证码
        boolean sent = sendVerificationEmail(userEmail, newCode.getCode(), username);

        if (sent) {
            // 更新session中的验证码
            session.setAttribute("resetCode", newCode.getCode());
            session.setAttribute("codeSentTime", LocalDateTime.now());

            result.put("success", true);
            result.put("message", "新的验证码已发送到您的邮箱");
        } else {
            result.put("success", false);
            result.put("message", "发送失败，请稍后重试");
        }

        return result;
    }

    /**
     * 发送验证邮件
     */
    private boolean sendVerificationEmail(String toEmail, String code, String username) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();

            message.setFrom(fromEmail);
            message.setTo(toEmail);
            message.setSubject("梦幻花坊 - 密码重置验证码");

            String emailContent = String.format(
                    "尊敬的 %s 用户：\n\n" +
                            "您正在申请重置密码，验证码为：\n\n" +
                            "    【%s】\n\n" +
                            "验证码15分钟内有效，请尽快使用。\n\n" +
                            "如非本人操作，请忽略此邮件。\n\n" +
                            "梦幻花坊团队\n" +
                            "%s",
                    username,
                    code,
                    LocalDateTime.now()
            );

            message.setText(emailContent);
            mailSender.send(message);

            System.out.println("邮件发送成功到: " + toEmail);
            System.out.println("验证码: " + code);

            return true;
        } catch (Exception e) {
            System.err.println("发送邮件失败：" + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 掩码邮箱
     */
    private String maskEmail(String email) {
        if (email == null || email.length() < 5) {
            return email;
        }

        int atIndex = email.indexOf('@');
        if (atIndex <= 3) {
            return email.charAt(0) + "***" + email.substring(atIndex);
        } else {
            return email.substring(0, 3) + "***" + email.substring(atIndex);
        }
    }
}
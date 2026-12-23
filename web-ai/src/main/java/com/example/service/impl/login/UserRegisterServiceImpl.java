package com.example.service.impl.login;

import com.example.mapper.UserMapper.UserRegisterMapper;
import com.example.pojo.User;
import com.example.service.API.loginAPI.EmailService;
import com.example.service.API.loginAPI.UserRegisterService;
import com.example.utils.EmailCodeUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 用户注册服务实现类
 */
@Service
public class UserRegisterServiceImpl implements UserRegisterService {

    private final UserRegisterMapper userRegisterMapper;
    
    private final EmailService emailService;
    
    private final EmailCodeUtils emailCodeUtils;
    
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Value("${redis.code-expiration:300}")
    private long codeExpiration; // 验证码过期时间（秒），默认 300 秒

    public UserRegisterServiceImpl(UserRegisterMapper userRegisterMapper, 
                                   EmailService emailService, 
                                   EmailCodeUtils emailCodeUtils) {
        this.userRegisterMapper = userRegisterMapper;
        this.emailService = emailService;
        this.emailCodeUtils = emailCodeUtils;
    }

    /**
     * 生成 6 位数字验证码
     */
    private String generateCode() {
        return emailCodeUtils.generateCode();
    }

    @Override
    public boolean sendEmailCode(String email) {
        try {
            // 生成验证码
            String code = generateCode();
            
            // 保存验证码到 Redis
            emailCodeUtils.saveCode(email, code, codeExpiration);

            // 发送邮件
            return emailService.sendVerificationCode(email, code);
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    @Override
    public boolean verifyEmailCode(String email, String code) {
        // 从 Redis 获取验证码
        String storedCode = emailCodeUtils.getCode(email);
        
        if (storedCode == null) {
            return false;
        }

        // 检查验证码是否匹配
        if (!code.equals(storedCode)) {
            return false;
        }

        // 验证成功后删除验证码
        emailCodeUtils.deleteCode(email);
        return true;
    }

    @Override
    public boolean checkUsernameExists(String username) {
        User user = userRegisterMapper.findByUsername(username);
        return user != null;
    }

    @Override
    public boolean register(User user) {
        try {
            // 检查用户名是否存在
            if (checkUsernameExists(user.getUsername())) {
                throw new RuntimeException("用户名已存在");
            }

            // 加密密码
            String encodedPassword = passwordEncoder.encode(user.getPassword());
            user.setPassword(encodedPassword);

            // 保存用户
            int result = userRegisterMapper.save(user);
            return result > 0;
        } catch (Exception e) {
            e.printStackTrace();
            throw e;
        }
    }

    @Override
    public User findByEmail(String email) {
        return userRegisterMapper.findByEmail(email);
    }

    @Override
    public boolean resetPassword(String email, String newPassword) {
        try {
            // 根据邮箱查找用户
            User user = findByEmail(email);
            if (user == null) {
                throw new RuntimeException("该邮箱未注册");
            }
            
            // 加密新密码
            String encodedPassword = passwordEncoder.encode(newPassword);
            
            // 更新密码
            int result = userRegisterMapper.updatePassword(user.getId(), encodedPassword);
            return result > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}

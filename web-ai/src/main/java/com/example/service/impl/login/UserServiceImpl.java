package com.example.service.impl.login;

import com.example.mapper.UserMapper.UserMapper;
import com.example.pojo.Loginlnof;
import com.example.pojo.User;
import com.example.service.API.loginAPI.UserService;
import com.example.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户服务实现类
 */
@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private JwtUtils jwtUtils;
    
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /**
     * 用户登录
     * @param loginlnof 用户信息
     * @return 登录成功的用户对象，失败返回 null
     */
    @Override
    public Loginlnof login(User loginlnof) {
        // 根据用户名查询用户
        User existingUser = userMapper.findByUsername(loginlnof.getUsername());
        
        // 验证用户是否存在且密码匹配
        if (existingUser != null && passwordEncoder.matches(loginlnof.getPassword(), existingUser.getPassword())) {
            // 生成 JWT 令牌
            Map<String, Object> claims = new HashMap<>();
            claims.put("username", existingUser.getUsername());
            claims.put("userId", existingUser.getId());
            claims.put("userRole", existingUser.getRole());
            String jwt = jwtUtils.generateToken(claims);
            // 密码哈希绝不返回给前端；登录凭证只有 JWT。
            return new Loginlnof(existingUser.getId(), existingUser.getUsername(), null, existingUser.getEmail(), existingUser.getRole(), true, jwt);
        }

        return null;
    }

    /**
     * 重置密码
     * @param email 邮箱地址
     * @param newPassword 新密码
     * @return 是否成功
     */
    @Override
    public boolean resetPassword(String email, String newPassword) {
        try {
            // 根据邮箱查找用户
            User user = userMapper.findByEmail(email);
            if (user == null) {
                throw new RuntimeException("该邮箱未注册");
            }
            
            // 加密新密码
            String encodedPassword = passwordEncoder.encode(newPassword);
            
            // 更新密码
            int result = userMapper.updatePassword(user.getId(), encodedPassword);
            return result > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 获取所有用户列表
     * @return 用户列表
     */
    @Override
    public List<User> getAllUsers() {
        try {
            List<User> users = userMapper.findAll();
            if (users != null) {
                // 用户列表只用于管理展示，清空内存对象中的密码哈希后再序列化。
                users.forEach(user -> user.setPassword(null));
            }
            return users;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * 删除用户
     * @param id 用户 ID
     * @return 是否成功
     */
    @Override
    public boolean deleteUser(Integer id) {
        try {
            int result = userMapper.deleteById(id);
            return result > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 更新用户角色
     * @param id 用户 ID
     * @param role 新角色
     * @return 是否成功
     */
    @Override
    public boolean updateUserRole(Integer id, String role) {
        try {
            int result = userMapper.updateRole(id, role);
            return result > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}


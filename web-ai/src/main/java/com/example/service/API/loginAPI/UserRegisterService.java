package com.example.service.API.loginAPI;

import com.example.pojo.User;

/**
 * 用户注册服务接口
 */
public interface UserRegisterService {

    /**
     * 发送邮箱验证码
     * @param email 邮箱地址
     * @return 是否发送成功
     */
    boolean sendEmailCode(String email);

    /**
     * 验证邮箱验证码
     * @param email 邮箱地址
     * @param code 验证码
     * @return 是否验证通过
     */
    boolean verifyEmailCode(String email, String code);

    /**
     * 检查用户名是否存在
     * @param username 用户名
     * @return 存在返回 true，不存在返回 false
     */
    boolean checkUsernameExists(String username);

    /**
     * 用户注册
     * @param user 用户信息
     * @return 注册结果
     */
    boolean register(User user);

    /**
     * 根据邮箱查找用户
     * @param email 邮箱地址
     * @return 用户信息，不存在返回 null
     */
    User findByEmail(String email);

    /**
     * 重置密码
     * @param email 邮箱地址
     * @param newPassword 新密码
     * @return 是否成功
     */
    boolean resetPassword(String email, String newPassword);
}

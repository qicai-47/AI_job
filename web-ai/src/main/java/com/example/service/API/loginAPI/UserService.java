package com.example.service.API.loginAPI;

import com.example.pojo.Loginlnof;
import com.example.pojo.User;

import java.util.List;

/**
 * 用户服务接口
 */
public interface UserService {


    /**
     * 用户登录
     * @param loginlnof 用户信息，包含用户名和密码
     * @return 登录成功的用户对象，失败返回 null
     */


    Loginlnof login(User loginlnof);

    /**
     * 重置密码
     * @param email 邮箱地址
     * @param newPassword 新密码
     * @return 是否成功
     */
    boolean resetPassword(String email, String newPassword);

    /**
     * 获取所有用户列表
     * @return 用户列表
     */
    List<User> getAllUsers();

    /**
     * 删除用户
     * @param id 用户 ID
     * @return 是否成功
     */
    boolean deleteUser(Integer id);

    /**
     * 更新用户角色
     * @param id 用户 ID
     * @param role 新角色
     * @return 是否成功
     */
    boolean updateUserRole(Integer id, String role);
}

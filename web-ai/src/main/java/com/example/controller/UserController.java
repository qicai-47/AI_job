package com.example.controller;

import com.example.pojo.Loginlnof;
import com.example.pojo.Result;
import com.example.pojo.User;
import com.example.service.API.loginAPI.UserService;
import com.example.service.API.loginAPI.UserRegisterService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户控制器
 */
@RestController
@RequestMapping("/login")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRegisterService userRegisterService;
    /**
     * 登录
     * @param loginlnof
     * @return 登录结果
     */
    @RequestMapping("/login")
    public Result login(@RequestBody User loginlnof) {
        try {
            Loginlnof loginUser = userService.login(loginlnof);
            if (loginUser != null) {
                return Result.success(loginUser);
            } else {
                return Result.error("用户名或密码错误");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "登录失败：" + e.getMessage());
        }
    }

    /**
     * 发送邮箱验证码
     * @param email 邮箱地址
     * @return 发送结果
     */
    @GetMapping("/sendCode")
    public Result sendCode(@RequestParam String email) {
        try {
            boolean success = userRegisterService.sendEmailCode(email);
            if (success) {
                return Result.success("验证码已发送");
            } else {
                return Result.error("验证码发送失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "验证码发送失败：" + e.getMessage());
        }
    }

    /**
     * 检查用户名是否存在
     * @param username 用户名
     * @return 检查结果
     */
    @GetMapping("/checkUsername")
    public Result checkUsername(@RequestParam String username) {
        try {
            boolean exists = userRegisterService.checkUsernameExists(username);
            return Result.success(!exists); // true 表示可用，false 表示已存在
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "检查用户名失败：" + e.getMessage());
        }
    }

    /**
     * 用户注册
     * @param user 用户信息
     * @return 注册结果
     */
    @PostMapping("/register")
    public Result register(@RequestBody User user) {
        try {
            // 验证必填字段
            if (user.getUsername() == null || user.getUsername().trim().isEmpty()) {
                return Result.error("用户名不能为空");
            }
            if (user.getPassword() == null || user.getPassword().trim().isEmpty()) {
                return Result.error("密码不能为空");
            }
            if (user.getEmail() == null || user.getEmail().trim().isEmpty()) {
                return Result.error("邮箱不能为空");
            }
            if (user.getCode() == null || user.getCode().trim().isEmpty()) {
                return Result.error("请输入验证码");
            }

            // 验证邮箱验证码
            if (!userRegisterService.verifyEmailCode(user.getEmail(), user.getCode())) {
                return Result.error("验证码错误或已过期");
            }

            // 注册
            boolean success = userRegisterService.register(user);
            if (success) {
                return Result.success("注册成功");
            } else {
                return Result.error("注册失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "注册失败：" + e.getMessage());
        }
    }

    /**
     * 验证邮箱验证码（用于忘记密码）
     * @param user 包含邮箱和验证码的对象
     * @return 验证结果
     */
    @PostMapping("/verifyEmail")
    public Result verifyEmail(@RequestBody User user) {
        try {
            if (user.getEmail() == null || user.getEmail().trim().isEmpty()) {
                return Result.error("邮箱不能为空");
            }
            if (user.getCode() == null || user.getCode().trim().isEmpty()) {
                return Result.error("请输入验证码");
            }

            boolean success = userRegisterService.verifyEmailCode(user.getEmail(), user.getCode());
            if (success) {
                return Result.success("验证通过");
            } else {
                return Result.error("验证码错误或已过期");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "验证失败：" + e.getMessage());
        }
    }

    /**
     * 重置密码
     * @param user 包含邮箱和新密码的对象
     * @return 重置结果
     */
    @PostMapping("/resetPassword")
    public Result resetPassword(@RequestBody User user) {
        try {
            if (user.getEmail() == null || user.getEmail().trim().isEmpty()) {
                return Result.error("邮箱不能为空");
            }
            if (user.getPassword() == null || user.getPassword().trim().isEmpty()) {
                return Result.error("请输入新密码");
            }
            if (user.getPassword().length() < 6 || user.getPassword().length() > 20) {
                return Result.error("密码长度为 6-20 位");
            }

            boolean success = userService.resetPassword(user.getEmail(), user.getPassword());
            if (success) {
                return Result.success("密码重置成功");
            } else {
                return Result.error("密码重置失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "重置失败：" + e.getMessage());
        }
    }

    /**
     * 获取所有用户列表（管理员功能）
     * @return 用户列表
     */
    @GetMapping("/list")
    public Result getAllUsers() {
        try {
            List<User> users = userService.getAllUsers();
            if (users != null) {
                return Result.success(users);
            }
            return Result.error("获取用户列表失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "获取用户列表失败：" + e.getMessage());
        }
    }

    /**
     * 删除用户（管理员功能）
     * @param id 用户 ID
     * @return 删除结果
     */
    @DeleteMapping("/delete/{id}")
    public Result deleteUser(@PathVariable Integer id) {
        try {
            boolean success = userService.deleteUser(id);
            if (success) {
                return Result.success("用户删除成功");
            }
            return Result.error("用户删除失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "删除失败：" + e.getMessage());
        }
    }

    /**
     * 更新用户角色（管理员功能）
     * @param user 包含 ID 和角色的对象
     * @return 更新结果
     */
    @PutMapping("/updateRole")
    public Result updateUserRole(@RequestBody User user) {
        try {
            if (user.getId() == null) {
                return Result.error("用户 ID 不能为空");
            }
            if (user.getRole() == null || user.getRole().trim().isEmpty()) {
                return Result.error("角色不能为空");
            }
            if (!"USER".equals(user.getRole()) && !"ADMIN".equals(user.getRole())) {
                return Result.error("角色必须是 USER 或 ADMIN");
            }

            boolean success = userService.updateUserRole(user.getId(), user.getRole());
            if (success) {
                return Result.success("用户角色更新成功");
            }
            return Result.error("用户角色更新失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "更新失败：" + e.getMessage());
        }
    }
}


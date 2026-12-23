package com.example.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class User {
    private Integer id;
    private String username;
    private String password;
    private String email;
    private String code; // 邮箱验证码
    private String role; // 用户权限等级：USER-普通用户，ADMIN-管理员，HANDLER-处理员
}

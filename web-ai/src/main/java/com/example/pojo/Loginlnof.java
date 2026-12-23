package com.example.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录信息封装类
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Loginlnof {
    /** 用户 ID*/
    private Integer id;
    /** 用户名*/
    private String username;
    /** 用户密码*/
    private String password;
    /** 用户邮箱*/
    private String email;
    /** 用户角色*/
    private String role;
    /** 登录状态*/
    private Boolean loginStatus;
    /** 登录令牌*/
    private String token;
}

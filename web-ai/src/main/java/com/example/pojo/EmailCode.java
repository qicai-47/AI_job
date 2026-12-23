package com.example.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 邮箱验证码实体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EmailCode {
    private Integer id;
    private String email;
    private String code;
    private Long createTime;
}

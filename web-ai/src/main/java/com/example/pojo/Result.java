package com.example.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一响应结果类
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result {
    /**响应状态码*/
    private Integer code;
    /**响应消息*/
    private String message;
    /**响应数据*/
    private Object data;

    /**
     * 成功响应
     * @param data 返回数据
     * @return 结果对象
     */
    public static Result success(Object data) {
        return new Result(200, "操作成功", data);
    }

    /**
     * 成功响应（带自定义消息）
     * @param data 返回数据
     * @param message 成功消息
     * @return 结果对象
     */
    public static Result success(Object data, String message) {
        return new Result(200, message, data);
    }

    /**
     * 成功响应（无数据）
     * @return 结果对象
     */
    public static Result success() {
        return new Result(200, "操作成功", null);
    }

    /**
     * 错误响应
     * @param message 错误信息
     * @return 结果对象
     */
    public static Result error(String message) {
        return new Result(500, message, null);
    }

    /**
     * 自定义错误响应
     * @param code 错误码
     * @param message 错误信息
     * @return 结果对象
     */
    public static Result error(Integer code, String message) {
        return new Result(code, message, null);
    }
}

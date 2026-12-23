package com.example.utils;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * 邮箱验证码工具类
 */
@Component
public class EmailCodeUtils {

    private final RedisTemplate<String, String> redisTemplate;

    public EmailCodeUtils(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 生成 6 位数字验证码
     * @return 验证码
     */
    public String generateCode() {
        Random random = new Random();
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            code.append(random.nextInt(10));
        }
        return code.toString();
    }

    /**
     * 保存验证码到 Redis
     * @param email 邮箱地址
     * @param code 验证码
     * @param expiration 过期时间（秒）
     */
    public void saveCode(String email, String code, long expiration) {
        redisTemplate.opsForValue().set("email:code:" + email, code, expiration, TimeUnit.SECONDS);
    }

    /**
     * 从 Redis 获取验证码
     * @param email 邮箱地址
     * @return 验证码，不存在返回 null
     */
    public String getCode(String email) {
        return redisTemplate.opsForValue().get("email:code:" + email);
    }

    /**
     * 删除验证码
     * @param email 邮箱地址
     */
    public void deleteCode(String email) {
        redisTemplate.delete("email:code:" + email);
    }

    /**
     * 检查验证码是否存在
     * @param email 邮箱地址
     * @return 存在返回 true
     */
    public boolean hasCode(String email) {
        return Boolean.TRUE.equals(redisTemplate.hasKey("email:code:" + email));
    }
}

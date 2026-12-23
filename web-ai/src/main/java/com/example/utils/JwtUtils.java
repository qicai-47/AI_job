package com.example.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 令牌操作工具类
 */
@Component
public class JwtUtils {

    /** JWT 密钥，从配置文件读取 */
    @Value("${jwt.secret}")
    private String secret;

    /** JWT 令牌过期时间（毫秒），从配置文件读取 */
    @Value("${jwt.expiration}")
    private Long expiration;

    /**
     * 获取密钥对象
     * @return SecretKey 密钥
     */
    private SecretKey getSigningKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * 生成 JWT 令牌
     * @param claims JWT 声明信息，包含用户自定义数据
     * @return JWT 令牌字符串，包含声明信息、签发时间和过期时间
     */
    public String generateToken(Map<String,Object> claims) {
        
        // 计算令牌过期时间
        Date now = new Date();
        Date expirationDate = new Date(now.getTime() + expiration);
        
        return Jwts.builder()
                .claims(claims)
                .issuedAt(now)
                .expiration(expirationDate)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * 校验 JWT 令牌
     * @param token JWT 令牌
     * @return true-校验成功，false-校验失败
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    
    /**
     * 从 Token 中获取用户 ID
     * @param token Token
     * @return 用户 ID
     */
    public Integer getUserIdFromToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return claims.get("userId", Integer.class);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从 Token 中获取用户角色
     * @param token Token
     * @return 用户角色（ADMIN/HANDLER/USER）
     */
    public String getUserRoleFromToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            // 兼容 userRole 和 role 两种字段名
            String role = claims.get("userRole", String.class);
            if (role == null) {
                role = claims.get("role", String.class);
            }
            return role;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 判断令牌是否过期
     * @param token JWT 令牌
     * @return true-已过期，false-未过期
     */
    public boolean isTokenExpired(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return claims.getExpiration().before(new Date());
        } catch (Exception e) {
            return true;
        }
    }
}

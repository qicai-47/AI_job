package com.example.utils;

import org.springframework.web.multipart.MultipartFile;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * MD5 工具类
 * 用于计算文件的 MD5 值，防止重复上传
 */
public class MD5Utils {

    /**
     * 计算文件的 MD5 值
     * @param file 上传的文件
     * @return 文件的 MD5 值（32 位十六进制字符串）
     */
    public static String getFileMD5(MultipartFile file) {
        try {
            // 获取文件字节数组
            byte[] bytes = file.getBytes();
            
            // 创建 MD5 消息摘要实例
            MessageDigest md = MessageDigest.getInstance("MD5");
            
            // 计算 MD5 值
            byte[] digest = md.digest(bytes);
            
            // 转换为十六进制字符串
            return bytesToHex(digest);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * 计算字节数组的 MD5 值
     * @param bytes 字节数组
     * @return MD5 值
     */
    public static String getBytesMD5(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(bytes);
            return bytesToHex(digest);
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * 计算字符串的 MD5 值
     * @param str 字符串
     * @return MD5 值
     */
    public static String getStringMD5(String str) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(str.getBytes());
            return bytesToHex(digest);
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * 将字节数组转换为十六进制字符串
     * @param bytes 字节数组
     * @return 十六进制字符串
     */
    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            // 将每个字节转换为两位十六进制数
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                sb.append('0'); // 不足两位补零
            }
            sb.append(hex);
        }
        return sb.toString().toUpperCase(); // 转为大写
    }
}

package com.example.utils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 将客户端传入的相对文件路径解析到受控上传目录，阻止 ../、绝对路径、盘符等目录穿越。
 */
public final class UploadStorage {

    private UploadStorage() {
    }

    public static Path resolveUploadFile(String baseDirectory, String filePath) throws IOException {
        if (filePath == null || filePath.trim().isEmpty() || filePath.indexOf('\0') >= 0) {
            throw new SecurityException("非法文件路径");
        }
        Path base = Paths.get(baseDirectory).toAbsolutePath().normalize();
        Path uploadRoot = base.resolve("data").resolve("uploads").normalize();
        String relative = filePath.trim().replace('\\', '/').replaceFirst("^/+", "");
        Path candidate = base.resolve(relative).normalize();
        if (!candidate.startsWith(uploadRoot)) {
            throw new SecurityException("文件路径越出上传目录");
        }
        if (Files.exists(candidate)) {
            Path realFile = candidate.toRealPath();
            Path realRoot = uploadRoot.toRealPath();
            if (!realFile.startsWith(realRoot)) {
                throw new SecurityException("文件真实路径越出上传目录");
            }
            return realFile;
        }
        return candidate;
    }

    /**
     * 将分片键映射为固定长度的安全目录名（只含十六进制字符），避免 fileKey 中的 ../ 污染目录。
     */
    public static String safeFileKey(String rawKey) {
        if (rawKey == null || rawKey.trim().isEmpty()) {
            throw new SecurityException("非法上传标识");
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawKey.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder("u_");
            for (int i = 0; i < 16; i++) {
                hex.append(String.format("%02x", digest[i]));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /**
     * 仅保留原始文件名的最后一段，去掉路径分隔符、控制字符和前导点，避免合并时写出上传目录。
     */
    public static String sanitizeFileName(String rawName) {
        if (rawName == null) {
            throw new SecurityException("非法文件名");
        }
        String name = rawName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "").trim();
        while (name.startsWith(".")) {
            name = name.substring(1);
        }
        if (name.isEmpty() || name.length() > 180) {
            throw new SecurityException("非法文件名");
        }
        return name;
    }
}

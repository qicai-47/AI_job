package com.example.controller;

import com.example.pojo.Result;
import com.example.utils.MD5Utils;
import com.example.utils.UploadStorage;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 文件上传控制器（支持分片上传）
 */
@RestController
@RequestMapping("/upload")
public class FileUploadController {

    // 用于存储已上传文件的 MD5 值，防止重复上传
    // key: MD5 值，value: 文件路径
    private static final Map<String, String> uploadedFileMD5Cache = new ConcurrentHashMap<>();
    
    // 用于存储分片上传的临时信息
    // key: fileKey (uniqueId + filename), value: ChunkInfo
    private static final Map<String, ChunkInfo> chunkUploadCache = new ConcurrentHashMap<>();
    
    // 分片上传临时目录
    private static final String chunkTempDir = System.getProperty("user.dir") + "/data/uploads/temp/";

    /**
     * 检查文件是否已上传（秒传功能）
     * @param fileMD5 文件 MD5 值
     * @return 结果
     */
    @GetMapping("/check")
    public Result checkFileExists(@RequestParam("fileMD5") String fileMD5) {
        try {
            String existingFilePath = uploadedFileMD5Cache.get(fileMD5);
            if (existingFilePath != null) {
                Map<String, Object> data = new HashMap<>();
                data.put("exists", true);
                data.put("filePath", existingFilePath);
                return Result.success(data);
            } else {
                Map<String, Object> data = new HashMap<>();
                data.put("exists", false);
                return Result.success(data);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("检查文件失败：" + e.getMessage());
        }
    }
    
    /**
     * 分片上传文件
     * @param file 分片文件
     * @param fileKey 文件唯一标识（uniqueId + filename）
     * @param chunkIndex 当前分片索引（从 0 开始）
     * @param totalChunks 总分片数
     * @param fileMD5 文件 MD5 值
     * @param fileName 文件名
     * @param fileSize 文件大小
     * @return 结果
     */
    @PostMapping("/chunk")
    public Result uploadChunk(
            @RequestParam("file") MultipartFile file,
            @RequestParam("fileKey") String fileKey,
            @RequestParam("chunkIndex") int chunkIndex,
            @RequestParam("totalChunks") int totalChunks,
            @RequestParam("fileMD5") String fileMD5,
            @RequestParam("fileName") String fileName,
            @RequestParam(value = "fileSize", required = false) Long fileSize) {
        try {
            String safeKey = UploadStorage.safeFileKey(fileKey);
            String safeName = UploadStorage.sanitizeFileName(fileName);
            // 检查文件是否为空
            if (file.isEmpty()) {
                return Result.error("分片不能为空");
            }
            
            // 检查是否已上传过该文件（秒传）
            String existingFilePath = uploadedFileMD5Cache.get(fileMD5);
            if (existingFilePath != null) {
                Map<String, Object> data = new HashMap<>();
                data.put("fileName", safeName);
                data.put("filePath", existingFilePath);
                data.put("isDuplicate", true);
                return Result.success(data);
            }
            
            // 获取或创建分片上传信息
            ChunkInfo chunkInfo = chunkUploadCache.computeIfAbsent(safeKey, k -> new ChunkInfo(safeKey, safeName, fileSize, fileMD5, totalChunks));
            
            // 保存分片
            String chunkDir = chunkTempDir + safeKey + "/";
            File chunkDirFile = new File(chunkDir);
            if (!chunkDirFile.exists()) {
                chunkDirFile.mkdirs();
            }
            
            File chunkFile = new File(chunkDir, "chunk_" + chunkIndex);
            file.transferTo(chunkFile);
            
            // 标记该分片已上传
            chunkInfo.markChunkUploaded(chunkIndex);
            
            // 检查是否所有分片都已上传完成
            if (chunkInfo.allChunksUploaded()) {
                // 合并分片
                String mergeResult = mergeChunks(chunkInfo);
                if (mergeResult != null) {
                    // 合并成功，清理临时文件
                    deleteDirectory(chunkDirFile);
                    
                    // 缓存文件 MD5
                    uploadedFileMD5Cache.put(fileMD5, mergeResult);
                    
                    // 从缓存中移除
                    chunkUploadCache.remove(safeKey);
                    
                    Map<String, Object> data = new HashMap<>();
                    data.put("fileName", safeName);
                    data.put("filePath", mergeResult);
                    data.put("fileSize", fileSize);
                    data.put("isDuplicate", false);
                    
                    return Result.success(data);
                } else {
                    return Result.error("分片合并失败");
                }
            } else {
                // 返回当前进度
                Map<String, Object> data = new HashMap<>();
                data.put("uploadedChunks", chunkInfo.getUploadedChunksCount());
                data.put("totalChunks", totalChunks);
                data.put("progress", (int)((chunkInfo.getUploadedChunksCount() * 100.0) / totalChunks));
                
                return Result.success(data);
            }
        } catch (IOException e) {
            e.printStackTrace();
            return Result.error("分片上传失败：" + e.getMessage());
        } catch (SecurityException e) {
            return Result.error(400, "非法的上传文件名或标识");
        }
    }
    
    /**
     * 合并分片文件
     */
    private String mergeChunks(ChunkInfo chunkInfo) throws IOException {
        // 生成最终文件名
        String newFileName = UUID.randomUUID().toString() + "_" + UploadStorage.sanitizeFileName(chunkInfo.getFileName());
        String uploadDir = System.getProperty("user.dir") + "/data/uploads/";
        File destFile = new File(uploadDir, newFileName);
        
        // 确保目录存在
        if (!destFile.getParentFile().exists()) {
            destFile.getParentFile().mkdirs();
        }
        
        // 合并分片
        try (RandomAccessFile raf = new RandomAccessFile(destFile, "rw")) {
            for (int i = 0; i < chunkInfo.getTotalChunks(); i++) {
                File chunkFile = new File(chunkTempDir + chunkInfo.getFileKey() + "/chunk_" + i);
                if (chunkFile.exists()) {
                    byte[] chunkBytes = java.nio.file.Files.readAllBytes(chunkFile.toPath());
                    raf.write(chunkBytes);
                } else {
                    throw new IOException("分片文件不存在：" + chunkFile.getName());
                }
            }
        }
        
        // 返回文件访问路径
        return "/data/uploads/" + newFileName;
    }
    
    /**
     * 删除目录及其下所有文件
     */
    private void deleteDirectory(File dir) {
        if (dir.isDirectory()) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File file : files) {
                    deleteDirectory(file);
                }
            }
            dir.delete();
        } else {
            dir.delete();
        }
    }
    
    /**
     * 内部类：分片上传信息
     */
    private static class ChunkInfo {
        private String fileKey;
        private String fileName;
        private Long fileSize;
        private String fileMD5;
        private int totalChunks;
        private boolean[] uploadedChunks;
        
        public ChunkInfo(String fileKey, String fileName, Long fileSize, String fileMD5, int totalChunks) {
            this.fileKey = fileKey;
            this.fileName = fileName;
            this.fileSize = fileSize;
            this.fileMD5 = fileMD5;
            this.totalChunks = totalChunks;
            this.uploadedChunks = new boolean[totalChunks];
        }
        
        public void markChunkUploaded(int chunkIndex) {
            if (chunkIndex >= 0 && chunkIndex < uploadedChunks.length) {
                uploadedChunks[chunkIndex] = true;
            }
        }
        
        public boolean allChunksUploaded() {
            for (boolean uploaded : uploadedChunks) {
                if (!uploaded) {
                    return false;
                }
            }
            return true;
        }
        
        public int getUploadedChunksCount() {
            int count = 0;
            for (boolean uploaded : uploadedChunks) {
                if (uploaded) {
                    count++;
                }
            }
            return count;
        }
        
        public String getFileKey() { return fileKey; }
        public String getFileName() { return fileName; }
        public Long getFileSize() { return fileSize; }
        public String getFileMD5() { return fileMD5; }
        public int getTotalChunks() { return totalChunks; }
    }
    
    /**
     * 删除已上传的文件
     * @param request 删除请求（包含 filePath）
     * @return 结果
     */
    @PostMapping("/delete")
    public Result deleteFile(@RequestBody Map<String, String> request) {
        try {
            String filePath = request.get("filePath");
            if (filePath == null || filePath.isEmpty()) {
                return Result.error("文件路径不能为空");
            }
            
            // 仅允许删除 <工作目录>/data/uploads 内的文件，阻止路径穿越删除任意文件。
            java.nio.file.Path safeFile = UploadStorage.resolveUploadFile(System.getProperty("user.dir"), filePath);
            File file = safeFile.toFile();
            
            if (file.exists() && file.isFile()) {
                // 删除文件
                if (file.delete()) {
                    // 从缓存中移除
                    uploadedFileMD5Cache.values().remove(filePath);
                    return Result.success("文件删除成功");
                } else {
                    return Result.error("文件删除失败");
                }
            } else {
                return Result.success("文件不存在，无需删除");
            }
        } catch (SecurityException e) {
            return Result.error(403, "非法的文件路径");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("文件删除异常：" + e.getMessage());
        }
    }
}

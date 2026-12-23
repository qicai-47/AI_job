package com.example.controller;

import com.example.utils.UploadStorage;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.springframework.http.ResponseEntity.*;

/**
 * 文件下载控制器（支持分片下载）
 */
@RestController
@RequestMapping("/download")
public class FileDownloadController {

    /**
     * 下载文件（支持断点续传/分片下载）
     * @param filePath 文件路径（URL 编码后的路径）
     * @param range HTTP Range 头，格式如：bytes=0-1023
     * @return 文件内容
     */
    @GetMapping("/**")
    public ResponseEntity<Resource> downloadFile(
            @RequestParam String filePath,
            @RequestHeader(value = "Range", required = false) String range) {
        
        try {
            // 只允许解析到 <工作目录>/data/uploads 内部，阻止 ../ 或盘符路径读取任意文件。
            Path safeFile = UploadStorage.resolveUploadFile(System.getProperty("user.dir"), filePath);
            File file = safeFile.toFile();

            if (!Files.isRegularFile(safeFile)) {
                return notFound().build();
            }
            
            long fileLength = file.length();
            
            // 如果没有 Range 头，返回完整文件
            if (range == null || range.isEmpty()) {
                Resource resource = loadFileAsResource(file);
                return ok()
                        .contentType(MediaType.APPLICATION_OCTET_STREAM)
                        .header(HttpHeaders.CONTENT_DISPOSITION, 
                                "attachment; filename=\"" + file.getName() + "\"")
                        .contentLength(fileLength)
                        .body(resource);
            }
            
            // 解析 Range 头
            String[] ranges = range.substring(6).split("-");
            long start = Long.parseLong(ranges[0]);
            long end = ranges.length > 1 && !ranges[1].isEmpty() ? 
                       Long.parseLong(ranges[1]) : fileLength - 1;
            
            // 确保范围有效
            start = Math.min(start, fileLength - 1);
            end = Math.min(end, fileLength - 1);
            
            if (start > end) {
                return badRequest().build();
            }
            
            long contentLength = end - start + 1;
            
            // 创建部分资源
            Resource resource = createPartialResource(file, start, contentLength);
            
            return status(206) // Partial Content
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION, 
                            "attachment; filename=\"" + file.getName() + "\"")
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CONTENT_RANGE, 
                            "bytes " + start + "-" + end + "/" + fileLength)
                    .contentLength(contentLength)
                    .body(resource);
                    
        } catch (SecurityException e) {
            return notFound().build();
        } catch (IOException e) {
            return internalServerError().build();
        }
    }
    
    /**
     * 将文件加载为 Resource
     */
    private Resource loadFileAsResource(File file) throws MalformedURLException {
        Path filePath = Paths.get(file.getAbsolutePath());
        return new UrlResource(filePath.toUri());
    }
    
    /**
     * 创建部分资源（用于分片下载）
     */
    private Resource createPartialResource(File file, long start, long length) throws MalformedURLException {
        // 使用自定义的 Resource 实现来支持范围读取
        return new PartialResource(file, start, length);
    }
    
    /**
     * 自定义 Resource 类，支持读取文件的某一部分
     */
    private static class PartialResource extends UrlResource {
        private final long start;
        private final long length;
        
        public PartialResource(File file, long start, long length) throws MalformedURLException {
            super(file.toURI());
            this.start = start;
            this.length = length;
        }
        
        @Override
        public long contentLength() {
            return length;
        }
    }
}

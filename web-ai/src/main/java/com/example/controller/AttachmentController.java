package com.example.controller;

import com.example.pojo.Result;
import com.example.pojo.Ticket;
import com.example.pojo.TicketAttachment;
import com.example.service.API.ticketAPI.TicketAttachmentService;
import com.example.service.API.ticketAPI.TicketService;
import com.example.utils.JwtUtils;
import com.example.utils.UploadStorage;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 工单附件关联控制器
 */
@RestController
@RequestMapping("/attachment")
public class AttachmentController {

    @Autowired
    private TicketAttachmentService ticketAttachmentService;

    @Autowired
    private TicketService ticketService;

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private HttpServletRequest request;

    private Integer currentUserId() {
        String token = request.getHeader("Authorization");
        return token == null ? null : jwtUtils.getUserIdFromToken(token);
    }

    private String currentRole() {
        String token = request.getHeader("Authorization");
        return token == null ? null : jwtUtils.getUserRoleFromToken(token);
    }

    private boolean isStaff(String role) {
        return "ADMIN".equals(role) || "HANDLER".equals(role) || "QC".equals(role);
    }

    private boolean canAccessTicket(Integer ticketId) {
        if (ticketId == null) return false;
        Ticket ticket = ticketService.getTicketById(ticketId);
        return ticket != null && (isStaff(currentRole())
                || (currentUserId() != null && currentUserId().equals(ticket.getUserId())));
    }

    /**
     * 批量添加附件关联
     * POST /api/attachment/batch/add
     */
    @PostMapping("/batch/add")
    public Result batchAddAttachments(@RequestBody List<Map<String, Object>> attachmentsData) {
        try {
            Integer callerId = currentUserId();
            if (callerId == null) {
                return Result.error(401, "请先登录");
            }
            List<TicketAttachment> attachments = new java.util.ArrayList<>();
            
            for (Map<String, Object> data : attachmentsData) {
                Integer ticketId = Integer.parseInt(data.get("ticketId").toString());
                if (!canAccessTicket(ticketId)) {
                    return Result.error(403, "无权为该工单添加附件");
                }
                TicketAttachment attachment = new TicketAttachment();
                attachment.setTicketId(ticketId);
                attachment.setFilePath(data.get("filePath").toString());
                attachment.setFileName(data.get("fileName").toString());
                attachment.setFileSize(Long.parseLong(data.get("fileSize").toString()));
                // 上传者身份取自已验证的 JWT，不信任前端传入值。
                attachment.setUploadUserId(callerId);
                attachment.setFileMd5(data.get("fileMd5").toString());
                attachment.setIsActive(1);
                
                // 如果传入了 uploadTime，使用传入的值，否则使用当前时间
                if (data.containsKey("uploadTime")) {
                    // 前端传入的是 ISO 8601 字符串格式
                    String timeStr = data.get("uploadTime").toString();
                    try {
                        java.time.LocalDateTime uploadTime = java.time.LocalDateTime.parse(timeStr);
                        attachment.setUploadTime(uploadTime);
                    } catch (Exception e) {
                        attachment.setUploadTime(java.time.LocalDateTime.now());
                    }
                } else {
                    attachment.setUploadTime(java.time.LocalDateTime.now());
                }
                
                attachments.add(attachment);
            }

            int count = ticketAttachmentService.batchAddAttachments(attachments);
            
            Map<String, Object> result = new HashMap<>();
            result.put("count", count);
            result.put("message", "批量添加成功");
            return Result.success(result);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("批量添加失败：" + e.getMessage());
        }
    }

    /**
     * 根据工单 ID 查询所有活跃附件
     * GET /api/attachment/list/{ticketId}
     */
    @GetMapping("/list/{ticketId}")
    public Result getAttachmentsByTicketId(@PathVariable Integer ticketId) {
        try {
            if (!canAccessTicket(ticketId)) {
                return Result.error(403, "无权查看该工单附件");
            }
            List<TicketAttachment> attachments = ticketAttachmentService.getAttachmentsByTicketId(ticketId);
            
            Map<String, Object> result = new HashMap<>();
            result.put("count", attachments.size());
            result.put("attachments", attachments);
            return Result.success(result);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 根据工单 ID 查询所有附件（包括已删除的）
     * GET /api/attachment/list-all/{ticketId}
     */
    @GetMapping("/list-all/{ticketId}")
    public Result getAllAttachmentsByTicketId(@PathVariable Integer ticketId) {
        try {
            if (!canAccessTicket(ticketId)) {
                return Result.error(403, "无权查看该工单附件");
            }
            List<TicketAttachment> attachments = ticketAttachmentService.getAllAttachmentsByTicketId(ticketId);
            
            Map<String, Object> result = new HashMap<>();
            result.put("count", attachments.size());
            result.put("attachments", attachments);
            return Result.success(result);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 根据文件路径查询附件
     * GET /api/attachment/by-path?filePath=xxx
     */
    @GetMapping("/by-path")
    public Result getAttachmentByFilePath(@RequestParam String filePath) {
        try {
            TicketAttachment attachment = ticketAttachmentService.getAttachmentByFilePath(filePath);
            
            if (attachment != null) {
                if (!canAccessTicket(attachment.getTicketId())) {
                    return Result.error(403, "无权查看该附件");
                }
                return Result.success(attachment);
            }
            return Result.error("未找到该附件");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 根据 MD5 查询附件（秒传功能）
     * GET /api/attachment/by-md5?fileMd5=xxx
     */
    @GetMapping("/by-md5")
    public Result getAttachmentsByMd5(@RequestParam String fileMd5) {
        try {
            List<TicketAttachment> attachments = ticketAttachmentService.getAttachmentsByMd5(fileMd5);
            if (!isStaff(currentRole())) {
                attachments = attachments.stream().filter(a -> canAccessTicket(a.getTicketId())).toList();
            }
            
            Map<String, Object> result = new HashMap<>();
            result.put("count", attachments.size());
            result.put("attachments", attachments);
            result.put("exists", !attachments.isEmpty());
            result.put("message", attachments.isEmpty() ? "文件不存在" : "文件已存在，可秒传");
            return Result.success(result);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 软删除单个附件
     * PUT /api/attachment/delete/{id}
     */
    @PutMapping("/delete/{id}")
    public Result deleteAttachment(@PathVariable String id) {
        try {
            // 如果 id 是 "attachment-0" 这种格式，说明是前端临时 ID，无法删除数据库记录
            // 直接返回成功，让前端自行移除
            if (id.contains("attachment-")) {
                Map<String, Object> res = new HashMap<>();
                res.put("message", "前端附件已移除");
                return Result.success(res);
            }
            
            // 否则尝试解析为整数，从数据库删除
            Integer attachmentId = Integer.parseInt(id);
            
            // 1. 先查询附件信息，获取文件路径
            TicketAttachment attachment = ticketAttachmentService.getAttachmentById(attachmentId);
            if (attachment == null) {
                return Result.error("附件不存在");
            }
            if (!canAccessTicket(attachment.getTicketId())) {
                return Result.error(403, "无权删除该附件");
            }
            
            // 2. 从数据库中删除附件关联
            boolean deleted = ticketAttachmentService.deleteAttachment(attachmentId);
            if (!deleted) {
                return Result.error("删除失败");
            }
            
            // 3. 删除实际文件
            String filePath = attachment.getFilePath();
            if (filePath != null && !filePath.isEmpty()) {
                try {
                    // 仅允许删除上传目录内的真实文件，避免数据库路径被污染后越界删除。
                    java.nio.file.Path safeFile = UploadStorage.resolveUploadFile(System.getProperty("user.dir"), filePath);
                    java.io.File file = safeFile.toFile();
                    if (file.exists() && file.isFile()) {
                        file.delete();
                    }
                } catch (Exception e) {
                    System.err.println("删除文件失败：" + e.getMessage());
                    // 文件删除失败不影响接口返回成功
                }
            }
            
            Map<String, Object> res = new HashMap<>();
            res.put("message", "删除成功");
            return Result.success(res);
        } catch (NumberFormatException e) {
            e.printStackTrace();
            return Result.error("无效的附件 ID");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("删除失败：" + e.getMessage());
        }
    }

    /**
     * 批量软删除附件
     * PUT /api/attachment/batch/delete
     */
    @PutMapping("/batch/delete")
    public Result batchDeleteAttachments(@RequestBody List<Integer> attachmentIds) {
        try {
            for (Integer attachmentId : attachmentIds) {
                TicketAttachment attachment = ticketAttachmentService.getAttachmentById(attachmentId);
                if (attachment == null || !canAccessTicket(attachment.getTicketId())) {
                    return Result.error(403, "包含无权操作的附件");
                }
            }
            int count = ticketAttachmentService.batchUpdateAttachmentStatus(attachmentIds, 0);
            
            Map<String, Object> result = new HashMap<>();
            result.put("count", count);
            result.put("message", "批量删除成功");
            return Result.success(result);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("批量删除失败：" + e.getMessage());
        }
    }
}

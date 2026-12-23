package com.example.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 工单附件关联实体类
 * 用于存储工单与附件文件的关联关系
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketAttachment {
    /**
     * 主键 ID
     */
    private Integer id;

    /**
     * 工单 ID（外键关联 ticket 表）
     */
    private Integer ticketId;

    /**
     * 文件存储路径
     */
    private String filePath;

    /**
     * 原始文件名
     */
    private String fileName;

    /**
     * 文件大小（字节）
     */
    private Long fileSize;

    /**
     * 上传时间
     */
    private LocalDateTime uploadTime;

    /**
     * 是否活跃（1-活跃，0-已删除/未使用）
     */
    private Integer isActive;

    /**
     * 上传用户 ID
     */
    private Integer uploadUserId;

    /**
     * 文件 MD5 值（用于秒传和去重）
     */
    private String fileMd5;
}

package com.example.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工单实体类
 * 用于记录和管理客户服务工单的完整信息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Ticket {
    /**
     * 工单 ID，主键
     */
    private Integer id;

    /**
     * 工单编号，系统自动生成的唯一标识符
     */
    private String ticketNo;

    // ==================== 1. 基础信息字段 ====================

    /**
     * 工单来源渠道（电话、表单、App、邮件等）
     */
    private String channel;

    /**
     * 提交时间，精确到秒
     */
    private LocalDateTime submitTime;

    // ==================== 2. 用户与联系人信息 ====================

    /**
     * 用户 ID，关联企业客户或内部员工账号
     */
    private Integer userId;

    /**
     * 联系人姓名
     */
    private String contactName;

    /**
     * 联系电话
     */
    private String contactPhone;

    /**
     * 联系邮箱
     */
    private String contactEmail;

    /**
     * 所属部门/项目组标识
     */
    private String department;

    // ==================== 3. 工单内容与分类 ====================

    /**
     * 问题描述，用户填写的详细问题文本
     */
    private String description;

    /**
     * 自动分类标签（通过 AI 工作流生成，如"设备故障"、"咨询投诉"、"功能请求"）
     */
    private String category;

    /**
     * 紧急程度（紧急、高、中、低）
     */
    private String priority;

    // ==================== 4. 附件与上下文 ====================

    /**
     * 附件文件路径列表（支持图片、日志文件、截图等）
     */
    private List<String> attachments;

    /**
     * 附件文件路径字符串（数据库存储用，逗号分隔）
     */
    private String attachmentsStr;

    /**
     * 关联的历史工单 ID 列表
     */
    private List<Integer> relatedTicketIds;

    // ==================== 5. 自动化处理元数据 ====================

    /**
     * 派单规则标识，系统自动生成的派单依据
     */
    private String dispatchRule;

    /**
     * 预期处理时限（基于 SLA 自动计算，如"2 小时内响应"）
     */
    private String expectedDeadline;

    // ==================== 6. 状态与流程控制 ====================

    /**
     * 初始状态（待分类、待派单、处理中、已解决、待验收等）
     */
    private String status;

    /**
     * 当前处理人 ID
     */
    private Integer currentHandlerId;

    /**
     * 当前处理人姓名
     */
    private String currentHandlerName;

    /**
     * 处理员留言/备注
     */
    private String handlerComment;

    /**
     * 最后更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 处理记录列表（操作日志、沟通记录等，支持时间轴展示）
     */
    private List<TicketRecord> records;

    /**
     * 用户评分（1-5分）
     */
    private Integer rating;

    // ==================== 7. 质检相关字段 ====================

    /**
     * 质检状态：待质检/质检通过/质检退回
     */
    private String qcStatus;

    /**
     * 质检评分（1-5）
     */
    private Integer qcRating;

    /**
     * 质检意见
     */
    private String qcComment;

    /**
     * 质检员ID
     */
    private Integer qcUserId;

    /**
     * 质检时间
     */
    private LocalDateTime qcTime;
}

package com.example.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 工单处理记录实体类
 * 用于记录工单生命周期中的操作日志和沟通记录
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TicketRecord {
    /**
     * 记录 ID，主键
     */
    private Integer id;

    /**
     * 关联的工单 ID
     */
    private Integer ticketId;

    /**
     * 操作人 ID
     */
    private Integer operatorId;

    /**
     * 操作人姓名
     */
    private String operatorName;

    /**
     * 操作类型（创建、派单、处理、转交、关闭等）
     */
    private String actionType;

    /**
     * 操作内容描述
     */
    private String actionContent;

    /**
     * 状态变更（从 X 状态变更为 Y 状态）
     */
    private String statusChange;

    /**
     * 备注信息
     */
    private String remark;

    /**
     * 用户评分（1-5分）
     */
    private Integer rating;

    /**
     * 操作时间
     */
    private LocalDateTime operationTime;
}

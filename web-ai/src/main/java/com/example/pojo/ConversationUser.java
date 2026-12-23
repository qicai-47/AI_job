package com.example.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户与对话关联实体类
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ConversationUser {
    /**
     * 主键 ID
     */
    private Integer id;
    
    /**
     * 用户 ID
     */
    private Integer userId;
    
    /**
     * 对话 ID
     */
    private String conversationId;
    
    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}

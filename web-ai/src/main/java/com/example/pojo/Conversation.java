package com.example.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 对话实体类
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Conversation {
    /**
     * 对话 ID
     */
    private String id;
    
    /**
     * 对话标题
     */
    private String title;
    
    /**
     * AI ID
     */
    private String aiId;
    
    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
    
    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}

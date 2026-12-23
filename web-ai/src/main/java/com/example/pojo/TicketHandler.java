package com.example.pojo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class TicketHandler {
    private Integer id;
    private Long userId;
    private String name; // 处理员姓名
    private String department;
    private String specialty;
    private Integer maxTickets;
    private Integer currentTickets;
    private Integer isAvailable;
    private Double rating;
    private Integer completedCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

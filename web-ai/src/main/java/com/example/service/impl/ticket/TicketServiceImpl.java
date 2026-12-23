package com.example.service.impl.ticket;

import com.example.mapper.TicketMapper.TicketMapper;
import com.example.pojo.Ticket;
import com.example.pojo.TicketAttachment;
import com.example.pojo.TicketHandler;
import com.example.pojo.TicketRecord;
import com.example.service.API.ticketAPI.TicketAttachmentService;
import com.example.service.API.ticketAPI.TicketService;
import com.example.service.impl.ticket.TicketHandlerServiceImpl;
import com.example.utils.TicketCategories;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 工单服务实现类
 */
@Service
public class TicketServiceImpl implements TicketService {

    @Autowired
    private TicketMapper ticketMapper;
    
    @Autowired
    private TicketAttachmentService ticketAttachmentService;
    
    @Autowired
    private TicketHandlerServiceImpl handlerService;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    @Qualifier("ticketTaskExecutor")
    private Executor ticketTaskExecutor;

    @Value("${python.ai.service.url:http://localhost:5000}")
    private String pythonAiServiceUrl;

    /**
     * 生成唯一工单号
     * @return 工单号
     */
    private String generateTicketNo() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String uuid = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "T" + timestamp + "-" + uuid;
    }

    @Override
    @Transactional
    public Integer createTicket(Ticket ticket) {
        // 生成工单号
        String ticketNo = generateTicketNo();
        ticket.setTicketNo(ticketNo);
        
        // 设置提交时间
        if (ticket.getSubmitTime() == null) {
            ticket.setSubmitTime(LocalDateTime.now());
        }
        
        // 设置初始状态
        if (ticket.getStatus() == null || ticket.getStatus().isEmpty()) {
            // 如果有描述，初始状态为“待分类”，否则为“待派单”
            ticket.setStatus("待分类");
        }
        
        // 设置更新时间
        if (ticket.getUpdateTime() == null) {
            ticket.setUpdateTime(LocalDateTime.now());
        }
        
        // 保存附件路径到 attachments 字段（兼容旧版）
        List<String> attachments = ticket.getAttachments();
        if (attachments == null || attachments.isEmpty()) {
            ticket.setAttachments(new ArrayList<>());
        } else {
            ticket.setAttachments(attachments);
        }
        
        // 插入工单
        int result = ticketMapper.insert(ticket);
        
        if (result > 0) {
            // 创建工单记录
            TicketRecord record = new TicketRecord();
            record.setTicketId(ticket.getId());
            record.setActionType("CREATE");
            record.setActionContent("用户创建了工单");
            record.setOperationTime(LocalDateTime.now());
            ticketMapper.insertRecord(record);
            
            // 如果有附件，添加到附件关联表
            if (attachments != null && !attachments.isEmpty() && ticket.getUserId() != null) {
                List<TicketAttachment> ticketAttachments = new ArrayList<>();
                for (String filePath : attachments) {
                    TicketAttachment attachment = new TicketAttachment();
                    attachment.setTicketId(ticket.getId());
                    attachment.setFilePath(filePath);
                    attachment.setFileName(filePath.substring(filePath.lastIndexOf('/') + 1));
                    attachment.setFileSize(0L); // 文件大小在上传时已确定，这里可以后续更新
                    attachment.setUploadUserId(ticket.getUserId());
                    attachment.setFileMd5("md5_" + System.currentTimeMillis());
                    attachment.setIsActive(1);
                    attachment.setUploadTime(LocalDateTime.now());
                    ticketAttachments.add(attachment);
                }
                
                // 批量添加附件关联
                ticketAttachmentService.batchAddAttachments(ticketAttachments);
            }
            
            // 异步调用 AI 分类（在主事务提交后执行）
            final String finalTicketNo = ticketNo;
            final String finalDescription = ticket.getDescription();
            final List<String> finalAttachments = attachments != null ? new ArrayList<>(attachments) : new ArrayList<>();
            
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        classifyTicketAsync(finalTicketNo, finalDescription, finalAttachments);
                    }
                }
            );
            
            return ticket.getId();
        }
        
        return null;
    }

    @Override
    public Ticket getTicketById(Integer id) {
        Ticket ticket = ticketMapper.findById(id);
        if (ticket != null) {
            // 加载工单记录
            List<TicketRecord> records = ticketMapper.findRecordsByTicketId(id);
            ticket.setRecords(records);
            
            // 从附件关联表加载附件路径
            try {
                List<TicketAttachment> attachments = ticketAttachmentService.getAttachmentsByTicketId(id);
                if (attachments != null && !attachments.isEmpty()) {
                    List<String> filePaths = new ArrayList<>();
                    for (TicketAttachment att : attachments) {
                        filePaths.add(att.getFilePath());
                    }
                    ticket.setAttachments(filePaths);
                }
            } catch (Exception e) {
                // 如果加载失败，使用原有的 attachments 字段
                ticket.setAttachments(ticket.getAttachments() != null ? ticket.getAttachments() : new ArrayList<>());
            }
        }
        return ticket;
    }

    @Override
    public Ticket getTicketByTicketNo(String ticketNo) {
        Ticket ticket = ticketMapper.findByTicketNo(ticketNo);
        if (ticket != null) {
            // 加载工单记录
            List<TicketRecord> records = ticketMapper.findRecordsByTicketId(ticket.getId());
            ticket.setRecords(records);
            
            // 从附件关联表加载附件路径
            try {
                List<TicketAttachment> attachments = ticketAttachmentService.getAttachmentsByTicketId(ticket.getId());
                if (attachments != null && !attachments.isEmpty()) {
                    List<String> filePaths = new ArrayList<>();
                    for (TicketAttachment att : attachments) {
                        filePaths.add(att.getFilePath());
                    }
                    ticket.setAttachments(filePaths);
                }
            } catch (Exception e) {
                ticket.setAttachments(ticket.getAttachments() != null ? ticket.getAttachments() : new ArrayList<>());
            }
        }
        return ticket;
    }

    @Override
    public List<Ticket> getUserTickets(Integer userId) {
        List<Ticket> tickets = ticketMapper.findByUserId(userId);
        // 为每个工单加载附件信息
        for (Ticket ticket : tickets) {
            try {
                List<TicketAttachment> attachments = ticketAttachmentService.getAttachmentsByTicketId(ticket.getId());
                if (attachments != null && !attachments.isEmpty()) {
                    List<String> filePaths = new ArrayList<>();
                    for (TicketAttachment att : attachments) {
                        filePaths.add(att.getFilePath());
                    }
                    ticket.setAttachments(filePaths);
                }
            } catch (Exception e) {
                // 忽略错误，保持原有数据
            }
        }
        return tickets;
    }

    @Override
    public List<Ticket> getAllTickets() {
        List<Ticket> tickets = ticketMapper.findAll();
        // 为每个工单加载附件信息
        for (Ticket ticket : tickets) {
            try {
                List<TicketAttachment> attachments = ticketAttachmentService.getAttachmentsByTicketId(ticket.getId());
                if (attachments != null && !attachments.isEmpty()) {
                    List<String> filePaths = new ArrayList<>();
                    for (TicketAttachment att : attachments) {
                        filePaths.add(att.getFilePath());
                    }
                    ticket.setAttachments(filePaths);
                }
            } catch (Exception e) {
                // 忽略错误，保持原有数据
            }
        }
        return tickets;
    }

    @Override
    @Transactional
    public boolean updateTicket(Ticket ticket) {
        // 获取旧工单信息，用于对比处理人变更
        Ticket oldTicket = null;
        if (ticket.getId() != null) {
            oldTicket = ticketMapper.findById(ticket.getId());
        }
        
        // 设置更新时间
        ticket.setUpdateTime(LocalDateTime.now());
        
        // 保存附件路径到 attachments 字段（兼容旧版）
        List<String> attachments = ticket.getAttachments();
        
        // 确保 attachments 不为 null
        if (attachments == null || attachments.isEmpty()) {
            ticket.setAttachments(new ArrayList<>());
        } else {
            ticket.setAttachments(attachments);
        }
        
        // 如果更新了评分，同步更新处理员评分（在数据库更新后执行）
        Integer handlerIdForRating = null;
        if (ticket.getRating() != null && ticket.getId() != null) {
            if (oldTicket != null && oldTicket.getCurrentHandlerId() != null) {
                handlerIdForRating = oldTicket.getCurrentHandlerId();
            }
        }
        
        // 如果分配了新的处理人，更新处理员的当前工单数并记录历史
        if (ticket.getCurrentHandlerId() != null && oldTicket != null) {
            Integer oldHandlerId = oldTicket.getCurrentHandlerId();
            Integer newHandlerId = ticket.getCurrentHandlerId();
            
            // 如果处理人发生变化（包括从null变为有值）
            if (oldHandlerId == null || !newHandlerId.equals(oldHandlerId)) {
                // 减少旧处理人的当前工单数（如果有旧处理人）
                if (oldHandlerId != null) {
                    decrementHandlerCurrentTickets(oldHandlerId);
                }
                
                // 增加新处理人的当前工单数
                incrementHandlerCurrentTickets(newHandlerId);
                
                // 记录到历史表
                recordHandlerAssignment(newHandlerId, ticket.getId(), ticket.getStatus());
            }
        }
        
        // 如果工单状态变为已解决或已关闭，更新历史记录和减少当前工单数
        if (oldTicket != null && ticket.getStatus() != null) {
            String oldStatus = oldTicket.getStatus();
            String newStatus = ticket.getStatus();
            
            // 检查是否从非完成状态变为完成状态
            boolean isCompleted = ("已解决".equals(newStatus) || "已关闭".equals(newStatus)) &&
                                  !("已解决".equals(oldStatus) || "已关闭".equals(oldStatus));
            
            if (isCompleted && oldTicket.getCurrentHandlerId() != null) {
                // 减少处理员的当前工单数
                decrementHandlerCurrentTickets(oldTicket.getCurrentHandlerId());
                
                // 增加处理员的完成工单数
                incrementHandlerCompletedCount(oldTicket.getCurrentHandlerId());
                
                // 更新历史记录
                updateHistoryOnComplete(oldTicket.getCurrentHandlerId(), ticket.getId(), newStatus, ticket.getRating());
                
                // 如果有评分，更新处理员评分
                if (ticket.getRating() != null) {
                    updateHandlerRating(oldTicket.getCurrentHandlerId(), ticket.getRating());
                }
                
                // 如果状态变为“已解决”，自动设置为“待质检”
                if ("已解决".equals(newStatus)) {
                    ticket.setQcStatus("待质检");
                }
            }
        }
        
        int result = ticketMapper.update(ticket);
        
        // 数据库更新后再计算平均分
        if (handlerIdForRating != null) {
            updateHandlerRating(handlerIdForRating, ticket.getRating());
        }
        
        return result > 0;
    }

    /**
     * 更新处理员评分（计算所有已评分工单的平均值）
     */
    private void updateHandlerRating(Integer handlerId, Integer newRating) {
        try {
            TicketHandler handler = handlerService.getHandlerByUserId(handlerId.longValue());
            if (handler != null) {
                Double avgRating = ticketMapper.calculateAverageRating(handlerId);
                
                if (avgRating != null) {
                    handler.setRating(Math.round(avgRating * 100.0) / 100.0);
                } else {
                    handler.setRating(5.0);
                }
                
                handlerService.updateHandler(handler);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 增加处理员的当前工单数
     */
    private void incrementHandlerCurrentTickets(Integer handlerId) {
        try {
            // ticket.current_handler_id 存的是处理员的 user_id；不能用它查 ticket_handler.id 主键。
            TicketHandler handler = handlerService.getHandlerByUserId(handlerId.longValue());
            if (handler != null) {
                Integer currentTickets = handler.getCurrentTickets() != null ? handler.getCurrentTickets() : 0;
                handler.setCurrentTickets(currentTickets + 1);
                handlerService.updateHandler(handler);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 减少处理员的当前工单数
     */
    private void decrementHandlerCurrentTickets(Integer handlerId) {
        try {
            TicketHandler handler = handlerService.getHandlerByUserId(handlerId.longValue());
            if (handler != null) {
                Integer currentTickets = handler.getCurrentTickets() != null ? handler.getCurrentTickets() : 0;
                handler.setCurrentTickets(Math.max(0, currentTickets - 1));
                handlerService.updateHandler(handler);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 增加处理员的完成工单数
     */
    private void incrementHandlerCompletedCount(Integer handlerId) {
        try {
            TicketHandler handler = handlerService.getHandlerByUserId(handlerId.longValue());
            if (handler != null) {
                Integer completedCount = handler.getCompletedCount() != null ? handler.getCompletedCount() : 0;
                handler.setCompletedCount(completedCount + 1);
                handlerService.updateHandler(handler);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 记录处理员工单分配历史
     */
    private void recordHandlerAssignment(Integer handlerId, Integer ticketId, String status) {
        try {
            TicketRecord record = new TicketRecord();
            record.setTicketId(ticketId);
            record.setOperatorId(handlerId);
            record.setActionType("ASSIGN");
            record.setActionContent("工单已分配给处理员");
            record.setStatusChange(status);
            record.setOperationTime(LocalDateTime.now());
            
            ticketMapper.insertRecord(record);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    /**
     * 工单完成时更新历史记录
     */
    private void updateHistoryOnComplete(Integer handlerId, Integer ticketId, String status, Integer rating) {
        try {
            TicketRecord record = new TicketRecord();
            record.setTicketId(ticketId);
            record.setOperatorId(handlerId);
            record.setActionType("COMPLETE");
            record.setActionContent("工单已完成");
            record.setStatusChange(status);
            record.setRating(rating);
            record.setOperationTime(LocalDateTime.now());
            
            ticketMapper.insertRecord(record);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    @Transactional
    public boolean updateTicketCategory(Integer ticketId, String category) {
        int result = ticketMapper.updateCategory(ticketId, category);
        return result > 0;
    }

    @Override
    @Transactional
    public boolean deleteTicket(Integer id) {
        // 1. 先获取工单的附件列表，用于删除文件
        List<TicketAttachment> attachments = ticketAttachmentService.getAllAttachmentsByTicketId(id);
        
        // 2. 获取工单信息，用于更新处理员统计
        Ticket ticket = ticketMapper.findById(id);
        if (ticket != null && ticket.getCurrentHandlerId() != null) {
            // 减少处理员的当前工单数
            decrementHandlerCurrentTickets(ticket.getCurrentHandlerId());
        }
        
        // 3. 删除工单记录
        List<TicketRecord> records = ticketMapper.findRecordsByTicketId(id);
        for (TicketRecord record : records) {
            ticketMapper.deleteRecordById(record.getId());
        }
        
        // 4. 物理删除附件关联和文件
        if (attachments != null && !attachments.isEmpty()) {
            for (TicketAttachment att : attachments) {
                // 4.1 从数据库删除附件关联
                ticketAttachmentService.deleteAttachment(att.getId());
                
                // 4.2 删除实际文件
                String filePath = att.getFilePath();
                if (filePath != null && !filePath.isEmpty()) {
                    try {
                        String fullPath = System.getProperty("user.dir") + filePath;
                        java.io.File file = new java.io.File(fullPath);
                        if (file.exists() && file.isFile()) {
                            file.delete();
                            System.out.println("删除工单附件：" + fullPath);
                        }
                    } catch (Exception e) {
                        System.err.println("删除工单附件失败：" + filePath + ", 错误：" + e.getMessage());
                        // 文件删除失败不影响继续处理
                    }
                }
            }
        }
        
        // 5. 删除工单
        int result = ticketMapper.deleteById(id);
        return result > 0;
    }

    @Override
    @Transactional
    public Integer addTicketRecord(TicketRecord record) {
        if (record.getOperationTime() == null) {
            record.setOperationTime(LocalDateTime.now());
        }
        
        int result = ticketMapper.insertRecord(record);
        if (result > 0) {
            return record.getId();
        }
        return null;
    }

    @Override
    public List<TicketRecord> getTicketRecords(Integer ticketId) {
        return ticketMapper.findRecordsByTicketId(ticketId);
    }

    /**
     * 解析 JSON 数组字符串为 List
     * @param jsonStr JSON 数组字符串，如 ["path1","path2"]
     * @return 解析后的列表
     */
    private List<String> parseJsonArray(String jsonStr) {
        List<String> result = new ArrayList<>();
        if (jsonStr == null || jsonStr.trim().isEmpty()) {
            return result;
        }
        
        // 移除方括号和空格
        String content = jsonStr.trim();
        if (content.startsWith("[") && content.endsWith("]")) {
            content = content.substring(1, content.length() - 1).trim();
        }
        
        if (content.isEmpty()) {
            return result;
        }
        
        // 使用正则表达式提取引号内的内容
        Pattern pattern = Pattern.compile("\"([^\"]+)\"");
        Matcher matcher = pattern.matcher(content);
        while (matcher.find()) {
            result.add(matcher.group(1));
        }
        
        return result;
    }
    
    /**
     * 异步调用 AI 分类服务
     */
    private void classifyTicketAsync(String ticketNo, String description, List<String> attachments) {
        if (description == null || description.trim().isEmpty()) {
            System.out.println("工单 " + ticketNo + " 描述为空，跳过分类");
            return;
        }
        
        // 使用有界线程池异步调用，避免阻塞主流程
        ticketTaskExecutor.execute(() -> {
            try {
                System.out.println("开始调用 AI 分类服务，工单号：" + ticketNo);
                
                // 构建请求参数
                java.util.Map<String, Object> request = new java.util.HashMap<>();
                request.put("ticket_no", ticketNo);
                
                org.springframework.http.HttpEntity<java.util.Map<String, Object>> entity = 
                    new org.springframework.http.HttpEntity<>(request);
                
                String pythonServiceUrl = pythonAiServiceUrl + "/api/classify-ticket";
                System.out.println("调用 Python 服务：" + pythonServiceUrl);
                
                org.springframework.http.ResponseEntity<java.util.Map> response = 
                    restTemplate.postForEntity(pythonServiceUrl, entity, java.util.Map.class);
                
                System.out.println("Python 服务响应状态：" + response.getStatusCode());
                
                if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                    java.util.Map<String, Object> responseBody = response.getBody();
                    System.out.println("Python 服务响应内容：" + responseBody);
                    
                    if (Integer.valueOf(200).equals(responseBody.get("code"))) {
                        String rawCategory = (String) responseBody.get("data");
                        String category = TicketCategories.normalize(rawCategory);
                        if (category == null) {
                            System.err.println("工单 " + ticketNo + " AI 返回非法分类：" + rawCategory + "，保留待分类");
                            return;
                        }
                        System.out.println("工单 " + ticketNo + " AI 分类成功：" + category);
                        
                        // 更新工单分类和状态
                        Ticket existingTicket = ticketMapper.findByTicketNo(ticketNo);
                        if (existingTicket != null) {
                            System.out.println("找到工单 ID：" + existingTicket.getId() + "，当前状态：" + existingTicket.getStatus());
                            
                            Ticket updateTicket = new Ticket();
                            updateTicket.setId(existingTicket.getId());
                            updateTicket.setCategory(category);
                            if ("待分类".equals(existingTicket.getStatus())) {
                                updateTicket.setStatus("待派单"); // 仅待分类工单在分类成功后推进状态
                            }
                            
                            int updateResult = ticketMapper.update(updateTicket);
                            System.out.println("更新结果：" + updateResult + " 行受影响");
                            
                            if (updateResult > 0) {
                                System.out.println("工单 " + ticketNo + " 状态已更新为：待派单");
                            } else {
                                System.err.println("工单 " + ticketNo + " 更新失败，影响行数为0");
                            }
                        } else {
                            System.err.println("未找到工单：" + ticketNo);
                        }
                    } else {
                        System.err.println("工单 " + ticketNo + " AI 分类失败：" + responseBody.get("message"));
                    }
                } else {
                    System.err.println("Python 服务响应异常：" + response.getStatusCode());
                }
            } catch (Exception e) {
                System.err.println("调用 AI 分类服务异常：" + e.getMessage());
                e.printStackTrace();
            }
        });
    }

    @Override
    @Transactional
    public String autoAssignTickets() {
        StringBuilder feedback = new StringBuilder();
        feedback.append("📋 自动派单计划反馈\n");
        feedback.append("========================================\n\n");
        
        try {
            // 1. 获取所有待派单的工单
            List<Ticket> pendingTickets = ticketMapper.findByStatus("待派单");
            if (pendingTickets == null || pendingTickets.isEmpty()) {
                feedback.append("✅ 当前没有待派单的工单\n");
                return feedback.toString();
            }
            
            feedback.append("🔍 发现 ").append(pendingTickets.size()).append(" 个待派单工单\n\n");
            
            // 2. 获取所有可用的处理员
            List<TicketHandler> availableHandlers = handlerService.getAvailableHandlers();
            if (availableHandlers == null || availableHandlers.isEmpty()) {
                feedback.append("⚠️ 没有可用的处理员，无法进行自动派单\n");
                return feedback.toString();
            }
            
            feedback.append("👥 可用处理员：").append(availableHandlers.size()).append(" 人\n\n");
            
            // 3. 按优先级排序工单（紧急 > 高 > 中 > 低）
            pendingTickets.sort((t1, t2) -> {
                java.util.function.Function<String, Integer> priorityOrder = p -> {
                    if ("紧急".equals(p)) return 0;
                    if ("高".equals(p)) return 1;
                    if ("中".equals(p)) return 2;
                    if ("低".equals(p)) return 3;
                    return 4;
                };
                return Integer.compare(priorityOrder.apply(t1.getPriority()), priorityOrder.apply(t2.getPriority()));
            });
            
            int assignedCount = 0;
            int skippedCount = 0;
            
            // 4. 为每个工单分配合适的处理员
            for (Ticket ticket : pendingTickets) {
                TicketHandler bestHandler = findBestHandler(ticket, availableHandlers);
                
                if (bestHandler != null) {
                    // 分配工单
                    Ticket updateTicket = new Ticket();
                    updateTicket.setId(ticket.getId());
                    updateTicket.setCurrentHandlerId(bestHandler.getUserId().intValue());
                    updateTicket.setCurrentHandlerName(bestHandler.getName());
                    updateTicket.setStatus("处理中");
                    updateTicket.setUpdateTime(LocalDateTime.now());
                    
                    int result = ticketMapper.update(updateTicket);
                    if (result > 0) {
                        // 更新处理员的当前工单数
                        handlerService.incrementCurrentTickets(bestHandler.getId());
                        
                        // 记录派单历史
                        recordHandlerAssignment(bestHandler.getId(), ticket.getId(), "处理中");
                        
                        assignedCount++;
                        feedback.append(String.format("✅ 工单 [%s] -> 处理员: %s (专业: %s)\n",
                            ticket.getTicketNo(),
                            bestHandler.getName(),
                            bestHandler.getSpecialty() != null ? bestHandler.getSpecialty() : "通用"
                        ));
                    } else {
                        skippedCount++;
                        feedback.append(String.format("❌ 工单 [%s] 分配失败\n", ticket.getTicketNo()));
                    }
                } else {
                    skippedCount++;
                    feedback.append(String.format("⚠️ 工单 [%s] 未找到合适的处理员（分类: %s, 优先级: %s）\n",
                        ticket.getTicketNo(),
                        ticket.getCategory() != null ? ticket.getCategory() : "未分类",
                        ticket.getPriority()
                    ));
                }
            }
            
            feedback.append("\n========================================\n");
            feedback.append(String.format("📊 派单统计：\n"));
            feedback.append(String.format("   - 成功分配：%d 个\n", assignedCount));
            feedback.append(String.format("   - 未能分配：%d 个\n", skippedCount));
            feedback.append(String.format("   - 总计处理：%d 个\n", pendingTickets.size()));
            
            if (skippedCount > 0) {
                feedback.append("\n💡 建议：请手动检查未能分配的工单，可能需要添加新的处理员或调整专业领域\n");
            }
            
        } catch (Exception e) {
            feedback.append("\n❌ 自动派单过程中发生错误：").append(e.getMessage()).append("\n");
            e.printStackTrace();
        }
        
        return feedback.toString();
    }
    
    /**
     * 为工单寻找最合适的处理员
     */
    private TicketHandler findBestHandler(Ticket ticket, List<TicketHandler> handlers) {
        String category = ticket.getCategory();
        String priority = ticket.getPriority();
        
        TicketHandler bestHandler = null;
        double bestScore = -1;
        
        for (TicketHandler handler : handlers) {
            // 检查是否已达到最大工单数
            if (handler.getCurrentTickets() >= handler.getMaxTickets()) {
                continue;
            }
            
            double score = 0;
            
            // 1. 评分（权重最高 - 评分高的优先）
            if (handler.getRating() != null) {
                score += handler.getRating() * 20; // 满分100分（5分*20）
            }
            
            // 2. 专业匹配度（权重次之）
            if (category != null && !category.isEmpty() && handler.getSpecialty() != null) {
                if (handler.getSpecialty().contains(category) || category.contains(handler.getSpecialty())) {
                    score += 40; // 完全匹配
                } else if (isRelatedCategory(category, handler.getSpecialty())) {
                    score += 25; // 相关匹配
                }
            }
            
            // 3. 当前负载（负载越低越好）
            if (handler.getMaxTickets() > 0) {
                double loadRatio = (double) handler.getCurrentTickets() / handler.getMaxTickets();
                score += (1 - loadRatio) * 15; // 最多15分
            }
            
            // 4. 优先级匹配（紧急工单优先分配给高评分处理员）
            if ("紧急".equals(priority) || "高".equals(priority)) {
                if (handler.getRating() != null && handler.getRating() >= 4.5) {
                    score += 15; // 高评分处理员额外加分
                } else if (handler.getRating() != null && handler.getRating() >= 4.0) {
                    score += 8;
                }
            }
            
            if (score > bestScore) {
                bestScore = score;
                bestHandler = handler;
            }
        }
        
        // 只有当分数达到一定阈值才返回，否则认为没有合适的处理员
        return bestScore >= 30 ? bestHandler : null;
    }
    
    /**
     * 判断两个分类是否相关
     */
    private boolean isRelatedCategory(String category1, String category2) {
        // 简单的关键词匹配，可以根据实际需求扩展
        String[][] relatedCategories = {
            {"产品质量", "维修服务", "配件与耗材"},
            {"退换货服务", "物流配送"},
            {"使用指导", "保修政策"},
            {"售后服务态度", "投诉与建议"}
        };
        
        for (String[] group : relatedCategories) {
            boolean hasCat1 = false, hasCat2 = false;
            for (String cat : group) {
                if (category1.contains(cat) || cat.contains(category1)) hasCat1 = true;
                if (category2.contains(cat) || cat.contains(category2)) hasCat2 = true;
            }
            if (hasCat1 && hasCat2) return true;
        }
        
        return false;
    }

    @Override
    @Transactional
    public boolean qcApprove(Integer ticketId, Integer qcId, Integer rating, String comment) {
        try {
            // 获取工单信息，检查质检权限
            Ticket existingTicket = ticketMapper.findById(ticketId);
            if (existingTicket == null) {
                return false;
            }
            
            // 如果工单已被质检过（有qcUserId），则只能由原质检员操作
            if (existingTicket.getQcUserId() != null && !existingTicket.getQcUserId().equals(qcId)) {
                throw new RuntimeException("只有原质检员才能对此工单进行质检操作");
            }
            
            Ticket ticket = new Ticket();
            ticket.setId(ticketId);
            ticket.setQcStatus("质检通过");
            ticket.setQcRating(rating);
            ticket.setQcComment(comment);
            ticket.setQcUserId(qcId);
            ticket.setQcTime(LocalDateTime.now());
            
            int result = ticketMapper.update(ticket);
            
            if (result > 0) {
                // 记录质检历史
                TicketRecord record = new TicketRecord();
                record.setTicketId(ticketId);
                record.setOperatorId(qcId);
                record.setActionType("QC_APPROVE");
                record.setActionContent("质检通过，评分：" + rating + "星");
                record.setRemark(comment);
                record.setOperationTime(LocalDateTime.now());
                ticketMapper.insertRecord(record);
            }
            
            return result > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    @Override
    @Transactional
    public boolean qcReject(Integer ticketId, Integer qcId, String comment) {
        try {
            // 获取工单信息，检查质检权限
            Ticket existingTicket = ticketMapper.findById(ticketId);
            if (existingTicket == null) {
                return false;
            }
            
            // 如果工单已被质检过（有qcUserId），则只能由原质检员操作
            if (existingTicket.getQcUserId() != null && !existingTicket.getQcUserId().equals(qcId)) {
                throw new RuntimeException("只有原质检员才能对此工单进行质检操作");
            }
            
            Ticket ticket = new Ticket();
            ticket.setId(ticketId);
            ticket.setQcStatus("质检退回");
            ticket.setQcComment(comment);
            ticket.setQcUserId(qcId);
            ticket.setQcTime(LocalDateTime.now());
            ticket.setStatus("质检退回"); // 直接显示质检退回状态
            
            int result = ticketMapper.update(ticket);
            
            if (result > 0) {
                // 记录质检历史
                TicketRecord record = new TicketRecord();
                record.setTicketId(ticketId);
                record.setOperatorId(qcId);
                record.setActionType("QC_REJECT");
                record.setActionContent("质检退回，需重新处理");
                record.setRemark(comment);
                record.setOperationTime(LocalDateTime.now());
                ticketMapper.insertRecord(record);
            }
            
            return result > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
}

package com.example.controller;

import com.example.pojo.Result;
import com.example.pojo.Ticket;
import com.example.pojo.TicketRecord;
import com.example.service.API.ticketAPI.TicketService;
import com.example.utils.JwtUtils;
import com.example.utils.TicketCategories;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * 工单控制器
 */
@RestController
@RequestMapping("/ticket")
public class TicketController {

    @Autowired
    private TicketService ticketService;
    
    @Autowired
    private JwtUtils jwtUtils;
    
    @Autowired
    private HttpServletRequest request;
    
    @Autowired
    private RestTemplate restTemplate;

    @Value("${python.ai.service.url:http://localhost:5000}")
    private String pythonAiServiceUrl;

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

    private boolean canAccessTicket(Ticket ticket, Integer userId, String role) {
        return ticket != null && (isStaff(role) || (userId != null && userId.equals(ticket.getUserId())));
    }

    /**
     * 创建售后工单
     * @param ticket 工单对象
     * @return 结果
     */
    @PostMapping("/create")
    public Result createTicket(@RequestBody Ticket ticket) {
        try {
            // 创建人始终取自已验签的 JWT，忽略请求体中伪造的 userId。
            String token = request.getHeader("Authorization");
            if (token != null && !token.isEmpty()) {
                try {
                    Integer userId = jwtUtils.getUserIdFromToken(token);
                    if (userId != null) {
                        ticket.setUserId(userId);
                    }
                } catch (Exception e) {
                    return Result.error(401, "无效的登录凭证");
                }
            }
            if (ticket.getUserId() == null) {
                return Result.error(401, "请先登录后再创建工单");
            }
            
            Integer ticketId = ticketService.createTicket(ticket);
            if (ticketId != null) {
                Ticket createdTicket = ticketService.getTicketById(ticketId);

                // 分类已在 TicketServiceImpl.createTicket 的事务提交后异步触发，这里不再重复调用
                return Result.success(createdTicket);
            }
            return Result.error("工单创建失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("工单创建失败：" + e.getMessage());
        }
    }

    /**
     * 根据 ID 获取工单详情
     * @param id 工单 ID
     * @return 结果
     */
    @GetMapping("/{id:\\d+}")
    public Result getTicketById(@PathVariable Integer id) {
        try {
            Ticket ticket = ticketService.getTicketById(id);
            if (ticket != null) {
                if (!canAccessTicket(ticket, currentUserId(), currentRole())) {
                    return Result.error(403, "无权访问该工单");
                }
                return Result.success(ticket);
            }
            return Result.error("工单不存在");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 根据工单号获取工单详情
     * @param ticketNo 工单号
     * @return 结果
     */
    @GetMapping("/no/{ticketNo}")
    public Result getTicketByTicketNo(@PathVariable String ticketNo) {
        try {
            Ticket ticket = ticketService.getTicketByTicketNo(ticketNo);
            if (ticket != null) {
                if (!canAccessTicket(ticket, currentUserId(), currentRole())) {
                    return Result.error(403, "无权访问该工单");
                }
                return Result.success(ticket);
            }
            return Result.error("工单不存在");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 获取用户的工单列表
     * @param userId 用户 ID
     * @return 结果
     */
    @GetMapping("/user/{userId}")
    public Result getUserTickets(@PathVariable Integer userId) {
        try {
            Integer callerId = currentUserId();
            if (!isStaff(currentRole()) && (callerId == null || !callerId.equals(userId))) {
                return Result.error(403, "只能查看自己的工单");
            }
            List<Ticket> tickets = ticketService.getUserTickets(userId);
            return Result.success(tickets);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 获取所有工单列表（管理员功能）
     * @return 结果
     */
    @GetMapping("/list")
    public Result getAllTickets() {
        try {
            String role = currentRole();
            Integer callerId = currentUserId();
            List<Ticket> tickets;
            if (isStaff(role)) {
                tickets = ticketService.getAllTickets();
            } else if (callerId != null) {
                // 普通用户访问全量接口时强制降级为仅返回本人数据，避免前端“所有人工单”选项造成越权。
                tickets = ticketService.getUserTickets(callerId);
            } else {
                return Result.error(403, "无权查看工单列表");
            }
            return Result.success(tickets);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("查询失败：" + e.getMessage());
        }
    }

    /**
     * 更新工单信息
     * @param ticket 工单对象
     * @return 结果
     */
    @PutMapping("/update")
    public Result updateTicket(@RequestBody Ticket ticket) {
        try {
            // 获取更新前的工单信息
            Ticket oldTicket = ticketService.getTicketById(ticket.getId());
            if (oldTicket == null) {
                return Result.error("工单不存在");
            }
            if (!canAccessTicket(oldTicket, currentUserId(), currentRole())) {
                return Result.error(403, "无权修改该工单");
            }
            
            // 检查工单是否已关闭
            if ("已关闭".equals(oldTicket.getStatus())) {
                return Result.error("工单已关闭，无法修改");
            }
            
            boolean success = ticketService.updateTicket(ticket);
            if (success) {
                // 如果描述或附件有变化，重新进行 AI 分类
                String oldDescription = oldTicket.getDescription();
                String newDescription = ticket.getDescription();
                boolean descriptionChanged = (oldDescription == null && newDescription != null) || 
                                           (oldDescription != null && !oldDescription.equals(newDescription));
                
                if (descriptionChanged && newDescription != null && !newDescription.trim().isEmpty()) {
                    try {
                        classifyAndSave(ticket.getTicketNo());
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                
                return Result.success("售后工单更新成功");
            }
            return Result.error("售后工单更新失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("工单更新失败：" + e.getMessage());
        }
    }

    /**
     * 更新售后工单分类（管理员功能）
     * @param params 包含工单 ID 和新分类的参数
     * @return 结果
     */
    @PutMapping("/update-category")
    public Result updateTicketCategory(@RequestBody Map<String, Object> params) {
        try {
            Integer ticketId = (Integer) params.get("ticketId");
            String category = (String) params.get("category");
            
            if (ticketId == null) {
                return Result.error("工单 ID 不能为空");
            }
            
            if (category == null || category.trim().isEmpty()) {
                return Result.error("分类不能为空");
            }
            
            Ticket ticket = ticketService.getTicketById(ticketId);
            if (ticket == null) {
                return Result.error("工单不存在");
            }
            
            // 检查工单是否已关闭
            if ("已关闭".equals(ticket.getStatus())) {
                return Result.error("售后工单已关闭，无法修改分类");
            }
            
            // 保存原始数据
            String oldCategory = ticket.getCategory();
            
            // 调用专门的分类更新方法
            boolean success = ticketService.updateTicketCategory(ticketId, category.trim());
            
            if (success) {
                // 如果原状态是“待分类”，自动改为“待处理”
                if ("待分类".equals(ticket.getStatus())) {
                    ticket.setStatus("待处理");
                    ticketService.updateTicket(ticket);
                }
                            
                return Result.success("售后工单分类更新成功");
            }
            return Result.error("售后工单分类更新失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("分类更新失败：" + e.getMessage());
        }
    }

    /**
     * 删除售后工单（管理员可删除所有，普通用户只能删除自己的）
     * @param id 工单 ID
     * @return 结果
     */
    @DeleteMapping("/delete/{id}")
    public Result deleteTicket(@PathVariable Integer id) {
        try {
            // 先获取工单信息
            Ticket ticket = ticketService.getTicketById(id);
            if (ticket == null) {
                return Result.error("工单不存在");
            }
            
            // 从请求头获取 Token
            String token = request.getHeader("Authorization");
            if (token == null || token.isEmpty()) {
                return Result.error("未授权访问");
            }
            
            // 从 Token 中解析用户 ID 和角色
            Integer currentUserId = jwtUtils.getUserIdFromToken(token);
            if (currentUserId == null) {
                return Result.error("无效的 Token");
            }
            
            String userRole = jwtUtils.getUserRoleFromToken(token);
            
            // 管理员可以删除所有工单，普通用户只能删除自己的
            if (!"ADMIN".equals(userRole) && !currentUserId.equals(ticket.getUserId())) {
                return Result.error("只能删除自己创建的售后工单");
            }
            
            boolean success = ticketService.deleteTicket(id);
            if (success) {
                return Result.success("售后工单删除成功");
            }
            return Result.error("售后工单删除失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("工单删除失败：" + e.getMessage());
        }
    }

    /**
     * 添加工单记录
     * @param record 工单记录对象
     * @return 结果
     */
    @PostMapping("/record/add")
    public Result addTicketRecord(@RequestBody TicketRecord record) {
        try {
            Integer recordId = ticketService.addTicketRecord(record);
            if (recordId != null) {
                return Result.success("记录添加成功");
            }
            return Result.error("记录添加失败");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("记录添加失败：" + e.getMessage());
        }
    }

    /**
     * 获取工单记录列表
     * @param ticketId 工单 ID
     * @return 结果
     */
    @GetMapping("/record/{ticketId}")
    public Result getTicketRecords(@PathVariable Integer ticketId) {
        try {
            List<TicketRecord> records = ticketService.getTicketRecords(ticketId);
            if (!canAccessTicket(ticketService.getTicketById(ticketId), currentUserId(), currentRole())) {
                return Result.error(403, "无权查看该工单记录");
            }
            return Result.success(records);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("查询失败：" + e.getMessage());
        }
    }
    
    /**
     * AI 自动分类售后工单
     * @param ticketNo 工单编号
     * @return 分类结果
     */
    @PostMapping("/auto-classify")
    public Result autoClassifyTicket(@RequestBody Map<String, String> params) {
        try {
            String ticketNo = params.get("ticketNo");
            if (ticketNo == null || ticketNo.isEmpty()) {
                return Result.error("售后工单编号不能为空");
            }
            
            // 调用 Python AI 服务进行分类
            String pythonAiUrl = pythonAiServiceUrl + "/api/classify-ticket";
            
            Map<String, String> requestBody = new HashMap<>();
            requestBody.put("ticket_no", ticketNo);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(requestBody, headers);
            
            ResponseEntity<Result> response = restTemplate.postForEntity(pythonAiUrl, entity, Result.class);
            
            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                Result result = response.getBody();
                if (result.getCode() == 200) {
                    // 分类成功，更新数据库
                    String rawCategory = (String) result.getData();
                    String category = TicketCategories.normalize(rawCategory);
                    if (category == null) {
                        return Result.error("AI 返回了非法分类标签，工单保留待分类");
                    }
                    
                    Ticket ticket = ticketService.getTicketByTicketNo(ticketNo);
                    if (ticket != null) {
                        ticket.setCategory(category);
                        if ("待分类".equals(ticket.getStatus())) {
                            ticket.setStatus("待派单");
                        }
                        ticketService.updateTicket(ticket);
                    }
                    
                    return Result.success(category);
                }
                return Result.error(result.getMessage());
            }
            
            return Result.error("AI 售后分类服务响应异常");
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("分类失败：" + e.getMessage());
        }
    }
    
    /**
     * 内部方法：调用 AI 分类并保存到数据库
     * @param ticketNo 工单编号
     */
    private void classifyAndSave(String ticketNo) {
        try {
            if (ticketNo == null || ticketNo.trim().isEmpty()) {
                return;
            }
            
            // 调用 Python AI 服务进行分类
            String pythonAiUrl = pythonAiServiceUrl + "/api/classify-ticket";
            
            Map<String, String> requestBody = new HashMap<>();
            requestBody.put("ticket_no", ticketNo);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(requestBody, headers);
            
            ResponseEntity<Result> response = restTemplate.postForEntity(pythonAiUrl, entity, Result.class);
            
            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                Result result = response.getBody();
                if (result.getCode() == 200) {
                    // 分类成功，更新数据库
                    String rawCategory = (String) result.getData();
                    String category = TicketCategories.normalize(rawCategory);
                    if (category == null) {
                        return;
                    }
                    
                    Ticket ticket = ticketService.getTicketByTicketNo(ticketNo);
                    if (ticket != null) {
                        ticket.setCategory(category);
                        // 与异步分类保持一致：仅把“待分类”推进到“待派单”。
                        if ("待分类".equals(ticket.getStatus())) {
                            ticket.setStatus("待派单");
                        }
                        ticketService.updateTicket(ticket);
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 自动派单 - 批量为待派单工单分配处理员
     * @return 派单结果反馈
     */
    @PostMapping("/auto-assign")
    public Result autoAssignTickets() {
        try {
            String feedback = ticketService.autoAssignTickets();
            return Result.success(feedback);
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("自动派单失败：" + e.getMessage());
        }
    }

    /**
     * 质检通过 - 确认工单处理结果
     * @param params 包含 ticketId, rating(可选), comment
     * @return 结果
     */
    @PostMapping("/qc/approve")
    public Result qcApprove(@RequestBody Map<String, Object> params) {
        try {
            Integer ticketId = (Integer) params.get("ticketId");
            Integer rating = params.get("rating") != null ? (Integer) params.get("rating") : null;
            String comment = (String) params.get("comment");
            
            if (ticketId == null) {
                return Result.error("参数不完整");
            }
            
            // 获取当前质检员ID
            String token = request.getHeader("Authorization");
            Integer qcId = jwtUtils.getUserIdFromToken(token);
            
            boolean success = ticketService.qcApprove(ticketId, qcId, rating, comment);
            
            if (success) {
                return Result.success("质检通过");
            } else {
                return Result.error("质检失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("质检失败：" + e.getMessage());
        }
    }

    /**
     * 质检退回 - 打回重处理
     * @param params 包含 ticketId, comment
     * @return 结果
     */
    @PostMapping("/qc/reject")
    public Result qcReject(@RequestBody Map<String, Object> params) {
        try {
            Integer ticketId = (Integer) params.get("ticketId");
            String comment = (String) params.get("comment");
            
            if (ticketId == null) {
                return Result.error("参数不完整");
            }
            
            // 获取当前质检员ID
            String token = request.getHeader("Authorization");
            Integer qcId = jwtUtils.getUserIdFromToken(token);
            
            boolean success = ticketService.qcReject(ticketId, qcId, comment);
            
            if (success) {
                return Result.success("已退回重处理");
            } else {
                return Result.error("退回失败");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return Result.error("退回失败：" + e.getMessage());
        }
    }
}

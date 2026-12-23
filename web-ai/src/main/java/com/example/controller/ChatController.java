package com.example.controller;

import com.example.pojo.Conversation;
import com.example.pojo.ConversationUser;
import com.example.pojo.Result;
import com.example.service.API.conversationAPI.ConversationService;
import com.example.service.API.conversationAPI.ConversationUserService;
import com.example.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * AI 客服聊天控制器
 */
@RestController
@RequestMapping("/ai")
public class ChatController {

    @Value("${python.ai.service.url:http://localhost:5000}")
    private String pythonAiServiceUrl;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private ConversationService conversationService;

    @Autowired
    private ConversationUserService conversationUserService;

    @Autowired
    private com.example.mapper.ConversationMapper.ChatHistoryMapper chatHistoryMapper;

    private Integer resolveUserId(String token) {
        return token == null ? null : jwtUtils.getUserIdFromToken(token);
    }

    private boolean ownsConversation(Integer userId, String conversationId) {
        return userId != null && conversationId != null
                && conversationUserService.findByUserIdAndConversationId(userId, conversationId) != null;
    }

    /**
     * 健康检查接口
     */
    @GetMapping("/health")
    public Result health() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "ok");
        return Result.success(response);
    }

    /**
     * 聊天接口 - 代理到 Python AI 服务
     */
    @PostMapping("/chat")
    public Result chat(@RequestBody Map<String, Object> request,
                       @RequestHeader(value = "Authorization", required = false) String token) {
        try {
            // 角色从 JWT 中解析，客户端不能通过修改 ai_id 越权调用管理端 Agent
            Integer userId = token != null ? jwtUtils.getUserIdFromToken(token) : null;
            String role = token != null ? jwtUtils.getUserRoleFromToken(token) : null;
            if (userId == null) {
                return Result.error(401, "请先登录");
            }
            String aiId = ("ADMIN".equals(role) || "HANDLER".equals(role))
                    ? "admin_ticket_assistant"
                    : "ai_assistant";

            // 构建请求参数
            Map<String, Object> aiRequest = new HashMap<>();
            aiRequest.put("question", request.getOrDefault("question", "")); /* 问题 */
            aiRequest.put("user_id", userId != null ? String.valueOf(userId) : "default_user"); /* 用户 ID */
            aiRequest.put("ai_id", aiId); /* AI ID */
            String conversationId = (String) request.getOrDefault("conversation_id", ""); /* 会话 ID */
            if (conversationId != null && !conversationId.trim().isEmpty()
                    && !ownsConversation(userId, conversationId)) {
                return Result.error(403, "无权访问该会话");
            }
            aiRequest.put("conversation_id", conversationId); /* 会话 ID */

            // 设置请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(aiRequest, headers);

            // 调用 Python AI 服务
            ResponseEntity<Map> response = restTemplate.postForEntity(
                pythonAiServiceUrl + "/ai/chat",
                entity,
                Map.class
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                Map<String, Object> responseBody = response.getBody();
                if (responseBody != null && Boolean.TRUE.equals(responseBody.get("success"))) {
                    Map<String, Object> data = (Map<String, Object>) responseBody.get("data");
                    
                    // 使用 AI 服务返回的 conversation_id 保存会话（新会话也能被记录）
                    String returnedConversationId = data != null
                            ? (String) data.get("conversation_id")
                            : null;
                    if (returnedConversationId != null && !returnedConversationId.isEmpty() && userId != null) {
                        try {
                            Conversation conversation = new Conversation();
                            conversation.setId(returnedConversationId);
                            conversation.setTitle((String) data.getOrDefault("title", "新对话"));
                            conversation.setAiId(aiId);
                            conversationService.create(conversation);

                            // 保存用户与对话的关联关系
                            conversationUserService.create(userId, returnedConversationId);
                        } catch (Exception e) {
                            // AI 侧已保存消息，Java 侧镜像失败不影响本次回答
                        }
                    }
                    
                    return Result.success(data);
                } else {
                    String errorMsg = responseBody != null ? 
                        String.valueOf(responseBody.getOrDefault("error", "AI 服务返回失败")) : 
                        "AI 服务返回失败";
                    return Result.error(errorMsg);
                }
            } else {
                return Result.error("AI 服务响应失败：" + response.getStatusCode());
            }

        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "调用 AI 服务失败：" + e.getMessage());
        }
    }

    /**
     * 获取历史对话记录
     */
    @GetMapping("/history")
    public Result getHistory(@RequestParam(required = false) String conversation_id,
                             @RequestParam(required = false) Integer user_id,
                             @RequestHeader(value = "Authorization", required = false) String token) {
        try {
            // 身份只来自已验签 JWT；user_id 查询参数仅为兼容旧前端保留，不再信任。
            Integer authenticatedUserId = resolveUserId(token);
            if (authenticatedUserId == null) {
                return Result.error(401, "请先登录");
            }
            // 如果没有传入 conversation_id 或为"all",返回对话列表
            if (conversation_id == null || "all".equals(conversation_id)) {
                return getAllConversations(authenticatedUserId);
            }
            if (!ownsConversation(authenticatedUserId, conversation_id)) {
                return Result.error(403, "无权访问该会话");
            }
            
            // 直接从数据库读取消息
            List<Map<String, Object>> messages = chatHistoryMapper.getMessagesByConversationId(conversation_id);
            
            // 转换消息格式：speaker -> role
            List<Map<String, Object>> formattedMessages = new ArrayList<>();
            for (Map<String, Object> msg : messages) {
                Map<String, Object> formattedMsg = new HashMap<>();
                
                // 转换 speaker 为 role
                String speaker = (String) msg.get("speaker");
                if ("user".equals(speaker)) {
                    formattedMsg.put("role", "user");
                } else if ("ai".equals(speaker)) {
                    formattedMsg.put("role", "assistant");
                } else {
                    formattedMsg.put("role", speaker != null ? speaker : "assistant");
                }
                
                // 复制 content
                formattedMsg.put("content", msg.get("content"));
                
                // 格式化时间
                Object timestamp = msg.get("timestamp");
                if (timestamp != null) {
                    // timestamp 可能是 LocalDateTime 或 Timestamp
                    String timeStr;
                    if (timestamp instanceof java.time.LocalDateTime) {
                        java.time.LocalDateTime ldt = (java.time.LocalDateTime) timestamp;
                        timeStr = String.format("%02d:%02d", ldt.getHour(), ldt.getMinute());
                    } else if (timestamp instanceof java.sql.Timestamp) {
                        java.sql.Timestamp ts = (java.sql.Timestamp) timestamp;
                        java.time.LocalDateTime ldt = ts.toLocalDateTime();
                        timeStr = String.format("%02d:%02d", ldt.getHour(), ldt.getMinute());
                    } else {
                        timeStr = java.time.LocalTime.now().toString().substring(0, 5);
                    }
                    formattedMsg.put("time", timeStr);
                } else {
                    formattedMsg.put("time", java.time.LocalTime.now().toString().substring(0, 5));
                }
                
                formattedMessages.add(formattedMsg);
            }
            
            // 构建返回数据
            Map<String, Object> resultData = new HashMap<>();
            resultData.put("messages", formattedMessages);
            
            return Result.success(resultData);

        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "获取历史记录失败：" + e.getMessage());
        }
    }

    /**
     * 获取所有对话列表
     */
    private Result getAllConversations(Integer userId) {
        try {
            // 如果传入了 user_id，返回该用户的历史对话
            if (userId != null) {
                List<ConversationUser> conversationUsers = conversationUserService.findByUserId(userId);
                List<Map<String, Object>> conversations = new ArrayList<>();
                
                for (ConversationUser cu : conversationUsers) {
                    Conversation conversation = conversationService.findById(cu.getConversationId());
                    if (conversation != null) {
                        Map<String, Object> convMap = new HashMap<>();
                        convMap.put("id", conversation.getId());
                        convMap.put("title", conversation.getTitle() != null ? conversation.getTitle() : "新对话");
                        convMap.put("ai_id", conversation.getAiId());
                        convMap.put("created_at", conversation.getCreatedAt() != null ? 
                            conversation.getCreatedAt().toString() : null);
                        convMap.put("updated_at", conversation.getUpdatedAt() != null ? 
                            conversation.getUpdatedAt().toString() : null);
                        conversations.add(convMap);
                    }
                }
                
                Map<String, Object> result = new HashMap<>();
                result.put("conversations", conversations);
                return Result.success(result);
            }
            
            // 没有传入 user_id，调用 Python AI 服务获取所有对话列表
            // 设置请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<Void> entity = new HttpEntity<>(headers);

            // 调用 Python AI 服务获取所有对话列表
            ResponseEntity<Map> response = restTemplate.exchange(
                pythonAiServiceUrl + "/ai/history?conversation_id=all",
                HttpMethod.GET,
                entity,
                Map.class
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                Map<String, Object> responseBody = response.getBody();
                if (responseBody != null && Boolean.TRUE.equals(responseBody.get("success"))) {
                    return Result.success(responseBody.get("data"));
                } else {
                    // 如果 Python 服务不支持，返回空列表
                    Map<String, Object> emptyData = new HashMap<>();
                    emptyData.put("conversations", new ArrayList<>());
                    return Result.success(emptyData, "暂无历史对话");
                }
            } else {
                // 返回空列表
                Map<String, Object> emptyData = new HashMap<>();
                emptyData.put("conversations", new ArrayList<>());
                return Result.success(emptyData, "暂无历史对话");
            }

        } catch (Exception e) {
            e.printStackTrace();
            // 返回空列表
            Map<String, Object> emptyData = new HashMap<>();
            emptyData.put("conversations", new ArrayList<>());
            return Result.success(emptyData, "暂无历史对话");
        }
    }

    /**
     * 删除历史对话记录
     */
    @RequestMapping(value = "/history", method = RequestMethod.DELETE)
    public Result deleteHistory(@RequestBody Map<String, Object> request,
                                @RequestHeader(value = "Authorization", required = false) String token) {
        try {
            // 获取会话 ID
            String conversationId = (String) request.get("conversation_id");
            Integer userId = resolveUserId(token);
            
            // 验证参数
            if (conversationId == null || conversationId.trim().isEmpty()) {
                return Result.error("conversation_id 不能为空");
            }
            if (userId == null) {
                return Result.error(401, "请先登录");
            }
            if (!ownsConversation(userId, conversationId)) {
                return Result.error(403, "无权删除该会话");
            }

            // 设置请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            // 构建请求体
            Map<String, Object> deleteRequest = new HashMap<>();
            deleteRequest.put("conversation_id", conversationId);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(deleteRequest, headers);

            // 调用 Python AI 服务
            ResponseEntity<Map> response = restTemplate.exchange(
                pythonAiServiceUrl + "/ai/history",
                HttpMethod.DELETE,
                entity,
                Map.class
            );

            boolean pythonDeleted = false;
            if (response.getStatusCode().is2xxSuccessful()) {
                Map<String, Object> responseBody = response.getBody();
                if (responseBody != null && Boolean.TRUE.equals(responseBody.get("success"))) {
                    pythonDeleted = true;
                    String message = (String) responseBody.getOrDefault("message", "删除成功");
                    System.out.println("Python 服务删除成功：" + message);
                } else {
                    String errorMsg = responseBody != null ? 
                        String.valueOf(responseBody.getOrDefault("error", "Python 服务删除失败")) : 
                        "Python 服务删除失败";
                    System.err.println("Python 服务返回错误：" + errorMsg);
                }
            } else {
                System.err.println("Python 服务响应失败：" + response.getStatusCode());
            }
            
            // 无论 Python 服务是否成功，都删除本地数据库记录
            if (userId != null) {
                System.out.println("删除数据库记录：user_id=" + userId + ", conversation_id=" + conversationId);
                conversationUserService.delete(userId, conversationId);
            }
            conversationService.delete(conversationId);
            
            return Result.success(null, "删除成功");

        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "删除历史记录失败：" + e.getMessage());
        }
    }

    /**
     * 更新对话标题
     */
    @PutMapping("/history/rename")
    public Result renameConversation(@RequestBody Map<String, Object> request,
                                     @RequestHeader(value = "Authorization", required = false) String token) {
        try {
            String conversationId = (String) request.get("conversation_id");
            String title = (String) request.get("title");
            Integer userId = resolveUserId(token);
            
            if (conversationId == null || conversationId.trim().isEmpty()) {
                return Result.error("conversation_id 不能为空");
            }
            
            if (title == null) {
                return Result.error("标题不能为空");
            }
            if (userId == null) {
                return Result.error(401, "请先登录");
            }
            if (!ownsConversation(userId, conversationId)) {
                return Result.error(403, "无权修改该会话");
            }

            // 设置请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            // 构建请求体
            Map<String, Object> renameRequest = new HashMap<>();
            renameRequest.put("conversation_id", conversationId);
            renameRequest.put("title", title);

            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(renameRequest, headers);

            // 调用 Python AI 服务
            ResponseEntity<Map> response = restTemplate.exchange(
                pythonAiServiceUrl + "/ai/history/rename",
                HttpMethod.PUT,
                entity,
                Map.class
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                Map<String, Object> responseBody = response.getBody();
                if (responseBody != null && Boolean.TRUE.equals(responseBody.get("success"))) {
                    // 同时更新数据库中的标题
                    conversationService.updateTitle(conversationId, title);
                    
                    return Result.success(null, "标题已更新");
                } else {
                    String errorMsg = responseBody != null ? 
                        String.valueOf(responseBody.getOrDefault("error", "更新标题失败")) : 
                        "更新标题失败";
                    return Result.error(errorMsg);
                }
            } else {
                return Result.error("AI 服务响应失败：" + response.getStatusCode());
            }

        } catch (Exception e) {
            e.printStackTrace();
            return Result.error(500, "更新标题失败：" + e.getMessage());
        }
    }
}

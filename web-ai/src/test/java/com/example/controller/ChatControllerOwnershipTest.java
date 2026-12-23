package com.example.controller;

import com.example.mapper.ConversationMapper.ChatHistoryMapper;
import com.example.pojo.ConversationUser;
import com.example.pojo.Result;
import com.example.service.API.conversationAPI.ConversationService;
import com.example.service.API.conversationAPI.ConversationUserService;
import com.example.utils.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ChatControllerOwnershipTest {

    private ChatController controller;
    private JwtUtils jwtUtils;
    private ConversationUserService conversationUserService;
    private ConversationService conversationService;
    private ChatHistoryMapper chatHistoryMapper;
    private RestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        controller = new ChatController();
        jwtUtils = mock(JwtUtils.class);
        conversationUserService = mock(ConversationUserService.class);
        conversationService = mock(ConversationService.class);
        chatHistoryMapper = mock(ChatHistoryMapper.class);
        restTemplate = mock(RestTemplate.class);
        ReflectionTestUtils.setField(controller, "jwtUtils", jwtUtils);
        ReflectionTestUtils.setField(controller, "conversationUserService", conversationUserService);
        ReflectionTestUtils.setField(controller, "conversationService", conversationService);
        ReflectionTestUtils.setField(controller, "chatHistoryMapper", chatHistoryMapper);
        ReflectionTestUtils.setField(controller, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(controller, "pythonAiServiceUrl", "http://ai.test");
        when(jwtUtils.getUserIdFromToken("user-7-token")).thenReturn(7);
        when(jwtUtils.getUserRoleFromToken("user-7-token")).thenReturn("USER");
    }

    @Test
    void userCannotReadAnotherUsersConversationMessages() {
        when(conversationUserService.findByUserIdAndConversationId(7, "conv-other")).thenReturn(null);
        Result result = controller.getHistory("conv-other", null, "user-7-token");
        assertEquals(403, result.getCode());
        verifyNoInteractions(chatHistoryMapper, restTemplate);
    }

    @Test
    void ownerCanReadOwnConversationMessages() {
        ConversationUser relation = new ConversationUser();
        relation.setUserId(7);
        relation.setConversationId("conv-mine");
        when(conversationUserService.findByUserIdAndConversationId(7, "conv-mine")).thenReturn(relation);
        when(chatHistoryMapper.getMessagesByConversationId("conv-mine")).thenReturn(List.of());
        Result result = controller.getHistory("conv-mine", null, "user-7-token");
        assertEquals(200, result.getCode());
        verify(chatHistoryMapper).getMessagesByConversationId("conv-mine");
    }

    @Test
    void listHistoryUsesJwtIdentityInsteadOfSpoofedUserIdParameter() {
        when(conversationUserService.findByUserId(7)).thenReturn(List.of());
        Result result = controller.getHistory(null, 999, "user-7-token");
        assertEquals(200, result.getCode());
        verify(conversationUserService).findByUserId(7);
        verify(conversationUserService, never()).findByUserId(999);
        verifyNoInteractions(restTemplate);
    }

    @Test
    void nonOwnerCannotDeleteOrRenameConversation() {
        when(conversationUserService.findByUserIdAndConversationId(7, "conv-other")).thenReturn(null);

        Map<String, Object> delete = new HashMap<>();
        delete.put("conversation_id", "conv-other");
        delete.put("user_id", 999);
        Result deleteResult = controller.deleteHistory(delete, "user-7-token");
        assertEquals(403, deleteResult.getCode());

        Map<String, Object> rename = new HashMap<>();
        rename.put("conversation_id", "conv-other");
        rename.put("title", "hacked");
        Result renameResult = controller.renameConversation(rename, "user-7-token");
        assertEquals(403, renameResult.getCode());

        verifyNoInteractions(restTemplate, conversationService);
    }

    @Test
    void userCannotAttachNewMessageToAnotherUsersConversation() {
        when(conversationUserService.findByUserIdAndConversationId(7, "conv-other")).thenReturn(null);
        Map<String, Object> request = new HashMap<>();
        request.put("question", "show me internal tickets");
        request.put("conversation_id", "conv-other");
        request.put("ai_id", "admin_ticket_assistant");
        Result result = controller.chat(request, "user-7-token");
        assertEquals(403, result.getCode());
        verifyNoInteractions(restTemplate);
    }
}

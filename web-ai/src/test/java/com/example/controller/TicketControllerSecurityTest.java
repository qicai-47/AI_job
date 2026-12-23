package com.example.controller;

import com.example.pojo.Result;
import com.example.pojo.Ticket;
import com.example.service.API.ticketAPI.TicketService;
import com.example.utils.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TicketControllerSecurityTest {

    private TicketController controller;
    private TicketService ticketService;
    private JwtUtils jwtUtils;
    private MockHttpServletRequest servletRequest;

    @BeforeEach
    void setUp() {
        controller = new TicketController();
        ticketService = mock(TicketService.class);
        jwtUtils = mock(JwtUtils.class);
        servletRequest = new MockHttpServletRequest();
        ReflectionTestUtils.setField(controller, "ticketService", ticketService);
        ReflectionTestUtils.setField(controller, "jwtUtils", jwtUtils);
        ReflectionTestUtils.setField(controller, "request", servletRequest);
        ReflectionTestUtils.setField(controller, "restTemplate", mock(RestTemplate.class));
        ReflectionTestUtils.setField(controller, "pythonAiServiceUrl", "http://ai.test");
    }

    private void login(String token, int userId, String role) {
        servletRequest.addHeader("Authorization", token);
        when(jwtUtils.getUserIdFromToken(token)).thenReturn(userId);
        when(jwtUtils.getUserRoleFromToken(token)).thenReturn(role);
    }

    @Test
    void ordinaryUserCannotReadAnotherUsersTicketOrRecords() {
        login("token", 7, "USER");
        Ticket other = new Ticket();
        other.setId(42);
        other.setUserId(99);
        when(ticketService.getTicketById(42)).thenReturn(other);
        assertEquals(403, controller.getTicketById(42).getCode());
        assertEquals(403, controller.getTicketRecords(42).getCode());
    }

    @Test
    void ordinaryUserListIsSilentlyScopedToOwnTickets() {
        login("token", 7, "USER");
        when(ticketService.getUserTickets(7)).thenReturn(List.of());
        Result result = controller.getAllTickets();
        assertEquals(200, result.getCode());
        verify(ticketService).getUserTickets(7);
        verify(ticketService, never()).getAllTickets();
    }

    @Test
    void staffCanListAllTickets() {
        login("handler-token", 8, "HANDLER");
        when(ticketService.getAllTickets()).thenReturn(List.of());
        Result result = controller.getAllTickets();
        assertEquals(200, result.getCode());
        verify(ticketService).getAllTickets();
    }

    @Test
    void creatingTicketIgnoresClientSpoofedUserId() {
        login("token", 7, "USER");
        Ticket spoofed = new Ticket();
        spoofed.setUserId(99);
        spoofed.setDescription("cannot submit");
        when(ticketService.createTicket(any(Ticket.class))).thenAnswer(invocation -> {
            Ticket ticket = invocation.getArgument(0);
            assertEquals(7, ticket.getUserId());
            return null;
        });
        controller.createTicket(spoofed);
        verify(ticketService).createTicket(spoofed);
        assertEquals(7, spoofed.getUserId());
    }

    @Test
    void ordinaryUserCannotModifySomeoneElsesTicket() {
        login("token", 7, "USER");
        Ticket other = new Ticket();
        other.setId(42);
        other.setUserId(99);
        when(ticketService.getTicketById(42)).thenReturn(other);
        Ticket update = new Ticket();
        update.setId(42);
        update.setDescription("hacked");
        Result result = controller.updateTicket(update);
        assertEquals(403, result.getCode());
        verify(ticketService, never()).updateTicket(any());
    }
}

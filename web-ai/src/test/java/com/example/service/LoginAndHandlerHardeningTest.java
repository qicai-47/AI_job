package com.example.service;

import com.example.mapper.TicketMapper.TicketHandlerMapper;
import com.example.mapper.UserMapper.UserMapper;
import com.example.mapper.UserMapper.UserRegisterMapper;
import com.example.pojo.Loginlnof;
import com.example.pojo.TicketHandler;
import com.example.pojo.User;
import com.example.service.impl.login.UserServiceImpl;
import com.example.service.impl.ticket.TicketHandlerServiceImpl;
import com.example.service.impl.ticket.TicketServiceImpl;
import com.example.utils.JwtUtils;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LoginAndHandlerHardeningTest {

    @Test
    void loginAndUserListNeverExposePasswordHashes() {
        UserMapper mapper = mock(UserMapper.class);
        JwtUtils jwt = mock(JwtUtils.class);
        UserServiceImpl service = new UserServiceImpl();
        ReflectionTestUtils.setField(service, "userMapper", mapper);
        ReflectionTestUtils.setField(service, "jwtUtils", jwt);
        String hash = new BCryptPasswordEncoder().encode("correct-password");
        User stored = new User();
        stored.setId(1);
        stored.setUsername("alice");
        stored.setEmail("alice@example.com");
        stored.setPassword(hash);
        stored.setRole("USER");
        when(mapper.findByUsername("alice")).thenReturn(stored);
        when(jwt.generateToken(any())).thenReturn("signed-jwt");

        User request = new User();
        request.setUsername("alice");
        request.setPassword("correct-password");
        Loginlnof result = service.login(request);
        assertNotNull(result);
        assertNull(result.getPassword());
        assertEquals("signed-jwt", result.getToken());

        when(mapper.findAll()).thenReturn(List.of(stored));
        assertNull(service.getAllUsers().get(0).getPassword());
    }

    @Test
    void handlerLoadUsesUserIdNotHandlerPrimaryKey() {
        TicketHandlerServiceImpl handlerService = mock(TicketHandlerServiceImpl.class);
        TicketServiceImpl service = new TicketServiceImpl();
        ReflectionTestUtils.setField(service, "handlerService", handlerService);
        TicketHandler handler = new TicketHandler();
        handler.setId(3);
        handler.setUserId(88L);
        handler.setCurrentTickets(2);
        when(handlerService.getHandlerByUserId(88L)).thenReturn(handler);
        when(handlerService.updateHandler(any())).thenReturn(true);

        ReflectionTestUtils.invokeMethod(service, "incrementHandlerCurrentTickets", 88);
        assertTrue(handler.getCurrentTickets() == 3);
        verify(handlerService, never()).getHandlerById(88);

        ReflectionTestUtils.invokeMethod(service, "decrementHandlerCurrentTickets", 88);
        assertTrue(handler.getCurrentTickets() == 2);
        verify(handlerService, never()).getHandlerById(88);
    }
}

package com.example.filter;

import com.example.utils.JwtUtils;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TokenFilterTest {

    private JwtUtils jwtUtils;
    private TokenFilter filter;

    @BeforeEach
    void setUp() {
        jwtUtils = mock(JwtUtils.class);
        filter = new TokenFilter();
        ReflectionTestUtils.setField(filter, "jwtUtils", jwtUtils);
    }

    private MockHttpServletResponse run(String method, String uri, String token, String role)
            throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        if (token != null) {
            request.addHeader("Authorization", token);
            when(jwtUtils.validateToken(token)).thenReturn(true);
            when(jwtUtils.getUserRoleFromToken(token)).thenReturn(role);
            when(jwtUtils.getUserIdFromToken(token)).thenReturn(7);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void publicLoginPageNeedsNoToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/login/login.html");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        assertNotNull(chain.getRequest());
        assertEquals(200, response.getStatus());
    }

    @Test
    void missingAndInvalidTokensAreRejected() throws Exception {
        MockHttpServletResponse missing = run("GET", "/ticket/list", null, null);
        assertEquals(401, missing.getStatus());

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/ticket/list");
        request.addHeader("Authorization", "bad-token");
        when(jwtUtils.validateToken("bad-token")).thenReturn(false);
        MockHttpServletResponse invalid = new MockHttpServletResponse();
        filter.doFilter(request, invalid, new MockFilterChain());
        assertEquals(401, invalid.getStatus());
    }

    @Test
    void ordinaryUserCannotEscalateThroughRoleManagement() throws Exception {
        MockHttpServletResponse response = run("PUT", "/login/updateRole", "user-token", "USER");
        assertEquals(403, response.getStatus());
        assertEquals(true, response.getContentAsString().contains("无权访问"));
    }

    @Test
    void adminOnlyEndpointsRejectOtherRolesAndAllowAdmin() throws Exception {
        for (String uri : new String[]{"/login/list", "/login/delete/1", "/handler/list",
                "/ticket/auto-assign", "/ticket/update-category"}) {
            assertEquals(403, run("POST", uri, "handler-token", "HANDLER").getStatus(), uri);
            assertEquals(403, run("POST", uri, "qc-token", "QC").getStatus(), uri);
        }
        MockHttpServletRequest adminRequest = new MockHttpServletRequest("GET", "/login/list");
        adminRequest.addHeader("Authorization", "admin-token");
        when(jwtUtils.validateToken("admin-token")).thenReturn(true);
        when(jwtUtils.getUserRoleFromToken("admin-token")).thenReturn("ADMIN");
        when(jwtUtils.getUserIdFromToken("admin-token")).thenReturn(1);
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse adminResponse = new MockHttpServletResponse();
        filter.doFilter(adminRequest, adminResponse, chain);
        assertNotNull(chain.getRequest());
        assertEquals(200, adminResponse.getStatus());
    }

    @Test
    void qualityControlOperationsRequireQcRole() throws Exception {
        assertEquals(403, run("POST", "/ticket/qc/approve", "admin-token", "ADMIN").getStatus());
        assertEquals(403, run("POST", "/ticket/qc/reject", "user-token", "USER").getStatus());
        assertEquals(200, run("POST", "/ticket/qc/approve", "qc-token", "QC").getStatus());
    }

    @Test
    void ordinaryTicketListingRemainsAvailableForControllerScopedFiltering() throws Exception {
        assertEquals(200, run("GET", "/ticket/list", "user-token", "USER").getStatus());
    }

    @Test
    void rolePolicyIsExplicitForPrivilegedRoutes() {
        assertEquals(java.util.Set.of("ADMIN"), TokenFilter.requiredRoles("PUT", "/login/updateRole"));
        assertEquals(java.util.Set.of("QC"), TokenFilter.requiredRoles("POST", "/ticket/qc/approve"));
        assertEquals(java.util.Set.of("ADMIN", "HANDLER"),
                TokenFilter.requiredRoles("POST", "/ticket/auto-classify"));
        assertNull(TokenFilter.requiredRoles("GET", "/ai/history"));
    }
}

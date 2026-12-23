package com.example.filter;

import com.example.utils.JwtUtils;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.Set;



/**
 * JWT 认证过滤器
 */
@WebFilter(filterName = "demoFilter", urlPatterns = "/*")
@Component
public class TokenFilter implements Filter {

    private static final Set<String> ADMIN_ONLY = Set.of("ADMIN");
    private static final Set<String> ADMIN_OR_HANDLER = Set.of("ADMIN", "HANDLER");
    private static final Set<String> QC_ONLY = Set.of("QC");

    @Autowired
    private JwtUtils jwtUtils;

    /**
     * 服务端角色策略：返回 null 表示任意已登录角色可访问（资源归属仍由业务层校验）。
     * 仅隐藏前端按钮不是授权；这里对明确的特权接口做第一道强制校验。
     */
    static Set<String> requiredRoles(String method, String requestURI) {
        // 用户管理：查看所有用户、删除用户、修改角色只允许管理员。
        if (requestURI.equals("/login/list")
                || requestURI.startsWith("/login/delete/")
                || requestURI.equals("/login/updateRole")) {
            return ADMIN_ONLY;
        }
        // 处理员档案及派单管理目前仅管理端使用。
        if (requestURI.equals("/handler") || requestURI.startsWith("/handler/")) {
            return ADMIN_ONLY;
        }
        if (requestURI.equals("/ticket/auto-assign")
                || requestURI.equals("/ticket/update-category")
                || requestURI.startsWith("/attachment/batch/delete")) {
            return ADMIN_ONLY;
        }
        // 质检操作只能由质检员执行，管理员不能越过质检角色直接操作。
        if (requestURI.startsWith("/ticket/qc/")) {
            return QC_ONLY;
        }
        // 人工触发/重跑 AI 分类、写工单记录属于处理端操作。
        if (requestURI.equals("/ticket/auto-classify")
                || requestURI.equals("/ticket/record/add")) {
            return ADMIN_OR_HANDLER;
        }
        return null;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        // 获取请求头中的 Token
        String token = httpRequest.getHeader("Authorization");
        
        // 当前请求路径
        String requestURI = httpRequest.getRequestURI();

        // 登录、注册等公开接口直接放行
        if (requestURI.endsWith("/login/login")
                || requestURI.endsWith("/login/sendCode")
                || requestURI.endsWith("/login/checkUsername")
                || requestURI.endsWith("/login/register")
                || requestURI.endsWith("/login/verifyEmail")
                || requestURI.endsWith("/login/resetPassword")
                || requestURI.endsWith("/login/login.html")
                || requestURI.endsWith("/login/register.html")
                || requestURI.endsWith("/login/forget-password.html")
                || requestURI.equals("/")
                || requestURI.endsWith("/index.html")
                // 放行所有前端静态页面；/ticket/create 等接口仍需 Token
                || requestURI.endsWith(".html")
                || requestURI.startsWith("/lib/")
                || requestURI.endsWith("/favicon.ico")
                || requestURI.contains("/.well-known/")
                || requestURI.equals("/api/health")
                || requestURI.equals("/health")) {
            chain.doFilter(request, response);
            return;
        }
        
        // 处理 OPTIONS 预检请求
        if ("OPTIONS".equalsIgnoreCase(httpRequest.getMethod())) {
            // 如果是 /api/ticket、/api/attachment、/api/history 或 /ai/history 的 OPTIONS 请求且 Token 有效，返回 204
            if ((requestURI.startsWith("/api/ticket") || requestURI.startsWith("/api/attachment") 
                 || requestURI.startsWith("/api/history") || requestURI.startsWith("/ai/history"))
                && StringUtils.hasText(token)
                && jwtUtils.validateToken(token)) {
                httpResponse.setStatus(204);  // 设置 204 No Content
                return;
            }
            // 其他 OPTIONS 请求直接放行
            chain.doFilter(request, response);
            return;
        }

        // 检查 Token 是否存在
        if (!StringUtils.hasText(token)) {
            httpResponse.setStatus(401);
            httpResponse.setContentType("application/json;charset=UTF-8");
            httpResponse.getWriter().write("{\"code\":401,\"message\":\"未登录，请先登录\",\"data\":null}");
            return;
        }

        // 验证 Token 是否有效
        boolean isValid = jwtUtils.validateToken(token);
        if (!isValid) {
            httpResponse.setStatus(401);
            httpResponse.setContentType("application/json;charset=UTF-8");
            httpResponse.getWriter().write("{\"code\":401,\"message\":\"Token 无效或已过期\",\"data\":null}");
            return;
        }

        String role = jwtUtils.getUserRoleFromToken(token);
        Set<String> allowedRoles = requiredRoles(httpRequest.getMethod(), requestURI);
        if (allowedRoles != null && (role == null || !allowedRoles.contains(role))) {
            httpResponse.setStatus(403);
            httpResponse.setContentType("application/json;charset=UTF-8");
            httpResponse.getWriter().write("{\"code\":403,\"message\":\"无权访问该接口\",\"data\":null}");
            return;
        }

        // 供控制器复用已验证的身份，避免信任请求参数中的 user_id / role。
        request.setAttribute("authenticatedUserId", jwtUtils.getUserIdFromToken(token));
        request.setAttribute("authenticatedRole", role);

        // Token 验证通过，继续执行后续操作
        chain.doFilter(request, response);
    }


}

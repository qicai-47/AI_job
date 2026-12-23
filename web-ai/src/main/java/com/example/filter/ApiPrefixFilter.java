package com.example.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 兼容前端使用的 /api 前缀。
 *
 * 原项目由 Nginx 将 /api/xxx 转发为后端 /xxx；直接启动 Spring Boot 时没有这层代理，
 * 这里把 /api 前缀去掉后再交给后续 Filter 和 Spring MVC。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiPrefixFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        String path = httpRequest.getRequestURI();

        if (path.equals("/api") || path.startsWith("/api/")) {
            String newPath = path.substring(4);
            HttpServletRequest wrapped = new HttpServletRequestWrapper(httpRequest) {
                @Override
                public String getRequestURI() {
                    return newPath;
                }

                @Override
                public String getServletPath() {
                    return newPath;
                }

                @Override
                public StringBuffer getRequestURL() {
                    StringBuffer url = new StringBuffer();
                    url.append(getScheme()).append("://").append(getServerName());
                    if (getServerPort() != 80 && getServerPort() != 443) {
                        url.append(':').append(getServerPort());
                    }
                    url.append(newPath);
                    return url;
                }
            };
            chain.doFilter(wrapped, response);
        } else {
            chain.doFilter(request, response);
        }
    }
}

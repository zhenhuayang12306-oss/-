package com.eldercare.common.sensitive;

import com.eldercare.security.LoginUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashSet;

/**
 * 动态脱敏上下文生命周期过滤器
 * 必须在 finally 块中执行 SensitiveContextHolder.clear()，防止 Tomcat 线程池复用引发串号与内存泄漏
 */
@Component
public class SensitiveContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof LoginUser loginUser) {
                SensitiveContext ctx = new SensitiveContext();
                ctx.setUserId(loginUser.getUserId());
                ctx.setRoles(loginUser.getRoles() != null ? new HashSet<>(loginUser.getRoles()) : new HashSet<>());
                ctx.setUserGridId(loginUser.getGridId());
                SensitiveContextHolder.set(ctx);
            }
            filterChain.doFilter(request, response);
        } finally {
            SensitiveContextHolder.clear();
        }
    }
}

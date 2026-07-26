package com.sellm.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 信任网关注入身份的鉴权过滤器(平台模式)。
 *
 * <p>网关 {@code JwtAuthGatewayFilter} 已完成 JWT 验签,并:先剥离外来 {@code X-User-*}
 * header 防伪造,再从 claims 注入 {@code X-User-Id / X-User-Name / X-User-Role / X-Org-Id}。
 * 本过滤器只信任这些注入值,构造与 {@link JwtAuthFilter} 完全同构的 {@link AuthPrincipal},
 * 使下游 {@code AccessGuard}/{@code @AuthenticationPrincipal}/Controller 无感知。
 *
 * <p><b>安全前提</b>:评估服务端口只允许网关访问(内网/安全组)。本过滤器不做"有 header 就信"
 * 之外的校验——真正的剥离与验签在网关。详见迁移设计 2026-06-28-assessment-agent-platform-integration。
 */
public class GatewayHeaderAuthFilter extends OncePerRequestFilter {

    static final String H_USER_ID = "X-User-Id";
    static final String H_USER_NAME = "X-User-Name";
    static final String H_USER_ROLE = "X-User-Role";
    static final String H_ORG_ID = "X-Org-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String username = trimToNull(request.getHeader(H_USER_NAME));
        String roleStr = trimToNull(request.getHeader(H_USER_ROLE));
        if (username != null && roleStr != null) {
            try {
                Long uid = parseLongOrNull(request.getHeader(H_USER_ID));
                Long org = parseLongOrNull(request.getHeader(H_ORG_ID));
                AuthPrincipal principal = new AuthPrincipal(uid, username, Role.valueOf(roleStr), org);
                var auth = new UsernamePasswordAuthenticationToken(
                    principal, null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + roleStr)));
                SecurityContextHolder.getContext().setAuthentication(auth);
            } catch (IllegalArgumentException e) {
                // role 非法(枚举值不存在) → 不设置认证,交授权层按未认证处理,避免 500
            }
        }
        chain.doFilter(request, response);
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static Long parseLongOrNull(String s) {
        String t = trimToNull(s);
        if (t == null) return null;
        try {
            return Long.valueOf(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

package com.sellm.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class GatewayHeaderAuthFilterTest {

    private final GatewayHeaderAuthFilter filter = new GatewayHeaderAuthFilter();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 合法网关header_认证成功且principal同构() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("X-User-Id", "42");
        req.addHeader("X-User-Name", "teacher01");
        req.addHeader("X-User-Role", "TEACHER");
        req.addHeader("X-Org-Id", "7");
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        AuthPrincipal p = (AuthPrincipal) auth.getPrincipal();
        assertThat(p.getUserId()).isEqualTo(42L);
        assertThat(p.getUsername()).isEqualTo("teacher01");
        assertThat(p.getRole()).isEqualTo(Role.TEACHER);
        assertThat(p.getOrgId()).isEqualTo(7L);
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_TEACHER");
        verify(chain).doFilter(org.mockito.ArgumentMatchers.eq(req), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void 无身份header_不设置认证() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void 非法角色_不设置认证而非抛500() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("X-User-Id", "1");
        req.addHeader("X-User-Name", "x");
        req.addHeader("X-User-Role", "ROOT");  // 枚举不存在
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void uid与orgId缺失或非数字_容错为null不阻断() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("X-User-Name", "parent01");
        req.addHeader("X-User-Role", "PARENT");
        // 无 X-User-Id / X-Org-Id
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        AuthPrincipal p = (AuthPrincipal) auth.getPrincipal();
        assertThat(p.getUserId()).isNull();
        assertThat(p.getOrgId()).isNull();
        assertThat(p.getRole()).isEqualTo(Role.PARENT);
    }
}

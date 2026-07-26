package com.sellm.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import jakarta.servlet.Filter;

@Configuration
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    /**
     * 鉴权来源:gateway(默认,平台模式,信任网关注入的 X-User-* header)
     * | jwt(过渡/单体直跑,服务自验 Authorization Bearer)。
     */
    @Value("${sellm.security.auth-source:gateway}")
    private String authSource;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                // 模型注册表内网拉取(供 smart-layer):部署侧只对内网开放,这里放行免登录
                .requestMatchers("/internal/**").permitAll()
                // 模型注册表后台管理:仅超管
                .requestMatchers("/api/admin/models/**").hasRole("SUPER_ADMIN")
                // 写评估/报告/IEP/诊断/训练周期:SUPER_ADMIN、TEACHER、MANAGER
                .requestMatchers(HttpMethod.POST, "/api/assessments/**", "/api/reports/**", "/api/ieps/**", "/api/diagnoses/**", "/api/training-cycles/**")
                    .hasAnyRole("SUPER_ADMIN", "TEACHER", "MANAGER")
                .requestMatchers(HttpMethod.PUT, "/api/assessments/**", "/api/reports/**", "/api/ieps/**", "/api/diagnoses/**", "/api/training-cycles/**")
                    .hasAnyRole("SUPER_ADMIN", "TEACHER", "MANAGER")
                // 儿童成长记录:读写所有已登录用户(含家长写自己孩子),行级权限在 controller 用 AccessGuard;
                // 须放在 /api/children/** 通配规则之前,否则会被 child 的 TEACHER/MANAGER 规则覆盖
                .requestMatchers(HttpMethod.POST, "/api/children/*/logs/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/children/*/logs/**").authenticated()
                // 评估媒体:上传/识别所有已登录用户(含家长传自己孩子),行级在 controller;放 child 通配前
                .requestMatchers(HttpMethod.POST, "/api/children/*/evaluation-media/**").authenticated()
                // 写 child:TEACHER、MANAGER;超管跨机构可管所有档案(行级 AccessGuard 仍把关)
                .requestMatchers(HttpMethod.POST, "/api/children/**").hasAnyRole("SUPER_ADMIN", "TEACHER", "MANAGER")
                .requestMatchers(HttpMethod.PUT, "/api/children/**").hasAnyRole("SUPER_ADMIN", "TEACHER", "MANAGER")
                .requestMatchers(HttpMethod.DELETE, "/api/children/**").hasAnyRole("SUPER_ADMIN", "TEACHER", "MANAGER")
                // 建账号:超管(建 MANAGER)+ 机构管理者(建 TEACHER/PARENT);具体角色能建什么由 controller 细分
                .requestMatchers(HttpMethod.POST, "/api/users/**").hasAnyRole("SUPER_ADMIN", "MANAGER")
                // 用户列表:超管看全部、管理者看本机构
                .requestMatchers(HttpMethod.GET, "/api/users").hasAnyRole("SUPER_ADMIN", "MANAGER")
                // 机构管理者:看本机构家长列表(比 /api/users 更具体,放其后但 path 不同不冲突)
                .requestMatchers(HttpMethod.GET, "/api/users/parents").hasRole("MANAGER")
                // 全角色改自己密码(任何登录用户);放在 /api/users/* 通配之前以正确命中
                .requestMatchers(HttpMethod.PUT, "/api/users/me/password").authenticated()
                // 老师:看分派给自己的待审家长 + 审核(通过/拒绝)
                .requestMatchers(HttpMethod.GET, "/api/users/pending").hasRole("TEACHER")
                .requestMatchers(HttpMethod.PUT, "/api/users/*/approve", "/api/users/*/reject").hasRole("TEACHER")
                // 机构管理者:微信家长激活流(看待激活 + 激活/拒绝);PUT 无通配兜底,须显式列防越权
                .requestMatchers(HttpMethod.GET, "/api/users/pending-wechat").hasRole("MANAGER")
                .requestMatchers(HttpMethod.PUT, "/api/users/*/activate-wechat", "/api/users/*/reject-wechat").hasRole("MANAGER")
                // 超管:编辑/软删用户(PUT/DELETE /api/users/{id});单段通配只命中 /{id},
                // 不命中 /me/password(两段)及上面已列的具体 PUT。无通配兜底须显式列防越权。
                .requestMatchers(HttpMethod.PUT, "/api/users/*/reset-password").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/users/*").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/users/*").hasRole("SUPER_ADMIN")
                // 机构端点:公开列表免登录(注册选机构),建机构/看全部限超管
                .requestMatchers(HttpMethod.GET, "/api/orgs/public").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/orgs/public/*/classes").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/orgs").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/orgs/batch").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/orgs/*").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/orgs/*").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/orgs").hasRole("SUPER_ADMIN")
                // 公开:班级下老师(注册选审核老师),免登录;放在 /api/classes 通配规则之前
                .requestMatchers(HttpMethod.GET, "/api/classes/public/*/teachers").permitAll()
                // 班级管理:超管/机构管理者(老师后续需读班级时再放开 GET);行级权限在 controller 控制
                .requestMatchers(HttpMethod.GET, "/api/classes/**").hasAnyRole("SUPER_ADMIN", "MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/classes/**").hasAnyRole("SUPER_ADMIN", "MANAGER")
                .requestMatchers(HttpMethod.PUT, "/api/classes/**").hasAnyRole("SUPER_ADMIN", "MANAGER")
                .requestMatchers(HttpMethod.DELETE, "/api/classes/**").hasAnyRole("SUPER_ADMIN", "MANAGER")
                // 量表库:写仅超管;读(列表/详情)所有已登录用户(评估时老师需动态取量表)
                .requestMatchers(HttpMethod.POST, "/api/scales/**").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/scales/**").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/scales/**").hasRole("SUPER_ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/scales/**").authenticated()
                // 其余 /api/** 需登录(GET 三角色都可,行级权限在 service 层用 AccessGuard 控制)
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            .exceptionHandling(e -> e
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .addFilterBefore(authFilter(), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * 按 {@code sellm.security.auth-source} 选择鉴权过滤器:
     * gateway → 信任网关注入的 X-User-* header;jwt → 服务自验 JWT(过渡)。
     * 两者产出同构的 AuthPrincipal,下游 RBAC/AccessGuard 无感知。
     */
    private Filter authFilter() {
        return "jwt".equalsIgnoreCase(authSource) ? jwtAuthFilter : new GatewayHeaderAuthFilter();
    }
}

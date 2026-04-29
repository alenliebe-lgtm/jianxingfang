package com.craftsman.config;

import com.craftsman.security.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Spring Security 配置类
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final UserDetailsService userDetailsService;
    private final CorsConfigurationSource corsConfigurationSource;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 启用CORS
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                // 禁用CSRF (使用JWT不需要)
                .csrf(AbstractHttpConfigurer::disable)
                // 配置请求授权规则
                .authorizeHttpRequests(auth -> auth
                        // ========== 公开接口 ==========
                        // 前台认证接口
                        .requestMatchers("/api/auth/**").permitAll()
                        // 管理员认证接口
                        .requestMatchers("/api/admin/auth/**").permitAll()
                        // 匠人查看自己的商品(需要认证，必须在 permitAll 之前)
                        .requestMatchers(HttpMethod.GET, "/api/products/my").hasRole("ARTISAN")
                        // 商品列表和详情(公开)
                        .requestMatchers(HttpMethod.GET, "/api/products/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()
                        // 热门匠人列表(公开)
                        .requestMatchers(HttpMethod.GET, "/api/users/artisans/popular").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/users/artisans/follows").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.GET, "/api/users/artisans/*/follow-status").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.POST, "/api/users/artisans/*/follow").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.DELETE, "/api/users/artisans/*/follow").hasAnyRole("CONSUMER", "ARTISAN")
                        // 社区动态(公开)
                        .requestMatchers(HttpMethod.GET, "/api/posts/**").permitAll()
                        // 游客提交定制需求(公开)
                        .requestMatchers(HttpMethod.POST, "/api/custom/requests/visitor").permitAll()
                        // 寻匠匹配查询(公开)
                        .requestMatchers(HttpMethod.POST, "/api/artisan/match").permitAll()

                        // ========== 定制需求接口 ==========
                        .requestMatchers(HttpMethod.POST, "/api/custom/requests").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.GET, "/api/custom/requests").hasAnyRole("CONSUMER", "ARTISAN")
                        // 更新定制状态（仅分配匠人或管理员）
                        .requestMatchers(HttpMethod.PUT, "/api/custom/requests/*/status")
                        .hasAnyRole("ARTISAN", "ADMIN")
                        // 方案提交(匠人)
                        .requestMatchers(HttpMethod.POST, "/api/custom/requests/*/proposals")
                        .hasRole("ARTISAN")
                        // 方案查询(消费者和匠人)
                        .requestMatchers(HttpMethod.GET, "/api/custom/requests/*/proposals")
                        .hasAnyRole("CONSUMER", "ARTISAN")
                        // 方案接受/拒绝(消费者)
                        .requestMatchers(HttpMethod.PUT, "/api/custom/proposals/*/accept")
                        .hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/custom/proposals/*/reject")
                        .hasAnyRole("CONSUMER", "ARTISAN")
                        // 匠人接受/拒绝需求邀请
                        .requestMatchers(HttpMethod.PUT, "/api/custom/requests/*/accept-invitation")
                        .hasRole("ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/custom/requests/*/reject-invitation")
                        .hasRole("ARTISAN")
                        // 聊天消息(消费者和匠人)
                        .requestMatchers("/api/chat/**").hasAnyRole("CONSUMER", "ARTISAN")

                        // ========== AI 推荐接口 ==========
                        .requestMatchers("/api/ai/**").hasAnyRole("CONSUMER", "ARTISAN")

                        // ========== 管理员专属接口 ==========
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")

                        // ========== 匠人专属接口 ==========
                        .requestMatchers(HttpMethod.POST, "/api/products").hasRole("ARTISAN")
                        .requestMatchers(HttpMethod.POST, "/api/files/products").hasAnyRole("ARTISAN", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/files/community").hasRole("ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/products/**").hasRole("ARTISAN")
                        .requestMatchers(HttpMethod.POST, "/api/messages/proposal").hasRole("ARTISAN")
                        .requestMatchers(HttpMethod.POST, "/api/custom/designs").hasRole("ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/ship").hasRole("ARTISAN")
                        .requestMatchers(HttpMethod.POST, "/api/posts").hasRole("ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/posts/*").hasRole("ARTISAN")
                        .requestMatchers(HttpMethod.DELETE, "/api/posts/*").hasRole("ARTISAN")
                        .requestMatchers("/api/artisan/**").hasRole("ARTISAN")

                        // ========== 消费者接口 ==========
                        .requestMatchers("/api/addresses/**").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers("/api/cart/**").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.GET, "/api/orders").hasAnyRole("CONSUMER", "ARTISAN", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/user/apply-artisan").hasRole("CONSUMER")
                        .requestMatchers(HttpMethod.POST, "/api/orders").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/pay").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/confirm").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/refund-request").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/review").hasAnyRole("CONSUMER", "ARTISAN")
                        .requestMatchers(HttpMethod.PUT, "/api/orders/*/refund").hasRole("ADMIN")

                        // ========== 其他需要认证的接口 ==========
                        .anyRequest().authenticated())
                // 无状态会话(JWT)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 添加JWT过滤器
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}

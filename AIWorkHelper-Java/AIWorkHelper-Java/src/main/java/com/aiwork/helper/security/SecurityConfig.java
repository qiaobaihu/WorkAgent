/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * Spring Security配置
 * 配置JWT认证、CORS、授权规则等
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
/* *在普通的 Java Web 项目里，请求从外面进来，直接就到了你的 Controller 。
但是，只要你在 pom.xml 里引入了 spring-boot-starter-security ，Spring Boot 就会自动在这个通道上设立一道“安检门”，这道门被称为 SecurityFilterChain （安全过滤器链） 。

这个安检门里， 默认站着十几个保安（内置过滤器） ，排成一队。每个请求进来，必须挨个通过这些保安的检查：

- 保安A (CorsFilter) ：检查跨域——“你是从哪个域名来的？允许访问吗？”
- 保安B (CsrfFilter) ：检查防跨站伪造——“你有合法的暗号吗？”（在这个配置里，你把他开除了： .csrf(AbstractHttpConfigurer::disable) ）
- 保安C (UsernamePasswordAuthenticationFilter) ：检查账密——“你是不是在提交用户名和密码想登录？”
- 保安D (AuthorizationFilter) ：检查权限——“你想访问这个接口，你有 VIP 权限吗？”
所以，你不需要手动去把这些默认过滤器一个一个加上去，Spring Security 已经默认帮你排好队了。
 */ 
// 定义安全配置类，负责 Spring Security 的全局配置
public class SecurityConfig {

    // 注入自定义的 JWT 认证过滤器，用于在请求到达控制器前解析并验证 JWT
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    /**
     * 密码加密器
     * 使用BCrypt算法，对应Go版本的bcrypt加密
     */
    // 将 BCryptPasswordEncoder 注册为 Spring Bean，供全局依赖注入
    // 每次加密结果不同，天然防彩虹表；与 Go 的 bcrypt 实现互认
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Security过滤器链配置
     */
    // 定义 SecurityFilterChain Bean，Spring Security 的核心配置入口
    // HttpSecurity 采用链式 DSL 风格，按顺序配置各项安全策略
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // 禁用CSRF（使用JWT不需要CSRF保护）
                // JWT 本身是无状态令牌，不依赖 Cookie，故关闭 CSRF 防护
                .csrf(AbstractHttpConfigurer::disable)

                // 配置CORS
                // 将前面定义的 corsConfigurationSource() 作为 CORS 配置源
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // 配置Session管理为无状态（使用JWT不需要Session）
                // 明确告诉 Spring Security 不创建 HttpSession，避免服务器端会话
                .sessionManagement(session ->
                    session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                // 配置授权规则
                // 使用 authorizeHttpRequests() 的 lambda 形式，按声明顺序匹配
                .authorizeHttpRequests(auth -> auth
                    // 允许 Spring MVC 的异步分发（用于 SSE 等流式响应）
                    .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ASYNC).permitAll()

                    // 登录接口允许匿名访问
                    // 用户获取 JWT 必须能匿名访问 /v1/user/login
                    .requestMatchers("/v1/user/login").permitAll()

                    // WebSocket连接允许访问（在WebSocket层面进行Token验证）
                    // WebSocket 握手阶段不拦截，后续在 STOMP 层用 Token 鉴权
                    .requestMatchers("/ws/**").permitAll()

                    // 健康检查接口允许访问
                    // 监控/探针接口无需认证，方便 Kubernetes 或运维检测
                    .requestMatchers("/actuator/**").permitAll()

                    // 知识库诊断接口允许访问
                    // 内部诊断或调试接口直接放行
                    .requestMatchers("/api/knowledge/diag/**").permitAll()

                    // 其他所有请求都需要认证
                    // 以上规则未覆盖到的任意请求，必须携带有效 JWT 才能访问
                    .anyRequest().authenticated()
                )

                // 添加JWT认证过滤器
                // 把自定义的 jwtAuthenticationFilter 放到 UsernamePasswordAuthenticationFilter 之前
                // 这样每次请求都会先被 JWT 过滤器处理，若验证成功则直接填充 SecurityContext
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        // 所有配置完成后，构建并返回 SecurityFilterChain 实例
        return http.build();
    }

    /**
     * CORS配置
     * 允许前端跨域访问
     */
    // 定义 CorsConfigurationSource Bean，供 Spring Security 和 Spring MVC 共享
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        // 新建一个 CorsConfiguration 对象，用于聚合跨域参数
        CorsConfiguration configuration = new CorsConfiguration();

        // 允许所有来源（生产环境应该限制具体域名）
        // 使用 setAllowedOriginPatterns 支持通配符，比 setAllowedOrigins 更灵活
        configuration.setAllowedOriginPatterns(List.of("*"));

        // 允许的HTTP方法
        // 常见 REST 方法全放开，OPTIONS 用于预检请求
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        // 允许的请求头
        // 允许所有请求头，方便前端自定义 headers（如 Authorization）
        configuration.setAllowedHeaders(List.of("*"));

        // 允许携带认证信息（Cookie、Authorization头等）
        // 必须设为 true，否则前端 axios/fetch 无法携带 Cookie 或 Authorization
        configuration.setAllowCredentials(true);

        // 暴露的响应头
        // 前端需要读取的响应头，如重新下发的 Token 或 WebSocket 相关
        configuration.setExposedHeaders(Arrays.asList("Authorization", "websocket"));

        // 将上述配置注册到 UrlBasedCorsConfigurationSource
        // 匹配路径模式 /**，即对所有接口生效
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        // 返回配置源，Spring 会自动注入到 CORS 过滤器
        return source;
    }
}

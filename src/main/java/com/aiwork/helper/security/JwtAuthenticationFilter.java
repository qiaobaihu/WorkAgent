/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * JWT认证过滤器
 * 拦截所有请求，从Header中提取JWT Token并验证
 * 对应Go版本: internal/middleware/jwt.go
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;

    /**
     * 过滤器核心逻辑
     * 对应Go: Jwt.Handler
     */
   
    /**
     * 必须重写：OncePerRequestFilter 强制要求实现的核心方法
     * 所有进入过滤器的请求都会先执行此方法，完成 JWT 校验与 SecurityContext 注入
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        try {
            // 从请求中提取JWT Token
            String jwt = getJwtFromRequest(request);

            // 如果Token存在且有效，则设置认证信息
            if (StringUtils.hasText(jwt) && jwtTokenProvider.validateToken(jwt)) {
                // 从Token中获取用户ID
                String userId = jwtTokenProvider.getUserIdFromToken(jwt);

                // 创建认证对象
                // 1. 构造 Spring Security 的认证令牌
                //    参数含义：principal=用户唯一标识；credentials=密码（JWT 场景无需）；authorities=权限集合（暂未分配）
                // 1. 把“当前是谁”这件事封装成 Spring Security 认识的“令牌”对象
                //    UsernamePasswordAuthenticationToken 就是 Spring Security 的“身份证”
                //    构造参数说明：
                //      ① userId：身份证上的“姓名”，后面 Controller 里用 authentication.getPrincipal() 就能拿到
                //      ② null：密码字段，JWT 场景下 token 本身就是密码，所以这里留空
                //      ③ new ArrayList<>()：权限列表，目前先给空集合，后续可以从数据库查角色再塞进来
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                userId,
                                null,
                                new ArrayList<>()
                        );
                // 2. 给身份证再贴一张“副页”，记录请求 IP、SessionId、请求时间等细节
                //    以后审计日志想查“谁在什么时间用什么 IP 访问的”，直接 authentication.getDetails() 就能拿到
                // 把当前请求的 IP、SessionId 等细节封装进认证对象，方便后续审计日志直接取
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                // 3. 把这张身份证放到“公安局”的档案柜（SecurityContextHolder）里
                //    从此整个线程任何地方只要调用 SecurityContextHolder.getContext().getAuthentication()
                //    都能拿到用户信息，@PreAuthorize("hasRole('ADMIN')") 这类注解也才能生效
                SecurityContextHolder.getContext().setAuthentication(authentication);

                // 4. 额外再给 request 这个“小背包”里塞两张纸条，方便后面随手取
                //    作用类似 Go 的 context.WithValue，在 Controller/Service 里直接 request.getAttribute(...) 即可
                // 把当前登录用户ID存进request属性，后续在Controller/Service里随时request.getAttribute("userId")就能拿到
                // 注：这里再存一次是为了让非 Spring Security 的代码（如业务 Service、工具类）也能零依赖地拿到 userId，
                //    否则它们必须引入 SecurityContextHolder，增加耦合；存 request 里相当于给“非公安系统”也开了个后门。
                request.setAttribute(JwtTokenProvider.IDENTIFY, userId);
                // 把完整的JWT字符串也存一份，方便后续业务层需要重新解析或记录日志时直接取
                request.setAttribute(JwtTokenProvider.AUTHORIZATION, jwt);
            }
        } catch (Exception e) {
            log.error("Could not set user authentication in security context", e);
        }

        // 继续过滤器链
        // 把当前请求和响应继续交给过滤器链中的下一个过滤器处理
        // 如果前面 JWT 校验通过，SecurityContext 已注入；若校验失败，也会继续往后走，由后续过滤器或异常处理器兜底
        filterChain.doFilter(request, response);
    }

    /**
     * 从HTTP请求中提取JWT Token
     * 对应Go: extractTokenFromHeader
     *
     * @param request HTTP请求
     * @return JWT Token字符串
     */
    private String getJwtFromRequest(HttpServletRequest request) {
        // 从Authorization头获取Token
        String bearerToken = request.getHeader(JwtTokenProvider.AUTHORIZATION);

        // 解析Bearer Token
        if (StringUtils.hasText(bearerToken)) {
            return jwtTokenProvider.resolveToken(bearerToken);
        }

        return null;
    }
}

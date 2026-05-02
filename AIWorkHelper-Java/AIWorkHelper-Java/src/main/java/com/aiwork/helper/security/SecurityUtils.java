/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.security;

import com.aiwork.helper.security.JwtTokenProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 安全工具类
 * 提供获取当前用户信息的便捷方法
 * 对应Go版本: pkg/token/ctxtoken.go 的 GetUId
 */
public class SecurityUtils {

    /**
     * 获取当前登录用户ID
     * 对应Go: token.GetUId(ctx)
     *
     * @return 用户ID，未登录返回null
     */
    public static String getCurrentUserId() {
        // 方法1: 从Spring Security上下文获取
        // SecurityContextHolder 是 Spring Security 提供的“工具类”——内部通过 ThreadLocal 保存安全上下文
        // SecurityContextHolder 内部通过 ThreadLocal 保存安全上下文，无需手动 new 实例即可直接获取
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof String) {
            return (String) authentication.getPrincipal();
        }

        // 方法2: 从请求属性获取（备用方案）
        // 逐行解释：
        // 1. 通过 Spring 提供的 RequestContextHolder 工具类拿到当前线程绑定的请求属性对象
        //    RequestContextHolder 是 Spring Web 提供的“工具类”——内部通过 ThreadLocal 保存当前请求上下文，
        //    因此无需手动 new 实例即可直接获取。
        // 注意：这里取到的是 Spring 绑定到当前线程的“请求上下文对象”，
        // 并不是 HTTP 请求体里的字段；真正的 attribute 需要从它再拿 HttpServletRequest 再 getAttribute
        ServletRequestAttributes attributes =
            (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        // 2. 如果当前线程确实绑定着请求（attributes 不为 null），就继续往下走
        if (attributes != null) {
            // 3. 从 attributes 中取出 HttpServletRequest 对象
            HttpServletRequest request = attributes.getRequest();
            // 4. 尝试从请求属性里取出预先存放的用户 ID（key 由 JwtTokenProvider.IDENTIFY 定义）
            Object userId = request.getAttribute(JwtTokenProvider.IDENTIFY);
            // 5. 如果取到的是字符串，就直接返回
            if (userId instanceof String) {
                return (String) userId;
            }
        }

        // 6. 走到这里说明两种方案都没拿到用户 ID，返回 null
        return null;
    }

    /**
     * 获取当前请求的JWT Token
     * 对应Go: token.GetTokenStr(ctx)
     *
     * @return JWT Token字符串
     */
    public static String getCurrentToken() {
        ServletRequestAttributes attributes =
            (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            Object token = request.getAttribute(JwtTokenProvider.AUTHORIZATION);
            if (token instanceof String) {
                return (String) token;
            }
        }
        return null;
    }

    /**
     * 检查当前用户是否已认证
     *
     * @return 是否已认证
     */
    public static boolean isAuthenticated() {
        return getCurrentUserId() != null;
    }
}

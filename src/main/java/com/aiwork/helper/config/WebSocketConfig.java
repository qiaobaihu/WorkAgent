/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.config;

import com.aiwork.helper.websocket.ChatWebSocketHandler;
import com.aiwork.helper.websocket.WebSocketHandshakeInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * WebSocket配置类
 * 对应Go版本: internal/handler/ws/ws.go NewWs()和Run()
 *
 * 注意：在Spring Boot中，WebSocket运行在主应用端口上（8888）
 * 如果需要在9000端口访问WebSocket，请配置反向代理或修改server.port为9000
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
// 定义 WebSocket 配置类，实现 WebSocketConfigurer 接口，用于配置 WebSocket 端点
public class WebSocketConfig implements WebSocketConfigurer {

    // 注入自定义的 ChatWebSocketHandler，用于处理 WebSocket 消息
    private final ChatWebSocketHandler chatWebSocketHandler;
    // 注入自定义的 WebSocketHandshakeInterceptor，用于拦截握手阶段
    private final WebSocketHandshakeInterceptor handshakeInterceptor;

    // 重写 registerWebSocketHandlers 方法，注册 WebSocket 处理器
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // 注册 WebSocket 处理器，对应 Go 的 http.HandleFunc("/ws", s.ServerWs)
        registry.addHandler(chatWebSocketHandler, "/ws")
                // 添加握手拦截器，可在握手前做权限校验等操作
                .addInterceptors(handshakeInterceptor)
                // 允许所有来源，对应 Go 的 CheckOrigin，开发阶段可设为 "*"，生产环境建议具体域名
                .setAllowedOrigins("*");
    }
}
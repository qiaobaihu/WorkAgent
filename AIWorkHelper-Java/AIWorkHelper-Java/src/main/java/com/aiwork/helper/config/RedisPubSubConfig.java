package com.aiwork.helper.config;

import com.aiwork.helper.websocket.WebSocketRedisSubscriber;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/**
 * Redis Pub/Sub 监听配置，用于支持 WebSocket 多实例横向扩展。
 */
@Configuration // 标记这是一个 Spring 配置类，会被容器扫描并注册为 Bean
@RequiredArgsConstructor // Lombok 注解，为所有 final 字段生成构造函数，实现依赖注入
public class RedisPubSubConfig {

    private final WebSocketRedisSubscriber webSocketRedisSubscriber; // 注入自定义的 Redis 消息订阅者，用于处理接收到的消息

    @Value("${websocket.pubsub.channel:aiworkhelper:websocket:push}") // 从配置文件中读取频道名，若未配置则使用默认值
    private String webSocketPushChannel; // 存储 WebSocket 消息广播的 Redis 频道名称

    @Bean // 声明一个 Spring Bean，由 Spring 容器管理其生命周期
    public RedisMessageListenerContainer redisMessageListenerContainer(RedisConnectionFactory connectionFactory) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer(); // 创建 Redis 消息监听器容器
        container.setConnectionFactory(connectionFactory); // 设置 Redis 连接工厂，用于获取连接
        container.addMessageListener(webSocketRedisSubscriber, new ChannelTopic(webSocketPushChannel)); // 将订阅者和频道绑定，实现消息监听
        return container; // 返回配置好的容器实例，供 Spring 注册为 Bean
    }
}

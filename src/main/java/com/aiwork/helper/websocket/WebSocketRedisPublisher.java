package com.aiwork.helper.websocket;

import com.aiwork.helper.dto.websocket.ChatMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;

/**
 * 将本实例产生的 WebSocket 推送事件发布到 Redis，供其他实例转发。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketRedisPublisher {

    private final StringRedisTemplate stringRedisTemplate;

    private final ObjectMapper objectMapper;

    @Value("${websocket.pubsub.channel:aiworkhelper:websocket:push}")
    private String channel;

    @Value("${websocket.instance-id:${random.uuid}}")
    private String instanceId;

    /**
     * 发布跨实例推送事件；Redis 异常不影响本机 WebSocket 发送。
     */
    public void publish(ChatMessage message, Collection<String> targetUserIds) {
        try {
            // 创建广播消息对象，用于封装跨实例推送所需的数据
            WebSocketBroadcastMessage broadcastMessage = new WebSocketBroadcastMessage();
            // 设置消息来源实例ID，标识这条消息是由哪个服务实例发出的
            broadcastMessage.setSourceInstanceId(instanceId);
            // 将业务消息体放入广播对象中
            broadcastMessage.setMessage(message);
            // 设置目标用户ID列表；如果外部传入为null，则使用空列表避免NPE，并用List.copyOf做不可变拷贝防止外部修改
            broadcastMessage.setTargetUserIds(targetUserIds == null ? List.of() : List.copyOf(targetUserIds));

            // 将广播消息序列化为JSON字符串，便于通过Redis发布
            String payload = objectMapper.writeValueAsString(broadcastMessage);
            // 使用Redis的发布/订阅功能，将序列化后的消息发送到指定频道，供其他实例消费
            stringRedisTemplate.convertAndSend(channel, payload);
        } catch (Exception e) {
            // 捕获所有异常，防止Redis操作失败影响本机WebSocket发送；记录错误日志带上消息ID方便排查
            log.error("发布WebSocket跨实例推送事件失败: messageId={}", message.getMessageId(), e);
        }
    }
}

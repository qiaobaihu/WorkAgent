package com.aiwork.helper.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

/**
 * 监听 Redis 推送事件，并将其他实例发布的消息转发给本实例在线用户。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketRedisSubscriber implements MessageListener {

    private final ObjectMapper objectMapper;

    private final ChatWebSocketHandler chatWebSocketHandler;

    @Value("${websocket.instance-id:${random.uuid}}")
    private String instanceId;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            String payload = new String(message.getBody());
            WebSocketBroadcastMessage broadcastMessage = objectMapper.readValue(payload, WebSocketBroadcastMessage.class);

            if (instanceId.equals(broadcastMessage.getSourceInstanceId())) {
                return;
            }

            chatWebSocketHandler.pushLocal(broadcastMessage.getMessage(), broadcastMessage.getTargetUserIds());
        } catch (Exception e) {
            log.error("处理Redis WebSocket推送事件失败", e);
        }
    }
}

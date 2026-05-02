package com.aiwork.helper.websocket;

import com.aiwork.helper.dto.websocket.ChatMessage;
import lombok.Data;

import java.util.List;

/**
 * Redis Pub/Sub 中传递的 WebSocket 推送事件。
 */
@Data
public class WebSocketBroadcastMessage {

    /**
     * 发送事件的应用实例ID，用于订阅端跳过自己发布的消息。
     */
    private String sourceInstanceId;

    /**
     * 需要推送给前端的聊天消息。
     */
    private ChatMessage message;

    /**
     * 目标用户ID列表；为空时表示广播给本实例所有在线用户。
     */
    private List<String> targetUserIds;
}

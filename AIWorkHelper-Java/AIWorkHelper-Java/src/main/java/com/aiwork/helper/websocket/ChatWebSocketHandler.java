package com.aiwork.helper.websocket;

import com.aiwork.helper.dto.websocket.ChatMessage;
import com.aiwork.helper.entity.enums.ChatType;
import com.aiwork.helper.service.ChatService;
import com.aiwork.helper.service.GroupService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket聊天处理器，负责连接管理、消息落库、ACK确认和跨实例推送。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler implements WebSocketHandler {

    private final ObjectMapper objectMapper;

    private final ChatService chatService;

    private final GroupService groupService;

    private final WebSocketRedisPublisher webSocketRedisPublisher;

    private final Map<String, WebSocketSession> uidToSession = new ConcurrentHashMap<>();

    private final Map<String, String> sessionToUid = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String userId = (String) session.getAttributes().get("userId");
        if (userId == null) {
            log.warn("WebSocket连接建立失败: 缺少userId");
            //关闭session连接
            closeQuietly(session);
            return;
        }

        addConnection(session, userId);
        log.info("WebSocket连接已建立: userId={}, sessionId={}", userId, session.getId());
    }

    @Override
    public void handleMessage(WebSocketSession session, WebSocketMessage<?> message) {
        // 1. 根据 sessionId 从映射表取出 userId，若找不到说明非法连接，直接返回
        String userId = sessionToUid.get(session.getId());
        if (userId == null) {
            log.warn("收到消息但找不到用户ID: sessionId={}", session.getId());
            return;
        }

        try {
            // 2. 提取文本载荷并做空值/心跳包过滤
            String payload = ((TextMessage) message).getPayload();
            if (payload == null || payload.trim().isEmpty() || "{}".equals(payload.trim())) {
                log.debug("收到空消息或心跳包: userId={}", userId);
                return;
            }

            // 3. JSON 反序列化，并强制写入发送人 ID
            ChatMessage wsMessage = objectMapper.readValue(payload, ChatMessage.class);
            wsMessage.setSendId(userId);

            // 4. 如果是 ACK 消息，调用 service 落库并结束
            if ("ack".equalsIgnoreCase(wsMessage.getMessageType())) {
                chatService.ackMessage(wsMessage.getMessageId(), userId);
                return;
            }

            // 5. 补齐缺失的 messageType，默认普通聊天
            if (wsMessage.getMessageType() == null || wsMessage.getMessageType().isBlank()) {
                wsMessage.setMessageType("chat");
            }

            // 6. 如果没有 chatType 则视为非聊天消息，直接丢弃
            if (wsMessage.getChatType() == null) {
                log.debug("收到非聊天消息: payload={}", payload);
                return;
            }

            // 7. 记录收到聊天消息日志
            log.info("收到WebSocket消息: userId={}, chatType={}, messageId={}",
                    userId, wsMessage.getChatType(), wsMessage.getMessageId());

            // 8. 根据聊天类型分发到对应处理逻辑
            if (wsMessage.getChatType().equals(ChatType.GROUP.getValue())) {
                handleGroupChat(wsMessage);
                return;
            }

            if (wsMessage.getChatType().equals(ChatType.SINGLE.getValue())) {
                handlePrivateChat(wsMessage);
                return;
            }

            // 9. 无法识别的聊天类型，记录警告
            log.warn("未知聊天类型: {}", wsMessage.getChatType());
        } catch (Exception e) {
            // 10. 捕获所有异常，记录错误日志
            log.error("处理WebSocket消息失败: userId={}", userId, e);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        String userId = sessionToUid.get(session.getId());
        log.error("WebSocket传输错误: userId={}, sessionId={}", userId, session.getId(), exception);
        closeConnection(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) {
        String userId = sessionToUid.get(session.getId());
        log.info("WebSocket连接已关闭: userId={}, sessionId={}, status={}", userId, session.getId(), closeStatus);
        closeConnection(session);
    }

    @Override
    public boolean supportsPartialMessages() {
        return false;
    }

    /**
     * 将一条 ChatMessage 推送到“当前实例”的本地 WebSocket 连接。
     * 1. 如果 targetUserIds 为 null 或空，则广播给所有在线用户；
     * 2. 否则仅给列表中“已连到本实例”的用户投递；
     * 3. 未连到本实例的用户由 Redis 广播或其他补偿机制处理。
     */
    public void pushLocal(ChatMessage message, Collection<String> targetUserIds) {
        if (targetUserIds == null || targetUserIds.isEmpty()) {
            uidToSession.values().forEach(session -> sendMessage(session, message));
            return;
        }

        for (String userId : targetUserIds) {
            WebSocketSession session = uidToSession.get(userId);
            if (session != null) {
                sendMessage(session, message);
            } else {
                log.debug("目标用户未连接到当前实例，等待其他实例推送或未读补偿: userId={}, messageId={}",
                        userId, message.getMessageId());
            }
        }
    }

    public int getOnlineUserCount() {
        return uidToSession.size();
    }

    public boolean isUserOnline(String userId) {
        return uidToSession.containsKey(userId);
    }

    private void addConnection(WebSocketSession session, String userId) {
        WebSocketSession existingSession = uidToSession.get(userId);
        if (existingSession != null && existingSession.isOpen()) {
            log.info("关闭用户旧连接: userId={}, 旧sessionId={}, 新sessionId={}", userId, existingSession.getId(), session.getId());
            // 先从 map 中移除旧的连接映射
            sessionToUid.remove(existingSession.getId());
            uidToSession.remove(userId);
            closeQuietly(existingSession);
        }

        uidToSession.put(userId, session);
        sessionToUid.put(session.getId(), userId);
    }

    private void closeConnection(WebSocketSession session) {
        String userId = sessionToUid.remove(session.getId());
        if (userId != null) {
            // 只有当当前保存的 session 是要关闭的 session 时才移除
            if (uidToSession.get(userId) == session) {
                uidToSession.remove(userId);
            }
            log.info("清理连接映射: userId={}, sessionId={}", userId, session.getId());
        }
        closeQuietly(session);
    }

    private void closeQuietly(WebSocketSession session) {
        if (session == null || !session.isOpen()) {
            return;
        }

        try {
            session.close();
        } catch (IOException e) {
            log.error("关闭WebSocket会话失败", e);
        }
    }

    private void sendMessage(WebSocketSession session, ChatMessage message) {
        if (session == null || !session.isOpen()) {
            log.warn("尝试向不可用会话发送消息: messageId={}", message.getMessageId());
            return;
        }

        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
        } catch (IOException e) {
            log.error("发送WebSocket消息失败: sessionId={}, messageId={}", session.getId(), message.getMessageId(), e);
        }
    }

    private void sendByUserIds(ChatMessage message, String... userIds) {
        // 如果 userIds 为 null，则使用空列表；否则将可变参数数组转换成 List
        List<String> targetUserIds = userIds == null ? List.of() : Arrays.asList(userIds);
        // 先在本地实例推送消息
        pushLocal(message, targetUserIds);
        webSocketRedisPublisher.publish(message, targetUserIds);
    }

    private void handlePrivateChat(ChatMessage message) {
        chatService.savePrivateChat(message);

        if (message.getRecvId() == null || message.getRecvId().isBlank()) {
            log.warn("私聊消息缺少接收者ID: messageId={}", message.getMessageId());
            return;
        }

        sendByUserIds(message, message.getRecvId());
        log.info("私聊消息已处理: from={}, to={}, messageId={}",
                message.getSendId(), message.getRecvId(), message.getMessageId());
    }

    private void handleGroupChat(ChatMessage message) {
        chatService.saveGroupChat(message);

        String groupId = message.getConversationId();
        if (groupId == null || groupId.isBlank()) {
            log.warn("群聊消息缺少conversationId: from={}, messageId={}", message.getSendId(), message.getMessageId());
            return;
        }

        // 如果发送者还不是群成员，则自动将其加入该群，避免“先发消息后进群”导致离线消息补发时找不到人
        String senderId = message.getSendId();
        if (senderId != null && !senderId.isBlank()) {
            try {
                if (!groupService.isMember(groupId, senderId)) {
                    groupService.addMember(groupId, senderId);
                }
            } catch (Exception e) {
                log.error("自动添加群成员失败: groupId={}, userId={}", groupId, senderId, e);
            }
        }

        List<String> memberIds = groupService.getGroupMemberIds(groupId);
        if (memberIds.isEmpty()) {
            log.warn("群聊没有成员记录，广播给所有在线用户: groupId={}, messageId={}", groupId, message.getMessageId());
            sendByUserIds(message);
            return;
        }

        sendByUserIds(message, memberIds.toArray(new String[0]));
        log.info("群聊消息已处理: groupId={}, from={}, memberCount={}, onlineMemberCount={}, messageId={}",
                groupId,
                message.getSendId(),
                memberIds.size(),
                memberIds.stream().filter(this::isUserOnline).count(),
                message.getMessageId());
    }
}

package com.aiwork.helper.service.impl;

import com.aiwork.helper.ai.agent.AgentService;
import com.aiwork.helper.dto.websocket.ChatMessage;
import com.aiwork.helper.entity.ChatLog;
import com.aiwork.helper.repository.ChatLogRepository;
import com.aiwork.helper.service.ChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 聊天服务实现，负责普通聊天落库、可靠消息状态和AI对话入口。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    /**
     * 聊天记录仓库，用于消息落库、ACK状态更新和未读消息查询。
     */
    private final ChatLogRepository chatLogRepository;

    /**
     * Agent服务，用于处理普通AI对话和SSE流式对话。
     */
    private final AgentService agentService;

    /**
     * 保存私聊消息。
     */
    @Override
    public void savePrivateChat(ChatMessage message) {
        // 记录私聊消息的发送双方，方便排查消息链路。
        log.info("保存私聊消息: from={}, to={}", message.getSendId(), message.getRecvId());
        // 将私聊消息写入统一聊天记录表。
        saveChatLog(message);
    }

    /**
     * 保存群聊消息。
     */
    @Override
    public void saveGroupChat(ChatMessage message) {
        // 记录群聊消息的发送者和会话ID，方便排查群消息投递问题。
        log.info("保存群聊消息: from={}, conversationId={}", message.getSendId(), message.getConversationId());
        // 将群聊消息写入统一聊天记录表。
        saveChatLog(message);
    }

    /**
     * 确认消息已经被某个用户收到或读取。
     */
    @Override
    public void ackMessage(String messageId, String userId) {
        // 校验messageId，避免空ACK污染消息状态。
        if (messageId == null || messageId.isBlank()) {
            // 记录无效ACK，方便前端联调时定位问题。
            log.warn("ACK消息失败: messageId为空, userId={}", userId);
            // 空消息ID无法确认，直接结束。
            return;
        }

        // 根据messageId查找唯一消息记录。
        chatLogRepository.findByMessageId(messageId).ifPresentOrElse(chatLog -> {
            // 如果ACK用户列表为空，则创建一个可变列表。
            if (chatLog.getAckUserIds() == null) {
                // ACK列表用于记录已确认收到消息的用户。
                chatLog.setAckUserIds(new ArrayList<>());
            }

            // 如果已读用户列表为空，则创建一个可变列表。
            if (chatLog.getReadUserIds() == null) {
                // 已读列表用于后续未读消息过滤。
                chatLog.setReadUserIds(new ArrayList<>());
            }

            // 如果用户还没有确认过该消息，则追加确认记录。
            if (!chatLog.getAckUserIds().contains(userId)) {
                // 追加当前确认用户，保证同一用户重复ACK不会产生重复数据。
                chatLog.getAckUserIds().add(userId);
            }

            // 如果用户还没有读过该消息，则追加已读记录。
            if (!chatLog.getReadUserIds().contains(userId)) {
                // ACK到达时同步视为已读，用于离线补偿后的状态回写。
                chatLog.getReadUserIds().add(userId);
            }

            // 记录最近一次ACK确认时间。
            chatLog.setAckAt(System.currentTimeMillis() / 1000);

            // 记录最近一次阅读时间。
            chatLog.setReadAt(System.currentTimeMillis() / 1000);

            // 更新时间戳，方便后续排查消息状态变化。
            chatLog.setUpdateAt(System.currentTimeMillis() / 1000);

            // 保存ACK和已读状态。
            chatLogRepository.save(chatLog);

            // 记录ACK成功日志。
            log.info("ACK消息成功: messageId={}, userId={}", messageId, userId);
        }, () ->
                // 找不到消息时只记日志，不影响WebSocket连接。
                log.warn("ACK消息失败: messageId不存在, messageId={}, userId={}", messageId, userId));
    }

    /**
     * 查询指定会话内当前用户的未读消息。
     */
    @Override
    public List<ChatMessage> getUnreadMessages(String userId, String conversationId, int limit) {
        // 会话ID为空时直接返回空列表，避免误查全量聊天记录。
        if (conversationId == null || conversationId.isBlank()) {
            // 返回空列表保持接口稳定。
            return new ArrayList<>();
        }

        // 限制单次未读拉取数量，避免一次返回过多消息。
        int safeLimit = limit > 0 ? Math.min(limit, 100) : 50;

        // 构建按发送时间升序的分页参数，便于前端按顺序补偿消息。
        PageRequest pageRequest = PageRequest.of(0, safeLimit, Sort.by(Sort.Direction.ASC, "sendTime"));

        // 查询当前会话中当前用户未读且不是自己发送的消息。
        List<ChatLog> unreadLogs = chatLogRepository.findUnreadByConversationId(conversationId, userId, pageRequest);

        // 转换成WebSocket消息DTO后返回给前端。
        return unreadLogs.stream()
                // 将数据库实体转换为前端可消费的消息结构。
                .map(this::convertToWebSocketMessage)
                // 收集为列表。
                .collect(Collectors.toList());
    }

    /**
     * 普通AI聊天入口，一次性返回完整答案。
     */
    @Override
    public String handleAIChat(String userId, String content, String relationId, Long startTime, Long endTime) {
        // 记录AI请求上下文，方便定位Agent执行问题。
        log.info("处理AI聊天: userId={}, relationId={}, startTime={}, endTime={}", userId, relationId, startTime, endTime);

        try {
            // 调用AgentService完成工具调用、记忆加载和最终回复生成。
            String aiResponse = agentService.chat(userId, content, relationId, startTime, endTime);

            // 记录响应长度，避免日志直接打印大段模型输出。
            log.info("AI响应成功: relationId={}, responseLength={}", relationId, aiResponse != null ? aiResponse.length() : 0);

            // 返回完整AI答案。
            return aiResponse;
        } catch (Exception e) {
            // 记录异常堆栈，便于排查模型调用或Tool调用问题。
            log.error("AI聊天处理失败: userId={}, relationId={}", userId, relationId, e);
            // 返回前端可读的降级文案。
            return "抱歉，AI服务暂时不可用，请稍后再试。";
        }
    }

    /**
     * SSE流式AI聊天入口。
     */
    @Override
    public void streamAIChat(String userId, String content, String relationId, Long startTime, Long endTime,
                             SseEmitter emitter) {
        // 记录流式请求开始日志。
        log.info("流式AI聊天开始: userId={}, relationId={}", userId, relationId);

        // 改进后的方式：新开一个线程同步阻塞消费 Flux，避免响应式流由于背压或同步阻塞导致的一次性缓冲吐出
        new Thread(() -> {
            try {
                // 订阅 AgentService 返回的模型片段流
                agentService.streamChat(userId, content, relationId, startTime, endTime)
                        // 每个片段到达时通过 SSE 推送给前端
                        .doOnNext(chunk -> sendSseChunk(emitter, chunk))
                        // 异常时关闭 SSE 连接并返回错误
                        .doOnError(error -> completeSseWithError(emitter, error))
                        // 完成时正常关闭 SSE 连接
                        .doOnComplete(emitter::complete)
                        // 阻塞当前新线程，直到流式响应结束
                        .blockLast();
            } catch (Exception e) {
                log.error("流式推送外层异常", e);
                emitter.completeWithError(e);
            }
        }).start();
    }

    /**
     * 保存聊天消息，并保证messageId幂等。
     */
    /**
     * 查询指定会话的最近聊天记录。
     */
    @Override
    public List<ChatMessage> getChatHistory(String conversationId, int limit) {
        if (conversationId == null || conversationId.isBlank()) {
            return new ArrayList<>();
        }
        int safeLimit = limit > 0 ? Math.min(limit, 100) : 50;
        PageRequest pageRequest = PageRequest.of(0, safeLimit, Sort.by(Sort.Direction.DESC, "sendTime"));
        List<ChatLog> logs = new ArrayList<>(chatLogRepository.findByConversationId(conversationId, pageRequest).getContent());
        Collections.reverse(logs);
        return logs.stream()
                .map(this::convertToWebSocketMessage)
                .collect(Collectors.toList());
    }

    private void saveChatLog(ChatMessage message) {
        // 如果客户端没有提供messageId，则服务端生成一个。
        if (message.getMessageId() == null || message.getMessageId().isBlank()) {
            // UUID用于支撑ACK确认、未读补偿和客户端重试幂等。
            message.setMessageId(UUID.randomUUID().toString());
        }

        // 如果messageType为空，则默认认为是普通聊天消息。
        if (message.getMessageType() == null || message.getMessageType().isBlank()) {
            // chat表示普通业务聊天消息。
            message.setMessageType("chat");
        }

        // 如果同一messageId已经落库，则说明客户端可能重试了同一条消息。
        if (chatLogRepository.findByMessageId(message.getMessageId()).isPresent()) {
            // 直接跳过重复写入，保证消息幂等。
            log.info("消息已存在，跳过重复落库: messageId={}", message.getMessageId());
            // 结束保存流程。
            return;
        }

        // 获取当前秒级时间戳。
        long currentTime = System.currentTimeMillis() / 1000;

        // 创建聊天记录实体。
        ChatLog chatLog = new ChatLog();

        // 保存消息唯一ID。
        chatLog.setMessageId(message.getMessageId());

        // 保存会话ID。
        chatLog.setConversationId(message.getConversationId());

        // 保存发送方用户ID。
        chatLog.setSendId(message.getSendId());

        // 保存接收方用户ID。
        chatLog.setRecvId(message.getRecvId());

        // 保存聊天类型。
        chatLog.setChatType(message.getChatType());

        // 保存消息文本内容。
        chatLog.setMsgContent(message.getContent());

        // 保存消息内容类型。
        chatLog.setContentType(message.getContentType());

        // 保存发送时间。
        chatLog.setSendTime(currentTime);

        // 保存创建时间。
        chatLog.setCreateAt(currentTime);

        // 保存更新时间。
        chatLog.setUpdateAt(currentTime);

        // 初始化ACK用户列表。
        chatLog.setAckUserIds(new ArrayList<>());

        // 初始化已读用户列表。
        chatLog.setReadUserIds(new ArrayList<>());

        // 发送者自己默认已读该消息。
        chatLog.getReadUserIds().add(message.getSendId());

        try {
            // 将消息写入MongoDB。
            chatLogRepository.save(chatLog);
            // 记录消息落库成功日志。
            log.debug("聊天消息已保存: messageId={}, id={}", message.getMessageId(), chatLog.getId());
        } catch (Exception e) {
            // 记录消息落库失败异常。
            log.error("保存聊天消息失败: messageId={}", message.getMessageId(), e);
        }
    }

    /**
     * 将ChatLog转换为WebSocket传输对象。
     */
    private ChatMessage convertToWebSocketMessage(ChatLog chatLog) {
        // 使用Builder组装前端需要的消息字段。
        return ChatMessage.builder()
                // 回填消息唯一ID。
                .messageId(chatLog.getMessageId())
                // 标记为普通聊天消息。
                .messageType("chat")
                // 回填会话ID。
                .conversationId(chatLog.getConversationId())
                // 回填发送方。
                .sendId(chatLog.getSendId())
                // 回填接收方。
                .recvId(chatLog.getRecvId())
                // 回填聊天类型。
                .chatType(chatLog.getChatType())
                // 回填消息内容。
                .content(chatLog.getMsgContent())
                // 回填内容类型，旧数据默认为文本。
                .contentType(chatLog.getContentType() != null ? chatLog.getContentType() : 1)
                // 只要存在ACK用户，就认为该消息被确认过。
                .acked(chatLog.getAckUserIds() != null && !chatLog.getAckUserIds().isEmpty())
                // 只要存在已读用户，就认为该消息存在阅读记录。
                .read(chatLog.getReadUserIds() != null && !chatLog.getReadUserIds().isEmpty())
                // 构建DTO。
                .build();
    }

    /**
     * 发送单个SSE片段。
     */
    private void sendSseChunk(SseEmitter emitter, String chunk) {
        // 空片段没有展示意义，直接跳过。
        if (chunk == null || chunk.isEmpty()) {
            // 跳过空片段。
            return;
        }

        try {
            // 将换行符转义，防止破坏 SSE 报文结构。前端解析时再替换回来。
            // 这样每一块数据必定只占一行 `data:`，避免前端解析混乱。
            String safeChunk = chunk.replace("\n", "\\n");
            log.debug("SSE chunk pushed: length={}", safeChunk.length());
            emitter.send(SseEmitter.event().data(safeChunk));
        } catch (Exception e) {
            // 客户端断开或网络异常时记录原因。
            log.warn("发送SSE片段失败: {}", e.getMessage());
            // 结束异常SSE连接，避免资源泄露。
            emitter.completeWithError(e);
        }
    }

    /**
     * 结束异常SSE连接。
     */
    private void completeSseWithError(SseEmitter emitter, Throwable error) {
        // 记录流式响应失败原因。
        log.error("流式AI聊天失败", error);
        // 将异常交给SseEmitter处理。
        emitter.completeWithError(error);
    }
}

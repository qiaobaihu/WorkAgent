/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.service;

import com.aiwork.helper.dto.websocket.ChatMessage;

import java.util.List;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 聊天服务接口
 * 对应Go版本: internal/logic/chat.go Chat接口
 */
public interface ChatService {

    /**
     * 处理私聊消息
     * 对应Go: PrivateChat(ctx, req)
     */
    void savePrivateChat(ChatMessage message);

    /**
     * 处理群聊消息
     * 对应Go: GroupChat(ctx, req)
     */
    void saveGroupChat(ChatMessage message);

    /**
     * 确认指定消息已经被当前用户接收或读取。
     *
     * @param messageId 消息唯一ID
     * @param userId 确认消息的用户ID
     */
    void ackMessage(String messageId, String userId);

    /**
     * 查询指定会话里当前用户未读的消息。
     *
     * @param userId 当前用户ID
     * @param conversationId 会话ID
     * @param limit 最大返回条数
     * @return 未读消息列表
     */
    List<ChatMessage> getUnreadMessages(String userId, String conversationId, int limit);

    /**
     * 处理AI聊天请求
     * 对应Go: AIChat(ctx, req)
     * @param userId 用户ID
     * @param content 用户输入内容
     * @param relationId 关联ID（群聊ID等）
     * @param startTime 开始时间（Unix时间戳）
     * @param endTime 结束时间（Unix时间戳）
     * @return AI响应内容
     */
    String handleAIChat(String userId, String content, String relationId, Long startTime, Long endTime);

    /**
     * 流式处理AI聊天请求，并通过SseEmitter持续返回片段。
     *
     * @param userId 用户ID
     * @param content 用户输入内容
     * @param relationId 关联ID
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param emitter SSE连接对象
     */
    void streamAIChat(String userId, String content, String relationId, Long startTime, Long endTime,
                      org.springframework.web.servlet.mvc.method.annotation.SseEmitter emitter);

    /**
     * 获取聊天历史
     * @param conversationId 会话ID
     * @param limit 限制数量
     * @return 聊天消息列表
     */
    List<ChatMessage> getChatHistory(String conversationId, int limit);
}

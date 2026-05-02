/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.repository;

import com.aiwork.helper.entity.ChatLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 聊天记录数据访问接口
 * 对应Go版本: internal/model/chatlogmodel.go
 */
@Repository
public interface ChatLogRepository extends MongoRepository<ChatLog, String> {

    /**
     * 根据会话ID查找聊天记录 (分页)
     * 对应Go: List with conversationId filter
     */
    Page<ChatLog> findByConversationId(String conversationId, Pageable pageable);

    /**
     * 根据消息唯一ID查询聊天记录，用于ACK确认和幂等写入。
     */
    Optional<ChatLog> findByMessageId(String messageId);

    /**
     * 根据会话ID和时间范围查找聊天记录
     */
    @Query("{'conversationId': ?0, 'sendTime': {$gte: ?1, $lte: ?2}}")
    Page<ChatLog> findByConversationIdAndTimeRange(String conversationId, Long startTime, Long endTime, Pageable pageable);

    /**
     * 根据发送者ID查找聊天记录
     */
    List<ChatLog> findBySendId(String sendId);

    /**
     * 根据接收者ID查找聊天记录
     */
    List<ChatLog> findByRecvId(String recvId);

    /**
     * 根据聊天类型查找聊天记录
     */
    List<ChatLog> findByChatType(Integer chatType);

    /**
     * 根据发送者ID和接收者ID查找私聊记录
     */
    @Query("{'sendId': ?0, 'recvId': ?1, 'chatType': 2}")
    List<ChatLog> findPrivateChatBetweenUsers(String sendId, String recvId);

    /**
     * 统计会话的消息数量
     */
    Long countByConversationId(String conversationId);

    /**
     * 删除会话的所有消息
     */
    void deleteByConversationId(String conversationId);

    /**
     * 根据会话ID和关系ID查找 (用于AI对话历史)
     * 对应Go: 支持relationId, startTime, endTime过滤
     */
    @Query("{'conversationId': ?0}")
    List<ChatLog> findByConversationIdOrderBySendTimeAsc(String conversationId);

    /**
     * 查询指定会话中当前用户未读且不是自己发送的消息。
     */
    @Query("{'conversationId': ?0, 'sendId': {$ne: ?1}, 'readUserIds': {$ne: ?1}}")
    List<ChatLog> findUnreadByConversationId(String conversationId, String userId, Pageable pageable);
}

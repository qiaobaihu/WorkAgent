/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.dto.websocket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * WebSocket聊天消息
 * 对应Go版本: internal/domain/ws.go Message
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage {

    /**
     * 消息唯一ID，用于客户端重试、服务端幂等和ACK确认。
     */
    private String messageId;

    /**
     * WebSocket消息动作，chat=普通聊天消息，ack=客户端确认已收到。
     */
    private String messageType;

    /**
     * 会话ID
     * - 群聊：每个群有独立的conversationId（支持多群聊）
     * - 私聊：双方用户ID生成的唯一标识
     */
    private String conversationId;

    /**
     * 接收者用户ID，群聊时为空
     */
    private String recvId;

    /**
     * 发送者用户ID，由服务器从JWT Token中提取
     */
    private String sendId;

    /**
     * 聊天类型：1=群聊，2=私聊
     */
    private Integer chatType;

    /**
     * 消息内容文本
     */
    private String content;

    /**
     * 内容类型：1=文字，2=图片，3=表情包等
     */
    private Integer contentType;

    /**
     * 当前消息是否已经被接收方确认。
     */
    private Boolean acked;

    /**
     * 当前消息是否已经被接收方读取。
     */
    private Boolean read;
}

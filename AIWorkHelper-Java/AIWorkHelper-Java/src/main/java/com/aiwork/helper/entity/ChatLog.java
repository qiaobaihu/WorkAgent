/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.util.List;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 聊天记录实体类
 */
@Data
@Document(collection = "chat_log")
public class ChatLog {

    @Id
    private String id;

    /**
     * 消息唯一ID，用于ACK确认、客户端重试和服务端幂等。
     */
    // sparse=true：允许字段为 null 或缺失的文档不参与唯一索引校验，避免 null 值冲突
    @Indexed(unique = true, sparse = true)
    @Field("messageId")
    private String messageId;

    /**
     * 会话ID
     * - 群聊：每个群有独立的conversationId（支���多群聊）
     * - 私聊：双方用户ID生成的唯一标识
     */
    @Indexed
    @Field("conversationId")
    private String conversationId;

    /**
     * 发送者用户ID
     */
    @Field("sendId")
    private String sendId;

    /**
     * 接收者用户ID (群聊时为空)
     */
    @Field("recvId")
    private String recvId;

    /**
     * 聊天类型 (1-群聊，2-私聊)
     */
    @Field("chatType")
    private Integer chatType;

    /**
     * 消息内容
     */
    @Field("msgContent")
    private String msgContent;

    /**
     * 内容类型：1=文本，2=图片，3=文件等。
     */
    @Field("contentType")
    private Integer contentType;

    /**
     * 已确认收到该消息的用户ID列表。
     */
    @Field("ackUserIds")
    private List<String> ackUserIds;

    /**
     * 已读取该消息的用户ID列表。
     */
    @Field("readUserIds")
    private List<String> readUserIds;

    /**
     * 最近一次ACK确认时间戳。
     */
    @Field("ackAt")
    private Long ackAt;

    /**
     * 最近一次阅读时间戳。
     */
    @Field("readAt")
    private Long readAt;

    /**
     * 发送时间戳
     */
    @Field("sendTime")
    private Long sendTime;

    /**
     * 更新时间戳
     */
    @Field("updateAt")
    private Long updateAt;

    /**
     * 创建时间戳
     */
    @Field("createAt")
    private Long createAt;
}

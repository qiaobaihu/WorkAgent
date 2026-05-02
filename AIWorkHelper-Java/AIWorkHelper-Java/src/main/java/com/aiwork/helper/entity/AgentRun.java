package com.aiwork.helper.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * Agent 一次完整执行记录。
 */
@Data
@Document(collection = "agent_run")
public class AgentRun {

    /**
     * MongoDB 主键，同时作为 Agent 执行链路的 runId 使用。
     */
    @Id
    private String id;

    /**
     * 发起本次 Agent 请求的用户 ID。
     */
    @Indexed
    @Field("userId")
    private String userId;

    /**
     * 本次请求的类型，例如普通对话或流式对话。
     */
    @Field("runType")
    private String runType;

    /**
     * 用户输入的原始问题。
     */
    @Field("input")
    private String input;

    /**
     * Agent 最终输出内容。
     */
    @Field("output")
    private String output;

    /**
     * 业务关联 ID，例如群聊 ID 或其他业务上下文 ID。
     */
    @Field("relationId")
    private String relationId;

    /**
     * 用户要求查询或处理的业务开始时间。
     */
    @Field("businessStartTime")
    private Long businessStartTime;

    /**
     * 用户要求查询或处理的业务结束时间。
     */
    @Field("businessEndTime")
    private Long businessEndTime;

    /**
     * 执行状态：RUNNING、SUCCESS、FAILED。
     */
    @Indexed
    @Field("status")
    private String status;

    /**
     * 执行开始时间，使用 Unix 毫秒时间戳便于排序。
     */
    @Indexed
    @Field("startAt")
    private Long startAt;

    /**
     * 执行结束时间，使用 Unix 毫秒时间戳便于排序。
     */
    @Field("endAt")
    private Long endAt;

    /**
     * 本次 Agent 执行总耗时，单位毫秒。
     */
    @Field("durationMs")
    private Long durationMs;

    /**
     * 失败时记录异常摘要，便于定位问题。
     */
    @Field("errorMessage")
    private String errorMessage;
}

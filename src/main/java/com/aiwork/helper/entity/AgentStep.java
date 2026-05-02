package com.aiwork.helper.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * Agent 执行过程中的单个 Tool 调用记录。
 */
@Data
@Document(collection = "agent_step")
public class AgentStep {

    /**
     * MongoDB 主键。
     */
    @Id
    private String id;

    /**
     * 所属 AgentRun 的 ID，用于串起完整执行链路。
     */
    @Indexed
    @Field("runId")
    private String runId;

    /**
     * Tool 名称，例如 queryKnowledge、createTodo。
     */
    @Indexed
    @Field("toolName")
    private String toolName;

    /**
     * Tool 入参快照，面试时可以讲成 Agent 可观测性的一部分。
     */
    @Field("input")
    private String input;

    /**
     * Tool 出参摘要，避免排查时只能看日志。
     */
    @Field("output")
    private String output;

    /**
     * Tool 执行状态：SUCCESS、FAILED。
     */
    @Indexed
    @Field("status")
    private String status;

    /**
     * Tool 开始执行时间。
     */
    @Field("startAt")
    private Long startAt;

    /**
     * Tool 结束执行时间。
     */
    @Field("endAt")
    private Long endAt;

    /**
     * Tool 执行耗时，单位毫秒。
     */
    @Field("durationMs")
    private Long durationMs;

    /**
     * Tool 调用失败时的异常摘要。
     */
    @Field("errorMessage")
    private String errorMessage;
}

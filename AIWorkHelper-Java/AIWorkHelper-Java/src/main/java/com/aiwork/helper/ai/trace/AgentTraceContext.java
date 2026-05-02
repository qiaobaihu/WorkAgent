package com.aiwork.helper.ai.trace;

/**
 * 保存当前线程正在执行的 Agent runId。
 */
public final class AgentTraceContext {

    /**
     * ThreadLocal 让 Tool 在不改方法签名的情况下拿到当前 runId。
     */
    private static final ThreadLocal<String> CURRENT_RUN_ID = new ThreadLocal<>();

    /**
     * 工具类不需要被实例化。
     */
    private AgentTraceContext() {
    }

    /**
     * 写入当前 Agent 执行链路 ID。
     */
    public static void setRunId(String runId) {
        CURRENT_RUN_ID.set(runId);
    }

    /**
     * 读取当前 Agent 执行链路 ID。
     */
    public static String getRunId() {
        return CURRENT_RUN_ID.get();
    }

    /**
     * 请求结束后清理 ThreadLocal，避免线程复用导致串号。
     */
    public static void clear() {
        CURRENT_RUN_ID.remove();
    }
}

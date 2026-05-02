package com.aiwork.helper.ai.trace;

import com.aiwork.helper.entity.AgentRun;
import com.aiwork.helper.entity.AgentStep;
import com.aiwork.helper.repository.AgentRunRepository;
import com.aiwork.helper.repository.AgentStepRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.function.Supplier;

/**
 * Agent 执行链路追踪服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentTraceService {

    /**
     * Tool 出参最多保存的字符数，避免 MongoDB 记录过大。
     */
    private static final int MAX_OUTPUT_LENGTH = 4000;

    /**
     * AgentRun 持久化仓库。
     */
    private final AgentRunRepository agentRunRepository;

    /**
     * AgentStep 持久化仓库。
     */
    private final AgentStepRepository agentStepRepository;

    /**
     * 创建一次 Agent 执行记录。
     */
    public String startRun(String userId, String runType, String input, String relationId,
                           Long businessStartTime, Long businessEndTime) {
        AgentRun run = new AgentRun();
        run.setUserId(userId);
        run.setRunType(runType);
        run.setInput(input);
        run.setRelationId(relationId);
        run.setBusinessStartTime(businessStartTime);
        run.setBusinessEndTime(businessEndTime);
        run.setStatus("RUNNING");
        run.setStartAt(System.currentTimeMillis());
        AgentRun saved = agentRunRepository.save(run);
        log.info("AgentRun started: runId={}, userId={}, runType={}", saved.getId(), userId, runType);
        return saved.getId();
    }

    /**
     * 标记 Agent 执行成功。
     */
    public void completeRun(String runId, String output) {
        agentRunRepository.findById(runId).ifPresent(run -> {
            long now = System.currentTimeMillis();
            run.setOutput(truncate(output));
            run.setStatus("SUCCESS");
            run.setEndAt(now);
            run.setDurationMs(now - run.getStartAt());
            agentRunRepository.save(run);
            log.info("AgentRun completed: runId={}, durationMs={}", runId, run.getDurationMs());
        });
    }

    /**
     * 标记 Agent 执行失败。
     */
    public void failRun(String runId, Throwable throwable) {
        agentRunRepository.findById(runId).ifPresent(run -> {
            long now = System.currentTimeMillis();
            run.setStatus("FAILED");
            run.setEndAt(now);
            run.setDurationMs(now - run.getStartAt());
            run.setErrorMessage(throwable.getMessage());
            agentRunRepository.save(run);
            log.warn("AgentRun failed: runId={}, error={}", runId, throwable.getMessage());
        });
    }

    /**
     * 包装 Tool 执行逻辑，并自动记录入参、出参、耗时和状态。
     */
    public String traceTool(String toolName, String input, Supplier<String> supplier) {
        String runId = AgentTraceContext.getRunId();
        long startAt = System.currentTimeMillis();
        try {
            String output = supplier.get();
            saveStep(runId, toolName, input, output, startAt, null);
            return output;
        } catch (RuntimeException e) {
            saveStep(runId, toolName, input, null, startAt, e);
            throw e;
        }
    }

    /**
     * 记录 AOP 捕获到的 Tool 调用结果。
     */
    public void recordToolStep(String toolName, String input, String output,
                               long startAt, Throwable throwable) {
        String runId = AgentTraceContext.getRunId();
        saveStep(runId, toolName, input, output, startAt, throwable);
    }

    /**
     * 保存单个 Tool 调用步骤。
     */
    private void saveStep(String runId, String toolName, String input, String output,
                          long startAt, Throwable throwable) {
        if (runId == null || runId.isBlank()) {
            return;
        }
        long endAt = System.currentTimeMillis();
        AgentStep step = new AgentStep();
        step.setRunId(runId);
        step.setToolName(toolName);
        step.setInput(truncate(input));
        step.setOutput(truncate(output));
        step.setStatus(throwable == null ? "SUCCESS" : "FAILED");
        step.setStartAt(startAt);
        step.setEndAt(endAt);
        step.setDurationMs(endAt - startAt);
        step.setErrorMessage(throwable == null ? null : throwable.getMessage());
        agentStepRepository.save(step);
        log.info("AgentStep saved: runId={}, toolName={}, status={}, durationMs={}",
                runId, toolName, step.getStatus(), step.getDurationMs());
    }

    /**
     * 截断长文本，避免追踪记录过大。
     */
    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        if (value.length() <= MAX_OUTPUT_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_OUTPUT_LENGTH) + "...";
    }
}

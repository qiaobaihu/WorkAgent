package com.aiwork.helper.controller;

import com.aiwork.helper.dto.response.ApiResponse;
import com.aiwork.helper.entity.AgentRun;
import com.aiwork.helper.entity.AgentStep;
import com.aiwork.helper.repository.AgentRunRepository;
import com.aiwork.helper.repository.AgentStepRepository;
import com.aiwork.helper.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Agent 执行链路查询接口。
 */
@RestController
@RequestMapping("/v1/agent-trace")
@RequiredArgsConstructor
public class AgentTraceController {

    /**
     * Agent Run 仓库。
     */
    private final AgentRunRepository agentRunRepository;

    /**
     * Agent Step 仓库。
     */
    private final AgentStepRepository agentStepRepository;

    /**
     * 查询当前用户最近的 Agent 执行记录。
     */
    @GetMapping("/runs")
    public ApiResponse<List<AgentRun>> runs(@RequestParam(defaultValue = "20") int limit) {
        // 获取当前登录用户的 ID，用于后续只查询该用户的数据
        String userId = SecurityUtils.getCurrentUserId();
        // 对前端传入的 limit 做安全限制：最小 1 条，最大 50 条，防止一次查太多或负数
        int safeLimit = Math.max(1, Math.min(limit, 50));
        // 根据用户 ID 倒序查询该用户的所有 AgentRun 记录（按开始时间降序）
        List<AgentRun> runs = agentRunRepository.findByUserIdOrderByStartAtDesc(userId)
                .stream()
                // 只取安全限制条数，避免返回过多数据
                .limit(safeLimit)
                // 收集成不可变 List 返回
                .toList();
        // 封装成统一响应对象并返回
        return ApiResponse.success(runs);
    }

    /**
     * 查询某次 Agent 执行下的 Tool 调用步骤。
     */
    @GetMapping("/runs/{runId}/steps")
    public ApiResponse<List<AgentStep>> steps(@PathVariable String runId) {
        return ApiResponse.success(agentStepRepository.findByRunIdOrderByStartAtAsc(runId));
    }
}

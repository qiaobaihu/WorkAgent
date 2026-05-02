package com.aiwork.helper.ai.trace;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 统一拦截 Spring AI Tool 方法并记录执行链路。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AgentToolTraceAspect {

    /**
     * Agent 执行链路追踪服务。
     */
    private final AgentTraceService agentTraceService;

    /**
     * JSON 序列化工具，用于记录 Tool 入参和出参。
     */
    private final ObjectMapper objectMapper;

    /**
     * 拦截所有带 @Tool 注解的方法。
     */
    @Around("@annotation(tool)")
    public Object traceToolCall(ProceedingJoinPoint joinPoint, Tool tool) throws Throwable {
        String runId = AgentTraceContext.getRunId();
        if (runId == null || runId.isBlank()) {
            return joinPoint.proceed();
        }
        long startAt = System.currentTimeMillis();
        String toolName = resolveToolName(joinPoint);
        String input = serializeInput(joinPoint);
        try {
            Object output = joinPoint.proceed();
            agentTraceService.recordToolStep(toolName, input, serializeObject(output), startAt, null);
            return output;
        } catch (Throwable throwable) {
            agentTraceService.recordToolStep(toolName, input, null, startAt, throwable);
            throw throwable;
        }
    }

    /**
     * 解析 Tool 名称，默认使用 Java 方法名。
     */
    private String resolveToolName(ProceedingJoinPoint joinPoint) {
        return joinPoint.getSignature().getName();
    }

    /**
     * 将方法参数组装成可读的 JSON 字符串。
     */
    private String serializeInput(ProceedingJoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String[] parameterNames = signature.getParameterNames();
        Object[] args = joinPoint.getArgs();
        Map<String, Object> input = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            String name = parameterNames != null && i < parameterNames.length ? parameterNames[i] : "arg" + i;
            input.put(name, args[i]);
        }
        return serializeObject(input);
    }

    /**
     * 将任意对象安全序列化成字符串。
     */
    private String serializeObject(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            log.debug("Tool trace serialize failed: {}", e.getMessage());
            return String.valueOf(value);
        }
    }
}

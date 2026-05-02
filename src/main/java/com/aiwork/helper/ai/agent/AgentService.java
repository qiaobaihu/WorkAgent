package com.aiwork.helper.ai.agent;

import com.aiwork.helper.ai.tools.ChatTools;
import com.aiwork.helper.ai.tools.TodoTools;
import com.aiwork.helper.ai.trace.AgentTraceContext;
import com.aiwork.helper.ai.trace.AgentTraceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * WorkAgent 核心服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {

    /**
     * Spring AI 的统一对话客户端，内部已注册 Tool 和 ChatMemory Advisor。
     */
    private final ChatClient chatClient;

    /**
     * Agent 执行链路追踪服务。
     */
    private final AgentTraceService agentTraceService;

    /**
     * 普通阻塞式 Agent 对话入口。
     */
    /**
     * 普通阻塞式 Agent 对话入口。
     * 逐行说明：
     * 1. 记录用户请求日志，包含 userId、relationId 与用户输入。
     * 2. 调用 agentTraceService 生成本次对话的唯一 runId，用于链路追踪。
     * 3. try 块开始：确保后续无论成功或异常都能正确清理 ThreadLocal。
     * 4. 将当前请求上下文（用户、时间范围、runId）绑定到 ThreadLocal，供后续 Tool 读取。
     * 5. 构造 ChatClient 请求：先设置系统提示词，再设置用户消息，再通过 advisor 指定对话记忆 ID。
     * 6. 使用阻塞式 call() 发起调用，并获取完整响应内容。
     * 7. 调用成功：将响应内容传入 agentTraceService 标记本次运行成功。
     * 8. 记录成功日志，输出 runId 与响应长度。
     * 9. 返回完整响应字符串。
     * 10. catch 块：任何异常均会被捕获。
     * 11. 异常时：调用 agentTraceService 标记本次运行失败，并传入异常对象。
     * 12. 记录错误日志，包含 runId、userId 与异常堆栈。
     * 13. 向用户返回固定错误提示，附带异常消息。
     * 14. finally 块：无论成功或异常，均清理 ThreadLocal，防止线程复用时上下文串扰。
     */
    public String chat(String userId, String userInput, String relationId, Long startTime, Long endTime) {
        log.info("Agent chat request: userId={}, relationId={}, input={}", userId, relationId, userInput);
        String runId = agentTraceService.startRun(userId, "CHAT", userInput, relationId, startTime, endTime);
        try {
            bindToolContext(userId, relationId, startTime, endTime, runId);
            String response = chatClient.prompt()
                    .system(buildSystemPrompt())
                    .user(userInput)
                    .advisors(advisorSpec -> advisorSpec
                            .param("chat_memory_conversation_id", userId))
                    .call()
                    .content();
            agentTraceService.completeRun(runId, response);
            log.info("Agent chat completed: runId={}, responseLength={}",
                    runId, response == null ? 0 : response.length());
            return response;
        } catch (Exception e) {
            agentTraceService.failRun(runId, e);
            log.error("Agent chat failed: runId={}, userId={}", runId, userId, e);
            return "抱歉，处理请求时发生错误: " + e.getMessage();
        } finally {
            clearToolContext();
        }
    }

    /**
     * SSE 流式 Agent 对话入口。
     */
    /**
     * SSE 流式 Agent 对话入口。
     * 逐行说明：
     * 1. 记录用户流式请求日志，包含 userId、relationId 与用户输入。
     * 2. 调用 agentTraceService 生成本次流式对话的唯一 runId，用于链路追踪。
     * 3. 初始化 StringBuilder，用于在流式过程中累积完整答案，便于最终落库追踪。
     * 4. 返回 Flux.defer：延迟执行，确保每个订阅都能拿到独立的上下文与 runId。
     * 5. 在延迟执行的 lambda 中，先将当前请求上下文绑定到 ThreadLocal，供后续 Tool 读取。
     * 6. 构造 ChatClient 请求：先设置系统提示词，再设置用户消息，再通过 advisor 指定对话记忆 ID。
     * 7. 使用 stream() 发起流式调用，获取 Flux<String> 类型的内容流。
     * 8. 对每一个流式片段（chunk）执行 doOnNext：将其追加到 streamedAnswer 中，实现累积。
     * 9. 当流式内容全部发送完成时，调用 agentTraceService.completeRun 标记成功，并传入累积的完整答案。
     * 10. 当流式过程中发生异常时，调用 agentTraceService.failRun 标记失败，并传入异常对象。
     * 11. 无论流式完成、异常还是取消，均在 doFinally 中清理 ThreadLocal，防止线程复用时上下文串扰。
     */
    public Flux<String> streamChat(String userId, String userInput, String relationId, Long startTime, Long endTime) {
        log.info("Agent stream request: userId={}, relationId={}, input={}", userId, relationId, userInput);
        String runId = agentTraceService.startRun(userId, "STREAM", userInput, relationId, startTime, endTime);
        StringBuilder streamedAnswer = new StringBuilder();
        // 使用 Flux.defer 延迟创建流，确保每个订阅都能拿到独立的 ThreadLocal 上下文与 runId
        return Flux.defer(() -> {
            // 在流开始之前，将当前请求的上下文绑定到 ThreadLocal，供后续 Tool 读取
            bindToolContext(userId, relationId, startTime, endTime, runId);
            return chatClient.prompt()
                    .system(buildSystemPrompt())
                    .user(userInput)
                    .advisors(advisorSpec -> advisorSpec
                            .param("chat_memory_conversation_id", userId))
                    .stream()
                    .content()
                    .doOnNext(chunk -> appendChunk(streamedAnswer, chunk))
                    .doOnComplete(() -> agentTraceService.completeRun(runId, streamedAnswer.toString()))
                    .doOnError(error -> agentTraceService.failRun(runId, error))
                    .doFinally(signalType -> clearToolContext());
        });
    }

    /**
     * 将当前请求上下文绑定到 ThreadLocal，供 Tool 读取。
     */
    private void bindToolContext(String userId, String relationId, Long startTime, Long endTime, String runId) {
        TodoTools.setCurrentUserId(userId);
        ChatTools.setChatContext(relationId, startTime, endTime);
        AgentTraceContext.setRunId(runId);
    }

    /**
     * 清理 ThreadLocal，避免容器线程复用时串用户上下文。
     */
    private void clearToolContext() {
        TodoTools.clearCurrentUserId();
        ChatTools.clearChatContext();
        AgentTraceContext.clear();
    }

    /**
     * 累积流式输出，方便最终落库追踪完整答案。
     */
    private void appendChunk(StringBuilder streamedAnswer, String chunk) {
        if (chunk != null) {
            streamedAnswer.append(chunk);
        }
    }

    /**
     * 构建 WorkAgent 系统提示词。
     */
    private String buildSystemPrompt() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        LocalDate tomorrow = today.plusDays(1);
        long nowTimestamp = now.atZone(ZoneId.systemDefault()).toEpochSecond();
        long tomorrowMidnight = tomorrow.atStartOfDay().atZone(ZoneId.systemDefault()).toEpochSecond();

        return String.format("""
                你是 WorkAgent 智能办公助手，负责帮助用户处理待办、审批、知识库问答和聊天总结等办公任务。

                ## 当前时间
                - 当前时间: %s
                - 当前时间戳: %d
                - 明天 00:00 时间戳: %d

                ## 可用工具
                - createTodo: 创建待办事项。
                - findTodos: 查询待办列表。
                - createLeaveApproval: 创建请假审批。
                - createPunchApproval: 创建补卡审批。
                - createGoOutApproval: 创建外出审批。
                - findApprovals: 查询审批记录。
                - queryKnowledge: 从知识库检索公司制度、流程或文档内容。
                - updateKnowledge: 使用上传 PDF 更新知识库。
                - clearKnowledge: 清空知识库。
                - getRecentUploadedFiles: 获取最近上传文件。
                - getLatestUploadedFilePath: 获取最近上传 PDF 路径。
                - getChatLogs: 获取当前聊天记录。
                - summarizeChatLogs: 总结聊天记录。
                - parseTime: 将自然语言时间转换成 Unix 时间戳。
                - getCurrentTime: 获取当前时间。
                - getUserIdByName: 根据用户名查询用户 ID。

                ## 执行要求
                1. 先判断用户意图，再选择必要的工具，不要无意义调用工具。
                2. 创建待办、审批前，如果涉及时间，请优先使用 parseTime 得到准确时间戳。
                3. 需要指定用户时，优先通过 getUserIdByName 获取用户 ID。
                4. 知识库回答必须优先基于检索内容，并在答案中保留来源信息。
                5. 总结聊天记录时，需要提取待办、决策、风险和后续动作。
                6. 如果信息不足，请用中文说明缺少什么，不要编造。

                ## 时间计算示例
                - 明天上午 9 点 = %d + 9 * 3600 = %d
                - 明天下午 2 点 = %d + 14 * 3600 = %d
                - 明天下午 2 点 30 分 = %d + 14 * 3600 + 30 * 60 = %d
                """,
                now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                nowTimestamp,
                tomorrowMidnight,
                tomorrowMidnight, tomorrowMidnight + 9 * 3600,
                tomorrowMidnight, tomorrowMidnight + 14 * 3600,
                tomorrowMidnight, tomorrowMidnight + 14 * 3600 + 30 * 60);
    }
}

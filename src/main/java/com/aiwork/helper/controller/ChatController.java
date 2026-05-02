package com.aiwork.helper.controller;

import com.aiwork.helper.dto.request.ChatRequest;
import com.aiwork.helper.dto.response.ApiResponse;
import com.aiwork.helper.dto.response.ChatResponse;
import com.aiwork.helper.dto.websocket.ChatMessage;
import com.aiwork.helper.security.SecurityUtils;
import com.aiwork.helper.service.ChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/v1/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping
    public ApiResponse<ChatResponse> chat(@RequestBody ChatRequest request) {
        String userId = SecurityUtils.getCurrentUserId();

        log.info("AI chat request: userId={}, chatType={}, relationId={}",
                userId, request.getChatType(), request.getRelationId());

        try {
            String aiResponse = chatService.handleAIChat(
                    userId,
                    request.getPrompts(),
                    request.getRelationId(),
                    request.getStartTime(),
                    request.getEndTime()
            );

            ChatResponse chatResponse = ChatResponse.builder()
                    .chatType(request.getChatType() != null ? request.getChatType() : 0)
                    .data(aiResponse)
                    .build();

            return ApiResponse.success(chatResponse);
        } catch (Exception e) {
            log.error("AI chat failed: userId={}, prompts={}", userId, request.getPrompts(), e);
            return ApiResponse.fail("AI service unavailable: " + e.getMessage());
        }
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> streamChat(@RequestBody ChatRequest request) {
        String userId = SecurityUtils.getCurrentUserId();
        // 创建一个永不超时的 SseEmitter 实例，用于向客户端持续推送 SSE（Server-Sent Events）流式数据
        SseEmitter emitter = new SseEmitter(0L);

        chatService.streamAIChat(
                userId,
                request.getPrompts(),
                request.getRelationId(),
                request.getStartTime(),
                request.getEndTime(),
                emitter
        );

        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .cacheControl(CacheControl.noCache())
                .header("Connection", "keep-alive")
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }
// 服务端发消息 -> 前端渲染 -> 前端调 /ack 接口 -> 服务端落库标记。 （闭环，确保消息必达）
    @PostMapping("/ack/{messageId}")
    public ApiResponse<Void> ackMessage(@PathVariable String messageId) {
        String userId = SecurityUtils.getCurrentUserId();
        chatService.ackMessage(messageId, userId);
        return ApiResponse.success(null);
    }
//前端初始化/重连 -> 调 /unread 接口拉取未被标记的消息 -> 前端渲染 -> 前端补调 /ack 接口。 （补偿，解决离线丢失）
    @GetMapping("/unread")
    public ApiResponse<List<ChatMessage>> unreadMessages(
            @RequestParam String conversationId,
            @RequestParam(defaultValue = "50") int limit) {
        String userId = SecurityUtils.getCurrentUserId();
        List<ChatMessage> messages = chatService.getUnreadMessages(userId, conversationId, limit);
        return ApiResponse.success(messages);
    }
}

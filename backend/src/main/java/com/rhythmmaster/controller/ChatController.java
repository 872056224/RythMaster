package com.rhythmmaster.controller;

import com.rhythmmaster.entity.dto.ApiResponse;
import com.rhythmmaster.service.ChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    /**
     * AI Chat endpoint with SSE streaming.
     * Accepts: { "message": "...", "mode": "local|cloud", "history": [...] }
     * Returns: SSE stream with events: status, output, done
     */
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@RequestBody Map<String, Object> request) {
        String message = (String) request.getOrDefault("message", "");
        String mode = (String) request.getOrDefault("mode", "local");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> history = (List<Map<String, Object>>) request.getOrDefault("history", List.of());

        if (message == null || message.isBlank()) {
            SseEmitter emitter = new SseEmitter();
            try {
                emitter.send(SseEmitter.event()
                        .name("error")
                        .data("{\"error\": \"消息不能为空\"}"));
                emitter.complete();
            } catch (Exception e) {
                emitter.completeWithError(e);
            }
            return emitter;
        }

        log.info("Chat request: mode={}, message={}", mode, message);
        return chatService.chat(message, mode, history);
    }

    /**
     * Health check for chat endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<ApiResponse<String>> health() {
        return ResponseEntity.ok(ApiResponse.success("Chat service is running"));
    }
}

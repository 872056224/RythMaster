package com.rhythmmaster.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

public interface ChatService {
    SseEmitter chat(String message, String mode, java.util.List<Map<String, Object>> history);
}

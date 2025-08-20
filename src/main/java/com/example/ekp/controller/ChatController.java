package com.example.ekp.controller;

import com.example.ekp.dto.ChatHistoryResponse;
import com.example.ekp.dto.ChatRequest;
import com.example.ekp.dto.ChatResponse;
import com.example.ekp.service.ChatService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Set;

@RestController
@RequestMapping("/api")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping(value = "/chat", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ChatResponse> chat(@RequestBody ChatRequest request) {
        // 如果沒有提供 sessionId，使用預設值
        String sessionId = request.sessionId() != null ? request.sessionId() : "default";

        return chatService.reply(request.message(), sessionId)
                .map(ChatResponse::new);
    }

    @DeleteMapping("/chat/session/{sessionId}")
    public Mono<Void> clearSession(@PathVariable String sessionId) {
        chatService.clearSession(sessionId);
        return Mono.empty();
    }

    @DeleteMapping("/chat/sessions")
    public Mono<Void> clearAllSessions() {
        chatService.clearAllSessions();
        return Mono.empty();
    }

    @GetMapping("/chat/session/{sessionId}/history")
    public Mono<ChatHistoryResponse> getSessionHistory(@PathVariable String sessionId) {
        return Mono.just(chatService.getSessionHistory(sessionId));
    }

    @GetMapping("/chat/sessions")
    public Mono<Set<String>> getAllSessions() {
        return Mono.just(chatService.getAllSessionIds());
    }

    @GetMapping("/chat/session/{sessionId}/exists")
    public Mono<Boolean> sessionExists(@PathVariable String sessionId) {
        return Mono.just(chatService.sessionExists(sessionId));
    }
}
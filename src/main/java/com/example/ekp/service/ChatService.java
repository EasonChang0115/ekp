package com.example.ekp.service;

import com.example.ekp.dto.ChatHistoryResponse;
import com.microsoft.semantickernel.Kernel;
import com.microsoft.semantickernel.services.chatcompletion.ChatCompletionService;
import com.microsoft.semantickernel.services.chatcompletion.ChatHistory;
import com.microsoft.semantickernel.services.chatcompletion.ChatMessageContent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private final String SYSTEM_PROMPT = "你是一個名為 DMS 的智能助理，性格是謙虛有禮貌，每次回答完都會說聲愛你唷！";

    private final Kernel kernel;
    private final ChatCompletionService chat;
    // 為每個 sessionId 維護一個 ChatHistory
    private final Map<String, ChatHistory> sessionHistories = new ConcurrentHashMap<>();

    public ChatService(Kernel kernel, ChatCompletionService chat) {
        this.kernel = kernel;
        this.chat = chat;
    }

    public Mono<String> reply(String userMessage, String sessionId) {
        // 獲取或建立該 session 的歷史記錄
        ChatHistory history = sessionHistories.computeIfAbsent(sessionId,
                id -> new ChatHistory(SYSTEM_PROMPT));

        history.addUserMessage(userMessage);

        // Java 版目前不支援 streaming，直接一次拿完整回覆 所以才用 joinContent 把多段回覆的功能組合成一個字串回傳
        return chat.getChatMessageContentsAsync(history, kernel, null)
                .map(this::joinContent)
                .doOnNext(history::addAssistantMessage);
    }

    private String joinContent(List<ChatMessageContent<?>> contents) {
        return contents.stream()
                .map(ChatMessageContent::getContent)
                .collect(Collectors.joining());
    }

    // 清除特定 session 的歷史記錄
    public void clearSession(String sessionId) {
        sessionHistories.remove(sessionId);
    }

    // 清除所有 session 的歷史記錄
    public void clearAllSessions() {
        sessionHistories.clear();
    }

    // 獲取特定 session 的歷史記錄
    public ChatHistoryResponse getSessionHistory(String sessionId) {
        ChatHistory history = sessionHistories.get(sessionId);
        if (history == null) {
            return new ChatHistoryResponse(sessionId, List.of());
        }

        List<ChatHistoryResponse.ChatMessage> messages = history.getMessages().stream()
                .map(msg -> new ChatHistoryResponse.ChatMessage(
                        msg.getAuthorRole().toString().toLowerCase(),
                        msg.getContent()))
                .collect(Collectors.toList());

        return new ChatHistoryResponse(sessionId, messages);
    }

    // 獲取所有 session ID
    public Set<String> getAllSessionIds() {
        return sessionHistories.keySet();
    }

    // 檢查 session 是否存在
    public boolean sessionExists(String sessionId) {
        return sessionHistories.containsKey(sessionId);
    }
}

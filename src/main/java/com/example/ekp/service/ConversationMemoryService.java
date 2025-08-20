package com.example.ekp.service;

import com.microsoft.semantickernel.services.chatcompletion.ChatHistory;
import com.microsoft.semantickernel.services.chatcompletion.ChatMessageContent;
import com.microsoft.semantickernel.services.chatcompletion.AuthorRole;
import org.springframework.stereotype.Service;

import java.time.Instant;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ConversationMemoryService {

    // 簡單 In-Memory：key = conversationId
    private final Map<String, ConversationState> store = new HashMap<>();

    // 參數可調
    private final int maxTurns;        // 最多保留幾輪完整消息
    private final int summaryAfter;    // 超過幾輪開始做摘要

    public ConversationMemoryService() {
        this(6, 8); // 預設：保留 6 輪，8 輪後開始摘要
    }

    public ConversationMemoryService(int maxTurns, int summaryAfter) {
        this.maxTurns = Math.max(4, maxTurns);
        this.summaryAfter = Math.max(6, summaryAfter);
    }

    public synchronized ConversationState get(String conversationId) {
        return store.computeIfAbsent(conversationId, ConversationState::new);
    }

    public synchronized void appendUser(String conversationId, String text) {
        var st = get(conversationId);
        st.history.addUserMessage(text);          // 內建 helper
        st.lastUpdated = Instant.now();
    }

    public synchronized void appendAssistant(String conversationId, String text) {
        var st = get(conversationId);
        st.history.addAssistantMessage(text);     // 內建 helper
        st.lastUpdated = Instant.now();
    }

    /** 超過門檻就做「滾動摘要」：把最早的多輪合併成一段 system summary */
    public synchronized boolean shouldSummarize(String conversationId) {
        var st = get(conversationId);
        int turns = countTurns(st.history);
        return turns >= summaryAfter;
    }

    public synchronized void applySummary(String conversationId, String summary) {
        var st = get(conversationId);
        // 清掉舊對話，留下 summary + 最近幾輪
        ChatHistory newH = new ChatHistory();
        if (summary != null && !summary.isBlank()) {
            newH.addSystemMessage("對話摘要（供模型參考）：\n" + summary);
            st.runningSummary = summary;
        }
        // 把最後 maxTurns*2 則訊息搬過來（user/assistant 各算一則）
        List<ChatMessageContent<?>> msgs = st.history.getMessages();
        int keep = Math.min(msgs.size(), maxTurns * 2);
        for (int i = Math.max(0, msgs.size() - keep); i < msgs.size(); i++) {
            newH.addMessage(msgs.get(i));
        }
        st.history = newH;
        st.lastUpdated = Instant.now();
    }

    /** 計算輪數：以 USER 與 ASSISTANT 的成對訊息近似估算 */
    private static int countTurns(ChatHistory h) {
        long users = h.getMessages().stream()
                .filter(m -> m.getAuthorRole() == AuthorRole.USER)
                .count();
        long assists = h.getMessages().stream()
                .filter(m -> m.getAuthorRole() == AuthorRole.ASSISTANT)
                .count();
        return (int) Math.min(users, assists);
    }

    // 會話狀態
    public static class ConversationState {
        public final String id;
        public ChatHistory history = new ChatHistory();
        public String runningSummary = "";
        public Instant lastUpdated = Instant.now();

        public ConversationState(String id) { this.id = id; }
    }
}

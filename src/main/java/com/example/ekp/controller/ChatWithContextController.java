package com.example.ekp.controller;

import com.example.ekp.service.ConversationMemoryService;
import com.example.ekp.utils.PgVectorRepository;
import com.microsoft.semantickernel.Kernel;
import com.microsoft.semantickernel.services.chatcompletion.*;
import com.microsoft.semantickernel.services.textembedding.TextEmbeddingGenerationService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/context")
public class ChatWithContextController {

    private final Kernel kernel;
    private final ChatCompletionService chat;
    private final TextEmbeddingGenerationService embedSvc;
    private final PgVectorRepository repo;
    private final ConversationMemoryService memory;

    public ChatWithContextController(
            Kernel kernel,
            ChatCompletionService chat,
            TextEmbeddingGenerationService embedSvc,
            PgVectorRepository repo) {
        this.kernel = kernel;
        this.chat = chat;
        this.embedSvc = embedSvc;
        this.repo = repo;
        this.memory = new ConversationMemoryService(6, 8);
    }

    /** 單一入口：支援 conversationId、可選 fileId（限定檔案檢索）與 topK */
    @PostMapping(value = "/ask", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Answer ask(@RequestBody Ask req) {
        String convId = (req.conversationId() == null || req.conversationId().isBlank())
                ? java.util.UUID.randomUUID().toString().replace("-", "")
                : req.conversationId();
        String userQ = req.message();

        var state = memory.get(convId);

        if (state.history.getMessages().isEmpty()) {
            state.history.addSystemMessage("""
                    你是專業的企業知識助理。請結合對話歷史和相關檔案內容來回答問題。

                    回答原則：
                    1. 優先考慮對話上下文和歷史記錄
                    2. 參考提供的檔案片段補充資訊
                    3. 如果檔案中沒有相關資訊，請基於對話內容和常識回答
                    4. 使用繁體中文，回答要簡潔有條理
                    5. 保持對話的連貫性和上下文理解
                    """);
        }
        String context = "";
        // 3) RAG：用問題做 embedding → 取 topK 片段
        if (req.fileId() != null && !req.fileId().isBlank()) {
            context = retrieveContext(userQ, req.fileId(), req.k() != null ? req.k() : 5);
        }


        // 4) 組合完整的用戶訊息（包含問題和相關資料）
        String fullUserMessage = userQ;
        if (!context.isEmpty()) {
            fullUserMessage = userQ + "\n\n[參考資料]\n" + context;
        }

        // 5) 對話記憶：加入完整的使用者訊息
        memory.appendUser(convId, fullUserMessage);

        // 6) 呼叫模型
        var out = chat.getChatMessageContentsAsync(state.history, kernel, null)
                .block(Duration.ofSeconds(60));

        String answer = (out == null || out.isEmpty() || out.get(0).getContent() == null)
                ? "（沒有取得結果）"
                : out.get(0).getContent();

        // 7) 把助理回覆加入對話記憶
        memory.appendAssistant(convId, answer);

        // 8) 若對話過長，讓模型幫你生成摘要，並把舊訊息收斂
        if (memory.shouldSummarize(convId)) {
            String summary = summarizeHistory(state.history);
            memory.applySummary(convId, summary);
        }

        return new Answer(convId, answer);
    }

    /** 針對當前問題做向量檢索，組合片段文字 */
    private String retrieveContext(String question, String fileId, int k) {
        var vec = embedSvc.generateEmbeddingsAsync(List.of(question)).block(Duration.ofSeconds(30));
        if (vec == null || vec.isEmpty())
            return "";
        var embedding = vec.get(0).getVector();
        float[] query = new float[embedding.size()];
        for (int i = 0; i < embedding.size(); i++) {
            query[i] = embedding.get(i);
        }

        List<PgVectorRepository.DocHit> hits = (fileId == null || fileId.isBlank())
                ? repo.topK(query, k)
                : repo.topKByFile(fileId, query, k);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < hits.size(); i++) {
            var h = hits.get(i);
            sb.append("[片段 ").append(i + 1).append(" | file=").append(h.fileId()).append(", id=").append(h.chunkId())
                    .append("]\n")
                    .append(h.content()).append("\n\n");
        }
        return sb.toString();
    }

    /** 用模型把整段 chat history 摘要成 1~2 段，供後續輪次帶入 */
    private String summarizeHistory(ChatHistory history) {
        ChatHistory h = new ChatHistory();
        h.addSystemMessage("請把以下對話精煉成 1~2 段摘要，保留事實、任務、未解問題。使用繁體中文。");
        // 只把 user/assistant 訊息丟進去摘要
        history.getMessages().forEach(m -> {
            if (m.getAuthorRole() == AuthorRole.USER)
                h.addUserMessage(m.getContent());
            if (m.getAuthorRole() == AuthorRole.ASSISTANT)
                h.addAssistantMessage(m.getContent());
        });
        var r = chat.getChatMessageContentsAsync(h, kernel, null).block(Duration.ofSeconds(30));
        return (r == null || r.isEmpty() || r.get(0).getContent() == null) ? "" : r.get(0).getContent();
    }

    // DTO
    public record Ask(String conversationId, String message, String fileId, Integer k) {
    }

    public record Answer(String conversationId, String answer) {
    }
}

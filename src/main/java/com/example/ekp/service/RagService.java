package com.example.ekp.service;

import com.microsoft.semantickernel.Kernel;
import com.microsoft.semantickernel.services.chatcompletion.*;
import com.microsoft.semantickernel.services.textembedding.TextEmbeddingGenerationService;
import com.microsoft.semantickernel.services.textembedding.Embedding;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import com.example.ekp.utils.*;

import java.time.Duration;
import java.util.*;

@Service
public class RagService {

    private final TextExtractor extractor;
    private final SimpleChunker chunker;
    private final TextEmbeddingGenerationService embedSvc;
    private final ChatCompletionService chatSvc;
    private final Kernel kernel;
    private final PgVectorRepository repo;

    private static final String DEFAULT_INGESTION_PROMPT = """
            你是企業知識助理。請根據提供的文件片段回答問題。
            回答請使用繁體中文，簡潔且有條理。
            """;

    @Value("${upload.dir:./uploads}")
    private String uploadDir;

    public RagService(TextExtractor extractor,
            SimpleChunker chunker,
            TextEmbeddingGenerationService embedSvc,
            ChatCompletionService chatSvc,
            Kernel kernel,
            PgVectorRepository repo) {
        this.extractor = extractor;
        this.chunker = chunker;
        this.embedSvc = embedSvc;
        this.chatSvc = chatSvc;
        this.kernel = kernel;
        this.repo = repo;
    }

    public String ingest(MultipartFile file) throws Exception {
        String fileId = UUID.randomUUID().toString().replace("-", "");
        String text = extractor.extract(file.getInputStream());

        List<String> chunks = chunker.chunk(text, 1200, 150);
        if (chunks.isEmpty())
            return fileId;
        List<Embedding> embeddingObjs = embedSvc.generateEmbeddingsAsync(chunks)
                .block(Duration.ofSeconds(120));
        List<float[]> embeddings = embeddingObjs == null ? List.of()
                : embeddingObjs.stream().map(e -> toFloatArray(e.getVector())).toList();

        repo.upsertChunks(fileId, chunks, embeddings);
        return fileId;
    }

    public String ask(String question, int k) {
        if (question == null || question.isBlank()) {
            return "請提供問題";
        }

        List<Embedding> qEmbObjs = embedSvc.generateEmbeddingsAsync(List.of(question))
                .block(Duration.ofSeconds(30));
        if (qEmbObjs == null || qEmbObjs.isEmpty())
            return "（無法產生查詢向量）";
        float[] qEmb = toFloatArray(qEmbObjs.get(0).getVector());

        var hits = repo.topK(qEmb, k);

        StringBuilder ctx = new StringBuilder();
        for (int i = 0; i < hits.size(); i++) {
            ctx.append("\n[片段 ").append(i + 1).append("]\n")
                    .append(hits.get(i).content());
        }

        ChatHistory h = new ChatHistory();
        h.addSystemMessage(DEFAULT_INGESTION_PROMPT);
        h.addSystemMessage("=== 文件片段開始 ===\n" + ctx + "\n=== 文件片段結束 ===");
        h.addUserMessage(question);

        var out = chatSvc.getChatMessageContentsAsync(h, kernel, null)
                .block(Duration.ofSeconds(60));

        if (out == null || out.isEmpty() || out.get(0).getContent() == null) {
            return "（沒有取得結果）";
        }
        return out.get(0).getContent();
    }

    /** 將 List<Float> 轉成 float[] */
    private static float[] toFloatArray(List<Float> list) {
        float[] arr = new float[list.size()];
        for (int i = 0; i < list.size(); i++) {
            arr[i] = list.get(i);
        }
        return arr;
    }
}
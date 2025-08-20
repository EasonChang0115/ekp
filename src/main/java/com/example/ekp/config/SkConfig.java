package com.example.ekp.config;

import com.azure.ai.openai.OpenAIAsyncClient;
import com.azure.ai.openai.OpenAIClientBuilder;
import com.azure.core.credential.KeyCredential;
import com.example.ekp.plugins.ToolsPlugin;
import com.microsoft.semantickernel.Kernel;
import com.microsoft.semantickernel.aiservices.openai.chatcompletion.OpenAIChatCompletion;
import com.microsoft.semantickernel.aiservices.openai.textembedding.OpenAITextEmbeddingGenerationService;
import com.microsoft.semantickernel.plugin.KernelPlugin;
import com.microsoft.semantickernel.plugin.KernelPluginFactory;
import com.microsoft.semantickernel.services.chatcompletion.ChatCompletionService;
import com.microsoft.semantickernel.services.textembedding.TextEmbeddingGenerationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;

@Configuration
public class SkConfig {

    @Value("${openai.api.key}")
    private String openaiApiKey;

    @Value("${openai.model:gpt-4o-mini}")
    private String modelId;

    @Value("${openai.model.embed:text-embedding-3-small}")
    private String embedModel;

    @Bean
    public ChatCompletionService chatCompletionService() {
        OpenAIAsyncClient client = new OpenAIClientBuilder()
                .credential(new KeyCredential(openaiApiKey))
                .buildAsyncClient();

        return OpenAIChatCompletion.builder()
                .withOpenAIAsyncClient(client)
                .withModelId(modelId)
                .build();
    }

    @Bean
    public TextEmbeddingGenerationService embeddingService() {
        OpenAIAsyncClient client = new OpenAIClientBuilder()
                .credential(new KeyCredential(openaiApiKey))
                .buildAsyncClient();

        return OpenAITextEmbeddingGenerationService.builder()
                .withOpenAIAsyncClient(client)
                .withModelId(embedModel)
                .build();
    }

    @Bean
    public KernelPlugin toolsKernelPlugin(ToolsPlugin bean) {
        return KernelPluginFactory.createFromObject(bean, "tools");
    }

    @Bean
    public Kernel kernel(ChatCompletionService chat, KernelPlugin toolsPlugin) {
        return Kernel.builder()
                .withAIService(ChatCompletionService.class, chat)
                .withPlugin(toolsPlugin) // 註冊 plugin hen 重要！！！
                .build();
    }
}

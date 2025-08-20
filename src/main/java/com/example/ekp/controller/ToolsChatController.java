package com.example.ekp.controller;

import com.microsoft.semantickernel.Kernel;
import com.microsoft.semantickernel.orchestration.ToolCallBehavior;
import com.microsoft.semantickernel.orchestration.PromptExecutionSettings;
import com.microsoft.semantickernel.orchestration.InvocationContext;
import com.microsoft.semantickernel.orchestration.InvocationReturnMode;
import com.microsoft.semantickernel.services.chatcompletion.ChatCompletionService;
import com.microsoft.semantickernel.services.chatcompletion.ChatHistory;
import com.microsoft.semantickernel.services.chatcompletion.ChatMessageContent;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/tools")
public class ToolsChatController {

    private final ChatCompletionService chat;
    private final Kernel kernel;

    public ToolsChatController(ChatCompletionService chat, Kernel kernel) {
        this.chat = chat;
        this.kernel = kernel;
    }

    @PostMapping(value = "/chat", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Answer chatWithTools(@RequestBody Prompt req) {
        ChatHistory history = new ChatHistory();
        history.addSystemMessage("""
你可以使用工具回答問題。可用工具：
- tools.nowInTz(tz): 查某時區現在時間
- tools.httpGet(url): 取一個 URL 的純文字
請在需要時自行呼叫合適的工具。
""");

        history.addUserMessage( req.message());

        PromptExecutionSettings prompt = PromptExecutionSettings.builder()
                .withTemperature(0.2)
                .build();

        InvocationContext ctx = new InvocationContext.Builder()
                .withPromptExecutionSettings(prompt)
                .withReturnMode(InvocationReturnMode.LAST_MESSAGE_ONLY)
                .withToolCallBehavior(ToolCallBehavior.allowAllKernelFunctions(true)) // autoInvoke=true
                .build();

        List<ChatMessageContent<?>> contents =
                chat.getChatMessageContentsAsync(history, kernel, ctx).block();

        String answer = (contents == null) ? "" :
                contents.stream().map(ChatMessageContent::getContent).collect(Collectors.joining());

        return new Answer(answer);
    }

    public record Prompt(String message) {}
    public record Answer(String answer) {}
}

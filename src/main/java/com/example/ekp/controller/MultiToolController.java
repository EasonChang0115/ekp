package com.example.ekp.controller;

import com.microsoft.semantickernel.Kernel;
import com.microsoft.semantickernel.semanticfunctions.KernelArguments;
import com.microsoft.semantickernel.orchestration.ToolCallBehavior;
import com.microsoft.semantickernel.semanticfunctions.KernelFunction;
import com.microsoft.semantickernel.services.chatcompletion.ChatCompletionService;
import org.springframework.web.bind.annotation.*;
import java.time.Duration;
import java.util.Optional;

@RestController
@RequestMapping("/api/multiTools")
public class MultiToolController {

    private final Kernel kernel;

    public MultiToolController(Kernel kernel, ChatCompletionService chat) {
        this.kernel = kernel;
    }

    @GetMapping(value = "/tea-or-work")
    public Answer teaOrWork() {
        String tz = "Asia/Taipei";

        String prompt = """
                你可以使用以下工具：
                - tools.getHourInTz(tz): 取得指定時區的小時 (0-23)
                - tools.chooseByHour(hour): 根據小時回傳動作字串（zh-TW）

                請嚴格照這個流程：
                1) 呼叫 tools.getHourInTz，參數 tz 為 Asia/Taipei
                2) 取得回傳的小時（hour），再呼叫 tools.chooseByHour(hour)
                3) 最終輸出僅回傳 tools.chooseByHour 的結果，不要加其他文字
                """;

        KernelFunction<Object> fn = KernelFunction.createFromPrompt(prompt).build();

        KernelArguments args = KernelArguments.builder()
                .withVariable("tz", tz)
                .build();

        String result;
        try {
            var functionResult = fn.invokeAsync(kernel)
                    .withArguments(args)
                    .withToolCallBehavior(ToolCallBehavior.allowAllKernelFunctions(true))
                    .block(Duration.ofSeconds(30)); // 超時避免卡住

            result = Optional.ofNullable(functionResult)
                    .map(fr -> (String) fr.getResult())
                    .filter(s -> !s.isBlank())
                    .orElse("（沒有取得結果）");

        } catch (Throwable ex) {
            result = "執行失敗：";
        }

        return new Answer(result);
    }

    // DTO
    public record Req(String tz) {
    }

    public record Answer(String answer) {
    }
}

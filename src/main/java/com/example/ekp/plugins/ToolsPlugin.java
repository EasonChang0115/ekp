package com.example.ekp.plugins;

import com.microsoft.semantickernel.semanticfunctions.annotations.DefineKernelFunction;
import com.microsoft.semantickernel.semanticfunctions.annotations.KernelFunctionParameter;
import org.springframework.stereotype.Component;

@Component
public class ToolsPlugin {

    @DefineKernelFunction(
            name = "nowInTz",
            description = "Get current time in the given IANA timezone",
            returnType = "java.lang.String",
            returnDescription = "Time string like 2025-08-15T10:20:30+08:00"
    )
    public String nowInTz(
            @KernelFunctionParameter(name = "tz", description = "IANA timezone, e.g. Asia/Taipei")
            String tz) {
        System.out.println("調用 nowInTz tools");
        return java.time.ZonedDateTime.now(java.time.ZoneId.of(tz)).toString();
    }

    @DefineKernelFunction(
            name = "httpGet",
            description = "Fetch a URL over HTTP GET and return text content",
            returnType = "java.lang.String",
            returnDescription = "Response body as string"
    )
    public String httpGet(
            @KernelFunctionParameter(name = "url", description = "The URL to fetch")
            String url) throws Exception {
        System.out.println("調用 httpGet tools");
        try (var client = java.net.http.HttpClient.newHttpClient()) {
            var req = java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).GET().build();
            var resp = client.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
            return resp.body();
        }
    }


    @DefineKernelFunction(
            name = "getHourInTz",
            description = "Return current hour (0-23) in the given IANA timezone",
            returnType = "java.lang.Integer",
            returnDescription = "Hour in 0..23"
    )
    public Integer getHourInTz(
            @KernelFunctionParameter(name = "tz", description = "IANA timezone, e.g. Asia/Taipei")
            String tz) {
        System.out.println("調用 getHourInTz tools");
        return java.time.ZonedDateTime.now(java.time.ZoneId.of(tz)).getHour();
    }

    @DefineKernelFunction(
            name = "chooseByHour",
            description = "Given an hour (0-23), return a zh-TW string for the action",
            returnType = "java.lang.String",
            returnDescription = "Action string in zh-TW"
    )
    public String chooseByHour(
            @KernelFunctionParameter(name = "hour", description = "Hour in 0..23")
            Integer hour) {
        System.out.println("調用 chooseByHour tools");

        if (hour == null) return "時間不明，先認真工作";
        // 上午 12 點 = 00:00；下午 12 點 = 12:00
        if (hour == 0)  return "認真工作";
        if (hour == 12) return "吃下午茶";
        // 其它時段你可自行擴寫；這裡示範簡單規則
        return (hour >= 13 && hour <= 17) ? "來杯咖啡，持續產出" : "保持專注";
    }
}

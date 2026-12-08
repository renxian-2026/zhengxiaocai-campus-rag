package com.zhengxiaocai.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 百炼 Responses API 客户端：联网搜索 + 网页正文提取 + 代码解释器。
 *
 * <p>这三个内置工具只存在于 Responses 协议（{@code /responses}），Chat Completions 仅支持 enable_search。
 * Spring AI 2.0.1 尚未提供 Responses 支持，故直接以 HTTP 调用，不影响主链路。</p>
 *
 * <p><b>注意</b>：本工程使用公共 dashscope 端点（无业务空间专属 host），默认走公共 dashscope 端点；
 * 若公共端点不支持 Responses 服务端工具，{@link #isAvailable()} 仍为 true 但调用会失败，
 * 调用方应优先用 {@link com.zhengxiaocai.rag.WebSearchService}（Bing/博查）兜底。</p>
 */
@Service
public class QwenResponsesService {

    private static final Logger log = LoggerFactory.getLogger(QwenResponsesService.class);

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final boolean enabled;
    private final String baseUrl;
    private final String model;
    private final List<String> tools;
    private final boolean enableThinking;
    private final String apiKey;
    private final OkHttpClient httpClient;

    public QwenResponsesService(
            @Value("${oa.ai.responses.enabled:true}") boolean enabled,
            @Value("${oa.ai.responses.base-url:https://dashscope.aliyuncs.com/compatible-mode/v1}") String baseUrl,
            @Value("${oa.ai.responses.model:qwen3.8-flash}") String model,
            @Value("${oa.ai.responses.tools:web_search,web_extractor,code_interpreter}") String tools,
            @Value("${oa.ai.responses.enable-thinking:true}") boolean enableThinking,
            @Value("${oa.ai.responses.timeout-seconds:180}") int timeoutSeconds,
            @Value("${spring.ai.openai.api-key:}") String apiKey) {
        this.enabled = enabled;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.model = model;
        this.tools = parseTools(tools);
        this.enableThinking = enableThinking;
        this.apiKey = apiKey;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(30))
                .writeTimeout(Duration.ofSeconds(30))
                .readTimeout(Duration.ofSeconds(Math.max(timeoutSeconds, 30)))
                .build();
    }

    public boolean isAvailable() {
        return enabled && StringUtils.hasText(apiKey);
    }

    /**
     * 携带内置工具向 Responses API 提问。
     *
     * @param question 需要联网检索或计算的问题
     * @return 模型答复正文；失败时返回可读的错误说明，不抛异常
     */
    public String ask(String question) {
        if (!isAvailable()) {
            return "联网检索能力未启用，请检查 oa.ai.responses 配置与 API Key。";
        }
        try {
            String payload = buildPayload(question);
            Request request = new Request.Builder()
                    .url(this.baseUrl + "/responses")
                    .header("Authorization", "Bearer " + this.apiKey)
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(payload.getBytes(StandardCharsets.UTF_8), JSON))
                    .build();
            try (Response response = httpClient.newCall(request).execute()) {
                String responseBody = response.body() == null ? "" : response.body().string();
                if (!response.isSuccessful()) {
                    log.warn("Responses API 调用失败 status={} body={}", response.code(), responseBody);
                    return "联网检索失败（HTTP " + response.code() + "）：" + abbreviate(responseBody);
                }
                return parseAnswer(responseBody);
            }
        } catch (Exception e) {
            log.error("Responses API 调用异常", e);
            return "联网检索异常：" + e.getMessage();
        }
    }

    private String buildPayload(String question) throws Exception {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", this.model);
        root.put("input", question);
        ArrayNode toolArray = root.putArray("tools");
        for (String tool : this.tools) {
            toolArray.addObject().put("type", tool);
        }
        if (this.enableThinking) {
            root.put("enable_thinking", true);
        }
        return objectMapper.writeValueAsString(root);
    }

    private String parseAnswer(String responseBody) throws Exception {
        JsonNode root = objectMapper.readTree(responseBody);
        StringBuilder answer = new StringBuilder();
        List<String> notes = new ArrayList<>();
        JsonNode output = root.get("output");
        if (output != null && output.isArray()) {
            for (JsonNode item : output) {
                String type = item.path("type").asText();
                switch (type) {
                    case "message" -> appendMessageText(item, answer);
                    case "web_search_call" -> {
                        String query = item.path("action").path("query").asText("");
                        notes.add("联网搜索" + (query.isBlank() ? "" : "：" + query));
                    }
                    case "web_extractor_call" -> {
                        String goal = item.path("goal").asText("");
                        notes.add("网页正文提取" + (goal.isBlank() ? "" : "：" + goal));
                    }
                    case "code_interpreter_call" -> notes.add("代码解释器执行");
                    default -> {
                        // 其余类型（reasoning 等）无需处理
                    }
                }
            }
        }
        if (answer.isEmpty()) {
            String error = root.path("error").path("message").asText("");
            if (!error.isBlank()) {
                return "联网检索未返回结果：" + error;
            }
            return "联网检索未返回有效内容。";
        }
        if (!notes.isEmpty()) {
            answer.append("\n\n（本次调用：").append(String.join("；", notes)).append("）");
        }
        return answer.toString();
    }

    private void appendMessageText(JsonNode item, StringBuilder answer) {
        JsonNode content = item.get("content");
        if (content == null || !content.isArray()) {
            return;
        }
        for (JsonNode part : content) {
            if ("output_text".equals(part.path("type").asText())) {
                answer.append(part.path("text").asText());
            }
        }
    }

    private List<String> parseTools(String raw) {
        List<String> result = new ArrayList<>();
        if (!StringUtils.hasText(raw)) {
            return result;
        }
        for (String item : raw.split(",")) {
            String name = item.trim().toLowerCase(Locale.ROOT);
            if (!name.isEmpty()) {
                result.add(name);
            }
        }
        return result;
    }

    private String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 300 ? text.substring(0, 300) + "..." : text;
    }
}

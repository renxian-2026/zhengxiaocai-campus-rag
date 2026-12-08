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

/**
 * 网页抓取服务（百炼 Anthropic 兼容协议侧）。
 *
 * <p>支持直接指定 URL 抓取页面正文。端点 {@code POST {base-url}/v1/messages}。</p>
 */
@Service
public class WebFetchService {

    private static final Logger log = LoggerFactory.getLogger(WebFetchService.class);

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private static final String BILLING_HEADER = "x-anthropic-billing-header: cc_entrypoint=cli;";

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final boolean enabled;
    private final String baseUrl;
    private final String model;
    private final String toolType;
    private final int maxTokens;
    private final String apiKey;
    private final OkHttpClient httpClient;

    public WebFetchService(
            @Value("${oa.ai.web-fetch.enabled:true}") boolean enabled,
            @Value("${oa.ai.web-fetch.base-url:}") String baseUrl,
            @Value("${oa.ai.web-fetch.model:qwen3.8-flash}") String model,
            @Value("${oa.ai.web-fetch.tool-type:web_fetch_20250910}") String toolType,
            @Value("${oa.ai.web-fetch.max-tokens:4096}") int maxTokens,
            @Value("${oa.ai.web-fetch.timeout-seconds:120}") int timeoutSeconds,
            @Value("${spring.ai.openai.api-key:}") String apiKey) {
        this.enabled = enabled;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.model = model;
        this.toolType = toolType;
        this.maxTokens = maxTokens;
        this.apiKey = apiKey;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(Duration.ofSeconds(30))
                .writeTimeout(Duration.ofSeconds(30))
                .readTimeout(Duration.ofSeconds(Math.max(timeoutSeconds, 30)))
                .build();
    }

    public boolean isAvailable() {
        return enabled && StringUtils.hasText(apiKey) && StringUtils.hasText(baseUrl);
    }

    /**
     * 抓取指定网址并按需求提炼内容。
     *
     * @param url    完整网址（http/https）
     * @param prompt 提炼要求，可为空
     * @return 页面内容的提炼结果；失败时返回可读说明，不抛异常
     */
    public String fetch(String url, String prompt) {
        if (!isAvailable()) {
            return "网页抓取能力未启用，请检查 oa.ai.web-fetch 配置与 API Key。";
        }
        if (!StringUtils.hasText(url) || !url.startsWith("http")) {
            return "请提供以 http:// 或 https:// 开头的完整网址。";
        }
        try {
            String instruction = StringUtils.hasText(prompt) ? prompt : "请提炼该页面的主要内容和结论。";
            String payload = buildPayload(url, instruction);
            Request request = new Request.Builder()
                    .url(this.baseUrl + "/v1/messages")
                    .header("Authorization", "Bearer " + this.apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(payload.getBytes(StandardCharsets.UTF_8), JSON))
                    .build();
            try (Response response = httpClient.newCall(request).execute()) {
                String responseBody = response.body() == null ? "" : response.body().string();
                if (!response.isSuccessful()) {
                    log.warn("web_fetch 调用失败 status={} body={}", response.code(), responseBody);
                    return "网页抓取失败（HTTP " + response.code() + "）：" + abbreviate(responseBody);
                }
                return parseAnswer(responseBody);
            }
        } catch (Exception e) {
            log.error("web_fetch 调用异常", e);
            return "网页抓取异常：" + e.getMessage();
        }
    }

    private String buildPayload(String url, String instruction) throws Exception {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", this.model);
        root.put("max_tokens", this.maxTokens);
        ArrayNode system = root.putArray("system");
        system.addObject().put("type", "text").put("text", BILLING_HEADER);
        ArrayNode messages = root.putArray("messages");
        messages.addObject()
                .put("role", "user")
                .put("content", instruction + "\n\n目标网址：" + url);
        ArrayNode tools = root.putArray("tools");
        tools.addObject().put("type", this.toolType).put("name", "web_fetch");
        return objectMapper.writeValueAsString(root);
    }

    private String parseAnswer(String responseBody) throws Exception {
        JsonNode root = objectMapper.readTree(responseBody);
        StringBuilder answer = new StringBuilder();
        JsonNode content = root.get("content");
        if (content != null && content.isArray()) {
            for (JsonNode part : content) {
                if ("text".equals(part.path("type").asText())) {
                    answer.append(part.path("text").asText());
                }
            }
        }
        if (answer.isEmpty()) {
            String error = root.path("error").path("message").asText("");
            if (!error.isBlank()) {
                return "网页抓取未返回结果：" + error;
            }
            return "网页抓取未返回有效内容。";
        }
        return answer.toString();
    }

    private String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 300 ? text.substring(0, 300) + "..." : text;
    }
}

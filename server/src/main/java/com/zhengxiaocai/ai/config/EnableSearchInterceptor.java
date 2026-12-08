package com.zhengxiaocai.ai.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.Buffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * 为 chat/completions 请求体注入百炼私有参数 enable_search=true。
 *
 * <p>OpenAI 官方协议没有该字段，SDK 无法透传，这里在 HTTP 层补齐。
 * <b>改造点</b>：仅对百炼（dashscope）端点注入；DeepSeek 等其他兼容端点直接跳过，
 * 避免向不识别该字段的端点注入无关参数。</p>
 */
public class EnableSearchInterceptor implements Interceptor {

    private static final Logger log = LoggerFactory.getLogger(EnableSearchInterceptor.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        if (!isChatRequest(request) || request.method().equalsIgnoreCase("GET")) {
            return chain.proceed(request);
        }
        // 仅对百炼端点注入百炼私有参数；DeepSeek 等其他端点跳过
        String host = request.url().host();
        if (host == null || !host.contains("dashscope")) {
            return chain.proceed(request);
        }
        RequestBody originalBody = request.body();
        if (originalBody == null) {
            return chain.proceed(request);
        }
        Buffer buffer = new Buffer();
        originalBody.writeTo(buffer);
        String json = buffer.readString(StandardCharsets.UTF_8);
        String patched = patchEnableSearch(json);
        if (patched == null) {
            return chain.proceed(request);
        }
        MediaType contentType = originalBody.contentType();
        RequestBody newBody = RequestBody.create(patched.getBytes(StandardCharsets.UTF_8), contentType);
        return chain.proceed(request.newBuilder().post(newBody).build());
    }

    private boolean isChatRequest(Request request) {
        String path = request.url().encodedPath();
        return path != null && path.contains("chat/completions");
    }

    private String patchEnableSearch(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isObject()) {
                return null;
            }
            ObjectNode objectNode = (ObjectNode) root;
            JsonNode model = objectNode.get("model");
            if (model != null && model.isTextual()
                    && model.asText().toLowerCase(Locale.ROOT).contains("vl")) {
                // 多模态模型（VLM）不支持 enable_search，注入会导致请求报错，直接跳过
                return null;
            }
            JsonNode existing = objectNode.get("enable_search");
            if (existing != null && existing.isBoolean() && existing.asBoolean()) {
                return null;
            }
            objectNode.put("enable_search", true);
            log.debug("已为百炼聊天请求注入 enable_search=true");
            return objectMapper.writeValueAsString(objectNode);
        } catch (Exception e) {
            log.warn("注入 enable_search 失败，沿用原始请求体: {}", e.getMessage());
            return null;
        }
    }
}

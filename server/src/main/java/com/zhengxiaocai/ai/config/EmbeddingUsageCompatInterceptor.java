package com.zhengxiaocai.ai.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * 兼容 OpenAI 官方 Java SDK 对 embedding 响应 usage 字段的强校验。
 *
 * <p>阿里云百炼 / MaaS 兼容接口经常只返回 total_tokens，或缺省 usage，
 * SDK 读取 prompt_tokens 时会抛出 OpenAIInvalidDataException。</p>
 */
public class EmbeddingUsageCompatInterceptor implements Interceptor {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingUsageCompatInterceptor.class);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        Response response = chain.proceed(request);
        if (!isEmbeddingRequest(request) || !response.isSuccessful() || response.body() == null) {
            return response;
        }
        ResponseBody originalBody = response.body();
        MediaType mediaType = originalBody.contentType();
        Charset charset = mediaType != null && mediaType.charset() != null
                ? mediaType.charset() : StandardCharsets.UTF_8;
        byte[] bytes = originalBody.bytes();
        String json = new String(bytes, charset);
        String patched = patchUsage(json);
        ResponseBody newBody = ResponseBody.create(patched, mediaType);
        return response.newBuilder().body(newBody).build();
    }

    private boolean isEmbeddingRequest(Request request) {
        String path = request.url().encodedPath();
        return path != null && path.contains("embedding");
    }

    private String patchUsage(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isObject()) {
                return json;
            }
            ObjectNode objectNode = (ObjectNode) root;
            ObjectNode usage = asObjectNode(objectNode.get("usage"));
            if (usage == null) {
                usage = objectMapper.createObjectNode();
                objectNode.set("usage", usage);
            }
            boolean changed = false;
            int promptTokens = readTokenCount(usage, "prompt_tokens", "input_tokens");
            int totalTokens = readTokenCount(usage, "total_tokens");
            if (!hasNumber(usage, "prompt_tokens")) {
                int value = promptTokens >= 0 ? promptTokens : Math.max(totalTokens, 0);
                usage.put("prompt_tokens", value);
                changed = true;
            }
            if (!hasNumber(usage, "total_tokens")) {
                int value = totalTokens >= 0 ? totalTokens : Math.max(readTokenCount(usage, "prompt_tokens"), 0);
                usage.put("total_tokens", value);
                changed = true;
            }
            if (changed) {
                log.debug("已补齐 embedding 响应 usage 字段: {}", usage);
                return objectMapper.writeValueAsString(objectNode);
            }
            return json;
        } catch (Exception e) {
            log.warn("补齐 embedding usage 失败，沿用原始响应: {}", e.getMessage());
            return json;
        }
    }

    private ObjectNode asObjectNode(JsonNode node) {
        if (node != null && node.isObject()) {
            return (ObjectNode) node;
        }
        return null;
    }

    private boolean hasNumber(ObjectNode usage, String field) {
        JsonNode node = usage.get(field);
        return node != null && node.isNumber();
    }

    private int readTokenCount(ObjectNode usage, String... keys) {
        for (String key : keys) {
            JsonNode node = usage.get(key);
            if (node == null || node.isNull()) {
                continue;
            }
            if (node.isNumber()) {
                return node.asInt();
            }
            if (node.isTextual()) {
                try {
                    return Integer.parseInt(node.asText().trim());
                } catch (NumberFormatException ignored) {
                    // 忽略无法解析的文本
                }
            }
        }
        return -1;
    }
}

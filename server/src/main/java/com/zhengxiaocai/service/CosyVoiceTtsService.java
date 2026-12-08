package com.zhengxiaocai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhengxiaocai.common.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

/**
 * CosyVoice 语音合成服务（阿里云百炼 WebSocket 协议）。
 *
 * 2026-11-24 新增：为 3D 数字人「郑小财」提供高品质服务端 TTS。
 * - 音色：龙安亲 longanqin_v3（亲和活泼女声，CosyVoice v3-flash）；
 * - 协议：百炼统一 WebSocket 推理入口 wss://dashscope.aliyuncs.com/api-ws/v1/inference/，
 *   交互流程 run-task →（流式收二进制 mp3）→ task-finished；
 * - 实现：JDK 17 内置 java.net.http.WebSocket，零新增依赖；
 * - 密钥：复用大模型对话已有的 spring.ai.openai.api-key（DashScope 同一密钥体系）。
 */
@Service
public class CosyVoiceTtsService {

	private static final Logger log = LoggerFactory.getLogger(CosyVoiceTtsService.class);

	/** 百炼 WebSocket 推理入口 */
	private static final String WS_URL = "wss://dashscope.aliyuncs.com/api-ws/v1/inference/";

	/** 数字人音色：龙安亲（用户选定） */
	private static final String VOICE = "longanqin_v3";

	/** 合成模型：CosyVoice v3 flash（低延迟流式） */
	private static final String MODEL = "cosyvoice-v3-flash";

	/** 单次合成文本长度上限（超长文本由前端分句后逐条调用规避） */
	private static final int MAX_TEXT_LEN = 1500;

	/** 合成超时（秒） */
	private static final int TIMEOUT_SECONDS = 60;

	private final ObjectMapper objectMapper = new ObjectMapper();

	/** DashScope 密钥（与 spring-ai 对话/向量共用同一把） */
	@Value("${spring.ai.openai.api-key}")
	private String apiKey;

	/**
	 * 合成一段文本为 mp3 音频。
	 *
	 * @param text 待合成文本（单次不超过 1500 字）
	 * @return mp3 音频字节
	 */
	public byte[] synthesize(String text) {
		if (text == null || text.isBlank()) {
			throw new BizException("文本不能为空");
		}
		String trimmed = text.trim();
		if (trimmed.length() > MAX_TEXT_LEN) {
			throw new BizException("文本过长，请分段合成");
		}
		try {
			byte[] raw = doSynthesize(trimmed).get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
			return trimToMp3Frame(raw);
		} catch (BizException e) {
			throw e;
		} catch (Exception e) {
			log.error("[数字人TTS] 合成失败: {}", e.getMessage());
			throw new BizException("语音合成失败，请稍后重试");
		}
	}

	/**
	 * 建立 WebSocket 会话并完成一次完整合成。
	 *
	 * @param text 文本
	 * @return 音频字节 future
	 */
	private CompletableFuture<byte[]> doSynthesize(String text) {
		String taskId = UUID.randomUUID().toString().replace("-", "");
		CompletableFuture<byte[]> future = new CompletableFuture<>();
		ByteArrayOutputStream audio = new ByteArrayOutputStream();
		HttpClient client = HttpClient.newHttpClient();

		WebSocket.Listener listener = new WebSocket.Listener() {

			/** 文本事件可能分帧到达，先缓冲 */
			private final StringBuilder textBuf = new StringBuilder();

			@Override
			public void onOpen(WebSocket ws) {
				try {
					Map<String, Object> header = new HashMap<>();
					header.put("action", "run-task");
					header.put("task_id", taskId);
					// streaming=out：一次提交全文，服务端流式返回音频
					header.put("streaming", "out");
					Map<String, Object> parameters = new HashMap<>();
					parameters.put("text_type", "PlainText");
					parameters.put("voice", VOICE);
					parameters.put("format", "mp3");
					parameters.put("sample_rate", 22050);
					parameters.put("volume", 60);
					parameters.put("rate", 1);
					parameters.put("pitch", 1);
					Map<String, Object> input = new HashMap<>();
					input.put("text", text);
					Map<String, Object> payload = new HashMap<>();
					payload.put("model", MODEL);
					payload.put("task_group", "audio");
					payload.put("task", "tts");
					payload.put("function", "SpeechSynthesizer");
					payload.put("parameters", parameters);
					payload.put("input", input);
					Map<String, Object> req = new HashMap<>();
					req.put("header", header);
					req.put("payload", payload);
					ws.sendText(objectMapper.writeValueAsString(req), true);
				} catch (Exception e) {
					future.completeExceptionally(e);
				}
				WebSocket.Listener.super.onOpen(ws);
			}

			@Override
			public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
				textBuf.append(data);
				if (last) {
					String msg = textBuf.toString();
					textBuf.setLength(0);
					try {
						Map<?, ?> node = objectMapper.readValue(msg, Map.class);
						Map<?, ?> head = (Map<?, ?>) node.get("header");
						String event = head == null ? "" : String.valueOf(head.get("event"));
						if ("task-failed".equals(event)) {
							log.warn("[数字人TTS] task-failed: {} {}", head.get("error_code"), head.get("error_message"));
							future.completeExceptionally(new BizException("合成被拒绝: " + head.get("error_message")));
							ws.abort();
						} else if ("task-finished".equals(event)) {
							future.complete(audio.toByteArray());
							try {
								ws.sendClose(WebSocket.NORMAL_CLOSURE, "done");
							} catch (Exception ignore) {
								// 连接可能已被服务端关闭，忽略
							}
						}
						// task-started / task-queued 等事件无需处理
					} catch (Exception e) {
						future.completeExceptionally(e);
					}
				}
				return WebSocket.Listener.super.onText(ws, data, last);
			}

			@Override
			public CompletionStage<?> onBinary(WebSocket ws, ByteBuffer data, boolean last) {
				byte[] chunk = new byte[data.remaining()];
				data.get(chunk);
				audio.writeBytes(chunk);
				return WebSocket.Listener.super.onBinary(ws, data, last);
			}

			@Override
			public void onError(WebSocket ws, Throwable error) {
				future.completeExceptionally(error);
			}
		};

		client.newWebSocketBuilder()
				.header("Authorization", "bearer " + apiKey)
				.header("user-agent", "zhengcai-digital-human/1.0")
				.connectTimeout(Duration.ofSeconds(15))
				.buildAsync(URI.create(WS_URL), listener);
		return future;
	}

	/**
	 * 防御性裁剪：若返回字节流头部混入了协议头，定位到第一个合法 mp3 帧同步字节
	 * （0xFF Exx 或 ID3 标签）再返回；正常情况下原样返回。
	 *
	 * @param raw 原始字节
	 * @return mp3 音频字节
	 */
	private byte[] trimToMp3Frame(byte[] raw) {
		if (raw.length < 4) {
			return raw;
		}
		if (raw[0] == 'I' && raw[1] == 'D' && raw[2] == '3') {
			return raw;
		}
		if ((raw[0] & 0xFF) == 0xFF && (raw[1] & 0xE0) == 0xE0) {
			return raw;
		}
		int scan = Math.min(raw.length - 2, 256);
		for (int i = 1; i < scan; i++) {
			if ((raw[i] & 0xFF) == 0xFF && (raw[i + 1] & 0xE0) == 0xE0) {
				byte[] out = new byte[raw.length - i];
				System.arraycopy(raw, i, out, 0, out.length);
				return out;
			}
		}
		return raw;
	}
}

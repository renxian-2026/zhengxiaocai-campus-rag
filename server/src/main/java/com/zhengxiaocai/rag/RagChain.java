package com.zhengxiaocai.rag;

import com.zhengxiaocai.ai.tool.RealtimeTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.document.Document;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * RAG 问答链。
 *
 * <p>检索源由本地 JSON 向量库 {@code CampusVectorStore} 改为 Spring AI 官方
 * {@link VectorStore}（Redis 向量库）；流式生成由 {@code ChatModel.stream} 改为
 * {@link ChatClient#stream()}，以支持挂载 {@link RealtimeTools} 工具调用。</p>
 *
 * <p><b>对外接口签名不变</b>：{@link #retrieve} 与 {@link #streamAnswer} 的签名、返回结构、
 * SSE 事件协议（session/notice/delta/done）均与改造前一致，{@code ChatController} 无需改动。</p>
 */
@Component
public class RagChain {

	private static final Logger log = LoggerFactory.getLogger(RagChain.class);

	/** 单条历史回答写入模型前的最大字符数 */
	public static final int HISTORY_ANSWER_MAX_CHARS = 800;

	private final VectorStore vectorStore;
	private final ChatClient chatClient;
	private final RealtimeTools realtimeTools;
	/** 配置文件中的聊天模型名称，避免运行时选项覆盖成 SDK 默认模型 */
	private final String chatModelName;

	/**
	 * 构造 RAG 链。
	 *
	 * @param vectorStore   Redis 向量库
	 * @param chatClient    Spring AI ChatClient（支持工具与流式）
	 * @param realtimeTools 联网检索工具
	 * @param chatModelName 聊天模型名称
	 */
	public RagChain(VectorStore vectorStore, ChatClient chatClient, RealtimeTools realtimeTools,
			@Value("${spring.ai.openai.chat.options.model:deepseek-chat}") String chatModelName) {
		this.vectorStore = vectorStore;
		this.chatClient = chatClient;
		this.realtimeTools = realtimeTools;
		this.chatModelName = chatModelName;
	}

	/**
	 * 检索相关知识分片，并按相似度阈值过滤。
	 *
	 * <p>返回结构与改造前一致：每个 hit 含 {@code document}（正文）、{@code metadata}
	 * （含 file_name / chunk_index / source_type）与 {@code score}（相似度），
	 * 供 {@code ChatController.buildSources} 组装"查看来源"。</p>
	 *
	 * @param question      问题
	 * @param topK          条数
	 * @param scoreThreshold 阈值
	 * @return 命中分片；检索异常时返回空列表，不抛出
	 */
	public List<Map<String, Object>> retrieve(String question, int topK, double scoreThreshold) {
		List<Map<String, Object>> hits = new ArrayList<>();
		try {
			List<Document> docs = vectorStore.similaritySearch(SearchRequest.builder()
					.query(question)
					.topK(Math.max(topK, 1))
					.similarityThreshold(scoreThreshold)
					.build());
			if (docs == null) {
				return hits;
			}
			for (Document doc : docs) {
				Map<String, Object> hit = new LinkedHashMap<>();
				hit.put("document", doc.getText() == null ? "" : doc.getText());
				Map<String, Object> meta = new LinkedHashMap<>();
				Map<String, Object> docMeta = doc.getMetadata();
				Object docName = docMeta == null ? null : docMeta.get("docName");
				meta.put("file_name", docName == null || String.valueOf(docName).isBlank()
						? "知识库" : String.valueOf(docName));
				meta.put("source_type", "kb");
				meta.put("chunk_index", parseChunkIndex(doc.getId()));
				hit.put("metadata", meta);
				hit.put("score", doc.getScore() == null ? 0D : doc.getScore());
				hits.add(hit);
			}
		} catch (Exception e) {
			log.warn("Redis 向量检索异常，返回空结果：{}", e.getMessage());
		}
		return hits;
	}

	/**
	 * 流式生成回答，逐 token 回调；可携带会话历史与联网结果。
	 *
	 * <p>使用 {@link ChatClient#stream()} 获取增量文本，挂载 {@link RealtimeTools}
	 * 使模型可调用联网检索工具；上下文由 {@link #buildMessages} 手动拼装（不依赖
	 * QuestionAnswerAdvisor），以保留 sources 与联网合并逻辑。</p>
	 *
	 * @param question     当前问题
	 * @param hits         检索结果（含知识库分片与联网结果）
	 * @param systemPrompt 系统提示
	 * @param temperature  温度
	 * @param history      历史消息
	 * @param webSearched  是否已尝试联网搜索
	 * @param onDelta      增量回调
	 * @return 完整回答
	 */
	public String streamAnswer(String question, List<Map<String, Object>> hits, String systemPrompt,
			double temperature, List<Map<String, String>> history, boolean webSearched, Consumer<String> onDelta) {
		List<Message> messages = buildMessages(question, hits, systemPrompt, history, webSearched);
		StringBuilder parts = new StringBuilder();
		Flux<String> flux = chatClient.prompt()
				.messages(messages)
				.options(OpenAiChatOptions.builder().model(chatModelName).temperature(temperature))
				.tools(realtimeTools)
				.stream()
				.content();
		flux.doOnNext(text -> {
			if (text != null && !text.isEmpty()) {
				parts.append(text);
				if (onDelta != null) {
					onDelta.accept(text);
				}
			}
		}).doOnError(e -> log.error("流式生成异常：{}", e.getMessage())).blockLast();
		return parts.toString();
	}

	/**
	 * 组装含会话记忆与检索上下文的完整消息列表。
	 *
	 * @param question     问题
	 * @param hits         检索结果
	 * @param systemPrompt 系统提示
	 * @param history      历史
	 * @param webSearched  是否已尝试联网搜索
	 * @return 模型消息
	 */
	public List<Message> buildMessages(String question, List<Map<String, Object>> hits, String systemPrompt,
			List<Map<String, String>> history, boolean webSearched) {
		String sysText = (systemPrompt == null || systemPrompt.isBlank())
				? "你是校园智能问答助手，请依据检索资料回答。"
				: systemPrompt;
		if (history != null && !history.isEmpty()) {
			sysText = sysText + "\n请结合此前的对话上下文理解学生当前问题中的指代（如“刚才那个”“再详细说说”），"
					+ "但最终仍须依据本次检索到的资料作答，不要编造。";
		}
		List<Message> messages = new ArrayList<>();
		messages.add(new SystemMessage(sysText));
		if (history != null) {
			for (Map<String, String> item : history) {
				String role = item.get("role") == null ? "" : item.get("role").trim();
				String content = trimHistoryContent(role, item.get("content"));
				if (content.isEmpty()) {
					continue;
				}
				if ("user".equals(role)) {
					messages.add(new UserMessage(content));
				} else if ("assistant".equals(role)) {
					messages.add(new AssistantMessage(content));
				}
			}
		}
		List<String> kbParts = new ArrayList<>();
		List<String> webParts = new ArrayList<>();
		if (hits != null) {
			for (Map<String, Object> hit : hits) {
				@SuppressWarnings("unchecked")
				Map<String, Object> meta = hit.get("metadata") instanceof Map
						? (Map<String, Object>) hit.get("metadata")
						: Map.of();
				Object doc = hit.get("document");
				String text = doc == null ? "" : String.valueOf(doc);
				if ("web".equals(String.valueOf(meta.getOrDefault("source_type", "")))) {
					String site = String.valueOf(meta.getOrDefault("file_name", "网页"));
					String url = String.valueOf(meta.getOrDefault("url", ""));
					webParts.add("[联网资料" + (webParts.size() + 1) + " 来源:" + site
							+ (url.isBlank() ? "" : " " + url) + "]\n" + text);
				} else {
					kbParts.add("[资料" + (kbParts.size() + 1) + " 来源:"
							+ meta.getOrDefault("file_name", "知识库") + "]\n" + text);
				}
			}
		}
		StringBuilder userPrompt = new StringBuilder();
		userPrompt.append("以下是校园知识库检索结果：\n");
		if (kbParts.isEmpty()) {
			userPrompt.append("（知识库未检索到相关资料）\n");
		} else {
			userPrompt.append(String.join("\n\n", kbParts)).append("\n");
		}
		if (!webParts.isEmpty()) {
			userPrompt.append("\n以下是联网搜索到的公开网页资料（非校内官方制度，仅供参考）：\n")
					.append(String.join("\n\n", webParts)).append("\n");
		}
		userPrompt.append("\n学生问题：").append(question).append("\n\n");
		if (!webParts.isEmpty() && !kbParts.isEmpty()) {
			userPrompt.append("请优先依据知识库资料回答；若知识库资料与本问题无关或明显不足，"
					+ "请改用联网资料作答，并在回答末尾以「参考来源：网站名 链接」的形式列出所引用的网页来源，不要编造。");
		} else if (!webParts.isEmpty()) {
			userPrompt.append("知识库未检索到相关资料，请依据上述联网资料回答，"
					+ "并在回答末尾以「参考来源：网站名 链接」的形式列出所引用的网页来源，不要编造。");
		} else if (!kbParts.isEmpty()) {
			userPrompt.append("请依据资料并结合对话上下文回答。若资料不足，请明确告知知识库暂未收录，不要编造。");
		} else if (webSearched) {
			userPrompt.append("知识库与联网搜索均未找到相关资料，请明确告知暂未收录该信息，"
					+ "并给出可行的查询建议（如建议查阅学校官网或招生简章），不要编造。");
		} else {
			userPrompt.append("知识库未收录该问题相关资料，请明确告知暂未收录，并给出可行的查询建议，不要编造。");
		}
		userPrompt.append("\n若问题涉及实时信息（天气、新闻、最新政策等）或需要联网检索，可调用 realtimeResearch 工具。");
		messages.add(new UserMessage(userPrompt.toString()));
		return messages;
	}

	/**
	 * 裁剪历史内容长度。
	 *
	 * @param role    角色
	 * @param content 内容
	 * @return 裁剪后文本
	 */
	private String trimHistoryContent(String role, String content) {
		String text = content == null ? "" : content.trim();
		if ("assistant".equals(role) && text.length() > HISTORY_ANSWER_MAX_CHARS) {
			return text.substring(0, HISTORY_ANSWER_MAX_CHARS) + "…";
		}
		return text;
	}

	/**
	 * 构造运行时聊天选项，覆盖温度并保留配置的模型名。
	 *
	 * @param temperature 采样温度
	 * @return OpenAI 聊天选项
	 */
	private OpenAiChatOptions buildRuntimeOptions(double temperature) {
		return OpenAiChatOptions.builder().model(chatModelName).temperature(temperature).build();
	}

	/**
	 * 从文档 id 解析分片序号（入库时格式 {@code kb-{docId}-{index}}）。
	 *
	 * @param id 文档 id
	 * @return 分片序号；解析失败返回 0
	 */
	private int parseChunkIndex(String id) {
		if (id == null || id.isBlank()) {
			return 0;
		}
		int idx = id.lastIndexOf('-');
		if (idx < 0 || idx >= id.length() - 1) {
			return 0;
		}
		try {
			return Integer.parseInt(id.substring(idx + 1));
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}

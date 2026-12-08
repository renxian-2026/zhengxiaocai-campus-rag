package com.zhengxiaocai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.dto.ChatAskDto;
import com.zhengxiaocai.dto.SessionTitleDto;
import com.zhengxiaocai.entity.ChatMessage;
import com.zhengxiaocai.entity.ChatSession;
import com.zhengxiaocai.entity.User;
import com.zhengxiaocai.mapper.ChatMessageMapper;
import com.zhengxiaocai.mapper.ChatSessionMapper;
import com.zhengxiaocai.mapper.UserMapper;
import com.zhengxiaocai.rag.RagChain;
import com.zhengxiaocai.rag.WebSearchService;
import com.zhengxiaocai.security.AuthHelper;
import com.zhengxiaocai.security.LoginUser;
import com.zhengxiaocai.service.ConfigService;
import com.zhengxiaocai.service.LogService;
import com.zhengxiaocai.util.VoConverter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 智能问答：会话管理与 SSE 流式 RAG 回答。
 */
@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

	private static final Logger log = LoggerFactory.getLogger(ChatController.class);

	private final AuthHelper authHelper;
	private final ChatSessionMapper sessionMapper;
	private final ChatMessageMapper messageMapper;
	private final UserMapper userMapper;
	private final LogService logService;
	private final ConfigService configService;
	private final RagChain ragChain;
	private final WebSearchService webSearchService;
	private final ObjectMapper objectMapper = new ObjectMapper();
	private final ExecutorService executor = Executors.newCachedThreadPool();

	/**
	 * 构造问答控制器。
	 *
	 * @param authHelper 鉴权助手
	 * @param sessionMapper 会话 Mapper
	 * @param messageMapper 消息 Mapper
	 * @param userMapper 学生 Mapper
	 * @param logService 日志服务
	 * @param configService 参数服务
	 * @param ragChain RAG 链
	 * @param webSearchService 联网搜索服务
	 */
	public ChatController(AuthHelper authHelper, ChatSessionMapper sessionMapper, ChatMessageMapper messageMapper,
			UserMapper userMapper, LogService logService, ConfigService configService, RagChain ragChain,
			WebSearchService webSearchService) {
		this.authHelper = authHelper;
		this.sessionMapper = sessionMapper;
		this.messageMapper = messageMapper;
		this.userMapper = userMapper;
		this.logService = logService;
		this.configService = configService;
		this.ragChain = ragChain;
		this.webSearchService = webSearchService;
	}

	/**
	 * 查询当前学生的会话列表。
	 *
	 * @param request 请求
	 * @return 会话列表
	 */
	@GetMapping("/sessions")
	public Result listSessions(HttpServletRequest request) {
		User user = authHelper.requireUser(request);
		List<ChatSession> rows = sessionMapper.selectList(new LambdaQueryWrapper<ChatSession>()
				.eq(ChatSession::getUserId, user.getId()).orderByDesc(ChatSession::getUpdateTime));
		List<Map<String, Object>> data = new ArrayList<>();
		for (ChatSession row : rows) {
			data.add(VoConverter.sessionToMap(row));
		}
		return Result.ok(data);
	}

	/**
	 * 新建空白会话。
	 *
	 * @param request 请求
	 * @return 会话
	 */
	@PostMapping("/sessions")
	public Result createSession(HttpServletRequest request) {
		User user = authHelper.requireUser(request);
		ChatSession row = new ChatSession();
		row.setUserId(user.getId());
		row.setTitle("新的会话");
		row.setMessageCount(0);
		sessionMapper.insert(row);
		return Result.ok(VoConverter.sessionToMap(row));
	}

	/**
	 * 修改会话标题。
	 *
	 * @param sid 会话编号
	 * @param body 标题
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/sessions/{sid}")
	public Result renameSession(@PathVariable Integer sid, @RequestBody SessionTitleDto body, HttpServletRequest request) {
		User user = authHelper.requireUser(request);
		ChatSession row = sessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
				.eq(ChatSession::getId, sid).eq(ChatSession::getUserId, user.getId()));
		if (row == null) {
			throw new BizException("会话不存在");
		}
		row.setTitle(body.getTitle());
		sessionMapper.updateById(row);
		return Result.ok(null, "已修改");
	}

	/**
	 * 删除会话及其消息。
	 *
	 * @param sid 会话编号
	 * @param request 请求
	 * @return 统一结果
	 */
	@DeleteMapping("/sessions/{sid}")
	public Result deleteSession(@PathVariable Integer sid, HttpServletRequest request) {
		User user = authHelper.requireUser(request);
		ChatSession row = sessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
				.eq(ChatSession::getId, sid).eq(ChatSession::getUserId, user.getId()));
		if (row == null) {
			throw new BizException("会话不存在");
		}
		messageMapper.delete(new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getSessionId, sid));
		sessionMapper.deleteById(sid);
		return Result.ok(null, "已删除");
	}

	/**
	 * 查询会话消息。
	 *
	 * @param sid 会话编号
	 * @param request 请求
	 * @return 消息列表
	 */
	@GetMapping("/sessions/{sid}/messages")
	public Result listMessages(@PathVariable Integer sid, HttpServletRequest request) {
		User user = authHelper.requireUser(request);
		ChatSession session = sessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
				.eq(ChatSession::getId, sid).eq(ChatSession::getUserId, user.getId()));
		if (session == null) {
			throw new BizException("会话不存在");
		}
		List<ChatMessage> rows = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
				.eq(ChatMessage::getSessionId, sid).orderByAsc(ChatMessage::getId));
		List<Map<String, Object>> data = new ArrayList<>();
		for (ChatMessage row : rows) {
			data.add(VoConverter.messageToMap(row));
		}
		return Result.ok(data);
	}

	/**
	 * 取检索结果中的最高相似度，用于判断知识库是否真的答得上来。
	 *
	 * @param hits 检索结果
	 * @return 最高相似度
	 */
	private double maxScoreOf(List<Map<String, Object>> hits) {
		double max = 0D;
		if (hits == null) {
			return max;
		}
		for (Map<String, Object> hit : hits) {
			Object score = hit.get("score");
			double value = score instanceof Number number ? number.doubleValue() : 0D;
			if (value > max) {
				max = value;
			}
		}
		return max;
	}

	/**
	 * 合并知识库分片与联网结果，知识库在前。
	 *
	 * @param kbHits 知识库分片
	 * @param webResults 联网结果
	 * @return 合并后的命中列表
	 */
	private List<Map<String, Object>> mergeHits(List<Map<String, Object>> kbHits,
			List<WebSearchService.WebResult> webResults) {
		List<Map<String, Object>> list = new ArrayList<>();
		if (kbHits != null) {
			list.addAll(kbHits);
		}
		list.addAll(toWebHits(webResults));
		return list;
	}

	/**
	 * 把联网搜索结果转换成与向量检索一致的命中结构，便于复用后续链路。
	 *
	 * @param webResults 联网结果
	 * @return 命中列表
	 */
	private List<Map<String, Object>> toWebHits(List<WebSearchService.WebResult> webResults) {
		List<Map<String, Object>> hits = new ArrayList<>();
		if (webResults == null) {
			return hits;
		}
		for (WebSearchService.WebResult result : webResults) {
			Map<String, Object> meta = new LinkedHashMap<>();
			meta.put("file_name", result.getSite() == null || result.getSite().isBlank()
					? "网页" : result.getSite());
			meta.put("chunk_index", 0);
			meta.put("source_type", "web");
			meta.put("url", result.getUrl());
			StringBuilder doc = new StringBuilder();
			doc.append("标题：").append(result.getTitle());
			if (result.getSnippet() != null && !result.getSnippet().isBlank()) {
				doc.append("\n摘要：").append(result.getSnippet());
			}
			Map<String, Object> hit = new LinkedHashMap<>();
			hit.put("document", doc.toString());
			hit.put("metadata", meta);
			hits.add(hit);
		}
		return hits;
	}

	/**
	 * 组装前端「查看来源」列表：知识库分片带相似度，联网结果带可点击链接。
	 *
	 * @param hits 命中列表
	 * @return 来源列表
	 */
	@SuppressWarnings("unchecked")
	private List<Map<String, Object>> buildSources(List<Map<String, Object>> hits) {
		List<Map<String, Object>> sources = new ArrayList<>();
		if (hits == null) {
			return sources;
		}
		for (Map<String, Object> hit : hits) {
			Map<String, Object> meta = hit.get("metadata") instanceof Map
					? (Map<String, Object>) hit.get("metadata")
					: Map.of();
			String content = hit.get("document") == null ? "" : String.valueOf(hit.get("document"));
			Map<String, Object> source = new LinkedHashMap<>();
			source.put("fileName", String.valueOf(meta.getOrDefault("file_name", "")));
			source.put("content", content.length() > 180 ? content.substring(0, 180) : content);
			if ("web".equals(String.valueOf(meta.getOrDefault("source_type", "")))) {
				source.put("fromWeb", true);
				source.put("url", String.valueOf(meta.getOrDefault("url", "")));
			} else {
				source.put("fromWeb", false);
				source.put("chunkIndex", meta.getOrDefault("chunk_index", 0));
				source.put("score", hit.getOrDefault("score", 0));
			}
			sources.add(source);
		}
		return sources;
	}

	/**
	 * RAG 流式问答，返回 SSE。
	 *
	 * @param body 提问
	 * @param request 请求
	 * @return SSE 流
	 */
	@PostMapping(value = "/ask", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public SseEmitter askQuestion(@RequestBody ChatAskDto body, HttpServletRequest request) {
		LoginUser payload = authHelper.requirePayload(request);
		if (!"user".equals(payload.getRole())) {
			throw new BizException("请使用学生账号提问");
		}
		String question = body.getQuestion() == null ? "" : body.getQuestion().trim();
		if (question.isEmpty()) {
			throw new BizException("问题不能为空");
		}
		User user = userMapper.selectById(payload.getId());
		if (user == null || user.getStatus() == null || user.getStatus() != 1) {
			throw new BizException("用户不存在或已被禁用");
		}
		ChatSession session = null;
		if (body.getSessionId() != null && body.getSessionId() > 0) {
			session = sessionMapper.selectOne(new LambdaQueryWrapper<ChatSession>()
					.eq(ChatSession::getId, body.getSessionId()).eq(ChatSession::getUserId, user.getId()));
		}
		if (session == null) {
			session = new ChatSession();
			session.setUserId(user.getId());
			session.setTitle(question.length() > 30 ? question.substring(0, 30) : question);
			session.setMessageCount(0);
			sessionMapper.insert(session);
		} else if (session.getMessageCount() == null || session.getMessageCount() == 0) {
			session.setTitle(question.length() > 30 ? question.substring(0, 30) : question);
			sessionMapper.updateById(session);
		}
		ChatMessage userMsg = new ChatMessage();
		userMsg.setSessionId(session.getId());
		userMsg.setUserId(user.getId());
		userMsg.setRole("user");
		userMsg.setContent(question);
		messageMapper.insert(userMsg);
		session.setMessageCount((session.getMessageCount() == null ? 0 : session.getMessageCount()) + 1);
		session.setUpdateTime(LocalDateTime.now());
		sessionMapper.updateById(session);

		Map<String, String> cfg = configService.getConfigMap();
		int topK = configService.getInt(cfg, "rag_top_k", 4);
		double threshold = configService.getDouble(cfg, "rag_score_threshold", 0.25);
		double temperature = configService.getDouble(cfg, "temperature", 0.3);
		int historyLimit = configService.getInt(cfg, "rag_history_limit", 10);
		historyLimit = Math.max(0, Math.min(historyLimit, 20));
		String systemPrompt = cfg.get("system_prompt");
		if (systemPrompt == null || systemPrompt.isBlank()) {
			systemPrompt = "你是校园智能问答助手，请依据检索资料回答。";
		}

		List<ChatMessage> historyRows = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
				.eq(ChatMessage::getSessionId, session.getId())
				.lt(ChatMessage::getId, userMsg.getId())
				.in(ChatMessage::getRole, "user", "assistant")
				.orderByDesc(ChatMessage::getId)
				.last("limit " + historyLimit));
		Collections.reverse(historyRows);
		List<Map<String, String>> chatHistory = new ArrayList<>();
		for (ChatMessage r : historyRows) {
			Map<String, String> item = new HashMap<>();
			item.put("role", r.getRole());
			item.put("content", r.getContent() == null ? "" : r.getContent());
			chatHistory.add(item);
		}
		String retrieveQuestion = question;
		if (!chatHistory.isEmpty()) {
			List<String> recentUserQs = new ArrayList<>();
			for (Map<String, String> h : chatHistory) {
				if ("user".equals(h.get("role")) && h.get("content") != null && !h.get("content").isBlank()) {
					recentUserQs.add(h.get("content").trim());
				}
			}
			if (recentUserQs.size() > 2) {
				recentUserQs = recentUserQs.subList(recentUserQs.size() - 2, recentUserQs.size());
			}
			if (!recentUserQs.isEmpty() && question.length() <= 30) {
				retrieveQuestion = String.join("\n", recentUserQs) + "\n" + question;
			}
		}
		String qPreview = question.length() > 40 ? question.substring(0, 40) : question;
		List<Map<String, Object>> retrieved = ragChain.retrieve(retrieveQuestion, topK, threshold);
		boolean webSearchEnabled = configService.getInt(cfg, "rag_web_search_enabled", 1) == 1;
		int webSearchCount = configService.getInt(cfg, "rag_web_search_count", 5);
		double webTriggerScore = configService.getDouble(cfg, "rag_web_trigger_score", 0.45);
		double maxScore = maxScoreOf(retrieved);
		boolean webSearched = webSearchEnabled && maxScore < webTriggerScore;
		List<WebSearchService.WebResult> webResults = webSearched
				? webSearchService.search(question, webSearchCount)
				: List.of();
		if (webSearched) {
			log.info("知识库最高相似度 {} 低于触发阈值 {}，联网搜索「{}」返回 {} 条结果",
					String.format("%.4f", maxScore), webTriggerScore,
					webSearchService.buildSearchQuery(question), webResults.size());
		}
		final List<Map<String, Object>> hits = mergeHits(retrieved, webResults);
		List<Map<String, Object>> sources = buildSources(hits);
		logService.writeLog(user.getUsername(), "user", "智能问答", "发起问答：" + qPreview, request);

		Integer sessionId = session.getId();
		Integer userId = user.getId();
		SseEmitter emitter = new SseEmitter(300000L);
		String finalSystemPrompt = systemPrompt;
		executor.execute(() -> {
			long start = System.currentTimeMillis();
			try {
				sendEvent(emitter, Map.of("type", "session", "sessionId", sessionId, "sources", sources));
				if (webSearched) {
					sendEvent(emitter, Map.of("type", "notice",
							"content", "知识库未收录，已联网搜索公开网页作为补充，回答仅供参考。"));
				}
				String answer = ragChain.streamAnswer(question, hits, finalSystemPrompt, temperature, chatHistory,
						webSearched, delta -> {
							try {
								sendEvent(emitter, Map.of("type", "delta", "content", delta));
							} catch (Exception e) {
								throw new RuntimeException(e);
							}
						});
				if (answer == null || answer.isBlank()) {
					answer = "暂时无法生成回答，请稍后重试。";
				} else {
					answer = answer.trim();
				}
				int duration = (int) (System.currentTimeMillis() - start);
				ChatMessage assistant = new ChatMessage();
				assistant.setSessionId(sessionId);
				assistant.setUserId(userId);
				assistant.setRole("assistant");
				assistant.setContent(answer);
				assistant.setSources(objectMapper.writeValueAsString(sources));
				assistant.setDurationMs(duration);
				assistant.setTokenCount(answer.length());
				messageMapper.insert(assistant);
				ChatSession sess = sessionMapper.selectById(sessionId);
				if (sess != null) {
					sess.setMessageCount((sess.getMessageCount() == null ? 0 : sess.getMessageCount()) + 1);
					sess.setUpdateTime(LocalDateTime.now());
					sessionMapper.updateById(sess);
				}
				Map<String, Object> done = new LinkedHashMap<>();
				done.put("type", "done");
				done.put("messageId", assistant.getId());
				done.put("content", answer);
				sendEvent(emitter, done);
				emitter.complete();
			} catch (Exception e) {
				try {
					sendEvent(emitter, Map.of("type", "error", "content", String.valueOf(e.getMessage())));
				} catch (Exception ignored) {
				}
				emitter.complete();
			}
		});
		return emitter;
	}

	/**
	 * 管理员查看全部会话。
	 *
	 * @param page 页码
	 * @param size 每页条数
	 * @param keyword 关键字
	 * @param request 请求
	 * @return 分页结果
	 */
	@GetMapping("/admin/sessions")
	public Result adminListSessions(@RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "") String keyword,
			HttpServletRequest request) {
		LoginUser payload = authHelper.requirePayload(request);
		if (!"admin".equals(payload.getRole())) {
			throw new BizException("需要管理员权限", 403);
		}
		LambdaQueryWrapper<ChatSession> q = new LambdaQueryWrapper<>();
		if (keyword != null && !keyword.isBlank()) {
			q.like(ChatSession::getTitle, keyword);
		}
		q.orderByDesc(ChatSession::getId);
		Page<ChatSession> p = sessionMapper.selectPage(new Page<>(page, size), q);
		Map<Integer, String> nameMap = new HashMap<>();
		List<Integer> userIds = new ArrayList<>();
		for (ChatSession r : p.getRecords()) {
			if (r.getUserId() != null) {
				userIds.add(r.getUserId());
			}
		}
		if (!userIds.isEmpty()) {
			List<User> users = userMapper.selectByIds(userIds);
			for (User u : users) {
				nameMap.put(u.getId(), u.getRealName());
			}
		}
		List<Map<String, Object>> data = new ArrayList<>();
		for (ChatSession r : p.getRecords()) {
			Map<String, Object> item = VoConverter.sessionToMap(r);
			item.put("realName", nameMap.getOrDefault(r.getUserId(), ""));
			data.add(item);
		}
		return Result.page(data, p.getTotal(), page, size);
	}

	/**
	 * 管理员查看问答消息。
	 *
	 * @param page 页码
	 * @param size 每页条数
	 * @param sessionId 会话编号
	 * @param keyword 关键字
	 * @param request 请求
	 * @return 分页结果
	 */
	@GetMapping("/admin/messages")
	public Result adminListMessages(@RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(value = "session_id", defaultValue = "0") int sessionId,
			@RequestParam(defaultValue = "") String keyword,
			HttpServletRequest request) {
		LoginUser payload = authHelper.requirePayload(request);
		if (!"admin".equals(payload.getRole())) {
			throw new BizException("需要管理员权限", 403);
		}
		LambdaQueryWrapper<ChatMessage> q = new LambdaQueryWrapper<>();
		if (sessionId > 0) {
			q.eq(ChatMessage::getSessionId, sessionId);
		}
		if (keyword != null && !keyword.isBlank()) {
			q.like(ChatMessage::getContent, keyword);
		}
		q.orderByDesc(ChatMessage::getId);
		Page<ChatMessage> p = messageMapper.selectPage(new Page<>(page, size), q);
		List<Map<String, Object>> data = new ArrayList<>();
		for (ChatMessage r : p.getRecords()) {
			data.add(VoConverter.messageToMap(r));
		}
		return Result.page(data, p.getTotal(), page, size);
	}

	/**
	 * 发送一条 SSE data 事件。
	 *
	 * @param emitter 发射器
	 * @param payload 内容
	 * @throws Exception 发送失败
	 */
	private void sendEvent(SseEmitter emitter, Map<String, Object> payload) throws Exception {
		String json = objectMapper.writeValueAsString(payload);
		emitter.send(SseEmitter.event().data(json));
	}
}

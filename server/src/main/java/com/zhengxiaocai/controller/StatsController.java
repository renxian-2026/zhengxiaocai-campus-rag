package com.zhengxiaocai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.entity.ChatMessage;
import com.zhengxiaocai.entity.Faq;
import com.zhengxiaocai.entity.Feedback;
import com.zhengxiaocai.entity.KbCategory;
import com.zhengxiaocai.entity.KbDocument;
import com.zhengxiaocai.entity.Notice;
import com.zhengxiaocai.entity.User;
import com.zhengxiaocai.mapper.ChatMessageMapper;
import com.zhengxiaocai.mapper.ChatSessionMapper;
import com.zhengxiaocai.mapper.FaqMapper;
import com.zhengxiaocai.mapper.FeedbackMapper;
import com.zhengxiaocai.mapper.KbCategoryMapper;
import com.zhengxiaocai.mapper.KbDocumentMapper;
import com.zhengxiaocai.mapper.NoticeMapper;
import com.zhengxiaocai.mapper.UserMapper;
import com.zhengxiaocai.security.AuthHelper;
import com.zhengxiaocai.util.DateUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台首页数据统计接口。
 */
@RestController
@RequestMapping("/api/v1/stats")
public class StatsController {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

	private final AuthHelper authHelper;
	private final UserMapper userMapper;
	private final KbDocumentMapper documentMapper;
	private final ChatSessionMapper sessionMapper;
	private final ChatMessageMapper messageMapper;
	private final FaqMapper faqMapper;
	private final NoticeMapper noticeMapper;
	private final FeedbackMapper feedbackMapper;
	private final KbCategoryMapper categoryMapper;

	/**
	 * 构造统计控制器。
	 *
	 * @param authHelper 鉴权助手
	 * @param userMapper 学生 Mapper
	 * @param documentMapper 文档 Mapper
	 * @param sessionMapper 会话 Mapper
	 * @param messageMapper 消息 Mapper
	 * @param faqMapper FAQ Mapper
	 * @param noticeMapper 公告 Mapper
	 * @param feedbackMapper 反馈 Mapper
	 * @param categoryMapper 分类 Mapper
	 */
	public StatsController(AuthHelper authHelper, UserMapper userMapper, KbDocumentMapper documentMapper,
			ChatSessionMapper sessionMapper, ChatMessageMapper messageMapper, FaqMapper faqMapper,
			NoticeMapper noticeMapper, FeedbackMapper feedbackMapper, KbCategoryMapper categoryMapper) {
		this.authHelper = authHelper;
		this.userMapper = userMapper;
		this.documentMapper = documentMapper;
		this.sessionMapper = sessionMapper;
		this.messageMapper = messageMapper;
		this.faqMapper = faqMapper;
		this.noticeMapper = noticeMapper;
		this.feedbackMapper = feedbackMapper;
		this.categoryMapper = categoryMapper;
	}

	/**
	 * 首页统计卡片数据。
	 *
	 * @param request 请求
	 * @return 统计结果
	 */
	@GetMapping("/overview")
	public Result overview(HttpServletRequest request) {
		authHelper.requireAdmin(request);
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("userCount", userMapper.selectCount(null));
		data.put("documentCount", documentMapper.selectCount(null));
		data.put("sessionCount", sessionMapper.selectCount(null));
		data.put("messageCount", messageMapper.selectCount(new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getRole, "user")));
		data.put("faqCount", faqMapper.selectCount(null));
		data.put("noticeCount", noticeMapper.selectCount(null));
		data.put("feedbackCount", feedbackMapper.selectCount(null));
		data.put("vectorDoneCount", documentMapper.selectCount(new LambdaQueryWrapper<KbDocument>().eq(KbDocument::getVectorStatus, "done")));
		return Result.ok(data);
	}

	/**
	 * 首页图表数据：近7日提问量、知识库分类占比、各分类问答热度。
	 *
	 * @param request 请求
	 * @return 图表数据
	 */
	@GetMapping("/charts")
	public Result charts(HttpServletRequest request) {
		authHelper.requireAdmin(request);
		LocalDate today = LocalDate.now();
		List<String> days = new ArrayList<>();
		Map<String, Integer> questionMap = new LinkedHashMap<>();
		for (int i = 6; i >= 0; i--) {
			String d = today.minusDays(i).format(DAY);
			days.add(d);
			questionMap.put(d, 0);
		}
		LocalDateTime start = today.minusDays(6).atStartOfDay();
		List<ChatMessage> msgs = messageMapper.selectList(new LambdaQueryWrapper<ChatMessage>()
				.eq(ChatMessage::getRole, "user").ge(ChatMessage::getCreateTime, start));
		for (ChatMessage m : msgs) {
			if (m.getCreateTime() == null) {
				continue;
			}
			String key = m.getCreateTime().toLocalDate().format(DAY);
			if (questionMap.containsKey(key)) {
				questionMap.put(key, questionMap.get(key) + 1);
			}
		}
		List<Map<String, Object>> pie = new ArrayList<>();
		List<Map<String, Object>> bar = new ArrayList<>();
		List<KbCategory> cats = categoryMapper.selectList(new LambdaQueryWrapper<KbCategory>().orderByAsc(KbCategory::getSortNum));
		for (KbCategory c : cats) {
			long docCnt = documentMapper.selectCount(new LambdaQueryWrapper<KbDocument>().eq(KbDocument::getCategoryId, c.getId()));
			List<Faq> faqs = faqMapper.selectList(new LambdaQueryWrapper<Faq>().eq(Faq::getCategoryId, c.getId()));
			int faqViews = 0;
			for (Faq f : faqs) {
				faqViews += f.getViewCount() == null ? 0 : f.getViewCount();
			}
			Map<String, Object> pieItem = new HashMap<>();
			pieItem.put("name", c.getName());
			pieItem.put("value", docCnt);
			pie.add(pieItem);
			Map<String, Object> barItem = new HashMap<>();
			barItem.put("name", c.getName());
			barItem.put("value", faqViews);
			bar.add(barItem);
		}
		List<Feedback> latest = feedbackMapper.selectList(new LambdaQueryWrapper<Feedback>()
				.orderByDesc(Feedback::getId).last("limit 6"));
		Map<Integer, String> users = new HashMap<>();
		List<Integer> userIds = new ArrayList<>();
		for (Feedback r : latest) {
			if (r.getUserId() != null) {
				userIds.add(r.getUserId());
			}
		}
		if (!userIds.isEmpty()) {
			for (User u : userMapper.selectByIds(userIds)) {
				users.put(u.getId(), u.getRealName());
			}
		}
		List<Map<String, Object>> feedbacks = new ArrayList<>();
		for (Feedback r : latest) {
			Map<String, Object> item = new LinkedHashMap<>();
			item.put("id", r.getId());
			item.put("realName", users.getOrDefault(r.getUserId(), ""));
			item.put("feedbackType", r.getFeedbackType());
			item.put("content", r.getContent() == null ? "" : r.getContent());
			item.put("createTime", DateUtil.formatDateTime(r.getCreateTime()));
			feedbacks.add(item);
		}
		List<Integer> values = new ArrayList<>();
		for (String d : days) {
			values.add(questionMap.get(d));
		}
		Map<String, Object> trend = new LinkedHashMap<>();
		trend.put("dates", days);
		trend.put("values", values);
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("questionTrend", trend);
		data.put("categoryPie", pie);
		data.put("categoryBar", bar);
		data.put("latestFeedback", feedbacks);
		return Result.ok(data);
	}
}

package com.zhengxiaocai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.dto.FeedbackDto;
import com.zhengxiaocai.entity.ChatMessage;
import com.zhengxiaocai.entity.Feedback;
import com.zhengxiaocai.entity.User;
import com.zhengxiaocai.mapper.ChatMessageMapper;
import com.zhengxiaocai.mapper.FeedbackMapper;
import com.zhengxiaocai.mapper.UserMapper;
import com.zhengxiaocai.security.AuthHelper;
import com.zhengxiaocai.service.LogService;
import com.zhengxiaocai.util.DateUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 问答反馈评价接口。
 */
@RestController
@RequestMapping("/api/v1/feedback")
public class FeedbackController {

	private final AuthHelper authHelper;
	private final FeedbackMapper feedbackMapper;
	private final ChatMessageMapper messageMapper;
	private final UserMapper userMapper;
	private final LogService logService;

	/**
	 * 构造反馈控制器。
	 *
	 * @param authHelper 鉴权助手
	 * @param feedbackMapper 反馈 Mapper
	 * @param messageMapper 消息 Mapper
	 * @param userMapper 学生 Mapper
	 * @param logService 日志服务
	 */
	public FeedbackController(AuthHelper authHelper, FeedbackMapper feedbackMapper, ChatMessageMapper messageMapper,
			UserMapper userMapper, LogService logService) {
		this.authHelper = authHelper;
		this.feedbackMapper = feedbackMapper;
		this.messageMapper = messageMapper;
		this.userMapper = userMapper;
		this.logService = logService;
	}

	/**
	 * 学生对回答点赞或点踩。
	 *
	 * @param body 反馈
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping
	public Result createFeedback(@RequestBody FeedbackDto body, HttpServletRequest request) {
		User user = authHelper.requireUser(request);
		if (!"like".equals(body.getFeedbackType()) && !"dislike".equals(body.getFeedbackType())) {
			throw new BizException("反馈类型不正确");
		}
		ChatMessage msg = messageMapper.selectOne(new LambdaQueryWrapper<ChatMessage>()
				.eq(ChatMessage::getId, body.getMessageId()).eq(ChatMessage::getUserId, user.getId()));
		if (msg == null) {
			throw new BizException("消息不存在");
		}
		Feedback exist = feedbackMapper.selectOne(new LambdaQueryWrapper<Feedback>()
				.eq(Feedback::getMessageId, body.getMessageId()).eq(Feedback::getUserId, user.getId()));
		if (exist != null) {
			exist.setFeedbackType(body.getFeedbackType());
			exist.setContent(body.getContent() == null ? "" : body.getContent());
			feedbackMapper.updateById(exist);
		} else {
			Feedback row = new Feedback();
			row.setMessageId(body.getMessageId());
			row.setUserId(user.getId());
			row.setFeedbackType(body.getFeedbackType());
			row.setContent(body.getContent() == null ? "" : body.getContent());
			feedbackMapper.insert(row);
		}
		logService.writeLog(user.getUsername(), "user", "问答反馈",
				body.getFeedbackType() + " 消息" + body.getMessageId(), request);
		return Result.ok(null, "感谢反馈");
	}

	/**
	 * 管理员查看反馈列表。
	 *
	 * @param page 页码
	 * @param size 每页条数
	 * @param feedbackType 类型
	 * @param request 请求
	 * @return 分页结果
	 */
	@GetMapping
	public Result listFeedback(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size,
			@RequestParam(value = "feedback_type", defaultValue = "") String feedbackType, HttpServletRequest request) {
		authHelper.requireAdmin(request);
		LambdaQueryWrapper<Feedback> q = new LambdaQueryWrapper<>();
		if (feedbackType != null && !feedbackType.isBlank()) {
			q.eq(Feedback::getFeedbackType, feedbackType);
		}
		q.orderByDesc(Feedback::getId);
		Page<Feedback> p = feedbackMapper.selectPage(new Page<>(page, size), q);
		Map<Integer, String> users = new HashMap<>();
		Map<Integer, String> msgs = new HashMap<>();
		List<Integer> userIds = new ArrayList<>();
		List<Integer> msgIds = new ArrayList<>();
		for (Feedback r : p.getRecords()) {
			if (r.getUserId() != null) {
				userIds.add(r.getUserId());
			}
			if (r.getMessageId() != null) {
				msgIds.add(r.getMessageId());
			}
		}
		if (!userIds.isEmpty()) {
			for (User u : userMapper.selectByIds(userIds)) {
				users.put(u.getId(), u.getRealName());
			}
		}
		if (!msgIds.isEmpty()) {
			for (ChatMessage m : messageMapper.selectByIds(msgIds)) {
				String c = m.getContent() == null ? "" : m.getContent();
				msgs.put(m.getId(), c.length() > 80 ? c.substring(0, 80) : c);
			}
		}
		List<Map<String, Object>> data = new ArrayList<>();
		for (Feedback r : p.getRecords()) {
			Map<String, Object> item = new LinkedHashMap<>();
			item.put("id", r.getId());
			item.put("messageId", r.getMessageId());
			item.put("userId", r.getUserId());
			item.put("realName", users.getOrDefault(r.getUserId(), ""));
			item.put("feedbackType", r.getFeedbackType());
			item.put("content", r.getContent() == null ? "" : r.getContent());
			item.put("messagePreview", msgs.getOrDefault(r.getMessageId(), ""));
			item.put("createTime", DateUtil.formatDateTime(r.getCreateTime()));
			data.add(item);
		}
		return Result.page(data, p.getTotal(), page, size);
	}

	/**
	 * 首页最新反馈。
	 *
	 * @param request 请求
	 * @return 最新反馈
	 */
	@GetMapping("/latest")
	public Result latestFeedback(HttpServletRequest request) {
		authHelper.requireAdmin(request);
		List<Feedback> rows = feedbackMapper.selectList(new LambdaQueryWrapper<Feedback>()
				.orderByDesc(Feedback::getId).last("limit 6"));
		return Result.ok(toLatestList(rows));
	}

	/**
	 * 转为首页反馈列表。
	 *
	 * @param rows 反馈
	 * @return 字典列表
	 */
	private List<Map<String, Object>> toLatestList(List<Feedback> rows) {
		Map<Integer, String> users = new HashMap<>();
		List<Integer> userIds = new ArrayList<>();
		for (Feedback r : rows) {
			if (r.getUserId() != null) {
				userIds.add(r.getUserId());
			}
		}
		if (!userIds.isEmpty()) {
			for (User u : userMapper.selectByIds(userIds)) {
				users.put(u.getId(), u.getRealName());
			}
		}
		List<Map<String, Object>> data = new ArrayList<>();
		for (Feedback r : rows) {
			Map<String, Object> item = new LinkedHashMap<>();
			item.put("id", r.getId());
			item.put("realName", users.getOrDefault(r.getUserId(), ""));
			item.put("feedbackType", r.getFeedbackType());
			item.put("content", r.getContent() == null ? "" : r.getContent());
			item.put("createTime", DateUtil.formatDateTime(r.getCreateTime()));
			data.add(item);
		}
		return data;
	}
}

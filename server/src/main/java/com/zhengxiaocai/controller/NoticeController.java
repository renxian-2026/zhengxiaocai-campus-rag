package com.zhengxiaocai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.dto.NoticeDto;
import com.zhengxiaocai.entity.Admin;
import com.zhengxiaocai.entity.Notice;
import com.zhengxiaocai.mapper.AdminMapper;
import com.zhengxiaocai.mapper.NoticeMapper;
import com.zhengxiaocai.security.AuthHelper;
import com.zhengxiaocai.security.LoginUser;
import com.zhengxiaocai.service.LogService;
import com.zhengxiaocai.util.VoConverter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 校园公告接口。
 */
@RestController
@RequestMapping("/api/v1/notices")
public class NoticeController {

	private final AuthHelper authHelper;
	private final NoticeMapper noticeMapper;
	private final AdminMapper adminMapper;
	private final LogService logService;

	/**
	 * 构造公告控制器。
	 *
	 * @param authHelper 鉴权助手
	 * @param noticeMapper 公告 Mapper
	 * @param adminMapper 管理员 Mapper
	 * @param logService 日志服务
	 */
	public NoticeController(AuthHelper authHelper, NoticeMapper noticeMapper, AdminMapper adminMapper, LogService logService) {
		this.authHelper = authHelper;
		this.noticeMapper = noticeMapper;
		this.adminMapper = adminMapper;
		this.logService = logService;
	}

	/**
	 * 分页查询公告。
	 *
	 * @param page 页码
	 * @param size 每页条数
	 * @param keyword 关键字
	 * @param request 请求
	 * @return 分页结果
	 */
	@GetMapping
	public Result listNotices(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "") String keyword, HttpServletRequest request) {
		LoginUser payload = authHelper.requirePayload(request);
		LambdaQueryWrapper<Notice> q = new LambdaQueryWrapper<>();
		if (!"admin".equals(payload.getRole())) {
			q.eq(Notice::getStatus, 1);
		}
		if (keyword != null && !keyword.isBlank()) {
			q.like(Notice::getTitle, keyword);
		}
		q.orderByDesc(Notice::getIsTop).orderByDesc(Notice::getId);
		Page<Notice> p = noticeMapper.selectPage(new Page<>(page, size), q);
		Map<Integer, String> admins = adminNameMap();
		List<Map<String, Object>> data = new ArrayList<>();
		for (Notice r : p.getRecords()) {
			data.add(VoConverter.noticeToMap(r, admins.getOrDefault(r.getAdminId(), "")));
		}
		return Result.page(data, p.getTotal(), page, size);
	}

	/**
	 * 公告详情并增加浏览量。
	 *
	 * @param nid 编号
	 * @return 详情
	 */
	@GetMapping("/{nid}")
	public Result noticeDetail(@PathVariable Integer nid) {
		Notice row = noticeMapper.selectById(nid);
		if (row == null) {
			throw new BizException("公告不存在");
		}
		row.setViewCount((row.getViewCount() == null ? 0 : row.getViewCount()) + 1);
		noticeMapper.updateById(row);
		Admin admin = row.getAdminId() == null ? null : adminMapper.selectById(row.getAdminId());
		return Result.ok(VoConverter.noticeToMap(row, admin == null ? "" : admin.getNickname()));
	}

	/**
	 * 新增公告。
	 *
	 * @param body 公告
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping
	public Result createNotice(@RequestBody NoticeDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		Notice row = new Notice();
		row.setTitle(body.getTitle());
		row.setContent(body.getContent());
		row.setAdminId(admin.getId());
		row.setIsTop(body.getIsTop() == null ? 0 : body.getIsTop());
		row.setStatus(body.getStatus() == null ? 1 : body.getStatus());
		row.setViewCount(0);
		row.setCover("");
		noticeMapper.insert(row);
		logService.writeLog(admin.getUsername(), "admin", "校园公告", "发布公告 " + body.getTitle(), request);
		return Result.ok(null, "新增成功");
	}

	/**
	 * 编辑公告。
	 *
	 * @param nid 编号
	 * @param body 公告
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/{nid}")
	public Result updateNotice(@PathVariable Integer nid, @RequestBody NoticeDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		Notice row = noticeMapper.selectById(nid);
		if (row == null) {
			throw new BizException("公告不存在");
		}
		row.setTitle(body.getTitle());
		row.setContent(body.getContent());
		row.setIsTop(body.getIsTop() == null ? 0 : body.getIsTop());
		row.setStatus(body.getStatus() == null ? 1 : body.getStatus());
		noticeMapper.updateById(row);
		logService.writeLog(admin.getUsername(), "admin", "校园公告", "编辑公告 " + body.getTitle(), request);
		return Result.ok(null, "保存成功");
	}

	/**
	 * 删除公告。
	 *
	 * @param nid 编号
	 * @param request 请求
	 * @return 统一结果
	 */
	@DeleteMapping("/{nid}")
	public Result deleteNotice(@PathVariable Integer nid, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		Notice row = noticeMapper.selectById(nid);
		if (row == null) {
			throw new BizException("公告不存在");
		}
		noticeMapper.deleteById(nid);
		logService.writeLog(admin.getUsername(), "admin", "校园公告", "删除公告 " + row.getTitle(), request);
		return Result.ok(null, "删除成功");
	}

	/**
	 * 管理员昵称映射。
	 *
	 * @return 映射
	 */
	private Map<Integer, String> adminNameMap() {
		Map<Integer, String> map = new HashMap<>();
		for (Admin a : adminMapper.selectList(null)) {
			map.put(a.getId(), a.getNickname());
		}
		return map;
	}
}

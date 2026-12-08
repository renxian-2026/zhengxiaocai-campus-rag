package com.zhengxiaocai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.dto.FaqDto;
import com.zhengxiaocai.entity.Admin;
import com.zhengxiaocai.entity.Faq;
import com.zhengxiaocai.entity.KbCategory;
import com.zhengxiaocai.mapper.FaqMapper;
import com.zhengxiaocai.mapper.KbCategoryMapper;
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
 * 常见问题接口。
 */
@RestController
@RequestMapping("/api/v1/faq")
public class FaqController {

	private final AuthHelper authHelper;
	private final FaqMapper faqMapper;
	private final KbCategoryMapper categoryMapper;
	private final LogService logService;

	/**
	 * 构造 FAQ 控制器。
	 *
	 * @param authHelper 鉴权助手
	 * @param faqMapper FAQ Mapper
	 * @param categoryMapper 分类 Mapper
	 * @param logService 日志服务
	 */
	public FaqController(AuthHelper authHelper, FaqMapper faqMapper, KbCategoryMapper categoryMapper, LogService logService) {
		this.authHelper = authHelper;
		this.faqMapper = faqMapper;
		this.categoryMapper = categoryMapper;
		this.logService = logService;
	}

	/**
	 * 分页查询 FAQ。学生端只看已发布。
	 *
	 * @param page 页码
	 * @param size 每页条数
	 * @param keyword 关键字
	 * @param categoryId 分类
	 * @param request 请求
	 * @return 分页结果
	 */
	@GetMapping
	public Result listFaq(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "") String keyword,
			@RequestParam(value = "category_id", defaultValue = "0") int categoryId,
			HttpServletRequest request) {
		LoginUser payload = authHelper.requirePayload(request);
		LambdaQueryWrapper<Faq> q = new LambdaQueryWrapper<>();
		if (!"admin".equals(payload.getRole())) {
			q.eq(Faq::getStatus, 1);
		}
		if (keyword != null && !keyword.isBlank()) {
			q.like(Faq::getQuestion, keyword);
		}
		if (categoryId > 0) {
			q.eq(Faq::getCategoryId, categoryId);
		}
		q.orderByAsc(Faq::getSortNum).orderByDesc(Faq::getId);
		Page<Faq> p = faqMapper.selectPage(new Page<>(page, size), q);
		return Result.page(attachCategory(p.getRecords()), p.getTotal(), page, size);
	}

	/**
	 * FAQ 热门榜单。
	 *
	 * @return 热门列表
	 */
	@GetMapping("/hot")
	public Result hotFaq() {
		List<Faq> rows = faqMapper.selectList(new LambdaQueryWrapper<Faq>().eq(Faq::getStatus, 1)
				.orderByDesc(Faq::getViewCount).last("limit 8"));
		return Result.ok(attachCategory(rows));
	}

	/**
	 * 查看 FAQ 详情并增加浏览量。
	 *
	 * @param fid 编号
	 * @return 详情
	 */
	@GetMapping("/{fid}")
	public Result faqDetail(@PathVariable Integer fid) {
		Faq row = faqMapper.selectById(fid);
		if (row == null) {
			throw new BizException("问题不存在");
		}
		row.setViewCount((row.getViewCount() == null ? 0 : row.getViewCount()) + 1);
		faqMapper.updateById(row);
		Map<Integer, String> cats = categoryNameMap();
		return Result.ok(VoConverter.faqToMap(row, cats.getOrDefault(row.getCategoryId(), "")));
	}

	/**
	 * 新增 FAQ。
	 *
	 * @param body FAQ
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping
	public Result createFaq(@RequestBody FaqDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		Faq row = new Faq();
		row.setQuestion(body.getQuestion());
		row.setAnswer(body.getAnswer());
		row.setCategoryId(body.getCategoryId() == null ? 0 : body.getCategoryId());
		row.setSortNum(body.getSortNum() == null ? 0 : body.getSortNum());
		row.setStatus(body.getStatus() == null ? 1 : body.getStatus());
		row.setViewCount(0);
		faqMapper.insert(row);
		String q = body.getQuestion() == null ? "" : body.getQuestion();
		logService.writeLog(admin.getUsername(), "admin", "常见问题", "新增问题 " + cut(q, 30), request);
		return Result.ok(null, "新增成功");
	}

	/**
	 * 编辑 FAQ。
	 *
	 * @param fid 编号
	 * @param body FAQ
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/{fid}")
	public Result updateFaq(@PathVariable Integer fid, @RequestBody FaqDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		Faq row = faqMapper.selectById(fid);
		if (row == null) {
			throw new BizException("问题不存在");
		}
		row.setQuestion(body.getQuestion());
		row.setAnswer(body.getAnswer());
		row.setCategoryId(body.getCategoryId() == null ? 0 : body.getCategoryId());
		row.setSortNum(body.getSortNum() == null ? 0 : body.getSortNum());
		row.setStatus(body.getStatus() == null ? 1 : body.getStatus());
		faqMapper.updateById(row);
		String q = body.getQuestion() == null ? "" : body.getQuestion();
		logService.writeLog(admin.getUsername(), "admin", "常见问题", "编辑问题 " + cut(q, 30), request);
		return Result.ok(null, "保存成功");
	}

	/**
	 * 删除 FAQ。
	 *
	 * @param fid 编号
	 * @param request 请求
	 * @return 统一结果
	 */
	@DeleteMapping("/{fid}")
	public Result deleteFaq(@PathVariable Integer fid, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		Faq row = faqMapper.selectById(fid);
		if (row == null) {
			throw new BizException("问题不存在");
		}
		faqMapper.deleteById(fid);
		String q = row.getQuestion() == null ? "" : row.getQuestion();
		logService.writeLog(admin.getUsername(), "admin", "常见问题", "删除问题 " + cut(q, 30), request);
		return Result.ok(null, "删除成功");
	}

	/**
	 * 给 FAQ 列表补充分类名称。
	 *
	 * @param rows FAQ 列表
	 * @return 字典列表
	 */
	private List<Map<String, Object>> attachCategory(List<Faq> rows) {
		Map<Integer, String> cats = categoryNameMap();
		List<Map<String, Object>> data = new ArrayList<>();
		for (Faq r : rows) {
			data.add(VoConverter.faqToMap(r, cats.getOrDefault(r.getCategoryId(), "")));
		}
		return data;
	}

	/**
	 * 分类名称映射。
	 *
	 * @return 映射
	 */
	private Map<Integer, String> categoryNameMap() {
		Map<Integer, String> cats = new HashMap<>();
		for (KbCategory c : categoryMapper.selectList(null)) {
			cats.put(c.getId(), c.getName());
		}
		return cats;
	}

	/**
	 * 截取字符串。
	 *
	 * @param text 原文
	 * @param max 最大长度
	 * @return 截取结果
	 */
	private String cut(String text, int max) {
		return text.length() > max ? text.substring(0, max) : text;
	}
}

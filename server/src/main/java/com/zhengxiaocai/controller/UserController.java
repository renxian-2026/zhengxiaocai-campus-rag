package com.zhengxiaocai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.dto.UserSaveDto;
import com.zhengxiaocai.entity.Admin;
import com.zhengxiaocai.entity.User;
import com.zhengxiaocai.mapper.UserMapper;
import com.zhengxiaocai.security.AuthHelper;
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
import java.util.List;
import java.util.Map;

/**
 * 学生用户管理接口（管理员使用）。
 */
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

	private final AuthHelper authHelper;
	private final UserMapper userMapper;
	private final LogService logService;

	/**
	 * 构造学生管理控制器。
	 *
	 * @param authHelper 鉴权助手
	 * @param userMapper 学生 Mapper
	 * @param logService 日志服务
	 */
	public UserController(AuthHelper authHelper, UserMapper userMapper, LogService logService) {
		this.authHelper = authHelper;
		this.userMapper = userMapper;
		this.logService = logService;
	}

	/**
	 * 分页查询学生列表。
	 *
	 * @param page 页码
	 * @param size 每页条数
	 * @param keyword 关键字
	 * @param status 状态
	 * @param request 请求
	 * @return 分页结果
	 */
	@GetMapping
	public Result listUsers(@RequestParam(defaultValue = "1") int page,
			@RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "") String keyword,
			@RequestParam(defaultValue = "-1") int status,
			HttpServletRequest request) {
		authHelper.requireAdmin(request);
		LambdaQueryWrapper<User> q = new LambdaQueryWrapper<>();
		if (keyword != null && !keyword.isBlank()) {
			q.and(w -> w.like(User::getUsername, keyword).or().like(User::getRealName, keyword).or().like(User::getPhone, keyword));
		}
		if (status == 0 || status == 1) {
			q.eq(User::getStatus, status);
		}
		q.orderByDesc(User::getId);
		Page<User> p = userMapper.selectPage(new Page<>(page, size), q);
		List<Map<String, Object>> records = new ArrayList<>();
		for (User row : p.getRecords()) {
			records.add(VoConverter.userToMap(row));
		}
		return Result.page(records, p.getTotal(), page, size);
	}

	/**
	 * 新增学生账号。
	 *
	 * @param body 学生信息
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping
	public Result createUser(@RequestBody UserSaveDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		Long exist = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, body.getUsername()));
		if (exist != null && exist > 0) {
			throw new BizException("学号已存在");
		}
		User user = new User();
		user.setUsername(body.getUsername());
		user.setPassword(body.getPassword() == null || body.getPassword().isBlank() ? "123456" : body.getPassword());
		user.setRealName(body.getRealName());
		user.setGender(("男".equals(body.getGender()) || "女".equals(body.getGender())) ? body.getGender() : "男");
		user.setCollege(body.getCollege() == null ? "" : body.getCollege());
		user.setMajor(body.getMajor() == null ? "" : body.getMajor());
		user.setClassName(body.getClassName() == null ? "" : body.getClassName());
		user.setPhone(body.getPhone() == null ? "" : body.getPhone());
		user.setStatus(body.getStatus() == null ? 1 : body.getStatus());
		user.setAvatar("/uploads/avatar/user1.png");
		userMapper.insert(user);
		logService.writeLog(admin.getUsername(), "admin", "学生管理", "新增学生 " + body.getUsername(), request);
		return Result.ok(null, "新增成功");
	}

	/**
	 * 编辑学生信息。
	 *
	 * @param userId 学生编号
	 * @param body 学生信息
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/{userId}")
	public Result updateUser(@PathVariable Integer userId, @RequestBody UserSaveDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		User user = userMapper.selectById(userId);
		if (user == null) {
			throw new BizException("学生不存在");
		}
		Long exist = userMapper.selectCount(new LambdaQueryWrapper<User>()
				.eq(User::getUsername, body.getUsername()).ne(User::getId, userId));
		if (exist != null && exist > 0) {
			throw new BizException("学号已被占用");
		}
		user.setUsername(body.getUsername());
		if (body.getPassword() != null && !body.getPassword().isBlank()) {
			user.setPassword(body.getPassword());
		}
		user.setRealName(body.getRealName());
		user.setGender(("男".equals(body.getGender()) || "女".equals(body.getGender())) ? body.getGender() : "男");
		user.setCollege(body.getCollege() == null ? "" : body.getCollege());
		user.setMajor(body.getMajor() == null ? "" : body.getMajor());
		user.setClassName(body.getClassName() == null ? "" : body.getClassName());
		user.setPhone(body.getPhone() == null ? "" : body.getPhone());
		user.setStatus(body.getStatus() == null ? 1 : body.getStatus());
		userMapper.updateById(user);
		logService.writeLog(admin.getUsername(), "admin", "学生管理", "编辑学生 " + body.getUsername(), request);
		return Result.ok(null, "保存成功");
	}

	/**
	 * 删除学生账号。
	 *
	 * @param userId 学生编号
	 * @param request 请求
	 * @return 统一结果
	 */
	@DeleteMapping("/{userId}")
	public Result deleteUser(@PathVariable Integer userId, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		User user = userMapper.selectById(userId);
		if (user == null) {
			throw new BizException("学生不存在");
		}
		userMapper.deleteById(userId);
		logService.writeLog(admin.getUsername(), "admin", "学生管理", "删除学生 " + user.getUsername(), request);
		return Result.ok(null, "删除成功");
	}
}

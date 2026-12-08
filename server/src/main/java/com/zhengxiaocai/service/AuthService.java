package com.zhengxiaocai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.dto.LoginDto;
import com.zhengxiaocai.dto.RegisterDto;
import com.zhengxiaocai.entity.Admin;
import com.zhengxiaocai.entity.User;
import com.zhengxiaocai.mapper.AdminMapper;
import com.zhengxiaocai.mapper.UserMapper;
import com.zhengxiaocai.security.JwtUtil;
import com.zhengxiaocai.util.VoConverter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 认证业务：管理员登录、学生登录与注册。
 */
@Service
public class AuthService {

	private final AdminMapper adminMapper;
	private final UserMapper userMapper;
	private final JwtUtil jwtUtil;
	private final LogService logService;

	/**
	 * 构造认证服务。
	 *
	 * @param adminMapper 管理员 Mapper
	 * @param userMapper 学生 Mapper
	 * @param jwtUtil JWT 工具
	 * @param logService 日志服务
	 */
	public AuthService(AdminMapper adminMapper, UserMapper userMapper, JwtUtil jwtUtil, LogService logService) {
		this.adminMapper = adminMapper;
		this.userMapper = userMapper;
		this.jwtUtil = jwtUtil;
		this.logService = logService;
	}

	/**
	 * 管理员登录，密码明文比对。
	 *
	 * @param body 登录请求
	 * @param request 请求
	 * @return token 与用户信息
	 */
	public Map<String, Object> adminLogin(LoginDto body, HttpServletRequest request) {
		Admin admin = adminMapper.selectOne(new LambdaQueryWrapper<Admin>().eq(Admin::getUsername, body.getUsername()));
		if (admin == null || admin.getPassword() == null || !admin.getPassword().equals(body.getPassword())) {
			throw new BizException("账号或密码错误");
		}
		String token = jwtUtil.createToken(admin.getId(), admin.getUsername(), "admin");
		logService.writeLog(admin.getUsername(), "admin", "登录", "管理员登录系统", request);
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("token", token);
		data.put("user", VoConverter.adminToMap(admin));
		return data;
	}

	/**
	 * 学生登录，密码明文比对。
	 *
	 * @param body 登录请求
	 * @param request 请求
	 * @return token 与用户信息
	 */
	public Map<String, Object> userLogin(LoginDto body, HttpServletRequest request) {
		User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, body.getUsername()));
		if (user == null || user.getPassword() == null || !user.getPassword().equals(body.getPassword())) {
			throw new BizException("学号或密码错误");
		}
		if (user.getStatus() == null || user.getStatus() != 1) {
			throw new BizException("账号已被禁用，请联系管理员");
		}
		String token = jwtUtil.createToken(user.getId(), user.getUsername(), "user");
		logService.writeLog(user.getUsername(), "user", "登录", "学生登录系统", request);
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("token", token);
		data.put("user", VoConverter.userToMap(user));
		return data;
	}

	/**
	 * 学生注册，需填写确认密码。
	 *
	 * @param body 注册请求
	 * @param request 请求
	 * @return token 与用户信息
	 */
	public Map<String, Object> userRegister(RegisterDto body, HttpServletRequest request) {
		if (body.getPassword() == null || !body.getPassword().equals(body.getConfirmPassword())) {
			throw new BizException("两次输入的密码不一致");
		}
		Long exist = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, body.getUsername()));
		if (exist != null && exist > 0) {
			throw new BizException("该学号已注册");
		}
		String gender = ("男".equals(body.getGender()) || "女".equals(body.getGender())) ? body.getGender() : "男";
		User user = new User();
		user.setUsername(body.getUsername());
		user.setPassword(body.getPassword());
		user.setRealName(body.getRealName());
		user.setGender(gender);
		user.setCollege(body.getCollege() == null ? "" : body.getCollege());
		user.setMajor(body.getMajor() == null ? "" : body.getMajor());
		user.setClassName(body.getClassName() == null ? "" : body.getClassName());
		user.setPhone(body.getPhone() == null ? "" : body.getPhone());
		user.setAvatar("/uploads/avatar/user1.png");
		user.setStatus(1);
		userMapper.insert(user);
		logService.writeLog(user.getUsername(), "user", "注册", "学生注册账号", request);
		String token = jwtUtil.createToken(user.getId(), user.getUsername(), "user");
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("token", token);
		data.put("user", VoConverter.userToMap(user));
		return data;
	}
}

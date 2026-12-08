package com.zhengxiaocai.controller;

import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.dto.LoginDto;
import com.zhengxiaocai.dto.RegisterDto;
import com.zhengxiaocai.security.AuthHelper;
import com.zhengxiaocai.service.AuthService;
import com.zhengxiaocai.util.VoConverter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：管理员登录、学生登录与注册。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthService authService;
	private final AuthHelper authHelper;

	/**
	 * 构造认证控制器。
	 *
	 * @param authService 认证服务
	 * @param authHelper 鉴权助手
	 */
	public AuthController(AuthService authService, AuthHelper authHelper) {
		this.authService = authService;
		this.authHelper = authHelper;
	}

	/**
	 * 管理员登录。
	 *
	 * @param body 登录请求
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping("/admin/login")
	public Result adminLogin(@RequestBody LoginDto body, HttpServletRequest request) {
		return Result.ok(authService.adminLogin(body, request));
	}

	/**
	 * 学生登录。
	 *
	 * @param body 登录请求
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping("/user/login")
	public Result userLogin(@RequestBody LoginDto body, HttpServletRequest request) {
		return Result.ok(authService.userLogin(body, request));
	}

	/**
	 * 学生注册。
	 *
	 * @param body 注册请求
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping("/user/register")
	public Result userRegister(@RequestBody RegisterDto body, HttpServletRequest request) {
		return Result.ok(authService.userRegister(body, request), "注册成功");
	}

	/**
	 * 获取当前管理员信息。
	 *
	 * @param request 请求
	 * @return 统一结果
	 */
	@GetMapping("/admin/info")
	public Result adminInfo(HttpServletRequest request) {
		return Result.ok(VoConverter.adminToMap(authHelper.requireAdmin(request)));
	}

	/**
	 * 获取当前学生信息。
	 *
	 * @param request 请求
	 * @return 统一结果
	 */
	@GetMapping("/user/info")
	public Result userInfo(HttpServletRequest request) {
		return Result.ok(VoConverter.userToMap(authHelper.requireUser(request)));
	}
}

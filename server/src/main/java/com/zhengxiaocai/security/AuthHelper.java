package com.zhengxiaocai.security;

import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.entity.Admin;
import com.zhengxiaocai.entity.User;
import com.zhengxiaocai.mapper.AdminMapper;
import com.zhengxiaocai.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * 请求鉴权助手，从 Authorization Bearer 解析当前登录人。
 */
@Component
public class AuthHelper {

	private final JwtUtil jwtUtil;
	private final AdminMapper adminMapper;
	private final UserMapper userMapper;

	/**
	 * 构造鉴权助手。
	 *
	 * @param jwtUtil JWT 工具
	 * @param adminMapper 管理员 Mapper
	 * @param userMapper 学生 Mapper
	 */
	public AuthHelper(JwtUtil jwtUtil, AdminMapper adminMapper, UserMapper userMapper) {
		this.jwtUtil = jwtUtil;
		this.adminMapper = adminMapper;
		this.userMapper = userMapper;
	}

	/**
	 * 解析当前登录载荷，未登录抛出 401。
	 *
	 * @param request 请求
	 * @return 登录人
	 */
	public LoginUser requirePayload(HttpServletRequest request) {
		String token = extractToken(request);
		if (token == null || token.isBlank()) {
			throw new BizException("请先登录", 401);
		}
		return jwtUtil.parseToken(token);
	}

	/**
	 * 校验当前登录人为管理员并返回管理员对象。
	 *
	 * @param request 请求
	 * @return 管理员
	 */
	public Admin requireAdmin(HttpServletRequest request) {
		LoginUser payload = requirePayload(request);
		if (!"admin".equals(payload.getRole())) {
			throw new BizException("需要管理员权限", 403);
		}
		Admin admin = adminMapper.selectById(payload.getId());
		if (admin == null) {
			throw new BizException("管理员不存在", 401);
		}
		return admin;
	}

	/**
	 * 校验当前登录人为学生并返回学生对象。
	 *
	 * @param request 请求
	 * @return 学生
	 */
	public User requireUser(HttpServletRequest request) {
		LoginUser payload = requirePayload(request);
		if (!"user".equals(payload.getRole())) {
			throw new BizException("需要学生权限", 403);
		}
		User user = userMapper.selectById(payload.getId());
		if (user == null) {
			throw new BizException("用户不存在", 401);
		}
		if (user.getStatus() == null || user.getStatus() != 1) {
			throw new BizException("账号已被禁用", 403);
		}
		return user;
	}

	/**
	 * 从请求头提取 Bearer Token。
	 *
	 * @param request 请求
	 * @return 令牌，可能为 null
	 */
	private String extractToken(HttpServletRequest request) {
		String header = request.getHeader("Authorization");
		if (header == null) {
			return null;
		}
		if (header.startsWith("Bearer ")) {
			return header.substring(7);
		}
		return header;
	}
}

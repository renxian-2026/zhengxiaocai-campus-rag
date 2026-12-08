package com.zhengxiaocai.security;

/**
 * JWT 载荷中的登录人信息。
 */
public class LoginUser {

	/** 主键 */
	private Integer id;

	/** 登录账号 */
	private String username;

	/** 身份 admin 或 user */
	private String role;

	/**
	 * 构造登录人。
	 *
	 * @param id 主键
	 * @param username 账号
	 * @param role 角色
	 */
	public LoginUser(Integer id, String username, String role) {
		this.id = id;
		this.username = username;
		this.role = role;
	}

	public Integer getId() {
		return id;
	}

	public void setId(Integer id) {
		this.id = id;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getRole() {
		return role;
	}

	public void setRole(String role) {
		this.role = role;
	}
}

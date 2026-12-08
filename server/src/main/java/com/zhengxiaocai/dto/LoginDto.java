package com.zhengxiaocai.dto;

/**
 * 登录请求体。
 */
public class LoginDto {

	/** 登录账号 */
	private String username;

	/** 登录密码 */
	private String password;

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}
}

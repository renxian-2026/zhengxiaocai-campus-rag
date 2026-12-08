package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 修改密码请求体。
 */
public class PasswordDto {

	/** 原密码 */
	@JsonProperty("old_password")
	private String oldPassword;

	/** 新密码 */
	@JsonProperty("new_password")
	private String newPassword;

	/** 确认新密码 */
	@JsonProperty("confirm_password")
	private String confirmPassword;

	public String getOldPassword() {
		return oldPassword;
	}

	public void setOldPassword(String oldPassword) {
		this.oldPassword = oldPassword;
	}

	public String getNewPassword() {
		return newPassword;
	}

	public void setNewPassword(String newPassword) {
		this.newPassword = newPassword;
	}

	public String getConfirmPassword() {
		return confirmPassword;
	}

	public void setConfirmPassword(String confirmPassword) {
		this.confirmPassword = confirmPassword;
	}
}

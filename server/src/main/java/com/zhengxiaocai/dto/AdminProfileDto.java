package com.zhengxiaocai.dto;

/**
 * 管理员资料修改请求体。
 */
public class AdminProfileDto {

	/** 昵称 */
	private String nickname;

	/** 手机号 */
	private String phone;

	/** 邮箱 */
	private String email;

	/** 性别 */
	private String gender;

	public String getNickname() {
		return nickname;
	}

	public void setNickname(String nickname) {
		this.nickname = nickname;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getGender() {
		return gender;
	}

	public void setGender(String gender) {
		this.gender = gender;
	}
}

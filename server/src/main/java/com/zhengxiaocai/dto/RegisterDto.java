package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 学生注册请求体，含确认密码。
 */
public class RegisterDto {

	/** 学号 */
	private String username;

	/** 密码 */
	private String password;

	/** 确认密码 */
	@JsonProperty("confirm_password")
	private String confirmPassword;

	/** 真实姓名 */
	@JsonProperty("real_name")
	private String realName;

	/** 性别 */
	private String gender = "男";

	/** 学院 */
	private String college = "";

	/** 专业 */
	private String major = "";

	/** 班级 */
	@JsonProperty("class_name")
	private String className = "";

	/** 手机号 */
	private String phone = "";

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

	public String getConfirmPassword() {
		return confirmPassword;
	}

	public void setConfirmPassword(String confirmPassword) {
		this.confirmPassword = confirmPassword;
	}

	public String getRealName() {
		return realName;
	}

	public void setRealName(String realName) {
		this.realName = realName;
	}

	public String getGender() {
		return gender;
	}

	public void setGender(String gender) {
		this.gender = gender;
	}

	public String getCollege() {
		return college;
	}

	public void setCollege(String college) {
		this.college = college;
	}

	public String getMajor() {
		return major;
	}

	public void setMajor(String major) {
		this.major = major;
	}

	public String getClassName() {
		return className;
	}

	public void setClassName(String className) {
		this.className = className;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}
}

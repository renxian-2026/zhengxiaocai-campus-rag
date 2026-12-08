package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 管理员新增或编辑学生请求体。
 */
public class UserSaveDto {

	/** 学号 */
	private String username;

	/** 密码，默认 123456 */
	private String password = "123456";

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

	/** 状态 */
	private Integer status = 1;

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

	public Integer getStatus() {
		return status;
	}

	public void setStatus(Integer status) {
		this.status = status;
	}
}

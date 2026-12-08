package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 学生资料修改请求体。
 */
public class UserProfileDto {

	/** 真实姓名 */
	@JsonProperty("real_name")
	private String realName;

	/** 性别 */
	private String gender;

	/** 学院 */
	private String college;

	/** 专业 */
	private String major;

	/** 班级 */
	@JsonProperty("class_name")
	private String className;

	/** 手机号 */
	private String phone;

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

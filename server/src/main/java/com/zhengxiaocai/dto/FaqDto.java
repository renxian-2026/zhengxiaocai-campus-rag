package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 常见问题请求体。
 */
public class FaqDto {

	/** 问题 */
	private String question;

	/** 答案 */
	private String answer;

	/** 所属分类 */
	@JsonProperty("category_id")
	private Integer categoryId = 0;

	/** 排序号 */
	@JsonProperty("sort_num")
	private Integer sortNum = 0;

	/** 状态 */
	private Integer status = 1;

	public String getQuestion() {
		return question;
	}

	public void setQuestion(String question) {
		this.question = question;
	}

	public String getAnswer() {
		return answer;
	}

	public void setAnswer(String answer) {
		this.answer = answer;
	}

	public Integer getCategoryId() {
		return categoryId;
	}

	public void setCategoryId(Integer categoryId) {
		this.categoryId = categoryId;
	}

	public Integer getSortNum() {
		return sortNum;
	}

	public void setSortNum(Integer sortNum) {
		this.sortNum = sortNum;
	}

	public Integer getStatus() {
		return status;
	}

	public void setStatus(Integer status) {
		this.status = status;
	}
}

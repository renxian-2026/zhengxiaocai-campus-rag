package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 提问请求体。
 */
public class ChatAskDto {

	/** 问题 */
	private String question;

	/** 会话编号 */
	@JsonProperty("session_id")
	private Integer sessionId;

	public String getQuestion() {
		return question;
	}

	public void setQuestion(String question) {
		this.question = question;
	}

	public Integer getSessionId() {
		return sessionId;
	}

	public void setSessionId(Integer sessionId) {
		this.sessionId = sessionId;
	}
}

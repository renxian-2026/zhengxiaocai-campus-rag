package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 问答反馈请求体。
 */
public class FeedbackDto {

	/** 消息编号 */
	@JsonProperty("message_id")
	private Integer messageId;

	/** 反馈类型 like/dislike */
	@JsonProperty("feedback_type")
	private String feedbackType;

	/** 反馈说明 */
	private String content = "";

	public Integer getMessageId() {
		return messageId;
	}

	public void setMessageId(Integer messageId) {
		this.messageId = messageId;
	}

	public String getFeedbackType() {
		return feedbackType;
	}

	public void setFeedbackType(String feedbackType) {
		this.feedbackType = feedbackType;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}
}

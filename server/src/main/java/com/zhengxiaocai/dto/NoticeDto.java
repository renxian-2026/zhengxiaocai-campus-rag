package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 校园公告请求体。
 */
public class NoticeDto {

	/** 标题 */
	private String title;

	/** 内容 */
	private String content;

	/** 是否置顶 */
	@JsonProperty("is_top")
	private Integer isTop = 0;

	/** 状态 */
	private Integer status = 1;

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public Integer getIsTop() {
		return isTop;
	}

	public void setIsTop(Integer isTop) {
		this.isTop = isTop;
	}

	public Integer getStatus() {
		return status;
	}

	public void setStatus(Integer status) {
		this.status = status;
	}
}

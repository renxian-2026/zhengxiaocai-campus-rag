package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 知识库分类请求体。
 */
public class CategoryDto {

	/** 分类名称 */
	private String name;

	/** 分类说明 */
	private String remark = "";

	/** 排序号 */
	@JsonProperty("sort_num")
	private Integer sortNum = 0;

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getRemark() {
		return remark;
	}

	public void setRemark(String remark) {
		this.remark = remark;
	}

	public Integer getSortNum() {
		return sortNum;
	}

	public void setSortNum(Integer sortNum) {
		this.sortNum = sortNum;
	}
}

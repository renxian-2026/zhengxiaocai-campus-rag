package com.zhengxiaocai.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量更新系统参数请求体。
 */
public class ConfigBatchDto {

	/** 参数列表 */
	private List<ConfigItemDto> items = new ArrayList<>();

	public List<ConfigItemDto> getItems() {
		return items;
	}

	public void setItems(List<ConfigItemDto> items) {
		this.items = items;
	}

	/**
	 * 单条系统参数。
	 */
	public static class ConfigItemDto {

		/** 参数键 */
		@JsonProperty("config_key")
		private String configKey;

		/** 参数值 */
		@JsonProperty("config_value")
		private String configValue;

		public String getConfigKey() {
			return configKey;
		}

		public void setConfigKey(String configKey) {
			this.configKey = configKey;
		}

		public String getConfigValue() {
			return configValue;
		}

		public void setConfigValue(String configValue) {
			this.configValue = configValue;
		}
	}
}

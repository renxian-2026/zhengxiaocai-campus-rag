package com.zhengxiaocai.service;

import com.zhengxiaocai.entity.SysConfig;
import com.zhengxiaocai.mapper.SysConfigMapper;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统参数读取服务。
 */
@Service
public class ConfigService {

	private final SysConfigMapper sysConfigMapper;

	/**
	 * 构造参数服务。
	 *
	 * @param sysConfigMapper 参数 Mapper
	 */
	public ConfigService(SysConfigMapper sysConfigMapper) {
		this.sysConfigMapper = sysConfigMapper;
	}

	/**
	 * 读取全部系统参数为字典。
	 *
	 * @return 键值对
	 */
	public Map<String, String> getConfigMap() {
		List<SysConfig> rows = sysConfigMapper.selectList(null);
		Map<String, String> map = new HashMap<>();
		for (SysConfig row : rows) {
			map.put(row.getConfigKey(), row.getConfigValue());
		}
		return map;
	}

	/**
	 * 读取整数配置。
	 *
	 * @param cfg 配置字典
	 * @param key 键
	 * @param defaultValue 默认值
	 * @return 整数值
	 */
	public int getInt(Map<String, String> cfg, String key, int defaultValue) {
		try {
			String v = cfg.get(key);
			if (v == null || v.isBlank()) {
				return defaultValue;
			}
			return (int) Double.parseDouble(v.trim());
		} catch (Exception e) {
			return defaultValue;
		}
	}

	/**
	 * 读取浮点配置。
	 *
	 * @param cfg 配置字典
	 * @param key 键
	 * @param defaultValue 默认值
	 * @return 浮点值
	 */
	public double getDouble(Map<String, String> cfg, String key, double defaultValue) {
		try {
			String v = cfg.get(key);
			if (v == null || v.isBlank()) {
				return defaultValue;
			}
			return Double.parseDouble(v.trim());
		} catch (Exception e) {
			return defaultValue;
		}
	}
}

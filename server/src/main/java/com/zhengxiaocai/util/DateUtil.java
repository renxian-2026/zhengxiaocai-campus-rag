package com.zhengxiaocai.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 日期时间格式化工具，界面统一使用 2026-11-02 17:25:17。
 */
public final class DateUtil {

	/** 日期时间格式 */
	private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

	/** 日期格式 */
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

	private DateUtil() {
	}

	/**
	 * 格式化为 yyyy-MM-dd HH:mm:ss。
	 *
	 * @param value 时间
	 * @return 格式化字符串，空值返回空串
	 */
	public static String formatDateTime(LocalDateTime value) {
		if (value == null) {
			return "";
		}
		return value.format(DATE_TIME);
	}

	/**
	 * 格式化为 yyyy-MM-dd。
	 *
	 * @param value 时间
	 * @return 格式化字符串，空值返回空串
	 */
	public static String formatDate(LocalDateTime value) {
		if (value == null) {
			return "";
		}
		return value.format(DATE);
	}
}

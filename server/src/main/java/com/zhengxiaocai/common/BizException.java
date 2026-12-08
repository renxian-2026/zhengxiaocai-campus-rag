package com.zhengxiaocai.common;

/**
 * 业务异常，由全局处理器转换为统一 JSON。
 */
public class BizException extends RuntimeException {

	/** 业务错误码 */
	private final int code;

	/**
	 * 使用默认 400 错误码构造业务异常。
	 *
	 * @param msg 错误信息
	 */
	public BizException(String msg) {
		this(msg, 400);
	}

	/**
	 * 指定错误码构造业务异常。
	 *
	 * @param msg 错误信息
	 * @param code 业务码
	 */
	public BizException(String msg, int code) {
		super(msg);
		this.code = code;
	}

	public int getCode() {
		return code;
	}
}

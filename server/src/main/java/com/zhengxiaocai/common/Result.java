package com.zhengxiaocai.common;

/**
 * 统一接口响应封装，结构为 {code, msg, data}。
 */
public class Result {

	/** 业务状态码，200 表示成功 */
	private int code;

	/** 提示信息 */
	private String msg;

	/** 业务数据 */
	private Object data;

	/**
	 * 成功响应。
	 *
	 * @param data 业务数据
	 * @return 统一结果
	 */
	public static Result ok(Object data) {
		return ok(data, "操作成功");
	}

	/**
	 * 成功响应（自定义提示）。
	 *
	 * @param data 业务数据
	 * @param msg 提示信息
	 * @return 统一结果
	 */
	public static Result ok(Object data, String msg) {
		Result result = new Result();
		result.setCode(200);
		result.setMsg(msg);
		result.setData(data);
		return result;
	}

	/**
	 * 失败响应。
	 *
	 * @param msg 错误信息
	 * @param code 业务码
	 * @return 统一结果
	 */
	public static Result fail(String msg, int code) {
		Result result = new Result();
		result.setCode(code);
		result.setMsg(msg);
		result.setData(null);
		return result;
	}

	/**
	 * 分页成功响应。
	 *
	 * @param records 当前页记录
	 * @param total 总条数
	 * @param page 页码
	 * @param size 每页条数
	 * @return 统一结果
	 */
	public static Result page(Object records, long total, int page, int size) {
		return ok(new PageData(records, total, page, size));
	}

	public int getCode() {
		return code;
	}

	public void setCode(int code) {
		this.code = code;
	}

	public String getMsg() {
		return msg;
	}

	public void setMsg(String msg) {
		this.msg = msg;
	}

	public Object getData() {
		return data;
	}

	public void setData(Object data) {
		this.data = data;
	}
}

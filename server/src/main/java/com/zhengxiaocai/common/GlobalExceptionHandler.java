package com.zhengxiaocai.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * 全局异常处理，HTTP 状态固定 200，错误信息写入业务 JSON。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	/**
	 * 处理业务异常。
	 *
	 * @param ex 业务异常
	 * @return 统一失败结果
	 */
	@ExceptionHandler(BizException.class)
	public ResponseEntity<Result> handleBiz(BizException ex) {
		return ResponseEntity.ok(Result.fail(ex.getMessage(), ex.getCode()));
	}

	/**
	 * 处理框架 HTTP 异常。
	 *
	 * @param ex HTTP 异常
	 * @return 统一失败结果
	 */
	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<Result> handleStatus(ResponseStatusException ex) {
		int code = ex.getStatusCode().value();
		String msg = ex.getReason() == null ? "请求失败" : ex.getReason();
		return ResponseEntity.ok(Result.fail(msg, code));
	}

	/**
	 * 处理未捕获异常。
	 *
	 * @param ex 异常
	 * @return 统一失败结果
	 */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<Result> handleOther(Exception ex) {
		ex.printStackTrace();
		String msg = ex.getMessage() == null ? "服务器内部错误" : ex.getMessage();
		return ResponseEntity.ok(Result.fail(msg, HttpStatus.INTERNAL_SERVER_ERROR.value()));
	}
}

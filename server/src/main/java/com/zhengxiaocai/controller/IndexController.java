package com.zhengxiaocai.controller;

import com.zhengxiaocai.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 根路径健康检查。
 */
@RestController
public class IndexController {

	/**
	 * 健康检查，返回项目名称。
	 *
	 * @return 统一结果
	 */
	@GetMapping("/")
	public Result root() {
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("name", "基于Spring AI 2.0的RAG校园智能问答助手");
		return Result.ok(data);
	}
}

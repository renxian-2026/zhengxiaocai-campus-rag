package com.zhengxiaocai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.dto.ConfigBatchDto;
import com.zhengxiaocai.entity.Admin;
import com.zhengxiaocai.entity.SysConfig;
import com.zhengxiaocai.entity.SysLog;
import com.zhengxiaocai.mapper.SysConfigMapper;
import com.zhengxiaocai.mapper.SysLogMapper;
import com.zhengxiaocai.security.AuthHelper;
import com.zhengxiaocai.service.LogService;
import com.zhengxiaocai.util.VoConverter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 操作日志与系统参数接口。
 */
@RestController
public class SystemController {

	private final AuthHelper authHelper;
	private final SysLogMapper sysLogMapper;
	private final SysConfigMapper sysConfigMapper;
	private final LogService logService;

	/**
	 * 构造系统控制器。
	 *
	 * @param authHelper 鉴权助手
	 * @param sysLogMapper 日志 Mapper
	 * @param sysConfigMapper 参数 Mapper
	 * @param logService 日志服务
	 */
	public SystemController(AuthHelper authHelper, SysLogMapper sysLogMapper, SysConfigMapper sysConfigMapper,
			LogService logService) {
		this.authHelper = authHelper;
		this.sysLogMapper = sysLogMapper;
		this.sysConfigMapper = sysConfigMapper;
		this.logService = logService;
	}

	/**
	 * 分页查询操作日志。
	 *
	 * @param page 页码
	 * @param size 每页条数
	 * @param keyword 关键字
	 * @param roleType 角色
	 * @param request 请求
	 * @return 分页结果
	 */
	@GetMapping("/api/v1/logs")
	public Result listLogs(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size,
			@RequestParam(defaultValue = "") String keyword,
			@RequestParam(value = "role_type", defaultValue = "") String roleType, HttpServletRequest request) {
		authHelper.requireAdmin(request);
		LambdaQueryWrapper<SysLog> q = new LambdaQueryWrapper<>();
		if (keyword != null && !keyword.isBlank()) {
			q.and(w -> w.like(SysLog::getContent, keyword).or().like(SysLog::getOperator, keyword).or().like(SysLog::getModule, keyword));
		}
		if (roleType != null && !roleType.isBlank()) {
			q.eq(SysLog::getRoleType, roleType);
		}
		q.orderByDesc(SysLog::getId);
		Page<SysLog> p = sysLogMapper.selectPage(new Page<>(page, size), q);
		List<Map<String, Object>> data = new ArrayList<>();
		for (SysLog r : p.getRecords()) {
			data.add(VoConverter.logToMap(r));
		}
		return Result.page(data, p.getTotal(), page, size);
	}

	/**
	 * 查询全部系统参数。
	 *
	 * @param request 请求
	 * @return 参数列表
	 */
	@GetMapping("/api/v1/config")
	public Result listConfig(HttpServletRequest request) {
		authHelper.requireAdmin(request);
		List<SysConfig> rows = sysConfigMapper.selectList(new LambdaQueryWrapper<SysConfig>().orderByAsc(SysConfig::getId));
		List<Map<String, Object>> data = new ArrayList<>();
		for (SysConfig r : rows) {
			data.add(VoConverter.configToMap(r));
		}
		return Result.ok(data);
	}

	/**
	 * 批量更新系统参数。
	 *
	 * @param body 参数列表
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/api/v1/config")
	public Result updateConfig(@RequestBody ConfigBatchDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		if (body.getItems() != null) {
			for (ConfigBatchDto.ConfigItemDto item : body.getItems()) {
				if (item.getConfigKey() == null) {
					continue;
				}
				SysConfig row = sysConfigMapper.selectOne(new LambdaQueryWrapper<SysConfig>()
						.eq(SysConfig::getConfigKey, item.getConfigKey()));
				if (row != null) {
					row.setConfigValue(item.getConfigValue());
					sysConfigMapper.updateById(row);
				}
			}
		}
		logService.writeLog(admin.getUsername(), "admin", "系统参数", "更新RAG参数配置", request);
		return Result.ok(null, "保存成功");
	}
}

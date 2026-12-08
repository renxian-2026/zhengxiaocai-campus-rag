package com.zhengxiaocai.service;

import com.zhengxiaocai.entity.SysLog;
import com.zhengxiaocai.mapper.SysLogMapper;
import com.zhengxiaocai.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

/**
 * 操作日志写入服务。
 */
@Service
public class LogService {

	private final SysLogMapper sysLogMapper;

	/**
	 * 构造日志服务。
	 *
	 * @param sysLogMapper 日志 Mapper
	 */
	public LogService(SysLogMapper sysLogMapper) {
		this.sysLogMapper = sysLogMapper;
	}

	/**
	 * 写入一条操作日志。
	 *
	 * @param operator 操作人
	 * @param roleType 角色
	 * @param module 模块
	 * @param content 描述
	 * @param request 请求，可为 null
	 */
	public void writeLog(String operator, String roleType, String module, String content, HttpServletRequest request) {
		SysLog log = new SysLog();
		log.setOperator(operator);
		log.setRoleType(roleType);
		log.setModule(module);
		log.setContent(content);
		log.setIp(IpUtil.getClientIp(request));
		sysLogMapper.insert(log);
	}
}

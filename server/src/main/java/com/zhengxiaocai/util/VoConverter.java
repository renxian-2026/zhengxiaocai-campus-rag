package com.zhengxiaocai.util;

import com.zhengxiaocai.entity.Admin;
import com.zhengxiaocai.entity.ChatMessage;
import com.zhengxiaocai.entity.ChatSession;
import com.zhengxiaocai.entity.DocChunk;
import com.zhengxiaocai.entity.Faq;
import com.zhengxiaocai.entity.KbCategory;
import com.zhengxiaocai.entity.KbDocument;
import com.zhengxiaocai.entity.Notice;
import com.zhengxiaocai.entity.SysConfig;
import com.zhengxiaocai.entity.SysLog;
import com.zhengxiaocai.entity.User;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 实体转前端驼峰字典，字段与 Python 版本保持一致。
 */
public final class VoConverter {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private VoConverter() {
	}

	/**
	 * 管理员对象转字典。
	 *
	 * @param admin 管理员
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> adminToMap(Admin admin) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", admin.getId());
		map.put("username", admin.getUsername());
		map.put("nickname", admin.getNickname());
		map.put("avatar", admin.getAvatar() == null ? "" : admin.getAvatar());
		map.put("phone", admin.getPhone() == null ? "" : admin.getPhone());
		map.put("email", admin.getEmail() == null ? "" : admin.getEmail());
		map.put("gender", admin.getGender() == null ? "男" : admin.getGender());
		map.put("createTime", DateUtil.formatDateTime(admin.getCreateTime()));
		map.put("updateTime", DateUtil.formatDateTime(admin.getUpdateTime()));
		return map;
	}

	/**
	 * 学生对象转字典。
	 *
	 * @param user 学生
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> userToMap(User user) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", user.getId());
		map.put("username", user.getUsername());
		map.put("realName", user.getRealName());
		map.put("avatar", user.getAvatar() == null ? "" : user.getAvatar());
		map.put("gender", user.getGender() == null ? "男" : user.getGender());
		map.put("college", user.getCollege() == null ? "" : user.getCollege());
		map.put("major", user.getMajor() == null ? "" : user.getMajor());
		map.put("className", user.getClassName() == null ? "" : user.getClassName());
		map.put("phone", user.getPhone() == null ? "" : user.getPhone());
		map.put("status", user.getStatus());
		map.put("createTime", DateUtil.formatDateTime(user.getCreateTime()));
		map.put("updateTime", DateUtil.formatDateTime(user.getUpdateTime()));
		return map;
	}

	/**
	 * 分类转字典。
	 *
	 * @param row 分类
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> categoryToMap(KbCategory row) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", row.getId());
		map.put("name", row.getName());
		map.put("remark", row.getRemark() == null ? "" : row.getRemark());
		map.put("sortNum", row.getSortNum());
		map.put("createTime", DateUtil.formatDateTime(row.getCreateTime()));
		return map;
	}

	/**
	 * 知识库文件转字典。
	 *
	 * @param row 文件
	 * @param categoryName 分类名称
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> documentToMap(KbDocument row, String categoryName) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", row.getId());
		map.put("categoryId", row.getCategoryId());
		map.put("categoryName", categoryName == null ? "" : categoryName);
		map.put("fileName", row.getFileName());
		map.put("fileType", row.getFileType());
		map.put("fileSize", row.getFileSize());
		map.put("filePath", row.getFilePath());
		map.put("vectorStatus", row.getVectorStatus());
		map.put("chunkCount", row.getChunkCount());
		map.put("adminId", row.getAdminId());
		map.put("createTime", DateUtil.formatDateTime(row.getCreateTime()));
		map.put("updateTime", DateUtil.formatDateTime(row.getUpdateTime()));
		return map;
	}

	/**
	 * 分片转字典。
	 *
	 * @param row 分片
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> chunkToMap(DocChunk row) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", row.getId());
		map.put("documentId", row.getDocumentId());
		map.put("chunkIndex", row.getChunkIndex());
		map.put("content", row.getContent());
		map.put("charCount", row.getCharCount());
		map.put("vectorId", row.getVectorId());
		map.put("createTime", DateUtil.formatDateTime(row.getCreateTime()));
		return map;
	}

	/**
	 * 会话转字典。
	 *
	 * @param row 会话
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> sessionToMap(ChatSession row) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", row.getId());
		map.put("userId", row.getUserId());
		map.put("title", row.getTitle());
		map.put("messageCount", row.getMessageCount());
		map.put("createTime", DateUtil.formatDateTime(row.getCreateTime()));
		map.put("updateTime", DateUtil.formatDateTime(row.getUpdateTime()));
		return map;
	}

	/**
	 * 消息转字典。
	 *
	 * @param row 消息
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> messageToMap(ChatMessage row) {
		List<Map<String, Object>> sources = new ArrayList<>();
		if (row.getSources() != null && !row.getSources().isBlank()) {
			try {
				sources = MAPPER.readValue(row.getSources(), new TypeReference<List<Map<String, Object>>>() {
				});
			} catch (Exception ignored) {
				sources = new ArrayList<>();
			}
		}
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", row.getId());
		map.put("sessionId", row.getSessionId());
		map.put("userId", row.getUserId());
		map.put("role", row.getRole());
		map.put("content", row.getContent() == null ? "" : row.getContent());
		map.put("sources", sources);
		map.put("durationMs", row.getDurationMs());
		map.put("tokenCount", row.getTokenCount());
		map.put("createTime", DateUtil.formatDateTime(row.getCreateTime()));
		return map;
	}

	/**
	 * FAQ 转字典。
	 *
	 * @param row FAQ
	 * @param categoryName 分类名称
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> faqToMap(Faq row, String categoryName) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", row.getId());
		map.put("question", row.getQuestion());
		map.put("answer", row.getAnswer() == null ? "" : row.getAnswer());
		map.put("categoryId", row.getCategoryId());
		map.put("categoryName", categoryName == null ? "" : categoryName);
		map.put("viewCount", row.getViewCount());
		map.put("sortNum", row.getSortNum());
		map.put("status", row.getStatus());
		map.put("createTime", DateUtil.formatDateTime(row.getCreateTime()));
		map.put("updateTime", DateUtil.formatDateTime(row.getUpdateTime()));
		return map;
	}

	/**
	 * 公告转字典。
	 *
	 * @param row 公告
	 * @param adminName 发布人昵称
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> noticeToMap(Notice row, String adminName) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", row.getId());
		map.put("title", row.getTitle());
		map.put("content", row.getContent() == null ? "" : row.getContent());
		map.put("adminId", row.getAdminId());
		map.put("adminName", adminName == null ? "" : adminName);
		map.put("isTop", row.getIsTop());
		map.put("viewCount", row.getViewCount());
		map.put("status", row.getStatus());
		map.put("createTime", DateUtil.formatDateTime(row.getCreateTime()));
		map.put("updateTime", DateUtil.formatDateTime(row.getUpdateTime()));
		return map;
	}

	/**
	 * 日志转字典。
	 *
	 * @param row 日志
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> logToMap(SysLog row) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", row.getId());
		map.put("operator", row.getOperator());
		map.put("roleType", row.getRoleType());
		map.put("module", row.getModule());
		map.put("content", row.getContent());
		map.put("ip", row.getIp());
		map.put("createTime", DateUtil.formatDateTime(row.getCreateTime()));
		return map;
	}

	/**
	 * 系统参数转字典。
	 *
	 * @param row 参数
	 * @return 驼峰字段 Map
	 */
	public static Map<String, Object> configToMap(SysConfig row) {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", row.getId());
		map.put("configKey", row.getConfigKey());
		map.put("configValue", row.getConfigValue());
		map.put("remark", row.getRemark() == null ? "" : row.getRemark());
		map.put("updateTime", DateUtil.formatDateTime(row.getUpdateTime()));
		return map;
	}
}

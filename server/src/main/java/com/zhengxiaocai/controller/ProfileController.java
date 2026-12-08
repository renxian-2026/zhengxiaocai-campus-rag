package com.zhengxiaocai.controller;

import com.zhengxiaocai.common.Result;
import com.zhengxiaocai.dto.AdminProfileDto;
import com.zhengxiaocai.dto.PasswordDto;
import com.zhengxiaocai.dto.UserProfileDto;
import com.zhengxiaocai.entity.Admin;
import com.zhengxiaocai.entity.User;
import com.zhengxiaocai.mapper.AdminMapper;
import com.zhengxiaocai.mapper.UserMapper;
import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.security.AuthHelper;
import com.zhengxiaocai.service.LogService;
import com.zhengxiaocai.util.FileUploadUtil;
import com.zhengxiaocai.util.VoConverter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 个人中心：头像上传、资料修改、密码修改。
 */
@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

	private final AuthHelper authHelper;
	private final AdminMapper adminMapper;
	private final UserMapper userMapper;
	private final LogService logService;
	private final FileUploadUtil fileUploadUtil;

	/**
	 * 构造个人中心控制器。
	 *
	 * @param authHelper 鉴权助手
	 * @param adminMapper 管理员 Mapper
	 * @param userMapper 学生 Mapper
	 * @param logService 日志服务
	 * @param fileUploadUtil 上传工具
	 */
	public ProfileController(AuthHelper authHelper, AdminMapper adminMapper, UserMapper userMapper,
			LogService logService, FileUploadUtil fileUploadUtil) {
		this.authHelper = authHelper;
		this.adminMapper = adminMapper;
		this.userMapper = userMapper;
		this.logService = logService;
		this.fileUploadUtil = fileUploadUtil;
	}

	/**
	 * 修改管理员个人资料。
	 *
	 * @param body 资料
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/admin")
	public Result updateAdminProfile(@RequestBody AdminProfileDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		if (body.getNickname() != null && !body.getNickname().isBlank()) {
			admin.setNickname(body.getNickname());
		}
		if (body.getPhone() != null) {
			admin.setPhone(body.getPhone());
		}
		if (body.getEmail() != null) {
			admin.setEmail(body.getEmail());
		}
		if ("男".equals(body.getGender()) || "女".equals(body.getGender())) {
			admin.setGender(body.getGender());
		}
		adminMapper.updateById(admin);
		logService.writeLog(admin.getUsername(), "admin", "个人中心", "修改个人资料", request);
		return Result.ok(VoConverter.adminToMap(adminMapper.selectById(admin.getId())), "资料已更新");
	}

	/**
	 * 修改管理员密码。
	 *
	 * @param body 密码
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/admin/password")
	public Result updateAdminPassword(@RequestBody PasswordDto body, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		if (admin.getPassword() == null || !admin.getPassword().equals(body.getOldPassword())) {
			throw new BizException("原密码不正确");
		}
		if (body.getNewPassword() == null || !body.getNewPassword().equals(body.getConfirmPassword())) {
			throw new BizException("两次输入的新密码不一致");
		}
		admin.setPassword(body.getNewPassword());
		adminMapper.updateById(admin);
		logService.writeLog(admin.getUsername(), "admin", "个人中心", "修改登录密码", request);
		return Result.ok(null, "密码已修改");
	}

	/**
	 * 上传管理员头像。
	 *
	 * @param file 文件
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping("/admin/avatar")
	public Result uploadAdminAvatar(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
		Admin admin = authHelper.requireAdmin(request);
		String path = fileUploadUtil.saveUpload(file, "avatar");
		admin.setAvatar(path);
		adminMapper.updateById(admin);
		logService.writeLog(admin.getUsername(), "admin", "个人中心", "上传头像", request);
		Admin fresh = adminMapper.selectById(admin.getId());
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("avatar", path);
		data.put("user", VoConverter.adminToMap(fresh));
		return Result.ok(data);
	}

	/**
	 * 修改学生个人资料。
	 *
	 * @param body 资料
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/user")
	public Result updateUserProfile(@RequestBody UserProfileDto body, HttpServletRequest request) {
		User user = authHelper.requireUser(request);
		if (body.getRealName() != null && !body.getRealName().isBlank()) {
			user.setRealName(body.getRealName());
		}
		if ("男".equals(body.getGender()) || "女".equals(body.getGender())) {
			user.setGender(body.getGender());
		}
		if (body.getCollege() != null) {
			user.setCollege(body.getCollege());
		}
		if (body.getMajor() != null) {
			user.setMajor(body.getMajor());
		}
		if (body.getClassName() != null) {
			user.setClassName(body.getClassName());
		}
		if (body.getPhone() != null) {
			user.setPhone(body.getPhone());
		}
		userMapper.updateById(user);
		logService.writeLog(user.getUsername(), "user", "个人中心", "修改个人资料", request);
		return Result.ok(VoConverter.userToMap(userMapper.selectById(user.getId())), "资料已更新");
	}

	/**
	 * 修改学生密码。
	 *
	 * @param body 密码
	 * @param request 请求
	 * @return 统一结果
	 */
	@PutMapping("/user/password")
	public Result updateUserPassword(@RequestBody PasswordDto body, HttpServletRequest request) {
		User user = authHelper.requireUser(request);
		if (user.getPassword() == null || !user.getPassword().equals(body.getOldPassword())) {
			throw new BizException("原密码不正确");
		}
		if (body.getNewPassword() == null || !body.getNewPassword().equals(body.getConfirmPassword())) {
			throw new BizException("两次输入的新密码不一致");
		}
		user.setPassword(body.getNewPassword());
		userMapper.updateById(user);
		logService.writeLog(user.getUsername(), "user", "个人中心", "修改登录密码", request);
		return Result.ok(null, "密码已修改");
	}

	/**
	 * 上传学生头像。
	 *
	 * @param file 文件
	 * @param request 请求
	 * @return 统一结果
	 */
	@PostMapping("/user/avatar")
	public Result uploadUserAvatar(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
		User user = authHelper.requireUser(request);
		String path = fileUploadUtil.saveUpload(file, "avatar");
		user.setAvatar(path);
		userMapper.updateById(user);
		logService.writeLog(user.getUsername(), "user", "个人中心", "上传头像", request);
		User fresh = userMapper.selectById(user.getId());
		Map<String, Object> data = new LinkedHashMap<>();
		data.put("avatar", path);
		data.put("user", VoConverter.userToMap(fresh));
		return Result.ok(data);
	}
}

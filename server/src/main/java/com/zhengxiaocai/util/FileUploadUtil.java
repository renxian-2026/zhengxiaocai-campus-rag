package com.zhengxiaocai.util;

import com.zhengxiaocai.config.AppProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 文件上传工具，统一保存到 配置的上传根目录。
 */
@Component
public class FileUploadUtil {

	/** 时间戳文件名格式 */
	private static final DateTimeFormatter NAME_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

	private final AppProperties appProperties;

	/**
	 * 构造上传工具。
	 *
	 * @param appProperties 应用配置
	 */
	public FileUploadUtil(AppProperties appProperties) {
		this.appProperties = appProperties;
	}

	/**
	 * 保存上传文件到指定子目录，返回 /uploads 相对路径。
	 *
	 * @param file 上传文件
	 * @param subDir 子目录名，如 avatar、kb、notice
	 * @return 相对访问路径
	 */
	public String saveUpload(MultipartFile file, String subDir) {
		String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
		int dot = original.lastIndexOf('.');
		String ext = dot >= 0 ? original.substring(dot).toLowerCase() : "";
		String name = LocalDateTime.now().format(NAME_TIME) + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8) + ext;
		Path folder = Paths.get(appProperties.getUploadRoot(), subDir);
		try {
			Files.createDirectories(folder);
			Path full = folder.resolve(name);
			file.transferTo(full.toFile());
			return "/uploads/" + subDir + "/" + name;
		} catch (IOException e) {
			throw new RuntimeException("文件保存失败：" + e.getMessage(), e);
		}
	}

	/**
	 * 把 /uploads/xxx 转成 ./uploads/xxx 绝对路径。
	 *
	 * @param relative 相对路径
	 * @return 绝对路径
	 */
	public Path absUploadPath(String relative) {
		String rel = relative == null ? "" : relative.replace("\\", "/");
		if (rel.startsWith("/uploads/")) {
			rel = rel.substring("/uploads/".length());
		} else if (rel.startsWith("uploads/")) {
			rel = rel.substring("uploads/".length());
		}
		return Paths.get(appProperties.getUploadRoot(), rel.replace("/", java.io.File.separator));
	}
}

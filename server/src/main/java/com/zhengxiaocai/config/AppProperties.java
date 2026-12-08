package com.zhengxiaocai.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 应用自定义配置，集中读取上传目录、JWT 与向量文件路径。
 */
@Component
public class AppProperties {

	/** 上传根目录 ./uploads */
	@Value("${app.upload-root}")
	private String uploadRoot;

	/** JWT 密钥 */
	@Value("${app.jwt-secret}")
	private String jwtSecret;

	/** JWT 过期小时数 */
	@Value("${app.jwt-expire-hours}")
	private int jwtExpireHours;

	/** SimpleVectorStore JSON 持久化文件 */
	@Value("${app.vector-file}")
	private String vectorFile;

	public String getUploadRoot() {
		return uploadRoot;
	}

	public String getJwtSecret() {
		return jwtSecret;
	}

	public int getJwtExpireHours() {
		return jwtExpireHours;
	}

	public String getVectorFile() {
		return vectorFile;
	}
}

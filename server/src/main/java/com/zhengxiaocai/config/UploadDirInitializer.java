package com.zhengxiaocai.config;

import com.zhengxiaocai.util.FileUploadUtil;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 启动时创建上传根目录及子目录。
 */
@Component
public class UploadDirInitializer implements ApplicationRunner {

	private final AppProperties appProperties;

	/**
	 * 构造初始化器。
	 *
	 * @param appProperties 应用配置
	 */
	public UploadDirInitializer(AppProperties appProperties) {
		this.appProperties = appProperties;
	}

	/**
	 * 确保 avatar、kb、notice、vector 目录存在。
	 *
	 * @param args 启动参数
	 * @throws Exception 创建目录失败
	 */
	@Override
	public void run(ApplicationArguments args) throws Exception {
		String root = appProperties.getUploadRoot();
		for (String sub : new String[] {"avatar", "kb", "notice", "vector"}) {
			Path path = Paths.get(root, sub);
			Files.createDirectories(path);
		}
	}
}

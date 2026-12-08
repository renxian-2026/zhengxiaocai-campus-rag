package com.zhengxiaocai.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Web 配置：跨域与上传静态资源映射。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

	private final AppProperties appProperties;

	/**
	 * 构造 Web 配置。
	 *
	 * @param appProperties 应用配置
	 */
	public WebMvcConfig(AppProperties appProperties) {
		this.appProperties = appProperties;
	}

	/**
	 * 允许前端跨域访问。
	 *
	 * @param registry 跨域注册表
	 */
	@Override
	public void addCorsMappings(CorsRegistry registry) {
		registry.addMapping("/**")
				.allowedOriginPatterns("*")
				.allowedMethods("*")
				.allowedHeaders("*")
				.allowCredentials(true);
	}

	/**
	 * 将 /uploads/** 映射到 ./uploads。
	 *
	 * @param registry 资源注册表
	 */
	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		Path root = Paths.get(appProperties.getUploadRoot()).toAbsolutePath().normalize();
		String location = root.toUri().toString();
		if (!location.endsWith("/")) {
			location = location + "/";
		}
		registry.addResourceHandler("/uploads/**").addResourceLocations(location);
	}
}

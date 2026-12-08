package com.zhengxiaocai;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 基于Spring AI 2.0的RAG校园智能问答助手启动类。
 */
@SpringBootApplication
@MapperScan("com.zhengxiaocai.mapper")
public class ServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(ServerApplication.class, args);
	}

}

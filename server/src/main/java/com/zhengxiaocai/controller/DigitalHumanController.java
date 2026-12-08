package com.zhengxiaocai.controller;

import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.security.AuthHelper;
import com.zhengxiaocai.service.CosyVoiceTtsService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 3D 数字人辅助接口。
 *
 * 2026-11-24 新增：高品质语音合成（CosyVoice 龙安亲音色）。
 * 前端语音引擎在「服务端合成」模式下，按句调用本接口换取 mp3 音频，
 * 并用音频能量驱动连续口型；合成失败时前端自动回退浏览器本地合成。
 */
@RestController
@RequestMapping("/api/v1/dh")
public class DigitalHumanController {

	private final CosyVoiceTtsService ttsService;
	private final AuthHelper authHelper;

	/**
	 * 构造数字人控制器。
	 *
	 * @param ttsService 语音合成服务
	 * @param authHelper 鉴权助手
	 */
	public DigitalHumanController(CosyVoiceTtsService ttsService, AuthHelper authHelper) {
		this.ttsService = ttsService;
		this.authHelper = authHelper;
	}

	/**
	 * 文本转语音（mp3）。
	 *
	 * @param body { text: 待合成文本 }
	 * @param request 请求（需登录）
	 * @return audio/mpeg 音频流
	 */
	@PostMapping("/tts")
	public ResponseEntity<byte[]> tts(@RequestBody Map<String, String> body, HttpServletRequest request) {
		authHelper.requirePayload(request);
		String text = body == null ? "" : body.getOrDefault("text", "");
		if (text == null || text.isBlank()) {
			throw new BizException("文本不能为空");
		}
		byte[] audio = ttsService.synthesize(text);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType("audio/mpeg"))
				.header("Cache-Control", "no-store")
				.body(audio);
	}
}

package com.zhengxiaocai.security;

import com.zhengxiaocai.common.BizException;
import com.zhengxiaocai.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 令牌签发与解析，管理员与学生共用，载荷用 role 区分身份。
 */
@Component
public class JwtUtil {

	private final AppProperties appProperties;

	/**
	 * 构造 JWT 工具。
	 *
	 * @param appProperties 应用配置
	 */
	public JwtUtil(AppProperties appProperties) {
		this.appProperties = appProperties;
	}

	/**
	 * 签发 JWT 令牌。
	 *
	 * @param userId 用户或管理员主键
	 * @param username 登录账号
	 * @param role 身份，admin 或 user
	 * @return JWT 字符串
	 */
	public String createToken(Integer userId, String username, String role) {
		Date expire = new Date(System.currentTimeMillis() + appProperties.getJwtExpireHours() * 3600L * 1000L);
		return Jwts.builder()
				.claim("id", userId)
				.claim("username", username)
				.claim("role", role)
				.expiration(expire)
				.signWith(secretKey())
				.compact();
	}

	/**
	 * 解析 JWT，失败时抛出 401。
	 *
	 * @param token 令牌
	 * @return 登录人
	 */
	public LoginUser parseToken(String token) {
		try {
			Claims claims = Jwts.parser()
					.verifyWith(secretKey())
					.build()
					.parseSignedClaims(token)
					.getPayload();
			Integer id = claims.get("id", Integer.class);
			if (id == null) {
				Number n = claims.get("id", Number.class);
				id = n == null ? null : n.intValue();
			}
			return new LoginUser(id, claims.get("username", String.class), claims.get("role", String.class));
		} catch (Exception e) {
			throw new BizException("登录已过期，请重新登录", 401);
		}
	}

	/**
	 * 生成 HMAC 密钥。
	 *
	 * @return 密钥
	 */
	private SecretKey secretKey() {
		byte[] bytes = appProperties.getJwtSecret().getBytes(StandardCharsets.UTF_8);
		if (bytes.length < 32) {
			byte[] padded = new byte[32];
			System.arraycopy(bytes, 0, padded, 0, bytes.length);
			bytes = padded;
		}
		return Keys.hmacShaKeyFor(bytes);
	}
}

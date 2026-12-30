package com.umc.backend.global.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** HS256 JWT 발급과 검증. 검증할 때 header의 alg는 읽지 않고 항상 HS256으로 확인한다. */
@Component
public class JwtService {

	private static final String ALGORITHM = "HmacSHA256";

	@Value("${app.jwt.access-ttl}")
	private Duration accessTtl;

	@Value("${app.jwt.refresh-ttl}")
	private Duration refreshTtl;

	@Value("${app.jwt.state-ttl}")
	private Duration stateTtl;

	private final SecretKeySpec key;

	private final JsonMapper json;

	public JwtService(@Value("${app.jwt.secret}") String secret, JsonMapper json) {
		byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
		if (bytes.length < 32) {
			throw new IllegalStateException("JWT_SECRET은 32바이트 이상이어야 합니다");
		}
		this.key = new SecretKeySpec(bytes, ALGORITHM);
		this.json = json;
	}

	public String issueAccessToken(Long userId) {
		return issue("access", userId.toString(), accessTtl);
	}

	public String issueRefreshToken(Long userId) {
		return issue("refresh", userId.toString(), refreshTtl);
	}

	public String issueStateToken(String provider, String subject) {
		return issue("state:" + provider, subject, stateTtl);
	}

	public Optional<Long> verifyAccessToken(String token) {
		return verify(token, "access").map(Long::valueOf);
	}

	public Optional<Long> verifyRefreshToken(String token) {
		return verify(token, "refresh").map(Long::valueOf);
	}

	public Optional<String> verifyStateToken(String token, String provider) {
		return verify(token, "state:" + provider);
	}

	private String issue(String type, String subject, Duration ttl) {
		Map<String, Object> claims = new LinkedHashMap<>();
		claims.put("typ", type);
		claims.put("sub", subject);
		claims.put("exp", Instant.now().plus(ttl).getEpochSecond());
		claims.put("jti", UUID.randomUUID().toString());
		String content = encode(Map.of("alg", "HS256", "typ", "JWT")) + "." + encode(claims);
		return content + "." + sign(content);
	}

	/** 서명, 종류, 만료가 모두 맞으면 subject를 돌려준다. */
	private Optional<String> verify(String token, String type) {
		if (token == null) {
			return Optional.empty();
		}
		String[] parts = token.split("\\.");
		if (parts.length != 3 || !MessageDigest.isEqual(
				sign(parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8),
				parts[2].getBytes(StandardCharsets.UTF_8))) {
			return Optional.empty();
		}
		Map<?, ?> claims = json.readValue(Base64.getUrlDecoder().decode(parts[1]), Map.class);
		if (!type.equals(claims.get("typ"))
				|| ((Number) claims.get("exp")).longValue() <= Instant.now().getEpochSecond()) {
			return Optional.empty();
		}
		return Optional.of((String) claims.get("sub"));
	}

	private String encode(Map<String, Object> value) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(json.writeValueAsBytes(value));
	}

	private String sign(String content) {
		try {
			Mac mac = Mac.getInstance(ALGORITHM);
			mac.init(key);
			return Base64.getUrlEncoder()
				.withoutPadding()
				.encodeToString(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException exception) {
			throw new IllegalStateException(exception);
		}
	}

}

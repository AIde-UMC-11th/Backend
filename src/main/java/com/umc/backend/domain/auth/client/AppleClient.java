package com.umc.backend.domain.auth.client;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.umc.backend.domain.user.entity.Provider;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@Component
public class AppleClient implements SocialClient {

	private final WebClient webClient;

	private final JsonMapper json;

	@Value("${app.apple.client-id}")
	private String clientId;

	@Value("${app.apple.team-id}")
	private String teamId;

	@Value("${app.apple.key-id}")
	private String keyId;

	@Value("${app.apple.private-key}")
	private String privateKey;

	@Value("${app.apple.redirect-uri}")
	private String redirectUri;

	@Value("${app.apple.issuer}")
	private String issuer;

	@Value("${app.apple.authorize-url}")
	private String authorizeUrl;

	@Value("${app.apple.token-url}")
	private String tokenUrl;

	@Value("${app.apple.client-secret-ttl}")
	private Duration clientSecretTtl;

	@Override
	public Provider provider() {
		return Provider.APPLE;
	}

	@Override
	public String authorizationUrl(String state) {
		requireConfigured(clientId, teamId, keyId, privateKey, redirectUri);
		return fillAuthorizeUrl(authorizeUrl, redirectUri, state);
	}

	@Override
	public SocialProfile fetchProfile(String code) {
		Token token = required(webClient.post()
			.uri(tokenUrl)
			.body(BodyInserters.fromFormData("grant_type", "authorization_code")
				.with("client_id", clientId)
				.with("client_secret", clientSecret())
				.with("redirect_uri", redirectUri)
				.with("code", code))
			.retrieve()
			.bodyToMono(Token.class)
			.block());
		Claims claims = idTokenClaims(required(token.idToken()));
		return new SocialProfile(Provider.APPLE, required(claims.sub()), claims.email(), null);
	}

	/**
	 * ID token은 Apple token 주소에서 TLS로 직접 받은 것이므로 서명 검증 대신 TLS 서버 인증에
	 * 의존한다(OIDC Core 3.1.3.7). 다른 경로로 받은 token에는 이 메서드를 쓰면 안 된다.
	 */
	private Claims idTokenClaims(String idToken) {
		String[] parts = idToken.split("\\.");
		if (parts.length == 3) {
			Claims claims = json.readValue(Base64.getUrlDecoder().decode(parts[1]), Claims.class);
			if (issuer.equals(claims.iss()) && clientId.equals(claims.aud()) && claims.exp() != null
					&& claims.exp() > Instant.now().getEpochSecond()) {
				return claims;
			}
		}
		throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Apple ID token이 올바르지 않습니다");
	}

	/** Apple의 client_secret은 고정 문자열이 아니라 .p8 키로 서명한 ES256 JWT다. */
	private String clientSecret() {
		Instant now = Instant.now();
		String content = encode(Map.of("alg", "ES256", "kid", keyId)) + "."
				+ encode(Map.of("iss", teamId, "iat", now.getEpochSecond(), "exp",
						now.plus(clientSecretTtl).getEpochSecond(), "aud", issuer, "sub", clientId));
		try {
			Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
			signature.initSign(signingKey());
			signature.update(content.getBytes(StandardCharsets.UTF_8));
			return content + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature.sign());
		}
		catch (GeneralSecurityException exception) {
			throw new IllegalStateException("APPLE_PRIVATE_KEY를 읽을 수 없습니다", exception);
		}
	}

	private PrivateKey signingKey() throws GeneralSecurityException {
		String base64 = privateKey.replaceAll("-----[^-]+-----|\\\\n|\\s", "");
		return KeyFactory.getInstance("EC")
			.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
	}

	private String encode(Map<String, Object> value) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(json.writeValueAsBytes(value));
	}

	private record Token(@JsonProperty("id_token") String idToken) {
	}

	private record Claims(String iss, String aud, String sub, String email, Long exp) {
	}

}

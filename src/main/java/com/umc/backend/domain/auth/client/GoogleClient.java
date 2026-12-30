package com.umc.backend.domain.auth.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.umc.backend.domain.user.entity.Provider;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

@RequiredArgsConstructor
@Component
public class GoogleClient implements SocialClient {

	private final WebClient webClient;

	@Value("${app.google.client-id}")
	private String clientId;

	@Value("${app.google.client-secret}")
	private String clientSecret;

	@Value("${app.google.redirect-uri}")
	private String redirectUri;

	@Value("${app.google.authorize-url}")
	private String authorizeUrl;

	@Value("${app.google.token-url}")
	private String tokenUrl;

	@Value("${app.google.user-info-url}")
	private String userInfoUrl;

	@Override
	public Provider provider() {
		return Provider.GOOGLE;
	}

	@Override
	public String authorizationUrl(String state) {
		requireConfigured(clientId, clientSecret, redirectUri);
		return fillAuthorizeUrl(authorizeUrl, redirectUri, state);
	}

	@Override
	public SocialProfile fetchProfile(String code) {
		Token token = required(webClient.post()
			.uri(tokenUrl)
			.body(BodyInserters.fromFormData("grant_type", "authorization_code")
				.with("client_id", clientId)
				.with("client_secret", clientSecret)
				.with("redirect_uri", redirectUri)
				.with("code", code))
			.retrieve()
			.bodyToMono(Token.class)
			.block());
		String accessToken = required(token.accessToken());
		UserInfo user = required(webClient.get()
			.uri(userInfoUrl)
			.headers(headers -> headers.setBearerAuth(accessToken))
			.retrieve()
			.bodyToMono(UserInfo.class)
			.block());
		return new SocialProfile(Provider.GOOGLE, required(user.sub()), user.email(), user.name());
	}

	private record Token(@JsonProperty("access_token") String accessToken) {
	}

	private record UserInfo(String sub, String email, String name) {
	}

}

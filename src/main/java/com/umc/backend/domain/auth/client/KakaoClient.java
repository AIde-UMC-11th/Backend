package com.umc.backend.domain.auth.client;

import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.umc.backend.domain.user.entity.Provider;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

@RequiredArgsConstructor
@Component
public class KakaoClient implements SocialClient {

	private final WebClient webClient;

	@Value("${app.kakao.client-id}")
	private String clientId;

	@Value("${app.kakao.client-secret}")
	private String clientSecret;

	@Value("${app.kakao.redirect-uri}")
	private String redirectUri;

	@Value("${app.kakao.authorize-url}")
	private String authorizeUrl;

	@Value("${app.kakao.token-url}")
	private String tokenUrl;

	@Value("${app.kakao.user-info-url}")
	private String userInfoUrl;

	@Override
	public Provider provider() {
		return Provider.KAKAO;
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
		Optional<UserInfo.Account> account = Optional.ofNullable(user.account());
		String email = account.map(UserInfo.Account::email).orElse(null);
		// 실명은 카카오 검수가 필요해서, 없으면 닉네임을 쓴다.
		String name = account.map(UserInfo.Account::name)
			.or(() -> account.map(UserInfo.Account::profile).map(UserInfo.Profile::nickname))
			.orElse(null);
		return new SocialProfile(Provider.KAKAO, String.valueOf(required(user.id())), email, name);
	}

	private record Token(@JsonProperty("access_token") String accessToken) {
	}

	private record UserInfo(Long id, @JsonProperty("kakao_account") Account account) {

		private record Account(String email, String name, Profile profile) {
		}

		private record Profile(String nickname) {
		}

	}

}

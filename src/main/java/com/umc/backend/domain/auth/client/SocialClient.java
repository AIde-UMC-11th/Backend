package com.umc.backend.domain.auth.client;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import com.umc.backend.domain.user.entity.Provider;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public interface SocialClient {

	Provider provider();

	/** 사용자를 보낼 소셜 로그인 화면 주소. */
	String authorizationUrl(String state);

	/** 콜백으로 받은 code를 token으로 바꾸고 사용자 정보를 가져온다. */
	SocialProfile fetchProfile(String code);

	/** yaml의 로그인 주소에서 {redirect_uri}, {state}를 채운다. */
	default String fillAuthorizeUrl(String template, String redirectUri, String state) {
		return template.replace("{redirect_uri}", URLEncoder.encode(redirectUri, StandardCharsets.UTF_8))
			.replace("{state}", state);
	}

	/** 키가 설정되지 않은 소셜은 503. */
	default void requireConfigured(String... values) {
		for (String value : values) {
			if (value == null || value.isBlank()) {
				throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "소셜 로그인 설정이 없습니다");
			}
		}
	}

	/** 소셜 응답에 꼭 있어야 하는 값. 없으면 401. */
	default <T> T required(T value) {
		if (value == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "소셜 로그인 응답이 올바르지 않습니다");
		}
		return value;
	}

}

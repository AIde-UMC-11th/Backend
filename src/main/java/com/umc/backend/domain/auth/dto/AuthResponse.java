package com.umc.backend.domain.auth.dto;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AuthResponse {

	public record AuthorizationUrl(String url, String state) {
	}

	public record Tokens(String accessToken, String refreshToken) {
	}

}

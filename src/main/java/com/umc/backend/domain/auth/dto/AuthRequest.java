package com.umc.backend.domain.auth.dto;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AuthRequest {

	/** name, email은 null 가능. Apple 첫 로그인 때 front가 채워 보낸다. */
	public record Login(String code, String state, String name, String email) {
	}

	public record Refresh(String refreshToken) {
	}

}

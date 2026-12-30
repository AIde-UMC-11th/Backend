package com.umc.backend.domain.auth.client;

import com.umc.backend.domain.user.entity.Provider;

public record SocialProfile(Provider provider, String socialId, String email, String name) {

	/** 소셜이 주지 않은 값만 front가 보낸 값으로 채운다. */
	public SocialProfile fillMissing(String fallbackName, String fallbackEmail) {
		return new SocialProfile(provider, socialId, email != null ? email : blankToNull(fallbackEmail),
				name != null ? name : blankToNull(fallbackName));
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value;
	}

}

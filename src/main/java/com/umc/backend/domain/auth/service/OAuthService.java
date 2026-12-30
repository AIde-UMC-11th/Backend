package com.umc.backend.domain.auth.service;

import java.util.List;

import com.umc.backend.domain.auth.client.SocialClient;
import com.umc.backend.domain.auth.client.SocialProfile;
import com.umc.backend.domain.auth.dto.AuthRequest;
import com.umc.backend.domain.auth.dto.AuthResponse;
import com.umc.backend.global.security.JwtService;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@Service
public class OAuthService {

	private final List<SocialClient> clients;

	private final AuthService authService;

	private final JwtService jwtService;

	/** state는 요청한 사용자에게 묶인다. 남의 code로 내 계정에 연동시키는 공격을 막는다. */
	public AuthResponse.AuthorizationUrl authorizationUrl(String providerName, Long userId) {
		SocialClient client = client(providerName);
		String state = jwtService.issueStateToken(client.provider().name(), stateSubject(userId));
		return new AuthResponse.AuthorizationUrl(client.authorizationUrl(state), state);
	}

	public AuthResponse.Tokens login(String providerName, AuthRequest.Login request, Long userId) {
		SocialClient client = client(providerName);
		if (request.code() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "code가 없습니다");
		}
		boolean validState = jwtService.verifyStateToken(request.state(), client.provider().name())
			.filter(stateSubject(userId)::equals)
			.isPresent();
		if (!validState) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "state가 올바르지 않습니다");
		}
		SocialProfile profile = client.fetchProfile(request.code())
			.fillMissing(request.name(), request.email());
		return userId == null ? authService.loginOrSignUp(profile) : authService.link(userId, profile);
	}

	private SocialClient client(String providerName) {
		return clients.stream()
			.filter(client -> client.provider().name().equalsIgnoreCase(providerName))
			.findFirst()
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
	}

	private static String stateSubject(Long userId) {
		return userId == null ? "anonymous" : userId.toString();
	}

}

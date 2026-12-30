package com.umc.backend.domain.auth.controller;

import com.umc.backend.domain.auth.dto.AuthRequest;
import com.umc.backend.domain.auth.dto.AuthResponse;
import com.umc.backend.domain.auth.service.AuthService;
import com.umc.backend.domain.auth.service.OAuthService;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final OAuthService oauthService;

	private final AuthService authService;

	@GetMapping("/{provider}/url")
	public AuthResponse.AuthorizationUrl authorizationUrl(@PathVariable String provider,
			@AuthenticationPrincipal Long userId) {
		return oauthService.authorizationUrl(provider, userId);
	}

	/** front가 콜백에서 받은 값을 보낸다. access token이 없으면 로그인/가입, 있으면 연동. */
	@PostMapping("/{provider}")
	public AuthResponse.Tokens login(@PathVariable String provider, @RequestBody AuthRequest.Login request,
			@AuthenticationPrincipal Long userId) {
		return oauthService.login(provider, request, userId);
	}

	@PostMapping("/refresh")
	public AuthResponse.Tokens refresh(@RequestBody AuthRequest.Refresh request) {
		return authService.refresh(request.refreshToken());
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void logout(@AuthenticationPrincipal Long userId) {
		authService.logout(userId);
	}

}

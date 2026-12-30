package com.umc.backend.domain.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

import com.umc.backend.domain.auth.client.SocialProfile;
import com.umc.backend.domain.auth.dto.AuthResponse;
import com.umc.backend.domain.user.entity.SocialAccount;
import com.umc.backend.domain.user.entity.User;
import com.umc.backend.domain.user.repository.SocialAccountRepository;
import com.umc.backend.domain.user.repository.UserRepository;
import com.umc.backend.global.security.JwtService;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 가입, 로그인, 연동, token 발급. */
@RequiredArgsConstructor
@Service
public class AuthService {

	private final UserRepository users;
	private final SocialAccountRepository socialAccounts;
	private final JwtService jwtService;

	/** token 없이 들어온 소셜 로그인. 처음 보는 소셜 ID면 email이 같아도 새 계정을 만든다. */
	@Transactional
	public AuthResponse.Tokens loginOrSignUp(SocialProfile profile) {
		User user = find(profile).map(SocialAccount::getUser).orElseGet(() -> signUp(profile));
		return issueTokens(user);
	}

	/** 로그인한 상태의 소셜 로그인. 다른 계정에 등록된 소셜이면 현재 계정으로 가져온다. */
	@Transactional
	public AuthResponse.Tokens link(Long userId, SocialProfile profile) {
		User me = findUser(userId);
		Optional<SocialAccount> found = find(profile);
		if (found.isPresent() && found.get().getUser().getId().equals(userId)) {
			return issueTokens(me);
		}
		if (socialAccounts.existsByUserIdAndProvider(userId, profile.provider())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 같은 소셜의 다른 계정이 연동되어 있습니다");
		}
		if (found.isPresent()) {
			takeOver(found.get(), me);
		}
		else {
			socialAccounts.save(new SocialAccount(me, profile.provider(), profile.socialId()));
		}
		return issueTokens(me);
	}

	@Transactional
	public AuthResponse.Tokens refresh(String refreshToken) {
		Long userId = jwtService.verifyRefreshToken(refreshToken).orElseThrow(AuthService::unauthorized);
		User user = findUser(userId);
		if (!hash(refreshToken).equals(user.getRefreshTokenHash())) {
			throw unauthorized();
		}
		return issueTokens(user);
	}

	@Transactional
	public void logout(Long userId) {
		findUser(userId).changeRefreshTokenHash(null);
	}

	private void takeOver(SocialAccount account, User me) {
		Long previousId = account.getUser().getId();
		account.moveTo(me);
		socialAccounts.flush();
		// 로그인 수단이 하나도 남지 않은 계정은 삭제한다.
		if (!socialAccounts.existsByUserId(previousId)) {
			users.deleteById(previousId);
		}
	}

	private Optional<SocialAccount> find(SocialProfile profile) {
		return socialAccounts.findByProviderAndSocialId(profile.provider(), profile.socialId());
	}

	private User signUp(SocialProfile profile) {
		User user = users.save(new User(profile.email(), profile.name()));
		socialAccounts.save(new SocialAccount(user, profile.provider(), profile.socialId()));
		return user;
	}

	private User findUser(Long userId) {
		return users.findById(userId).orElseThrow(AuthService::unauthorized);
	}

	/** 사용자당 refresh token은 하나다. 새로 발급하면 이전 것은 못 쓴다. */
	private AuthResponse.Tokens issueTokens(User user) {
		String access = jwtService.issueAccessToken(user.getId());
		String refresh = jwtService.issueRefreshToken(user.getId());
		user.changeRefreshTokenHash(hash(refresh));
		return new AuthResponse.Tokens(access, refresh);
	}

	private static String hash(String token) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static ResponseStatusException unauthorized() {
		return new ResponseStatusException(HttpStatus.UNAUTHORIZED);
	}

}

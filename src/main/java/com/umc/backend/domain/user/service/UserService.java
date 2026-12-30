package com.umc.backend.domain.user.service;

import java.util.List;

import com.umc.backend.domain.user.dto.UserResponse;
import com.umc.backend.domain.user.entity.Provider;
import com.umc.backend.domain.user.entity.SocialAccount;
import com.umc.backend.domain.user.entity.User;
import com.umc.backend.domain.user.repository.SocialAccountRepository;
import com.umc.backend.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@RequiredArgsConstructor
@Service
public class UserService {

	private final UserRepository users;

	private final SocialAccountRepository socialAccounts;

	@Transactional(readOnly = true)
	public UserResponse getUser(Long userId) {
		User user = users.findById(userId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
		List<Provider> providers = socialAccounts.findAllByUserId(userId)
			.stream()
			.map(SocialAccount::getProvider)
			.toList();
		return new UserResponse(user.getId(), user.getEmail(), user.getName(), providers);
	}

}

package com.umc.backend.domain.user.repository;

import com.umc.backend.domain.user.entity.Provider;
import com.umc.backend.domain.user.entity.SocialAccount;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {

	Optional<SocialAccount> findByProviderAndSocialId(Provider provider, String socialId);

	List<SocialAccount> findAllByUserId(Long userId);

	boolean existsByUserId(Long userId);

	boolean existsByUserIdAndProvider(Long userId, Provider provider);

}

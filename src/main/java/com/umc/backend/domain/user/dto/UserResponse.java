package com.umc.backend.domain.user.dto;

import java.util.List;

import com.umc.backend.domain.user.entity.Provider;

public record UserResponse(Long userId, String email, String name, List<Provider> providers) {
}

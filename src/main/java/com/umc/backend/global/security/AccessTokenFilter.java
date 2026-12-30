package com.umc.backend.global.security;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import com.umc.backend.domain.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

@RequiredArgsConstructor
public class AccessTokenFilter extends OncePerRequestFilter {

	private static final String PREFIX = "Bearer ";

	private final JwtService jwt;

	private final UserRepository users;

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		// 만료된 access token을 함께 보내도 갱신은 되어야 한다.
		return request.getRequestURI().endsWith("/api/auth/refresh");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (header != null && header.startsWith(PREFIX)) {
			Optional<Long> userId = jwt.verifyAccessToken(header.substring(PREFIX.length()))
				.filter(users::existsById);
			if (userId.isEmpty()) {
				response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
				return;
			}
			SecurityContext context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(
					UsernamePasswordAuthenticationToken.authenticated(userId.get(), null, List.of()));
			SecurityContextHolder.setContext(context);
		}
		chain.doFilter(request, response);
	}

}

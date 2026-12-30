package com.umc.backend.global.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.reactive.function.client.WebClientException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {

	/** 예외에 적은 메시지를 응답 body로 내려준다. */
	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<ErrorResponse> rejected(ResponseStatusException exception) {
		return ResponseEntity.status(exception.getStatusCode()).body(new ErrorResponse(exception.getReason()));
	}

	/** 소셜 제공자가 요청을 거절하면 401, 제공자 장애나 통신 실패면 502. */
	@ExceptionHandler(WebClientException.class)
	public ResponseEntity<Void> providerFailed(WebClientException exception) {
		boolean rejected = exception instanceof WebClientResponseException response
				&& response.getStatusCode().is4xxClientError();
		return ResponseEntity.status(rejected ? HttpStatus.UNAUTHORIZED : HttpStatus.BAD_GATEWAY).build();
	}

}

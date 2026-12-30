package com.umc.backend.global.config;

import java.time.Duration;

import io.netty.channel.ChannelOption;
import reactor.netty.http.client.HttpClient;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

	@Bean
	public WebClient socialWebClient(WebClient.Builder builder,
			@Value("${app.http.connect-timeout}") Duration connectTimeout,
			@Value("${app.http.read-timeout}") Duration readTimeout) {
		HttpClient client = HttpClient.create()
			.option(ChannelOption.CONNECT_TIMEOUT_MILLIS, Math.toIntExact(connectTimeout.toMillis()))
			.responseTimeout(readTimeout);
		return builder.clientConnector(new ReactorClientHttpConnector(client)).build();
	}

}

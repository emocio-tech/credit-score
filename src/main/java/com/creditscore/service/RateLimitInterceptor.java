package com.creditscore.service;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class RateLimitInterceptor implements ClientHttpRequestInterceptor {

    private final TokenUsageService tokenUsageService;

    public RateLimitInterceptor(TokenUsageService tokenUsageService) {
        this.tokenUsageService = tokenUsageService;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        ClientHttpResponse response = execution.execute(request, body);
        var headers = response.getHeaders();
        tokenUsageService.updateRateLimit(new TokenUsageService.RateLimitSnapshot(
                parseLong(headers.getFirst("x-ratelimit-limit-tokens")),
                parseLong(headers.getFirst("x-ratelimit-remaining-tokens")),
                headers.getFirst("x-ratelimit-reset-tokens"),
                parseLong(headers.getFirst("x-ratelimit-limit-requests")),
                parseLong(headers.getFirst("x-ratelimit-remaining-requests")),
                headers.getFirst("x-ratelimit-reset-requests")
        ));
        return response;
    }

    private Long parseLong(String value) {
        if (value == null) return null;
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

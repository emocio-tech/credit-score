package com.creditscore.configurations;

import com.creditscore.service.RateLimitInterceptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LlmConfiguration {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }

    @Bean
    public RestClientCustomizer rateLimitCustomizer(RateLimitInterceptor interceptor) {
        return builder -> builder.requestInterceptors(list -> list.add(interceptor));
    }
}

package com.creditscore.service;

import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class TokenUsageService {

    private final AtomicLong totalCalls = new AtomicLong();
    private final AtomicLong totalPromptTokens = new AtomicLong();
    private final AtomicLong totalCompletionTokens = new AtomicLong();
    private final ConcurrentHashMap<String, long[]> byConversation = new ConcurrentHashMap<>();
    private volatile RateLimitSnapshot lastRateLimit;

    public void record(String conversationId, Usage usage) {
        long prompt = usage != null && usage.getPromptTokens() != null ? usage.getPromptTokens() : 0;
        long completion = usage != null && usage.getCompletionTokens() != null ? usage.getCompletionTokens() : 0;

        totalCalls.incrementAndGet();
        totalPromptTokens.addAndGet(prompt);
        totalCompletionTokens.addAndGet(completion);

        byConversation.merge(conversationId, new long[]{1, prompt, completion},
                (existing, incoming) -> new long[]{
                        existing[0] + incoming[0],
                        existing[1] + incoming[1],
                        existing[2] + incoming[2]
                });
    }

    public void updateRateLimit(RateLimitSnapshot snapshot) {
        lastRateLimit = snapshot;
    }

    public Map<String, Object> getStats() {
        long promptTotal = totalPromptTokens.get();
        long completionTotal = totalCompletionTokens.get();

        Map<String, Object> conversations = new HashMap<>();
        byConversation.forEach((id, arr) -> conversations.put(id, Map.of(
                "calls", arr[0],
                "promptTokens", arr[1],
                "completionTokens", arr[2],
                "totalTokens", arr[1] + arr[2]
        )));

        return Map.of(
                "totalCalls", totalCalls.get(),
                "totalPromptTokens", promptTotal,
                "totalCompletionTokens", completionTotal,
                "totalTokens", promptTotal + completionTotal,
                "lastRateLimit", lastRateLimit != null ? lastRateLimit : Map.of(),
                "conversations", conversations
        );
    }

    public record RateLimitSnapshot(
            Long tokensLimit,
            Long tokensRemaining,
            String tokensReset,
            Long requestsLimit,
            Long requestsRemaining,
            String requestsReset
    ) {}
}

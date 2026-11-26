package com.creditscore.controller.doc;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.Map;

@Tag(name = "Stats", description = "LLM token usage and provider rate-limit monitoring")
public interface TokenStatsControllerDoc {

    @Operation(
            summary = "Get token usage and rate-limit stats",
            description = """
                    Returns cumulative token usage since the application started, broken down globally \
                    and per conversation, plus the rate-limit headers received from the last LLM call.
                    Use `lastRateLimit.tokensLimit` vs `totalTokens` to evaluate whether your provider's \
                    token-per-minute cap is sufficient.
                    All counters reset on application restart (in-memory only).
                    """,
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Stats retrieved successfully",
                            content = @Content(
                                    mediaType = "application/json",
                                    schema = @Schema(example = """
                                            {
                                              "totalCalls": 5,
                                              "totalPromptTokens": 3200,
                                              "totalCompletionTokens": 850,
                                              "totalTokens": 4050,
                                              "lastRateLimit": {
                                                "tokensLimit": 10000,
                                                "tokensRemaining": 5950,
                                                "tokensReset": "PT4.2S",
                                                "requestsLimit": 500,
                                                "requestsRemaining": 495,
                                                "requestsReset": "PT0.1S"
                                              },
                                              "conversations": {
                                                "uuid-1": {
                                                  "calls": 3,
                                                  "promptTokens": 2100,
                                                  "completionTokens": 600,
                                                  "totalTokens": 2700
                                                }
                                              }
                                            }
                                            """)
                            )
                    )
            }
    )
    Map<String, Object> getTokenStats();
}

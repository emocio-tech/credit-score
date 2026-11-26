package com.creditscore.controller;

import com.creditscore.controller.doc.TokenStatsControllerDoc;
import com.creditscore.service.TokenUsageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/stats")
public class TokenStatsController implements TokenStatsControllerDoc {

    private final TokenUsageService tokenUsageService;

    public TokenStatsController(TokenUsageService tokenUsageService) {
        this.tokenUsageService = tokenUsageService;
    }

    @GetMapping("/tokens")
    public Map<String, Object> getTokenStats() {
        return tokenUsageService.getStats();
    }
}

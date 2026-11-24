package com.creditscore.service;

import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class CreditScoreService {

    private final Map<String, Integer> scoreList = Map.of("John", 33);

    public Integer getCreditScore(String name) {
        return scoreList.getOrDefault(name, 0);
    }


}

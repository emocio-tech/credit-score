package com.creditscore.service.tools;

import com.creditscore.service.CreditScoreService;
import com.creditscore.service.HelloService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

@Service
public class ToolsService {

    private final HelloService helloService;
    private final CreditScoreService creditScoreService;

    public ToolsService(HelloService helloService, CreditScoreService creditScoreService) {
        this.helloService = helloService;
        this.creditScoreService = creditScoreService;
    }

    @Tool(description = "Says hello to a person by name")
    public String sayHello(String name) {
        return this.helloService.sayHello(name);
    }

    @Tool(description = "Gets the credit score for a given person")
    public Integer getScore(String name) {
        return this.creditScoreService.getCreditScore(name);
    }
}

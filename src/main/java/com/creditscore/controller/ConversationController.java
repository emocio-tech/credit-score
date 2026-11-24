package com.creditscore.controller;

import com.creditscore.service.tools.ToolsService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ConversationController {

    private final ChatClient chatClient;
    private final ToolsService toolsService;

    public ConversationController(ChatClient chatClient, ToolsService toolsService) {
        this.chatClient = chatClient;
        this.toolsService = toolsService;
    }

    @PostMapping("/conversations")
    public String chat(@RequestBody String message) {
        return chatClient.prompt()
                .user(message)
                .tools(toolsService)
                .call()
                .content();
    }
}

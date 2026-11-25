package com.creditscore.controller;

import com.creditscore.service.tools.ToolsService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ConversationController {

    private final String systemPrompt;
    private final ChatClient chatClient;
    private final ToolsService toolsService;
    private final ChatMemory chatMemory = MessageWindowChatMemory.builder()
            .chatMemoryRepository(new InMemoryChatMemoryRepository())
            .build();

    public ConversationController(ChatClient chatClient, ToolsService toolsService) throws IOException {
        this.chatClient = chatClient;
        this.toolsService = toolsService;
        this.systemPrompt = new ClassPathResource("prompt/system-prompt.md")
                .getContentAsString(StandardCharsets.UTF_8);
    }

    @PostMapping(value = "/conversations")
    public Map<String, String> chat(@RequestBody String message,
                                    @RequestParam String conversationId) {
        String chatResponse = chatClient.prompt()
                .system(systemPrompt)
                .advisors(a -> a
                        .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .user(message)
                .tools(toolsService)
                .call()
                .content();
        return Map.of("content", chatResponse);
    }
}

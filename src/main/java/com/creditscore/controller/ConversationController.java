package com.creditscore.controller;

import com.creditscore.controller.doc.ConversationControllerDoc;
import com.creditscore.service.tools.ToolsService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ConversationController implements ConversationControllerDoc {

    private static final String START_CONVERSATION_PROMPT= """
            Présente-toi en suivant strictement la formule d'ouverture définie dans le prompt système.
            Ajoute ensuite 1 à 2 phrases engageantes pour inviter le client à parler de son projet de crédit,
            puis pose une question ouverte pour démarrer la conversation.
            """;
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

    // Initiate a new conversation — backend sends Marie's opening greeting, no user message needed.
    @PostMapping(value = "/conversations/start")
    public Map<String, String> start() {
        String conversationId = UUID.randomUUID().toString();
        String greeting = chatClient.prompt()
                .system(systemPrompt)
                .advisors(a -> a
                        .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .user(START_CONVERSATION_PROMPT)
                .call()
                .content();
        return Map.of("conversationId", conversationId, "content", greeting);
    }

    @PostMapping(value = "/conversations/{conversationId}/messages")
    public Map<String, String> chat(@PathVariable String conversationId,
                                    @RequestBody String message) {
        String chatResponse = chatClient.prompt()
                .system(systemPrompt)
                .advisors(a -> a
                        .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .user(message)
                .tools(toolsService)
                .call()
                .content();
        return Map.of("conversationId", conversationId, "content", chatResponse);
    }
}

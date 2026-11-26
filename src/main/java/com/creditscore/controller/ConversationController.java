package com.creditscore.controller;

import com.creditscore.controller.doc.ConversationControllerDoc;
import com.creditscore.service.DossierService;
import com.creditscore.service.EtatChatService;
import com.creditscore.service.SaisieDirecteService;
import com.creditscore.service.TokenUsageService;
import com.creditscore.service.tools.CreditTools;
import com.creditscore.service.tools.ToolsService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ConversationController implements ConversationControllerDoc {

    private static final String ACCUEIL =
            "Bonjour, je suis Marie, votre assistante virtuelle. "
                    + "Je vais vous aider à préparer votre demande de crédit. Quel projet souhaitez-vous financer ?";


    private static final String START_CONVERSATION_PROMPT = """
            Présente-toi en suivant strictement la formule d'ouverture définie dans le prompt système.
            Ajoute ensuite 1 à 2 phrases engageantes pour inviter le client à parler de son projet de crédit,
            puis pose une question ouverte pour démarrer la conversation.
            """;
    private final String systemPrompt;
    private final ChatClient chatClient;
    private final ToolsService toolsService;

    private final EtatChatService etatChatService;
    private final DossierService dossierService;
    private final SaisieDirecteService saisieDirecteService;
    private final CreditTools creditTools;
    private final TokenUsageService tokenUsageService;
    private final ChatMemory chatMemory = MessageWindowChatMemory.builder()
            .chatMemoryRepository(new InMemoryChatMemoryRepository())
            .build();

    public ConversationController(ChatClient chatClient, CreditTools creditTools, ToolsService toolsService, EtatChatService etatChatService, DossierService dossierService, SaisieDirecteService saisieDirecteService, TokenUsageService tokenUsageService) throws IOException {
        this.chatClient = chatClient;
        this.creditTools = creditTools;
        this.etatChatService = etatChatService;
        this.dossierService = dossierService;
        this.toolsService = toolsService;
        this.saisieDirecteService = saisieDirecteService;
        this.tokenUsageService = tokenUsageService;
        this.systemPrompt = new ClassPathResource("prompt/system-prompt.md")
                .getContentAsString(StandardCharsets.UTF_8);
    }


    // Initialise une conversation : crée le dossier et renvoie l'accueil fixe (pas d'appel LLM, rien en mémoire)
    @PostMapping("/conversations/start")
    public EtatChat start() {
        String conversationId = UUID.randomUUID().toString();
        dossierService.creer(conversationId);
        ChatResponse response = chatClient.prompt()
                .system(systemPrompt)
                .advisors(a -> a
                        .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .user(START_CONVERSATION_PROMPT)
                .call()
                .chatResponse();
        recordUsage(conversationId, response);
        return etatChatService.construire(conversationId, response.getResult().getOutput().getText(), etatChatService.instantane(conversationId));       // après le LLM
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public EtatChat chat(@PathVariable String conversationId,
                         @RequestBody String message) {
        Map<String, Object> avant = etatChatService.instantane(conversationId);   // avant le LLM

        // 1. Réponse simple (« neuf », « seul », « 400 000 »…) : enregistrée par le code, sans LLM
        if (saisieDirecteService.traiter(conversationId, message)) {
            return etatChatService.construire(conversationId, "", avant);
        }

        ChatResponse response = chatClient.prompt()
                .system(systemPrompt)
                .user(message)
                .advisors(a -> a.advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .tools(creditTools, toolsService)
                .toolContext(Map.of("conversationId", conversationId))
                .call()
                .chatResponse();
        recordUsage(conversationId, response);
        return etatChatService.construire(conversationId, response.getResult().getOutput().getText(), avant);       // après le LLM
    }

    private void recordUsage(String conversationId, ChatResponse response) {
        tokenUsageService.record(conversationId, response.getMetadata().getUsage());
    }
}

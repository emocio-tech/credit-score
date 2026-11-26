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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

@RestController
@RequestMapping("/api")
public class ConversationController implements ConversationControllerDoc {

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

    public ConversationController(ChatClient chatClient, CreditTools creditTools, ToolsService toolsService,
                                  EtatChatService etatChatService, DossierService dossierService,
                                  SaisieDirecteService saisieDirecteService, TokenUsageService tokenUsageService)
            throws IOException {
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

    /** Initialise une conversation : crée le dossier et fait générer l'accueil par le LLM (sans outils). */
    @PostMapping("/conversations/start")
    public EtatChat start() {
        String conversationId = UUID.randomUUID().toString();
        dossierService.creer(conversationId);
        ChatResponse response = chatClient.prompt()
                .system(systemPrompt)
                .advisors(memoire(conversationId))
                .user(START_CONVERSATION_PROMPT)
                .call()
                .chatResponse();
        recordUsage(conversationId, response);
        return etatChatService.construire(conversationId, texte(response), etatChatService.instantane(conversationId));
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public EtatChat chat(@PathVariable String conversationId, @RequestBody String message) {
        Map<String, Object> avant = etatChatService.instantane(conversationId); // avant le LLM

        // 1. Réponse simple (« neuf », « seul », « 400 000 »…) : enregistrée par le code, sans LLM
        if (saisieDirecteService.traiter(conversationId, message)) {
            return etatChatService.construire(conversationId, "", avant);
        }

        // 2. Sinon, le LLM formule et propose des valeurs via les outils
        ChatResponse response = chatClient.prompt()
                .system(systemPrompt)
                .user(message)
                .advisors(memoire(conversationId))
                .tools(creditTools, toolsService)
                .toolContext(Map.of(ToolsService.CLE_CONVERSATION_ID, conversationId))
                .call()
                .chatResponse();
        recordUsage(conversationId, response);
        return etatChatService.construire(conversationId, texte(response), avant); // après le LLM
    }

    /** Rattache l'appel à la mémoire de la conversation. */
    private Consumer<ChatClient.AdvisorSpec> memoire(String conversationId) {
        return a -> a
                .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .param(ChatMemory.CONVERSATION_ID, conversationId);
    }

    private static String texte(ChatResponse response) {
        return response.getResult().getOutput().getText();
    }

    private void recordUsage(String conversationId, ChatResponse response) {
        tokenUsageService.record(conversationId, response.getMetadata().getUsage());
    }
}

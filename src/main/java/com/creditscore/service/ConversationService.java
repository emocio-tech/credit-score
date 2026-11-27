package com.creditscore.service;

import com.creditscore.controller.EtatChat;
import com.creditscore.service.tools.CreditTools;
import com.creditscore.service.tools.PersistenceTools;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClient.ChatClientRequestSpec;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Orchestration d'une conversation : chaque message est traité par le LLM avec ses outils,
 * puis enregistrement du dossier complet en base (outil {@code mettre_a_jour_dossier} imposé au LLM).
 * Le contrôleur ne fait que relayer les requêtes HTTP.
 */
@Service
public class ConversationService {

    private static final Logger LOG = LogManager.getLogger(ConversationService.class);

    private static final String START_CONVERSATION_PROMPT = """
            Présente-toi en suivant strictement la formule d'ouverture définie dans le prompt système.
            Ajoute ensuite 1 à 2 phrases engageantes pour inviter le client à parler de son projet de crédit,
            puis pose une question ouverte pour démarrer la conversation.
            """;

    private static final String OUTIL_ENREGISTRER_DOSSIER = "mettre_a_jour_dossier";

    private static final String ENREGISTRER_DOSSIER_PROMPT = """
            Le dossier est complet. Enregistre-le en base en appelant l'outil mettre_a_jour_dossier, en recopiant
            les valeurs de l'état du dossier : type_credit = immobilier (crédit immobilier) ou consommation
            (crédit auto, avec sous_type_conso = auto_moto) ; prix_bien et apport (immobilier) ou montant_souhaite
            = prix du véhicule (auto) ; nb_emprunteurs, revenus_nets_mensuels, credits_en_cours_mensuels,
            duree_mois. N'invente aucune valeur.
            """;

    private static final String RAPPEL_ENREGISTRER = """
            RAPPEL IMPORTANT : le client vient de répondre à la PROCHAINE QUESTION et tu n'as enregistré aucune valeur.
            Appelle MAINTENANT l'outil indiqué dans la consigne avec la valeur donnée par le client dans son message
            (« Pas d'apport » = apport 0, « Aucun crédit » = creditsEnCoursMensuels 0, un nombre seul = le montant
            demandé en euros). N'écris aucune réponse avant d'avoir appelé l'outil.
            """;

    private final String systemPrompt;
    private final ChatClient chatClient;
    private final CreditTools creditTools;
    private final PersistenceTools persistanceTools;
    private final EtatChatService etatChatService;
    private final DossierService dossierService;
    private final TokenUsageService tokenUsageService;
    private final ChatMemory chatMemory = MessageWindowChatMemory.builder()
            .chatMemoryRepository(new InMemoryChatMemoryRepository())
            .build();
    /** Conversations dont le dossier complet a déjà été enregistré en base (évite des appels LLM inutiles). */
    private final Set<String> dossiersEnregistres = ConcurrentHashMap.newKeySet();

    public ConversationService(ChatClient chatClient, CreditTools creditTools, PersistenceTools persistanceTools,
                               EtatChatService etatChatService, DossierService dossierService,
                               TokenUsageService tokenUsageService)
            throws IOException {
        this.chatClient = chatClient;
        this.creditTools = creditTools;
        this.persistanceTools = persistanceTools;
        this.etatChatService = etatChatService;
        this.dossierService = dossierService;
        this.tokenUsageService = tokenUsageService;
        this.systemPrompt = new ClassPathResource("prompt/system-prompt.md")
                .getContentAsString(StandardCharsets.UTF_8);
    }

    /** Crée le dossier et fait générer l'accueil par le LLM (sans outils). */
    public EtatChat demarrer() {
        String conversationId = UUID.randomUUID().toString();
        dossierService.creer(conversationId);
        ChatResponse response = appeler(conversationId, chatClient.prompt()
                .system(systemPrompt)
                .advisors(memoire(conversationId))
                .user(START_CONVERSATION_PROMPT));
        return etatChatService.construire(conversationId, texte(response), etatChatService.instantane(conversationId));
    }

    /**
     * Traite un message : toujours via le LLM. Si le LLM répond sans rien enregistrer alors que le message répond à
     * la question en cours, il est relancé une fois avec un rappel explicite (c'est toujours lui qui enregistre).
     * Enregistre ensuite le dossier s'il est complet.
     */
    public EtatChat repondre(String conversationId, String message) {
        Map<String, Object> avant = etatChatService.instantane(conversationId); // avant le LLM

        String texteLlm = texte(demanderAuLlm(conversationId, message, null));
        if (relanceNecessaire(conversationId, message, avant)) {
            LOG.warn("Le LLM n'a rien enregistré pour la conversation {} : relance", conversationId);
            texteLlm = texte(demanderAuLlm(conversationId, message, RAPPEL_ENREGISTRER));
        }

        EtatChat etat = etatChatService.construire(conversationId, texteLlm, avant); // après le LLM
        enregistrerSiComplet(conversationId, etat);
        return etat;
    }

    // ---------- Appels au LLM ----------

    /**
     * Le LLM formule la réponse et propose des valeurs via les outils (vérifiées par rapport au message).
     * Avec un {@code rappel} (relance), l'appel n'utilise pas la mémoire : le message de l'utilisateur n'y est
     * pas ajouté une seconde fois.
     */
    private ChatResponse demanderAuLlm(String conversationId, String message, String rappel) {
        String consigne = "\n\nPROCHAINE QUESTION (état actuel du dossier : " + dossierService.resume(conversationId)
                + ") : " + dossierService.consigne(dossierService.prochainChamp(conversationId))
                + (rappel == null ? "" : "\n\n" + rappel);
        ChatClientRequestSpec requete = chatClient.prompt()
                .system(systemPrompt + consigne)
                .user(message);
        if (rappel == null) {
            requete = requete.advisors(memoire(conversationId));
        }
        return appeler(conversationId, requete
                .tools(creditTools, persistanceTools)
                .toolContext(Map.of(
                        PersistenceTools.CLE_CONVERSATION_ID, conversationId,
                        CreditTools.CLE_MESSAGE_UTILISATEUR, message)));
    }

    /** Le message répond à la question en cours (pas de « ? ») mais le LLM n'a enregistré ni valeur ni refus. */
    private boolean relanceNecessaire(String conversationId, String message, Map<String, Object> avant) {
        return dossierService.prochainChamp(conversationId) != null
                && message != null && !message.isBlank() && !message.contains("?")
                && avant.equals(dossierService.valeurs(conversationId))
                && !dossierService.aUnRefus(conversationId);
    }

    /**
     * Dossier complet : appel LLM dédié où {@code mettre_a_jour_dossier} est le seul outil disponible, avec une
     * consigne explicite (une seule fois par conversation). Le paramètre {@code tool_choice} n'est pas utilisé : le
     * proxy LiteLLM / Bedrock Nova le refuse (HTTP 400). L'exécution interne de Spring AI est désactivée et c'est
     * {@link #executerOutils} qui exécute l'appel demandé par le LLM. Cet appel n'utilise pas la mémoire : un message
     * assistant avec appel d'outil sans réponse d'outil invaliderait les requêtes suivantes.
     */
    private void enregistrerSiComplet(String conversationId, EtatChat etat) {
        if (!etat.termine() || !dossiersEnregistres.add(conversationId)) {
            return;
        }
        try {
            ChatResponse response = appeler(conversationId, chatClient.prompt()
                    .system("État actuel du dossier : " + dossierService.resume(conversationId))
                    .user(ENREGISTRER_DOSSIER_PROMPT)
                    .options(OpenAiChatOptions.builder().internalToolExecutionEnabled(false).build())
                    .tools(persistanceTools));
            executerOutils(conversationId, response);
        } catch (RuntimeException e) {
            dossiersEnregistres.remove(conversationId);   // nouvel essai au prochain message
            LOG.error("Enregistrement du dossier {} en base impossible", conversationId, e);
        }
    }

    /** Exécute les appels d'outils demandés par le LLM (l'exécution interne de Spring AI étant désactivée). */
    private void executerOutils(String conversationId, ChatResponse response) {
        if (!response.hasToolCalls()) {
            throw new IllegalStateException("le LLM n'a pas appelé l'outil " + OUTIL_ENREGISTRER_DOSSIER
                    + " (texte renvoyé : '" + texte(response) + "')");
        }
        LOG.info("Appels d'outils demandés par le LLM : {}", response.getResult().getOutput().getToolCalls());
        ToolContext contexte = new ToolContext(Map.of(PersistenceTools.CLE_CONVERSATION_ID, conversationId));
        ToolCallback[] outils = ToolCallbacks.from(persistanceTools);
        for (ToolCall appel : response.getResult().getOutput().getToolCalls()) {
            for (ToolCallback outil : outils) {
                if (outil.getToolDefinition().name().equals(appel.name())) {
                    outil.call(appel.arguments(), contexte);
                }
            }
        }
    }

    // ---------- Outils communs ----------

    /** Exécute la requête et comptabilise les tokens consommés. */
    private ChatResponse appeler(String conversationId, ChatClientRequestSpec requete) {
        ChatResponse response = requete.call().chatResponse();
        tokenUsageService.record(conversationId, response.getMetadata().getUsage());
        return response;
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
}

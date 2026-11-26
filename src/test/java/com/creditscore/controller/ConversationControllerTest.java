package com.creditscore.controller;

import com.creditscore.chat.TypeCredit;
import com.creditscore.chat.calcul.CalculsCredit;
import com.creditscore.service.DossierPersistenceService;
import com.creditscore.service.DossierService;
import com.creditscore.service.EtatChatService;
import com.creditscore.service.SaisieDirecteService;
import com.creditscore.service.TokenUsageService;
import com.creditscore.service.tools.CreditTools;
import com.creditscore.service.tools.ToolsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClient.CallResponseSpec;
import org.springframework.ai.chat.client.ChatClient.ChatClientRequestSpec;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Test unitaire du contrôleur : ChatClient simulé (la chaîne fluide renvoie le même spec), services réels. */
class ConversationControllerTest {

    private ChatClient chatClient;
    private ChatClientRequestSpec spec;
    private CallResponseSpec callSpec;
    private DossierService dossiers;
    private ToolsService toolsService;
    private ConversationController controller;

    @BeforeEach
    void setUp() throws IOException {
        chatClient = mock(ChatClient.class);
        callSpec = mock(CallResponseSpec.class);
        // Toute méthode du spec qui renvoie un spec renvoie le spec lui-même ; call() renvoie callSpec.
        spec = mock(ChatClientRequestSpec.class, invocation -> {
            Class<?> type = invocation.getMethod().getReturnType();
            if (type == CallResponseSpec.class) return callSpec;
            if (type.isInstance(invocation.getMock())) return invocation.getMock();
            return null;
        });
        when(chatClient.prompt()).thenReturn(spec);

        dossiers = new DossierService();
        CalculsCredit calculs = new CalculsCredit();
        // Le contrôleur passe par CreditTools ; ToolsService appartient au pipeline JPA, qui n'est
        // pas encore branché ici — son service de persistance est donc simulé.
        toolsService = new ToolsService(dossiers, mock(DossierPersistenceService.class));
        controller = new ConversationController(chatClient, new CreditTools(dossiers, calculs), toolsService,
                new EtatChatService(dossiers, calculs), dossiers, new SaisieDirecteService(dossiers),
                mock(TokenUsageService.class));
    }

    private ChatResponse mockChatResponse(String text) {
        ChatResponse response = mock(ChatResponse.class);
        Generation generation = mock(Generation.class);
        AssistantMessage message = mock(AssistantMessage.class);
        when(response.getResult()).thenReturn(generation);
        when(generation.getOutput()).thenReturn(message);
        when(message.getText()).thenReturn(text);
        when(response.getMetadata()).thenReturn(mock(ChatResponseMetadata.class));
        return response;
    }

    private void whenLlmReturns(String text) {
        when(callSpec.chatResponse()).thenReturn(mockChatResponse(text));
    }

    @Test
    void start_creeLeDossierEtRenvoieLAccueilDuLlm() {
        whenLlmReturns("Bonjour, je suis Marie. Quel projet souhaitez-vous financer ?");

        EtatChat etat = controller.start();

        assertThat(etat.conversationId()).isNotBlank();
        assertThat(dossiers.existe(etat.conversationId())).isTrue();
        assertThat(etat.content()).isEqualTo("Bonjour, je suis Marie. Quel projet souhaitez-vous financer ?");
        assertThat(etat.champsAjoutes()).isEmpty();
        assertThat(etat.suggestions()).containsExactly("Crédit immobilier", "Crédit auto");
        assertThat(etat.completude()).isZero();
        assertThat(etat.termine()).isFalse();
    }

    @Test
    void start_unIdentifiantParConversation() {
        whenLlmReturns("Bonjour ?");

        assertThat(controller.start().conversationId()).isNotEqualTo(controller.start().conversationId());
    }

    @Test
    void chat_reponseSimpleTraiteeSansAppelAuLlm() {
        String id = "conv-1";
        dossiers.creer(id);

        EtatChat etat = controller.chat(id, "Crédit immobilier");

        verify(chatClient, never()).prompt();
        assertThat(etat.content()).isEqualTo("Noté : crédit immobilier. Quel est le prix du bien ?");
        assertThat(etat.champsAjoutes()).containsExactly("type_credit");
        assertThat(dossiers.trouver(id).orElseThrow().getTypeCredit()).isEqualTo(TypeCredit.IMMOBILIER);
    }

    @Test
    void chat_valeurRefuseeParLeCodeSansAppelAuLlm() {
        String id = "conv-1";
        dossiers.creer(id);
        dossiers.choisirType(id, TypeCredit.IMMOBILIER);

        EtatChat etat = controller.chat(id, "-5000");

        verify(chatClient, never()).prompt();
        assertThat(etat.content()).startsWith("Je n'ai pas pu enregistrer cette information : le montant ne peut pas être négatif");
    }

    @Test
    void chat_questionLibreEnvoyeeAuLlm() {
        String id = "conv-1";
        dossiers.creer(id);
        whenLlmReturns("Le taux dépend de votre profil.");

        EtatChat etat = controller.chat(id, "Quel sera le taux ?");

        verify(spec).user("Quel sera le taux ?");
        assertThat(etat.content()).isEqualTo("Le taux dépend de votre profil. "
                + "S'agit-il d'un crédit immobilier ou d'un crédit auto ?");
        assertThat(etat.champsAjoutes()).isEmpty();
    }

    @Test
    void chat_transmetLeConversationIdAuxToolsViaLeToolContext() {
        String id = "conv-42";
        dossiers.creer(id);
        whenLlmReturns("Réponse ?");

        controller.chat(id, "Bonjour");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(spec).toolContext(captor.capture());
        assertThat(captor.getValue()).containsEntry("conversationId", id);
    }

    @Test
    void chat_enregistrementParUnToolPendantLAppelLlm() {
        String id = "conv-1";
        dossiers.creer(id);
        // Simule le LLM qui appelle l'outil pendant call().chatResponse()
        when(callSpec.chatResponse()).thenAnswer(inv -> {
            dossiers.choisirType(id, TypeCredit.AUTO);
            return mockChatResponse("Noté !");   // texte ignoré : le message vient du code
        });

        EtatChat etat = controller.chat(id, "Je voudrais financer une voiture, pouvez-vous m'aider");

        assertThat(etat.champsAjoutes()).containsExactly("type_credit");
        assertThat(etat.content()).isEqualTo("Noté : crédit auto. Quel est le prix du véhicule ?");
    }

    @Test
    void chat_llmSystemPromptEstEnvoye() {
        String id = "conv-1";
        dossiers.creer(id);
        whenLlmReturns("Oui ?");

        controller.chat(id, "Bonjour");

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(spec).system(prompt.capture());
        assertThat(prompt.getValue()).isNotBlank();
    }
}

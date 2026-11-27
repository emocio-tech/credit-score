package com.creditscore.controller;

import com.creditscore.chat.TypeCredit;
import com.creditscore.chat.calcul.CalculsCredit;
import com.creditscore.controller.doc.ConversationControllerDoc.MessageRequest;
import com.creditscore.service.ConversationService;
import com.creditscore.service.DossierPersistenceService;
import com.creditscore.service.DossierService;
import com.creditscore.service.EtatChatService;
import com.creditscore.service.TokenUsageService;
import com.creditscore.service.tools.CreditTools;
import com.creditscore.service.tools.PersistenceTools;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClient.CallResponseSpec;
import org.springframework.ai.chat.client.ChatClient.ChatClientRequestSpec;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Test unitaire du contrôleur : ChatClient simulé (la chaîne fluide renvoie le même spec), services réels. */
class ConversationControllerTest {

    private ChatClient chatClient;
    private ChatClientRequestSpec spec;
    private CallResponseSpec callSpec;
    private DossierService dossiers;
    private PersistenceTools persistanceTools;
    private DossierPersistenceService persistence;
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
        persistence = mock(DossierPersistenceService.class);
        persistanceTools = new PersistenceTools(persistence);
        controller = new ConversationController(new ConversationService(chatClient,
                new CreditTools(dossiers, calculs), persistanceTools, new EtatChatService(dossiers, calculs), dossiers,
                mock(TokenUsageService.class)));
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
        ChatResponse response = mockChatResponse(text);   // créé avant le stubbing (pas de stubbing imbriqué)
        when(callSpec.chatResponse()).thenReturn(response);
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
    void chat_reponseSimplePasseToujoursParLeLlm() {
        String id = "conv-1";
        dossiers.creer(id);
        // Le LLM appelle l'outil pendant l'appel : aucune saisie directe par le code
        when(callSpec.chatResponse()).thenAnswer(inv -> {
            dossiers.choisirType(id, TypeCredit.IMMOBILIER);
            return mockChatResponse("Noté !");
        });

        EtatChat etat = controller.chat(id, new MessageRequest("Crédit immobilier"));

        verify(chatClient).prompt();
        assertThat(etat.content()).isEqualTo("Noté : crédit immobilier. Quel est le prix du bien ?");
        assertThat(etat.champsAjoutes()).containsExactly("type_credit");
        assertThat(dossiers.trouver(id).orElseThrow().getTypeCredit()).isEqualTo(TypeCredit.IMMOBILIER);
    }

    @Test
    void chat_leLlmNEnregistreRien_ilEstRelanceEtEnregistreLuiMeme() {
        String id = "conv-1";
        dossiers.creer(id);
        dossiers.choisirType(id, TypeCredit.IMMOBILIER);
        dossiers.renseignerImmobilier(id, 60_000.0, null, null, null);   // prochaine question : l'apport
        AtomicInteger appels = new AtomicInteger();
        when(callSpec.chatResponse()).thenAnswer(inv -> {
            if (appels.incrementAndGet() == 2) {
                dossiers.renseignerImmobilier(id, null, 0.0, null, null);   // à la relance, le LLM appelle l'outil
            }
            return mockChatResponse("Désolé, je ne comprends pas.");
        });

        EtatChat etat = controller.chat(id, new MessageRequest("Pas d'apport"));

        org.mockito.Mockito.verify(chatClient, org.mockito.Mockito.times(2)).prompt();
        ArgumentCaptor<String> systemes = ArgumentCaptor.forClass(String.class);
        verify(spec, org.mockito.Mockito.times(2)).system(systemes.capture());
        assertThat(systemes.getAllValues().get(0)).doesNotContain("RAPPEL IMPORTANT");
        assertThat(systemes.getAllValues().get(1)).contains("RAPPEL IMPORTANT");
        assertThat(etat.champsAjoutes()).containsExactly("apport");
        assertThat(etat.content()).startsWith("Noté : pas d'apport.");
    }

    @Test
    void chat_relanceUneSeuleFoisMemeSiLeLlmEchoueEncore() {
        String id = "conv-1";
        dossiers.creer(id);
        dossiers.choisirType(id, TypeCredit.IMMOBILIER);
        dossiers.renseignerImmobilier(id, 60_000.0, null, null, null);
        whenLlmReturns("Désolé, je ne comprends pas.");

        EtatChat etat = controller.chat(id, new MessageRequest("Pas d'apport"));

        org.mockito.Mockito.verify(chatClient, org.mockito.Mockito.times(2)).prompt();
        assertThat(dossiers.trouver(id).orElseThrow().getApport()).isNull();   // le code n'enregistre rien lui-même
        assertThat(etat.champsAjoutes()).isEmpty();
    }

    @Test
    void chat_pasDeRelanceSiLeLlmAEnregistre() {
        String id = "conv-1";
        dossiers.creer(id);
        when(callSpec.chatResponse()).thenAnswer(inv -> {
            dossiers.choisirType(id, TypeCredit.AUTO);
            return mockChatResponse("Noté !");
        });

        controller.chat(id, new MessageRequest("Une voiture"));

        org.mockito.Mockito.verify(chatClient, org.mockito.Mockito.times(1)).prompt();
    }

    @Test
    void chat_dossierCompletForceLOutilEtEnregistreEnBaseUneSeuleFois() {
        String id = "conv-1";
        dossiers.creer(id);
        dossiers.renseignerImmobilier(id, 300_000.0, 0.0, false, 240);
        dossiers.renseignerEmprunteurs(id, 1, 3_000.0, null);   // il ne manque que les crédits en cours

        // Appel 1 : le LLM enregistre « aucun crédit » via l'outil du chat.
        // Appel 2 (dossier complet) : le LLM, forcé d'appeler l'outil, renvoie un appel de mettre_a_jour_dossier.
        // Appel 3 (« merci ») : simple réponse, le dossier est déjà enregistré.
        List<ToolCall> appels = List.of(new ToolCall("1", "function", "mettre_a_jour_dossier",
                "{\"type_credit\":\"immobilier\",\"prix_bien\":300000,\"apport\":0,\"duree_mois\":240}"));
        ChatResponse enregistrement = mockChatResponse("");
        when(enregistrement.hasToolCalls()).thenReturn(true);
        when(enregistrement.getResult().getOutput().getToolCalls()).thenReturn(appels);
        ChatResponse simple = mockChatResponse("De rien.");
        AtomicInteger numero = new AtomicInteger();
        when(callSpec.chatResponse()).thenAnswer(inv -> switch (numero.incrementAndGet()) {
            case 1 -> {
                dossiers.renseignerEmprunteurs(id, null, null, 0.0);
                yield simple;
            }
            case 2 -> enregistrement;
            default -> simple;
        });

        EtatChat etat = controller.chat(id, new MessageRequest("Aucun crédit"));
        controller.chat(id, new MessageRequest("merci"));   // dossier déjà enregistré : pas de second appel

        assertThat(etat.termine()).isTrue();
        assertThat(etat.content()).startsWith("Noté : aucun crédit en cours.");
        ArgumentCaptor<com.creditscore.model.Dossier> dossier = ArgumentCaptor.forClass(com.creditscore.model.Dossier.class);
        verify(persistence, org.mockito.Mockito.times(1)).creerOuMettreAJour(dossier.capture());
        assertThat(dossier.getValue().getTypeCredit()).isEqualTo(com.creditscore.model.TypeCredit.IMMOBILIER);
        assertThat(dossier.getValue().getPrixBien()).isEqualByComparingTo("300000");
        assertThat(dossier.getValue().getDureeMois()).isEqualTo(240);
    }

    @Test
    void toolsService_rappelerLOutilMetAJourLeMemeDossier() {
        org.springframework.ai.chat.model.ToolContext contexte =
                new org.springframework.ai.chat.model.ToolContext(Map.of(PersistenceTools.CLE_CONVERSATION_ID, "conv-1"));
        when(persistence.creerOuMettreAJour(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new com.creditscore.model.Dossier().avecId(7L));

        persistanceTools.mettreAJourDossier("immobilier", null, null, null, null, null, null, null, null, contexte);
        persistanceTools.mettreAJourDossier("immobilier", null, null, null, null, null, null, null, null, contexte);

        ArgumentCaptor<com.creditscore.model.Dossier> dossier = ArgumentCaptor.forClass(com.creditscore.model.Dossier.class);
        verify(persistence, org.mockito.Mockito.times(2)).creerOuMettreAJour(dossier.capture());
        assertThat(dossier.getAllValues().get(0).getId()).isNull();   // 1er appel : création
        assertThat(dossier.getAllValues().get(1).getId()).isEqualTo(7L);   // 2e appel : mise à jour du même dossier
    }

    @Test
    void chat_valeurRefuseeParLesOutilsAffichee() {
        String id = "conv-1";
        dossiers.creer(id);
        dossiers.choisirType(id, TypeCredit.IMMOBILIER);
        // Le LLM propose une valeur que le code refuse (mémorisée par noterRefus)
        when(callSpec.chatResponse()).thenAnswer(inv -> {
            dossiers.noterRefus(id, "le montant ne peut pas être négatif");
            return mockChatResponse("Très bien.");
        });

        EtatChat etat = controller.chat(id, new MessageRequest("-5000"));

        assertThat(etat.content()).startsWith("Je n'ai pas pu enregistrer cette information : le montant ne peut pas être négatif");
    }

    @Test
    void chat_questionLibreEnvoyeeAuLlm() {
        String id = "conv-1";
        dossiers.creer(id);
        whenLlmReturns("Le taux dépend de votre profil.");

        EtatChat etat = controller.chat(id, new MessageRequest("Quel sera le taux ?"));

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

        controller.chat(id, new MessageRequest("Bonjour ?"));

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

        EtatChat etat = controller.chat(id, new MessageRequest("Je voudrais financer une voiture, pouvez-vous m'aider"));

        assertThat(etat.champsAjoutes()).containsExactly("type_credit");
        assertThat(etat.content()).isEqualTo("Noté : crédit auto. Quel est le prix du véhicule ?");
    }

    @Test
    void chat_llmSystemPromptEstEnvoye() {
        String id = "conv-1";
        dossiers.creer(id);
        whenLlmReturns("Oui ?");

        controller.chat(id, new MessageRequest("Bonjour ?"));

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(spec).system(prompt.capture());
        assertThat(prompt.getValue()).isNotBlank();
    }
}

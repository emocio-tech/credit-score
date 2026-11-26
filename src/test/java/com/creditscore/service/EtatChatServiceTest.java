package com.creditscore.service;

import com.creditscore.chat.TypeCredit;
import com.creditscore.chat.calcul.CalculsCredit;
import com.creditscore.controller.EtatChat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EtatChatServiceTest {

    private static final String ID = "conv-1";
    private static final String QUESTION_TYPE = "S'agit-il d'un crédit immobilier ou d'un crédit auto ?";
    private static final String QUESTION_PRIX = "Quel est le prix du bien ?";

    private DossierService dossiers;
    private EtatChatService service;

    @BeforeEach
    void setUp() {
        dossiers = new DossierService();
        dossiers.creer(ID);
        service = new EtatChatService(dossiers, new CalculsCredit());
    }

    @Nested
    class Instantane {

        @Test
        void copieLesValeursDuDossier() {
            dossiers.choisirType(ID, TypeCredit.IMMOBILIER);

            Map<String, Object> avant = service.instantane(ID);
            dossiers.renseignerImmobilier(ID, 300_000.0, null, null, null);

            assertThat(avant).containsEntry("type_credit", "immobilier").containsEntry("prix_bien", null);
        }

        @Test
        void effaceLeRefusDuTourPrecedent() {
            dossiers.noterRefus(ID, "ancien refus");
            service.instantane(ID);
            assertThat(dossiers.retirerRefus(ID)).isNull();
        }
    }

    @Nested
    class MessageEcritParLeCode {

        @Test
        void confirmeLeTypeEtPoseLaQuestionSuivante() {
            Map<String, Object> avant = service.instantane(ID);
            dossiers.choisirType(ID, TypeCredit.IMMOBILIER);

            EtatChat etat = service.construire(ID, "texte llm ignoré", avant);

            assertThat(etat.content()).isEqualTo("Noté : crédit immobilier. " + QUESTION_PRIX);
            assertThat(etat.champsAjoutes()).containsExactly("type_credit");
            assertThat(etat.termine()).isFalse();
            assertThat(etat.conversationId()).isEqualTo(ID);
        }

        @Test
        void confirmeEtAjouteLesMontantsCalcules() {
            dossiers.choisirType(ID, TypeCredit.IMMOBILIER);
            Map<String, Object> avant = service.instantane(ID);
            dossiers.renseignerImmobilier(ID, 500_000.0, 30_000.0, null, null);

            EtatChat etat = service.construire(ID, "", avant);

            assertThat(etat.content()).isEqualTo("Noté : prix du bien 500 000 €, apport 30 000 €. "
                    + "Frais de notaire estimés : 40 000 €, besoin de financement : 510 000 €. "
                    + "Le bien est-il neuf ou ancien ?");
            assertThat(etat.champsAjoutes()).containsExactly("prix_bien", "apport");
            assertThat(etat.suggestions()).containsExactly("Neuf", "Ancien");
        }

        @Test
        void dossierContientLesMontantsCalcules() {
            dossiers.choisirType(ID, TypeCredit.IMMOBILIER);
            Map<String, Object> avant = service.instantane(ID);
            dossiers.renseignerImmobilier(ID, 300_000.0, 50_000.0, false, null);

            EtatChat etat = service.construire(ID, "", avant);

            assertThat(etat.dossier()).containsEntry("prix_bien", 300_000.0);
            assertThat((BigDecimal) etat.dossier().get("frais_notaire_estimes")).isEqualByComparingTo("24000");
            assertThat((BigDecimal) etat.dossier().get("besoin_financement")).isEqualByComparingTo("274000");
        }

        @Test
        void montantsCalculesNullTantQueLesDonneesManquent() {
            EtatChat etat = service.construire(ID, "Bonjour ?", service.instantane(ID));

            assertThat(etat.dossier()).containsEntry("frais_notaire_estimes", null).containsEntry("besoin_financement", null);
        }

        @Test
        void creditAuto_pasDeFraisDeNotaire() {
            Map<String, Object> avant = service.instantane(ID);
            dossiers.renseignerAuto(ID, 15_000.0, null, null);

            EtatChat etat = service.construire(ID, "", avant);

            assertThat(etat.content()).isEqualTo("Noté : crédit auto, prix du véhicule 15 000 €. "
                    + "Besoin de financement : 15 000 €. Le véhicule est-il neuf ou d'occasion ?");
        }

        @Test
        void modificationSansImpactSurLesCalculs_pasDePhraseDeMontants() {
            dossiers.renseignerImmobilier(ID, 300_000.0, null, null, null);
            Map<String, Object> avant = service.instantane(ID);
            dossiers.renseignerImmobilier(ID, null, null, null, 240);

            EtatChat etat = service.construire(ID, "", avant);

            assertThat(etat.content()).startsWith("Noté : durée 20 ans. ").doesNotContain("Frais de notaire");
        }

        @Test
        void refusAfficheParLeCode() {
            dossiers.choisirType(ID, TypeCredit.IMMOBILIER);
            Map<String, Object> avant = service.instantane(ID);
            dossiers.noterRefus(ID, "l'apport ne peut pas dépasser le prix du bien");

            EtatChat etat = service.construire(ID, "Noté, enregistré !", avant);

            assertThat(etat.content()).isEqualTo(
                    "Je n'ai pas pu enregistrer cette information : l'apport ne peut pas dépasser le prix du bien. " + QUESTION_PRIX);
            assertThat(etat.champsAjoutes()).isEmpty();
        }

        @Test
        void refusEstConsommeParConstruire() {
            Map<String, Object> avant = service.instantane(ID);
            dossiers.noterRefus(ID, "raison");

            service.construire(ID, "", avant);

            assertThat(dossiers.retirerRefus(ID)).isNull();
        }

        @Test
        void unChangementPrimeSurUnRefus() {
            Map<String, Object> avant = service.instantane(ID);
            dossiers.choisirType(ID, TypeCredit.AUTO);
            dossiers.noterRefus(ID, "autre chose");

            EtatChat etat = service.construire(ID, "", avant);

            assertThat(etat.content()).startsWith("Noté : crédit auto");
        }

        @Test
        void valeurIdentiqueNEstPasUnAjout() {
            dossiers.choisirType(ID, TypeCredit.IMMOBILIER);
            Map<String, Object> avant = service.instantane(ID);
            dossiers.choisirType(ID, TypeCredit.IMMOBILIER);   // rien de nouveau

            EtatChat etat = service.construire(ID, "", avant);

            assertThat(etat.champsAjoutes()).isEmpty();
        }

        @Test
        void formulationsDesChamps() {
            Map<String, Object> avant = service.instantane(ID);
            dossiers.renseignerImmobilier(ID, 300_000.0, 0.0, true, 66);
            dossiers.renseignerEmprunteurs(ID, 2, 3_000.0, 0.0);

            String content = service.construire(ID, "", avant).content();

            assertThat(content).contains("crédit immobilier", "prix du bien 300 000 €", "pas d'apport", "bien neuf",
                    "durée 66 mois", "2 emprunteurs", "revenus nets 3 000 € par mois", "aucun crédit en cours");
        }

        @Test
        void formulationsAlternatives() {
            Map<String, Object> avant = service.instantane(ID);
            dossiers.renseignerAuto(ID, 9_000.0, true, 48);
            dossiers.renseignerEmprunteurs(ID, 1, null, 250.0);

            String content = service.construire(ID, "", avant).content();

            assertThat(content).contains("véhicule d'occasion", "durée 4 ans", "vous empruntez seul", "crédits en cours 250 € par mois");
        }
    }

    @Nested
    class Fin {

        @Test
        void dossierCompletTermine() {
            dossiers.renseignerImmobilier(ID, 300_000.0, 0.0, false, 240);
            dossiers.renseignerEmprunteurs(ID, 1, 3_000.0, 0.0);
            Map<String, Object> avant = service.instantane(ID);
            dossiers.renseignerEmprunteurs(ID, null, 3_500.0, null);

            EtatChat etat = service.construire(ID, "", avant);

            assertThat(etat.termine()).isTrue();
            assertThat(etat.completude()).isEqualTo(100);
            assertThat(etat.suggestions()).isEmpty();
            assertThat(etat.content()).endsWith(EtatChatService.FIN);
        }
    }

    @Nested
    class TexteDuLlm {

        private EtatChat apresTourSansChangement(String texteLlm) {
            return service.construire(ID, texteLlm, service.instantane(ID));
        }

        @Test
        void conserveUneReponseQuiFinitParUneQuestion() {
            assertThat(apresTourSansChangement("Un crédit auto ou immobilier ?").content())
                    .isEqualTo("Un crédit auto ou immobilier ?");
        }

        @Test
        void ajouteLaQuestionSuivanteSiLeTexteNEnContientPas() {
            assertThat(apresTourSansChangement("Le taux dépend de votre profil.").content())
                    .isEqualTo("Le taux dépend de votre profil. " + QUESTION_TYPE);
        }

        @Test
        void retireLaMiseEnFormeMarkdown() {
            assertThat(apresTourSansChangement("## **Bonjour** ?").content()).isEqualTo("Bonjour ?");
        }

        @Test
        void texteVideOuNullDonneNonCompris() {
            assertThat(apresTourSansChangement(null).content()).isEqualTo(EtatChatService.NON_COMPRIS + QUESTION_TYPE);
            assertThat(apresTourSansChangement("   ").content()).isEqualTo(EtatChatService.NON_COMPRIS + QUESTION_TYPE);
            assertThat(apresTourSansChangement("**").content()).isEqualTo(EtatChatService.NON_COMPRIS + QUESTION_TYPE);
        }

        @Test
        void sujetsInterditsRemplacesParLeRepli() {
            for (String interdit : List.of("Vous êtes éligible !", "Votre score est bon.", "Votre prêt sera accordé.",
                    "Vos chances d'obtenir ce prêt sont bonnes.", "Votre taux d'endettement est de 30 %.",
                    "Votre mensualité estimée est de 900 €.")) {
                assertThat(apresTourSansChangement(interdit).content())
                        .as(interdit)
                        .isEqualTo("C'est votre courtier qui étudiera votre dossier et vous répondra sur ce point. " + QUESTION_TYPE);
            }
        }

        @Test
        void faussesConfirmationsRemplaceesParNonCompris() {
            for (String faux : List.of("Noté, merci !", "C'est enregistré.", "J'ai toutes les informations.")) {
                assertThat(apresTourSansChangement(faux).content())
                        .as(faux)
                        .isEqualTo(EtatChatService.NON_COMPRIS + QUESTION_TYPE);
            }
        }

        @Test
        void interditPrimeSurFausseConfirmation() {
            assertThat(apresTourSansChangement("Noté, vous êtes éligible").content()).startsWith("C'est votre courtier");
        }

        @Test
        void texteLlmIgnoreQuandLeDossierAChange() {
            Map<String, Object> avant = service.instantane(ID);
            dossiers.choisirType(ID, TypeCredit.AUTO);

            assertThat(service.construire(ID, "Vous êtes éligible", avant).content()).doesNotContain("éligible");
        }
    }
}

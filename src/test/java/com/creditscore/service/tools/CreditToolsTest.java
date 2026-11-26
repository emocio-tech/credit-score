package com.creditscore.service.tools;

import com.creditscore.chat.DossierCredit;
import com.creditscore.chat.TypeCredit;
import com.creditscore.chat.calcul.CalculsCredit;
import com.creditscore.service.DossierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CreditToolsTest {

    private static final String ID = "conv-1";

    private DossierService dossiers;
    private CreditTools tools;

    @BeforeEach
    void setUp() {
        dossiers = new DossierService();
        dossiers.creer(ID);
        tools = new CreditTools(dossiers, new CalculsCredit());
    }

    private static ToolContext ctx(String message) {
        Map<String, Object> m = new HashMap<>();
        m.put("conversationId", ID);
        if (message != null) m.put("messageUtilisateur", message);
        return new ToolContext(m);
    }

    private DossierCredit dossier() {
        return dossiers.trouver(ID).orElseThrow();
    }

    @Nested
    class ChoisirTypeCredit {

        @Test
        void enregistreLeTypeEtDonneLaProchaineQuestion() {
            String r = tools.choisirTypeCredit(TypeCredit.IMMOBILIER, ctx("Je veux acheter une maison"));

            assertThat(r).startsWith("ok : type_credit");
            assertThat(r).contains("| prochaine question : demande le prix du bien");
            assertThat(dossier().getTypeCredit()).isEqualTo(TypeCredit.IMMOBILIER);
        }

        @Test
        void refuseUnTypeNonMentionneParLUtilisateur() {
            String r = tools.choisirTypeCredit(TypeCredit.IMMOBILIER, ctx("Je veux un crédit"));

            assertThat(r).startsWith("valeur refusée : le type de crédit n'est pas précisé dans votre message");
            assertThat(dossier().getTypeCredit()).isNull();
            assertThat(dossiers.retirerRefus(ID)).isEqualTo("le type de crédit n'est pas précisé dans votre message");
        }

        @Test
        void sansMessageDansLeContexte_pasDeVerification() {
            assertThat(tools.choisirTypeCredit(TypeCredit.AUTO, ctx(null))).startsWith("ok : type_credit");
            assertThat(dossier().getTypeCredit()).isEqualTo(TypeCredit.AUTO);
        }

        @Test
        void memeTypeDeuxFois_rienDeNouveau() {
            tools.choisirTypeCredit(TypeCredit.AUTO, ctx("une voiture"));
            assertThat(tools.choisirTypeCredit(TypeCredit.AUTO, ctx("une voiture"))).startsWith("ok (rien de nouveau)");
        }

        @Test
        void typeNull_refuse() {
            String r = tools.choisirTypeCredit(null, ctx(null));
            assertThat(r).startsWith("valeur refusée : type de crédit manquant");
        }
    }

    @Nested
    class RenseignerCreditImmobilier {

        @Test
        void enregistreEtRenvoieLesMontantsCalcules() {
            String r = tools.renseignerCreditImmobilier(280_000.0, null, null, null, ctx("Une maison à 280 000 euros"));

            assertThat(r).startsWith("ok : type_credit, prix_bien");
            assertThat(r).contains("| frais de notaire estimés (calcul du système) : 22 400 €");
            assertThat(r).contains("| besoin de financement (calcul du système) : 302 400 €");
            assertThat(r).contains("| prochaine question : demande le montant de l'apport");
            assertThat(dossier().getPrixBien()).isEqualTo(280_000.0);
        }

        @Test
        void ecarteLesValeursAbsentesDuMessage() {
            String r = tools.renseignerCreditImmobilier(280_000.0, 50_000.0, true, 300, ctx("maison à 280 000"));

            assertThat(r).startsWith("ok : type_credit, prix_bien");
            DossierCredit d = dossier();
            assertThat(d.getPrixBien()).isEqualTo(280_000.0);
            assertThat(d.getApport()).isNull();
            assertThat(d.getBienNeuf()).isNull();
            assertThat(d.getDureeMois()).isNull();
        }

        @Test
        void toutesLesValeursAbsentes_refus() {
            String r = tools.renseignerCreditImmobilier(280_000.0, null, null, null, ctx("une maison"));

            assertThat(r).startsWith("valeur refusée : elle ne figure pas clairement dans votre message");
            assertThat(dossier().getPrixBien()).isNull();
            assertThat(dossiers.retirerRefus(ID)).isEqualTo("elle ne figure pas clairement dans votre message");
        }

        @Test
        void typeNonMentionneEtDossierSansType_refus() {
            String r = tools.renseignerCreditImmobilier(280_000.0, null, null, null, ctx("280 000 euros"));

            assertThat(r).startsWith("valeur refusée : le type de crédit n'est pas précisé dans votre message");
            assertThat(dossier().getTypeCredit()).isNull();
        }

        @Test
        void typeDejaChoisi_nExigePasDeLeMentionnerDeNouveau() {
            dossiers.choisirType(ID, TypeCredit.IMMOBILIER);

            String r = tools.renseignerCreditImmobilier(280_000.0, null, null, null, ctx("280 000 euros"));

            assertThat(r).startsWith("ok : prix_bien");
        }

        @Test
        void refusDeValidationRenvoyeAuModeleEtNoteDansLeDossierService() {
            String r = tools.renseignerCreditImmobilier(100_000.0, 200_000.0, null, null,
                    ctx("maison à 100 000 avec 200 000 d'apport"));

            assertThat(r).startsWith("valeur refusée : l'apport ne peut pas dépasser le prix du bien")
                    .endsWith("Explique-le simplement et repose la question.");
            assertThat(dossiers.retirerRefus(ID)).isEqualTo("l'apport ne peut pas dépasser le prix du bien");
            assertThat(dossier().getPrixBien()).isNull();   // tout ou rien
            assertThat(dossier().getTypeCredit()).isNull();
        }

        @Test
        void refuseSiLeDossierEstAuto() {
            dossiers.choisirType(ID, TypeCredit.AUTO);

            String r = tools.renseignerCreditImmobilier(280_000.0, null, null, null, ctx(null));

            assertThat(r).contains("votre dossier concerne un crédit auto");
        }

        @Test
        void memeValeurDeuxFois_rienDeNouveau() {
            tools.renseignerCreditImmobilier(280_000.0, null, null, null, ctx("maison 280 000"));
            String r = tools.renseignerCreditImmobilier(280_000.0, null, null, null, ctx("maison 280 000"));

            assertThat(r).startsWith("ok (rien de nouveau)");
        }

        @Test
        void montantNeufAppliqueLeBonTauxDeNotaire() {
            String r = tools.renseignerCreditImmobilier(200_000.0, null, true, null, ctx("un logement neuf à 200 000"));

            assertThat(r).contains("frais de notaire estimés (calcul du système) : 5 000 €");
        }

        @Test
        void dossierTermine_prochaineQuestionAucune() {
            dossiers.renseignerEmprunteurs(ID, 1, 3_000.0, 0.0);
            dossiers.renseignerImmobilier(ID, 300_000.0, 0.0, false, 240);

            String r = tools.renseignerCreditImmobilier(310_000.0, null, null, null, ctx("310 000"));

            assertThat(r).contains("prochaine question : AUCUNE");
        }
    }

    @Nested
    class RenseignerCreditAuto {

        @Test
        void enregistreTout() {
            String r = tools.renseignerCreditAuto(15_000.0, true, 48, ctx("voiture d'occasion à 15 000 euros sur 48 mois"));

            assertThat(r).startsWith("ok : type_credit, montant_vehicule, vehicule_occasion, duree_mois");
            assertThat(r).contains("besoin de financement (calcul du système) : 15 000 €").doesNotContain("frais de notaire");
            DossierCredit d = dossier();
            assertThat(d.getTypeCredit()).isEqualTo(TypeCredit.AUTO);
            assertThat(d.getMontantVehicule()).isEqualTo(15_000.0);
            assertThat(d.getVehiculeOccasion()).isTrue();
            assertThat(d.getDureeMois()).isEqualTo(48);
        }

        @Test
        void ecarteLesValeursAbsentesDuMessage() {
            tools.renseignerCreditAuto(15_000.0, true, 48, ctx("une voiture à 15 000"));

            DossierCredit d = dossier();
            assertThat(d.getMontantVehicule()).isEqualTo(15_000.0);
            assertThat(d.getVehiculeOccasion()).isNull();
            assertThat(d.getDureeMois()).isNull();
        }

        @Test
        void typeNonMentionne_refus() {
            String r = tools.renseignerCreditAuto(15_000.0, null, null, ctx("15 000 euros"));

            assertThat(r).startsWith("valeur refusée : le type de crédit n'est pas précisé dans votre message");
        }

        @Test
        void montantHorsLimite_refus() {
            String r = tools.renseignerCreditAuto(150.0, null, null, ctx("voiture à 150 euros"));

            assertThat(r).startsWith("valeur refusée : le prix du véhicule doit être d'au moins 200 €");
        }

        @Test
        void refuseSiLeDossierEstImmobilier() {
            dossiers.choisirType(ID, TypeCredit.IMMOBILIER);

            assertThat(tools.renseignerCreditAuto(15_000.0, null, null, ctx(null)))
                    .contains("votre dossier concerne un crédit immobilier");
        }
    }

    @Nested
    class RenseignerEmprunteurs {

        @Test
        void enregistreTout() {
            String r = tools.renseignerEmprunteurs(1, 3_000.0, 0.0, ctx("je suis seul, 3000 euros de revenus, aucun crédit"));

            assertThat(r).startsWith("ok : nb_emprunteurs, revenus_nets_mensuels, credits_en_cours_mensuels");
            DossierCredit d = dossier();
            assertThat(d.getNbEmprunteurs()).isEqualTo(1);
            assertThat(d.getRevenusNetsMensuels()).isEqualTo(3_000.0);
            assertThat(d.getCreditsEnCoursMensuels()).isZero();
        }

        @Test
        void ecarteLesValeursInventees() {
            tools.renseignerEmprunteurs(2, 4_000.0, 500.0, ctx("revenus de 4 000 euros"));

            DossierCredit d = dossier();
            assertThat(d.getNbEmprunteurs()).isNull();
            assertThat(d.getRevenusNetsMensuels()).isEqualTo(4_000.0);
            assertThat(d.getCreditsEnCoursMensuels()).isNull();
        }

        @Test
        void rienDeMentionne_refus() {
            String r = tools.renseignerEmprunteurs(2, 4_000.0, 500.0, ctx("bonjour"));

            assertThat(r).startsWith("valeur refusée : elle ne figure pas clairement dans votre message");
        }

        @Test
        void nbEmprunteursHorsLimite_refus() {
            String r = tools.renseignerEmprunteurs(7, null, null, ctx("nous sommes 7"));

            assertThat(r).startsWith("valeur refusée : le nombre d'emprunteurs doit être entre 1 et 4");
        }

        @Test
        void sansMessage_pasDeVerification() {
            assertThat(tools.renseignerEmprunteurs(2, 4_000.0, null, ctx(null)))
                    .startsWith("ok : nb_emprunteurs, revenus_nets_mensuels");
        }
    }

    @Nested
    class ContexteEtDeclaration {

        @Test
        void conversationIdAbsentDuContexte_erreur() {
            ToolContext sansId = new ToolContext(Map.of("messageUtilisateur", "maison"));
            assertThatThrownBy(() -> tools.choisirTypeCredit(TypeCredit.IMMOBILIER, sansId))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("conversationId");
            assertThatThrownBy(() -> tools.renseignerEmprunteurs(1, null, null, null))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        void conversationInconnue_erreur() {
            ToolContext inconnue = new ToolContext(Map.of("conversationId", "inconnue"));
            assertThatThrownBy(() -> tools.choisirTypeCredit(TypeCredit.AUTO, inconnue))
                    .isInstanceOf(IllegalStateException.class);
        }

        @Test
        void quatreToolsExposesAuLlmSansLeToolContext() {
            ToolCallback[] callbacks = ToolCallbacks.from(tools);

            assertThat(Arrays.stream(callbacks).map(c -> c.getToolDefinition().name()))
                    .containsExactlyInAnyOrder("choisirTypeCredit", "renseignerCreditImmobilier",
                            "renseignerCreditAuto", "renseignerEmprunteurs");
            for (ToolCallback c : callbacks) {
                assertThat(c.getToolDefinition().inputSchema()).as(c.getToolDefinition().name()).doesNotContain("toolContext");
                assertThat(c.getToolDefinition().description()).isNotBlank();
            }
        }

        @Test
        void choisirTypeCreditDeclareLEnumDesTypes() {
            ToolCallback callback = Arrays.stream(ToolCallbacks.from(tools))
                    .filter(c -> c.getToolDefinition().name().equals("choisirTypeCredit")).findFirst().orElseThrow();

            assertThat(callback.getToolDefinition().inputSchema()).contains("IMMOBILIER").contains("AUTO");
        }

        @Test
        void parametresDesOutilsDeSaisieSontFacultatifs() {
            ToolCallback callback = Arrays.stream(ToolCallbacks.from(tools))
                    .filter(c -> c.getToolDefinition().name().equals("renseignerCreditAuto")).findFirst().orElseThrow();

            // aucun « required » listant les paramètres : le LLM ne doit pas être poussé à les inventer
            assertThat(callback.getToolDefinition().inputSchema()).doesNotContain("\"required\":[\"montantVehicule\"");
        }
    }
}

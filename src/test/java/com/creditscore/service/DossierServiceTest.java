package com.creditscore.service;

import com.creditscore.chat.DossierCredit;
import com.creditscore.chat.TypeCredit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DossierServiceTest {

    private static final String ID = "conv-1";

    private DossierService service;

    @BeforeEach
    void setUp() {
        service = new DossierService();
        service.creer(ID);
    }

    @Nested
    class Cycle {

        @Test
        void creerEstIdempotent() {
            DossierCredit premier = service.creer("autre");
            assertThat(service.creer("autre")).isSameAs(premier);
        }

        @Test
        void trouverEtExiste() {
            assertThat(service.existe(ID)).isTrue();
            assertThat(service.trouver(ID)).isPresent();
            assertThat(service.existe("inconnu")).isFalse();
            assertThat(service.trouver("inconnu")).isEmpty();
        }

        @Test
        void conversationInconnueRefusee() {
            assertThatThrownBy(() -> service.choisirType("inconnu", TypeCredit.AUTO))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("inconnu");
            assertThatThrownBy(() -> service.valeurs("inconnu")).isInstanceOf(IllegalStateException.class);
        }

        @Test
        void refusEstLuPuisEfface() {
            assertThat(service.retirerRefus(ID)).isNull();
            service.noterRefus(ID, "raison");
            assertThat(service.retirerRefus(ID)).isEqualTo("raison");
            assertThat(service.retirerRefus(ID)).isNull();
        }
    }

    @Nested
    class ChoisirType {

        @Test
        void fixeLeType() {
            assertThat(service.choisirType(ID, TypeCredit.IMMOBILIER)).containsExactly("type_credit");
            assertThat(service.trouver(ID).orElseThrow().getTypeCredit()).isEqualTo(TypeCredit.IMMOBILIER);
        }

        @Test
        void memeTypeNeChangeRien() {
            service.choisirType(ID, TypeCredit.AUTO);
            assertThat(service.choisirType(ID, TypeCredit.AUTO)).isEmpty();
        }

        @Test
        void changerDeTypeEffaceLesChampsSpecifiquesMaisPasLesCommuns() {
            service.renseignerImmobilier(ID, 300_000.0, 10_000.0, true, 240);
            service.renseignerEmprunteurs(ID, 2, 4_000.0, 0.0);

            assertThat(service.choisirType(ID, TypeCredit.AUTO)).containsExactly("type_credit");

            DossierCredit d = service.trouver(ID).orElseThrow();
            assertThat(d.getTypeCredit()).isEqualTo(TypeCredit.AUTO);
            assertThat(d.getPrixBien()).isNull();
            assertThat(d.getApport()).isNull();
            assertThat(d.getBienNeuf()).isNull();
            assertThat(d.getDureeMois()).isNull();
            assertThat(d.getNbEmprunteurs()).isEqualTo(2);
            assertThat(d.getRevenusNetsMensuels()).isEqualTo(4_000.0);
        }

        @Test
        void typeNullRefuse() {
            assertThatThrownBy(() -> service.choisirType(ID, null)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class RenseignerImmobilier {

        @Test
        void enregistreTout_etFixeLeTypeImplicitement() {
            List<String> changes = service.renseignerImmobilier(ID, 400_000.0, 50_000.0, false, 240);

            assertThat(changes).containsExactly("type_credit", "prix_bien", "apport", "bien_neuf", "duree_mois");
            DossierCredit d = service.trouver(ID).orElseThrow();
            assertThat(d.getTypeCredit()).isEqualTo(TypeCredit.IMMOBILIER);
            assertThat(d.getPrixBien()).isEqualTo(400_000.0);
            assertThat(d.getApport()).isEqualTo(50_000.0);
            assertThat(d.getBienNeuf()).isFalse();
            assertThat(d.getDureeMois()).isEqualTo(240);
        }

        @Test
        void nEcraseQueLesValeursFourniesEtDifferentes() {
            service.renseignerImmobilier(ID, 400_000.0, 50_000.0, null, null);

            List<String> changes = service.renseignerImmobilier(ID, 400_000.0, 60_000.0, null, null);

            assertThat(changes).containsExactly("apport");
            assertThat(service.trouver(ID).orElseThrow().getPrixBien()).isEqualTo(400_000.0);
        }

        @Test
        void valeursNullNeChangentRien() {
            service.choisirType(ID, TypeCredit.IMMOBILIER);
            assertThat(service.renseignerImmobilier(ID, null, null, null, null)).isEmpty();
        }

        @Test
        void refuseUnPrixOuApportNegatif() {
            assertThatThrownBy(() -> service.renseignerImmobilier(ID, -1.0, null, null, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("le prix du bien ne peut pas être négatif");
            assertThatThrownBy(() -> service.renseignerImmobilier(ID, null, -1.0, null, null))
                    .hasMessage("l'apport ne peut pas être négatif");
        }

        @Test
        void dureeEntre60Et300() {
            assertThatThrownBy(() -> service.renseignerImmobilier(ID, null, null, null, 59))
                    .hasMessage("la durée (en mois) doit être entre 60 et 300");
            assertThatThrownBy(() -> service.renseignerImmobilier(ID, null, null, null, 301))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(service.renseignerImmobilier(ID, null, null, null, 60)).contains("duree_mois");
            assertThat(service.renseignerImmobilier(ID, null, null, null, 300)).contains("duree_mois");
        }

        @Test
        void apportNePeutPasDepasserLePrix() {
            assertThatThrownBy(() -> service.renseignerImmobilier(ID, 100_000.0, 100_001.0, null, null))
                    .hasMessage("l'apport ne peut pas dépasser le prix du bien");
            assertThat(service.renseignerImmobilier(ID, 100_000.0, 100_000.0, null, null)).contains("apport");
        }

        @Test
        void apportComparePrixDejaEnregistre() {
            service.renseignerImmobilier(ID, 100_000.0, null, null, null);
            assertThatThrownBy(() -> service.renseignerImmobilier(ID, null, 150_000.0, null, null))
                    .hasMessage("l'apport ne peut pas dépasser le prix du bien");
        }

        @Test
        void toutOuRien_uneValeurInvalideNEcritRien() {
            assertThatThrownBy(() -> service.renseignerImmobilier(ID, 300_000.0, null, true, 10))
                    .isInstanceOf(IllegalArgumentException.class);

            DossierCredit d = service.trouver(ID).orElseThrow();
            assertThat(d.getTypeCredit()).isNull();
            assertThat(d.getPrixBien()).isNull();
            assertThat(d.getBienNeuf()).isNull();
        }

        @Test
        void refuseSiLeDossierEstDejaAuto() {
            service.choisirType(ID, TypeCredit.AUTO);
            assertThatThrownBy(() -> service.renseignerImmobilier(ID, 300_000.0, null, null, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("votre dossier concerne un crédit auto ; pour changer de projet, précisez-le");
        }
    }

    @Nested
    class RenseignerAuto {

        @Test
        void enregistreTout_etFixeLeTypeImplicitement() {
            List<String> changes = service.renseignerAuto(ID, 15_000.0, true, 48);

            assertThat(changes).containsExactly("type_credit", "montant_vehicule", "vehicule_occasion", "duree_mois");
            DossierCredit d = service.trouver(ID).orElseThrow();
            assertThat(d.getTypeCredit()).isEqualTo(TypeCredit.AUTO);
            assertThat(d.getMontantVehicule()).isEqualTo(15_000.0);
            assertThat(d.getVehiculeOccasion()).isTrue();
            assertThat(d.getDureeMois()).isEqualTo(48);
        }

        @Test
        void montantEntre200Et75000() {
            assertThatThrownBy(() -> service.renseignerAuto(ID, 199.0, null, null))
                    .hasMessage("le prix du véhicule doit être d'au moins 200 €");
            assertThatThrownBy(() -> service.renseignerAuto(ID, 75_001.0, null, null))
                    .hasMessageContaining("75 000");
            assertThatThrownBy(() -> service.renseignerAuto(ID, -5.0, null, null))
                    .hasMessage("le prix du véhicule ne peut pas être négatif");
            assertThat(service.renseignerAuto(ID, 200.0, null, null)).contains("montant_vehicule");
            assertThat(service.renseignerAuto(ID, 75_000.0, null, null)).contains("montant_vehicule");
        }

        @Test
        void dureeEntre6Et96() {
            assertThatThrownBy(() -> service.renseignerAuto(ID, null, null, 5))
                    .hasMessage("la durée (en mois) doit être entre 6 et 96");
            assertThatThrownBy(() -> service.renseignerAuto(ID, null, null, 97))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(service.renseignerAuto(ID, null, null, 6)).contains("duree_mois");
            assertThat(service.renseignerAuto(ID, null, null, 96)).contains("duree_mois");
        }

        @Test
        void toutOuRien() {
            assertThatThrownBy(() -> service.renseignerAuto(ID, 15_000.0, true, 200))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(service.trouver(ID).orElseThrow().getMontantVehicule()).isNull();
            assertThat(service.trouver(ID).orElseThrow().getTypeCredit()).isNull();
        }

        @Test
        void refuseSiLeDossierEstDejaImmobilier() {
            service.choisirType(ID, TypeCredit.IMMOBILIER);
            assertThatThrownBy(() -> service.renseignerAuto(ID, 15_000.0, null, null))
                    .hasMessage("votre dossier concerne un crédit immobilier ; pour changer de projet, précisez-le");
        }
    }

    @Nested
    class RenseignerEmprunteurs {

        @Test
        void enregistreTout() {
            List<String> changes = service.renseignerEmprunteurs(ID, 2, 5_000.0, 300.0);

            assertThat(changes).containsExactly("nb_emprunteurs", "revenus_nets_mensuels", "credits_en_cours_mensuels");
            DossierCredit d = service.trouver(ID).orElseThrow();
            assertThat(d.getNbEmprunteurs()).isEqualTo(2);
            assertThat(d.getRevenusNetsMensuels()).isEqualTo(5_000.0);
            assertThat(d.getCreditsEnCoursMensuels()).isEqualTo(300.0);
        }

        @Test
        void nbEmprunteursEntre1Et4() {
            assertThatThrownBy(() -> service.renseignerEmprunteurs(ID, 0, null, null))
                    .hasMessage("le nombre d'emprunteurs doit être entre 1 et 4");
            assertThatThrownBy(() -> service.renseignerEmprunteurs(ID, 5, null, null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(service.renseignerEmprunteurs(ID, 4, null, null)).containsExactly("nb_emprunteurs");
        }

        @Test
        void refuseLesMontantsNegatifs() {
            assertThatThrownBy(() -> service.renseignerEmprunteurs(ID, null, -1.0, null))
                    .hasMessage("le montant des revenus ne peut pas être négatif");
            assertThatThrownBy(() -> service.renseignerEmprunteurs(ID, null, null, -1.0))
                    .hasMessage("le montant des crédits en cours ne peut pas être négatif");
        }

        @Test
        void zeroCreditEstUneValeurValide() {
            assertThat(service.renseignerEmprunteurs(ID, null, null, 0.0)).containsExactly("credits_en_cours_mensuels");
        }

        @Test
        void toutOuRien() {
            assertThatThrownBy(() -> service.renseignerEmprunteurs(ID, 2, -1.0, null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(service.trouver(ID).orElseThrow().getNbEmprunteurs()).isNull();
        }
    }

    @Nested
    class Pilotage {

        @Test
        void valeursDansLOrdreAvecNullPourLesChampsVides() {
            Map<String, Object> v = service.valeurs(ID);

            assertThat(v.keySet()).containsExactly("type_credit", "prix_bien", "apport", "bien_neuf",
                    "montant_vehicule", "vehicule_occasion", "duree_mois", "nb_emprunteurs",
                    "revenus_nets_mensuels", "credits_en_cours_mensuels");
            assertThat(v.values()).containsOnlyNulls();
        }

        @Test
        void typeCreditExposeEnMinuscules() {
            service.choisirType(ID, TypeCredit.IMMOBILIER);
            assertThat(service.valeurs(ID)).containsEntry("type_credit", "immobilier");
        }

        @Test
        void parcoursImmobilierParDefaut() {
            assertThat(service.parcours(ID)).containsExactly("type_credit", "prix_bien", "apport", "bien_neuf",
                    "duree_mois", "nb_emprunteurs", "revenus_nets_mensuels", "credits_en_cours_mensuels");
        }

        @Test
        void parcoursAuto() {
            service.choisirType(ID, TypeCredit.AUTO);
            assertThat(service.parcours(ID)).containsExactly("type_credit", "montant_vehicule", "vehicule_occasion",
                    "duree_mois", "nb_emprunteurs", "revenus_nets_mensuels", "credits_en_cours_mensuels");
        }

        @Test
        void prochainChampSuitLOrdreDuParcours() {
            assertThat(service.prochainChamp(ID)).isEqualTo("type_credit");
            service.choisirType(ID, TypeCredit.IMMOBILIER);
            assertThat(service.prochainChamp(ID)).isEqualTo("prix_bien");
            service.renseignerImmobilier(ID, 300_000.0, null, null, null);
            assertThat(service.prochainChamp(ID)).isEqualTo("apport");
        }

        @Test
        void prochainChampNullQuandDossierComplet() {
            remplirImmobilier();
            assertThat(service.prochainChamp(ID)).isNull();
        }

        @Test
        void prochainChampIgnoreLesChampsDeLAutreType() {
            service.renseignerAuto(ID, 15_000.0, false, 48);
            assertThat(service.prochainChamp(ID)).isEqualTo("nb_emprunteurs");
        }

        @Test
        void completude() {
            assertThat(service.completude(ID)).isZero();
            service.choisirType(ID, TypeCredit.IMMOBILIER);
            service.renseignerImmobilier(ID, 300_000.0, null, null, null);
            assertThat(service.completude(ID)).isEqualTo(25);   // 2 / 8
            remplirImmobilier();
            assertThat(service.completude(ID)).isEqualTo(100);
        }

        @Test
        void resume() {
            assertThat(service.resume(ID)).isEqualTo("vide");
            service.renseignerImmobilier(ID, 400_000.0, null, null, null);
            assertThat(service.resume(ID)).isEqualTo("type_credit=immobilier, prix_bien=400000.0");
        }

        private void remplirImmobilier() {
            service.renseignerImmobilier(ID, 300_000.0, 0.0, false, 240);
            service.renseignerEmprunteurs(ID, 1, 3_000.0, 0.0);
        }
    }

    @Nested
    class Textes {

        @Test
        void questionParChamp() {
            assertThat(service.question("type_credit")).isEqualTo("S'agit-il d'un crédit immobilier ou d'un crédit auto ?");
            assertThat(service.question("prix_bien")).isEqualTo("Quel est le prix du bien ?");
            assertThat(service.question("nb_emprunteurs")).isEqualTo("Empruntez-vous seul ou à deux ?");
        }

        @Test
        void questionVideSiChampNullOuInconnu() {
            assertThat(service.question(null)).isEmpty();
            assertThat(service.question("inconnu")).isEmpty();
        }

        @Test
        void questionDefiniePourChaqueChampDuParcours() {
            service.parcours(ID).forEach(c -> assertThat(service.question(c)).as(c).isNotBlank());
            service.choisirType(ID, TypeCredit.AUTO);
            service.parcours(ID).forEach(c -> assertThat(service.question(c)).as(c).isNotBlank());
        }

        @Test
        void consigneDossierComplet() {
            assertThat(service.consigne(null)).startsWith("AUCUNE");
        }

        @Test
        void consigneIndiqueLOutilEtLeParametre() {
            assertThat(service.consigne("type_credit")).contains("choisirTypeCredit");
            assertThat(service.consigne("apport")).contains("renseignerCreditImmobilier").contains("apport");
            assertThat(service.consigne("montant_vehicule")).contains("renseignerCreditAuto").contains("montantVehicule");
            assertThat(service.consigne("nb_emprunteurs")).contains("renseignerEmprunteurs");
            assertThat(service.consigne("apport")).endsWith("N'écris jamais « Noté » si tu n'as pas appelé l'outil.");
        }

        @Test
        void consigneChampInconnuRepris() {
            assertThat(service.consigne("xyz")).startsWith("demande xyz");
        }

        @Test
        void boutons() {
            assertThat(service.boutons(ID, "type_credit")).containsExactly("Crédit immobilier", "Crédit auto");
            assertThat(service.boutons(ID, "apport")).containsExactly("Pas d'apport");
            assertThat(service.boutons(ID, "bien_neuf")).containsExactly("Neuf", "Ancien");
            assertThat(service.boutons(ID, "vehicule_occasion")).containsExactly("Neuf", "D'occasion");
            assertThat(service.boutons(ID, "nb_emprunteurs")).containsExactly("Seul", "À deux");
            assertThat(service.boutons(ID, "credits_en_cours_mensuels")).containsExactly("Aucun crédit");
        }

        @Test
        void boutonsDureeSelonLeType() {
            assertThat(service.boutons(ID, "duree_mois")).containsExactly("15 ans", "20 ans", "25 ans");   // immo par défaut
            service.choisirType(ID, TypeCredit.AUTO);
            assertThat(service.boutons(ID, "duree_mois")).containsExactly("2 ans", "4 ans", "6 ans");
        }

        @Test
        void boutonsVidesPourSaisieLibreOuChampNull() {
            assertThat(service.boutons(ID, "prix_bien")).isEmpty();
            assertThat(service.boutons(ID, "revenus_nets_mensuels")).isEmpty();
            assertThat(service.boutons(ID, null)).isEmpty();
        }
    }
}

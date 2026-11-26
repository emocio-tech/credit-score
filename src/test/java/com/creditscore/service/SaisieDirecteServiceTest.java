package com.creditscore.service;

import com.creditscore.chat.DossierCredit;
import com.creditscore.chat.TypeCredit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SaisieDirecteServiceTest {

    private static final String ID = "conv-1";

    private DossierService dossiers;
    private SaisieDirecteService service;

    @BeforeEach
    void setUp() {
        dossiers = new DossierService();
        dossiers.creer(ID);
        service = new SaisieDirecteService(dossiers);
    }

    private DossierCredit dossier() {
        return dossiers.trouver(ID).orElseThrow();
    }

    @Test
    void messageNullOuVide_laisseLeLlm() {
        assertThat(service.traiter(ID, null)).isFalse();
        assertThat(service.traiter(ID, "")).isFalse();
        assertThat(service.traiter(ID, "   ")).isFalse();
    }

    @Test
    void dossierCompletLaisseLeLlm() {
        dossiers.renseignerImmobilier(ID, 300_000.0, 0.0, false, 240);
        dossiers.renseignerEmprunteurs(ID, 1, 3_000.0, 0.0);

        assertThat(service.traiter(ID, "neuf")).isFalse();
    }

    @Test
    void type_credit() {
        assertThat(service.traiter(ID, "Je cherche une maison")).isTrue();
        assertThat(dossier().getTypeCredit()).isEqualTo(TypeCredit.IMMOBILIER);
    }

    @Test
    void type_creditAmbiguOuAbsent_laisseLeLlm() {
        assertThat(service.traiter(ID, "bonjour")).isFalse();
        assertThat(service.traiter(ID, "une maison ou une voiture")).isFalse();
        assertThat(dossier().getTypeCredit()).isNull();
    }

    @Test
    void parcoursImmobilierCompletSansLlm() {
        assertThat(service.traiter(ID, "Crédit immobilier")).isTrue();
        assertThat(service.traiter(ID, "400 000")).isTrue();
        assertThat(service.traiter(ID, "Pas d'apport")).isTrue();
        assertThat(service.traiter(ID, "Neuf")).isTrue();
        assertThat(service.traiter(ID, "20 ans")).isTrue();
        assertThat(service.traiter(ID, "À deux")).isTrue();
        assertThat(service.traiter(ID, "5 000")).isTrue();
        assertThat(service.traiter(ID, "Aucun crédit")).isTrue();

        DossierCredit d = dossier();
        assertThat(d.getTypeCredit()).isEqualTo(TypeCredit.IMMOBILIER);
        assertThat(d.getPrixBien()).isEqualTo(400_000.0);
        assertThat(d.getApport()).isZero();
        assertThat(d.getBienNeuf()).isTrue();
        assertThat(d.getDureeMois()).isEqualTo(240);
        assertThat(d.getNbEmprunteurs()).isEqualTo(2);
        assertThat(d.getRevenusNetsMensuels()).isEqualTo(5_000.0);
        assertThat(d.getCreditsEnCoursMensuels()).isZero();
        assertThat(dossiers.prochainChamp(ID)).isNull();
    }

    @Test
    void parcoursAutoSansLlm() {
        assertThat(service.traiter(ID, "Crédit auto")).isTrue();
        assertThat(service.traiter(ID, "15 000")).isTrue();
        assertThat(service.traiter(ID, "D'occasion")).isTrue();
        assertThat(service.traiter(ID, "4 ans")).isTrue();
        assertThat(service.traiter(ID, "Seul")).isTrue();

        DossierCredit d = dossier();
        assertThat(d.getTypeCredit()).isEqualTo(TypeCredit.AUTO);
        assertThat(d.getMontantVehicule()).isEqualTo(15_000.0);
        assertThat(d.getVehiculeOccasion()).isTrue();
        assertThat(d.getDureeMois()).isEqualTo(48);
        assertThat(d.getNbEmprunteurs()).isEqualTo(1);
        assertThat(dossiers.prochainChamp(ID)).isEqualTo("revenus_nets_mensuels");
    }

    @Test
    void reponseAmbigue_laisseLeLlmEtNeChangeRien() {
        dossiers.choisirType(ID, TypeCredit.IMMOBILIER);

        assertThat(service.traiter(ID, "entre 100 000 et 200 000")).isFalse();
        assertThat(service.traiter(ID, "Quel est le taux ?")).isFalse();
        assertThat(dossier().getPrixBien()).isNull();
        assertThat(dossiers.retirerRefus(ID)).isNull();
    }

    @Test
    void bienNeufAmbigu_laisseLeLlm() {
        dossiers.renseignerImmobilier(ID, 300_000.0, 0.0, null, null);
        assertThat(service.traiter(ID, "neuf ou ancien ?")).isFalse();
    }

    @Test
    void montantNegatifRefuseParLeCode() {
        dossiers.choisirType(ID, TypeCredit.IMMOBILIER);

        assertThat(service.traiter(ID, "-5000")).isTrue();

        assertThat(dossier().getPrixBien()).isNull();
        assertThat(dossiers.retirerRefus(ID)).isEqualTo("le montant ne peut pas être négatif");
    }

    @Test
    void valeurInvalideNoteeCommeRefus() {
        dossiers.renseignerImmobilier(ID, 100_000.0, null, null, null);   // prochain champ : apport

        assertThat(service.traiter(ID, "500 000")).isTrue();

        assertThat(dossier().getApport()).isNull();
        assertThat(dossiers.retirerRefus(ID)).isEqualTo("l'apport ne peut pas dépasser le prix du bien");
    }

    @Test
    void dureeHorsLimitesRefusee() {
        dossiers.renseignerImmobilier(ID, 300_000.0, 0.0, false, null);   // prochain champ : durée

        assertThat(service.traiter(ID, "40 ans")).isTrue();   // 480 mois

        assertThat(dossier().getDureeMois()).isNull();
        assertThat(dossiers.retirerRefus(ID)).isEqualTo("la durée (en mois) doit être entre 60 et 300");
    }

    @Test
    void prixVehiculeTropEleveRefuse() {
        dossiers.choisirType(ID, TypeCredit.AUTO);

        assertThat(service.traiter(ID, "100 000")).isTrue();

        assertThat(dossier().getMontantVehicule()).isNull();
        assertThat(dossiers.retirerRefus(ID)).contains("75 000");
    }
}

package com.creditscore.chat;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DossierCreditTest {

    @Test
    void nouveauDossierEstVide() {
        DossierCredit d = new DossierCredit();
        assertThat(d.getTypeCredit()).isNull();
        assertThat(d.getPrixBien()).isNull();
        assertThat(d.getDureeMois()).isNull();
        assertThat(d.getNbEmprunteurs()).isNull();
    }

    @Test
    void viderChampsSpecifiquesEffaceSeulementLesChampsDuTypeEtLaDuree() {
        DossierCredit d = new DossierCredit();
        d.setTypeCredit(TypeCredit.IMMOBILIER);
        d.setPrixBien(300_000.0);
        d.setApport(20_000.0);
        d.setBienNeuf(true);
        d.setMontantVehicule(10_000.0);
        d.setVehiculeOccasion(false);
        d.setDureeMois(240);
        d.setNbEmprunteurs(2);
        d.setRevenusNetsMensuels(4_000.0);
        d.setCreditsEnCoursMensuels(100.0);

        d.viderChampsSpecifiques();

        assertThat(d.getPrixBien()).isNull();
        assertThat(d.getApport()).isNull();
        assertThat(d.getBienNeuf()).isNull();
        assertThat(d.getMontantVehicule()).isNull();
        assertThat(d.getVehiculeOccasion()).isNull();
        assertThat(d.getDureeMois()).isNull();
        // champs communs conservés
        assertThat(d.getTypeCredit()).isEqualTo(TypeCredit.IMMOBILIER);
        assertThat(d.getNbEmprunteurs()).isEqualTo(2);
        assertThat(d.getRevenusNetsMensuels()).isEqualTo(4_000.0);
        assertThat(d.getCreditsEnCoursMensuels()).isEqualTo(100.0);
    }
}

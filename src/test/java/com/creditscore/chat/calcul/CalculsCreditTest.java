package com.creditscore.chat.calcul;

import com.creditscore.chat.DossierCredit;
import com.creditscore.chat.TypeCredit;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CalculsCreditTest {

    private final CalculsCredit calculs = new CalculsCredit();

    private static DossierCredit immo(Double prix, Double apport, Boolean neuf) {
        DossierCredit d = new DossierCredit();
        d.setTypeCredit(TypeCredit.IMMOBILIER);
        d.setPrixBien(prix);
        d.setApport(apport);
        d.setBienNeuf(neuf);
        return d;
    }

    private static DossierCredit auto(Double montant) {
        DossierCredit d = new DossierCredit();
        d.setTypeCredit(TypeCredit.AUTO);
        d.setMontantVehicule(montant);
        return d;
    }

    // ---------- R3 : frais de notaire ----------

    @Test
    void fraisNotaireAncien_8Pourcent() {
        assertThat(calculs.fraisNotaireEstimes(immo(300_000.0, null, false))).hasValueSatisfying(
                v -> assertThat(v).isEqualByComparingTo("24000"));
    }

    @Test
    void fraisNotaireNeuf_2Virgule5Pourcent() {
        assertThat(calculs.fraisNotaireEstimes(immo(300_000.0, null, true))).hasValueSatisfying(
                v -> assertThat(v).isEqualByComparingTo("7500"));
    }

    @Test
    void fraisNotaire_ancienParDefautSiNeufInconnu() {
        assertThat(calculs.fraisNotaireEstimes(immo(200_000.0, null, null))).hasValueSatisfying(
                v -> assertThat(v).isEqualByComparingTo("16000"));
    }

    @Test
    void fraisNotaire_arrondiALEuro() {
        assertThat(calculs.fraisNotaireEstimes(immo(100_001.0, null, false))).hasValueSatisfying(
                v -> assertThat(v).isEqualByComparingTo("8000"));   // 8000,08
        assertThat(calculs.fraisNotaireEstimes(immo(100_020.0, null, false))).hasValueSatisfying(
                v -> assertThat(v).isEqualByComparingTo("8002"));   // 8001,6
    }

    @Test
    void fraisNotaire_videSansPrixOuSiNonImmobilier() {
        assertThat(calculs.fraisNotaireEstimes(immo(null, null, null))).isEmpty();
        assertThat(calculs.fraisNotaireEstimes(auto(15_000.0))).isEmpty();
        assertThat(calculs.fraisNotaireEstimes(new DossierCredit())).isEmpty();
    }

    // ---------- R4 : besoin de financement ----------

    @Test
    void besoinImmo_prixPlusFraisMoinsApport() {
        assertThat(calculs.besoinFinancement(immo(300_000.0, 50_000.0, false))).hasValueSatisfying(
                v -> assertThat(v).isEqualByComparingTo("274000"));
    }

    @Test
    void besoinImmo_sansApportEnregistre() {
        assertThat(calculs.besoinFinancement(immo(300_000.0, null, true))).hasValueSatisfying(
                v -> assertThat(v).isEqualByComparingTo("307500"));
    }

    @Test
    void besoinImmo_neJamaisEtreNegatif() {
        assertThat(calculs.besoinFinancement(immo(100_000.0, 150_000.0, false))).hasValueSatisfying(
                v -> assertThat(v).isEqualByComparingTo(BigDecimal.ZERO));
    }

    @Test
    void besoinImmo_videSansPrix() {
        assertThat(calculs.besoinFinancement(immo(null, 10_000.0, false))).isEmpty();
    }

    @Test
    void besoinAuto_egalAuPrixDuVehicule() {
        assertThat(calculs.besoinFinancement(auto(15_000.0))).hasValueSatisfying(
                v -> assertThat(v).isEqualByComparingTo("15000"));
    }

    @Test
    void besoinAuto_videSansMontant() {
        assertThat(calculs.besoinFinancement(auto(null))).isEmpty();
    }

    @Test
    void besoin_videSansTypeDeCredit() {
        assertThat(calculs.besoinFinancement(new DossierCredit())).isEmpty();
    }
}

package com.creditscore.chat.control;

import com.creditscore.chat.TypeCredit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ControleSaisieTest {

    @Nested
    class TypeMentionne {

        @ParameterizedTest
        @ValueSource(strings = {"Je veux acheter une maison", "un appartement T3", "Prêt immobilier", "construire à Lyon", "UN STUDIO"})
        void reconnaitLImmobilier(String message) {
            assertThat(ControleSaisie.typeMentionne(message, TypeCredit.IMMOBILIER)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"une voiture", "Un véhicule d'occasion", "une moto", "un SUV 4x4", "un camping-car"})
        void reconnaitLAuto(String message) {
            assertThat(ControleSaisie.typeMentionne(message, TypeCredit.AUTO)).isTrue();
        }

        @Test
        void refuseUnTypeNonMentionne() {
            assertThat(ControleSaisie.typeMentionne("Je veux un crédit", TypeCredit.IMMOBILIER)).isFalse();
            assertThat(ControleSaisie.typeMentionne("Je veux un crédit", TypeCredit.AUTO)).isFalse();
            assertThat(ControleSaisie.typeMentionne("J'achète une voiture", TypeCredit.IMMOBILIER)).isFalse();
        }

        @Test
        void pasDeVerificationSiMessageOuTypeNull() {
            assertThat(ControleSaisie.typeMentionne(null, TypeCredit.AUTO)).isTrue();
            assertThat(ControleSaisie.typeMentionne("bonjour", null)).isTrue();
        }
    }

    @Nested
    class MontantMentionne {

        @ParameterizedTest
        @CsvSource(delimiter = '|', value = {
                "400 000 euros | 400000",
                "400000 | 400000",
                "400.000 € | 400000",
                "400k | 400000",
                "400 mille | 400000",
                "1,2 million | 1200000",
                "prix 15 000 | 15000"})
        void trouveLeMontantSousSesDifferentesFormes(String message, double valeur) {
            assertThat(ControleSaisie.montantMentionne(message, valeur)).isTrue();
        }

        @Test
        void refuseUnMontantAbsentDuMessage() {
            assertThat(ControleSaisie.montantMentionne("Je gagne 3 000 euros", 4000.0)).isFalse();
        }

        @ParameterizedTest
        @ValueSource(strings = {"aucun", "Pas d'apport", "non", "sans apport", "0", "zéro"})
        void zeroAccepteSiNegationOuZero(String message) {
            assertThat(ControleSaisie.montantMentionne(message, 0.0)).isTrue();
        }

        @Test
        void zeroRefuseSansNegation() {
            assertThat(ControleSaisie.montantMentionne("j'ai 20 000 euros", 0.0)).isFalse();
        }

        @Test
        void pasDeVerificationSiNull() {
            assertThat(ControleSaisie.montantMentionne(null, 100.0)).isTrue();
            assertThat(ControleSaisie.montantMentionne("bonjour", null)).isTrue();
        }
    }

    @Nested
    class DureeMentionnee {

        @Test
        void accepteMoisEtAns() {
            assertThat(ControleSaisie.dureeMentionnee("300 mois", 300)).isTrue();
            assertThat(ControleSaisie.dureeMentionnee("25 ans", 300)).isTrue();
            assertThat(ControleSaisie.dureeMentionnee("sur 25 années", 300)).isTrue();
        }

        @Test
        void refuseUneDureeAbsente() {
            assertThat(ControleSaisie.dureeMentionnee("20 ans", 300)).isFalse();
            assertThat(ControleSaisie.dureeMentionnee("300 mois", 240)).isFalse();
        }

        @Test
        void nombreSansUniteNEstPasConvertiEnAns() {
            assertThat(ControleSaisie.dureeMentionnee("25", 300)).isFalse();
        }

        @Test
        void pasDeVerificationSiNull() {
            assertThat(ControleSaisie.dureeMentionnee(null, 12)).isTrue();
            assertThat(ControleSaisie.dureeMentionnee("bonjour", null)).isTrue();
        }
    }

    @Nested
    class ReponsesFermees {

        @Test
        void nbEmprunteurs() {
            assertThat(ControleSaisie.nbEmprunteursMentionne("Seul", 1)).isTrue();
            assertThat(ControleSaisie.nbEmprunteursMentionne("1", 1)).isTrue();
            assertThat(ControleSaisie.nbEmprunteursMentionne("À deux", 2)).isTrue();
            assertThat(ControleSaisie.nbEmprunteursMentionne("avec ma femme", 2)).isTrue();
            assertThat(ControleSaisie.nbEmprunteursMentionne("nous sommes 3", 3)).isTrue();
            assertThat(ControleSaisie.nbEmprunteursMentionne("Seul", 2)).isFalse();
            assertThat(ControleSaisie.nbEmprunteursMentionne("bonjour", 1)).isFalse();
            assertThat(ControleSaisie.nbEmprunteursMentionne(null, 2)).isTrue();
            assertThat(ControleSaisie.nbEmprunteursMentionne("x", null)).isTrue();
        }

        @Test
        void bienNeuf() {
            assertThat(ControleSaisie.neufMentionne("Un bien neuf", true)).isTrue();
            assertThat(ControleSaisie.neufMentionne("en VEFA", true)).isTrue();
            assertThat(ControleSaisie.neufMentionne("Ancien", false)).isTrue();
            assertThat(ControleSaisie.neufMentionne("Ancien", true)).isFalse();
            assertThat(ControleSaisie.neufMentionne("Neuf", false)).isFalse();
            assertThat(ControleSaisie.neufMentionne(null, true)).isTrue();
            assertThat(ControleSaisie.neufMentionne("x", null)).isTrue();
        }

        @Test
        void vehiculeOccasion() {
            assertThat(ControleSaisie.occasionMentionnee("D'occasion", true)).isTrue();
            assertThat(ControleSaisie.occasionMentionnee("de seconde main", true)).isTrue();
            assertThat(ControleSaisie.occasionMentionnee("Neuve", false)).isTrue();
            assertThat(ControleSaisie.occasionMentionnee("zéro km", false)).isTrue();
            assertThat(ControleSaisie.occasionMentionnee("Neuve", true)).isFalse();
            assertThat(ControleSaisie.occasionMentionnee(null, true)).isTrue();
            assertThat(ControleSaisie.occasionMentionnee("x", null)).isTrue();
        }
    }

    @Nested
    class LectureDirecte {

        @Test
        void lireType() {
            assertThat(ControleSaisie.lireType("une maison")).contains(TypeCredit.IMMOBILIER);
            assertThat(ControleSaisie.lireType("Crédit auto")).contains(TypeCredit.AUTO);
            assertThat(ControleSaisie.lireType("une maison et une voiture")).isEmpty();
            assertThat(ControleSaisie.lireType("bonjour")).isEmpty();
        }

        @Test
        void lireNeuf() {
            assertThat(ControleSaisie.lireNeuf("Neuf")).contains(true);
            assertThat(ControleSaisie.lireNeuf("Ancien")).contains(false);
            assertThat(ControleSaisie.lireNeuf("neuf ou ancien ?")).isEmpty();
            assertThat(ControleSaisie.lireNeuf("bonjour")).isEmpty();
        }

        @Test
        void lireOccasion() {
            assertThat(ControleSaisie.lireOccasion("D'occasion")).contains(true);
            assertThat(ControleSaisie.lireOccasion("Neuf")).contains(false);
            assertThat(ControleSaisie.lireOccasion("neuf ou d'occasion")).isEmpty();
            assertThat(ControleSaisie.lireOccasion("bonjour")).isEmpty();
        }

        @Test
        void lireNbEmprunteurs() {
            assertThat(ControleSaisie.lireNbEmprunteurs("Seul")).contains(1);
            assertThat(ControleSaisie.lireNbEmprunteurs("1")).contains(1);
            assertThat(ControleSaisie.lireNbEmprunteurs("À deux")).contains(2);
            assertThat(ControleSaisie.lireNbEmprunteurs("bonjour")).isEmpty();
        }

        @Test
        void lireMontant() {
            assertThat(ControleSaisie.lireMontant("400 000")).contains(400000.0);
            assertThat(ControleSaisie.lireMontant("environ 250k")).contains(250000.0);
            assertThat(ControleSaisie.lireMontant("Pas d'apport")).contains(0.0);
            assertThat(ControleSaisie.lireMontant("Aucun crédit")).contains(0.0);
        }

        @Test
        void lireMontantVideSiAmbiguOuAbsentOuNegatif() {
            assertThat(ControleSaisie.lireMontant("100 000 et 200 000")).isEmpty();
            assertThat(ControleSaisie.lireMontant("bonjour")).isEmpty();
            assertThat(ControleSaisie.lireMontant("-5000")).isEmpty();
            assertThat(ControleSaisie.lireMontant("moins - 5000")).isEmpty();
        }

        @Test
        void lireDureeAvecUnite() {
            assertThat(ControleSaisie.lireDuree("20 ans", true)).contains(240);
            assertThat(ControleSaisie.lireDuree("200 mois", true)).contains(200);
            assertThat(ControleSaisie.lireDuree("4 ans", false)).contains(48);
        }

        @Test
        void lireDureeSansUniteSeDevineSelonLeType() {
            assertThat(ControleSaisie.lireDuree("20", true)).contains(240);   // petit → années
            assertThat(ControleSaisie.lireDuree("300", true)).contains(300);  // grand → mois
            assertThat(ControleSaisie.lireDuree("4", false)).contains(48);
            assertThat(ControleSaisie.lireDuree("48", false)).contains(48);
        }

        @Test
        void lireDureeVideSiAmbigue() {
            assertThat(ControleSaisie.lireDuree("bonjour", true)).isEmpty();
            assertThat(ControleSaisie.lireDuree("20 ans et 6 mois", true)).isEmpty();
            assertThat(ControleSaisie.lireDuree("20 ans ou 240 mois", true)).isEmpty();
            assertThat(ControleSaisie.lireDuree("20 ans mois", true)).isEmpty();
        }
    }

    @Nested
    class Nombres {

        @Test
        void gereSeparateursEtUnites() {
            assertThat(ControleSaisie.nombres("400 000")).isEqualTo(List.of(400000.0));
            assertThat(ControleSaisie.nombres("400 000")).isEqualTo(List.of(400000.0));
            assertThat(ControleSaisie.nombres("1 200,50")).isEqualTo(List.of(1200.5));
            assertThat(ControleSaisie.nombres("1,5 million")).isEqualTo(List.of(1_500_000.0));
            assertThat(ControleSaisie.nombres("350k")).isEqualTo(List.of(350_000.0));
            assertThat(ControleSaisie.nombres("rien")).isEmpty();
        }
    }
}

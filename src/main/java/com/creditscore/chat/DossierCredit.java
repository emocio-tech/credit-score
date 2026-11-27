package com.creditscore.chat;

import lombok.Getter;
import lombok.Setter;

/**
 * Dossier de crédit d'une conversation : uniquement les données déclarées. Champs null = pas encore renseignés.
 * Les montants calculés (frais de notaire, besoin de financement, mensualité, endettement) sont dans CalculsCredit.
 */
@Getter
@Setter
public class DossierCredit {

    private TypeCredit typeCredit;

    // Immobilier
    private Double prixBien;
    private Double apport;
    private Boolean bienNeuf;

    // Auto
    private Double montantVehicule;
    private Boolean vehiculeOccasion;

    // Commun
    private Integer dureeMois;
    private Integer nbEmprunteurs;
    private Double revenusNetsMensuels;
    private Double creditsEnCoursMensuels;

    /** Immobilier est le parcours par défaut tant que le type n'est pas choisi. */
    public boolean estImmobilier() {
        return typeCredit != TypeCredit.AUTO;
    }

    /** Code du type en minuscules (« immobilier », « auto »), null s'il n'est pas choisi. */
    public String codeType() {
        return typeCredit == null ? null : typeCredit.name().toLowerCase();
    }

    /** Efface les champs propres à l'autre type quand l'utilisateur change de type de crédit. */
    public void viderChampsSpecifiques() {
        prixBien = null;
        apport = null;
        bienNeuf = null;
        montantVehicule = null;
        vehiculeOccasion = null;
        dureeMois = null; // les durées usuelles diffèrent (immo 15-25 ans, auto 2-7 ans)
    }
}

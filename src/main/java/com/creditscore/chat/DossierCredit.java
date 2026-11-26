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

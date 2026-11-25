package com.creditscore.service.tools.dossier;

import com.creditscore.service.tools.dossier.TypeCredit;

/**
 * Dossier de crédit d'une conversation : uniquement les données déclarées. Champs null = pas encore renseignés.
 * Les montants calculés (frais de notaire, besoin de financement, mensualité, endettement) sont dans CalculsCredit.
 */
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

    // ---------- Accesseurs ----------

    public TypeCredit getTypeCredit() { return typeCredit; }
    public Double getPrixBien() { return prixBien; }
    public Double getApport() { return apport; }
    public Boolean getBienNeuf() { return bienNeuf; }
    public Double getMontantVehicule() { return montantVehicule; }
    public Boolean getVehiculeOccasion() { return vehiculeOccasion; }
    public Integer getDureeMois() { return dureeMois; }
    public Integer getNbEmprunteurs() { return nbEmprunteurs; }
    public Double getRevenusNetsMensuels() { return revenusNetsMensuels; }
    public Double getCreditsEnCoursMensuels() { return creditsEnCoursMensuels; }

    // Mutateurs réservés au DossierService (même package) : il valide avant d'écrire
    void setTypeCredit(TypeCredit v) { typeCredit = v; }
    void setPrixBien(Double v) { prixBien = v; }
    void setApport(Double v) { apport = v; }
    void setBienNeuf(Boolean v) { bienNeuf = v; }
    void setMontantVehicule(Double v) { montantVehicule = v; }
    void setVehiculeOccasion(Boolean v) { vehiculeOccasion = v; }
    void setDureeMois(Integer v) { dureeMois = v; }
    void setNbEmprunteurs(Integer v) { nbEmprunteurs = v; }
    void setRevenusNetsMensuels(Double v) { revenusNetsMensuels = v; }
    void setCreditsEnCoursMensuels(Double v) { creditsEnCoursMensuels = v; }

    /** Efface les champs propres à l'autre type quand l'utilisateur change de type de crédit. */
    void viderChampsSpecifiques() {
        prixBien = null; apport = null; bienNeuf = null;
        montantVehicule = null; vehiculeOccasion = null;
        dureeMois = null; // les durées usuelles diffèrent (immo 15-25 ans, auto 2-7 ans)
    }
}

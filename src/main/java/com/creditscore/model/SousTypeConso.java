package com.creditscore.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Sous-type de crédit à la consommation — spec 001 § 5.3.
 *
 * <p>Les libellés alimentent les boutons de réponse rapide du chat
 * (question 2 du parcours conso, spec 001 § 6) et la ligne « Crédit choisi » du panneau.</p>
 *
 * <p>Ce champ n'a de sens que si {@link Dossier#getTypeCredit()} vaut
 * {@link TypeCredit#CONSOMMATION} ; il est remis à {@code null} sinon
 * (invariant porté par {@link Dossier#setTypeCredit(TypeCredit)}).</p>
 */
public enum SousTypeConso {

    PRET_PERSONNEL("pret_personnel", "Prêt personnel"),
    AUTO_MOTO("auto_moto", "Crédit auto / moto"),
    TRAVAUX("travaux", "Prêt travaux"),
    RENOUVELABLE("renouvelable", "Crédit renouvelable"),
    LOA("loa", "Location avec option d'achat (LOA)"),
    REGROUPEMENT("regroupement", "Regroupement de crédits"),
    ETUDIANT("etudiant", "Prêt étudiant");

    private final String code;
    private final String libelle;

    SousTypeConso(String code, String libelle) {
        this.code = code;
        this.libelle = libelle;
    }

    /** Code transporté en JSON et dans les arguments du LLM. */
    @JsonValue
    public String code() {
        return code;
    }

    /** Libellé affiché à l'écran (panneau, pastilles, boutons). */
    public String libelle() {
        return libelle;
    }

    @JsonCreator
    public static SousTypeConso depuisCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String recherche = code.trim().toLowerCase();
        for (SousTypeConso sousType : values()) {
            if (sousType.code.equals(recherche)) {
                return sousType;
            }
        }
        throw new IllegalArgumentException("sous_type_conso inconnu : " + code);
    }
}

package com.creditscore.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Type de crédit demandé — spec 001 § 5.1 (champ {@code type_credit}).
 *
 * <p>Le libellé est celui affiché dans le panneau « Votre dossier » du design
 * {@code Emocio-Chat.dc.html} (ligne « Type de crédit » → « Immobilier »).</p>
 */
public enum TypeCredit {

    IMMOBILIER("immobilier", "Immobilier"),
    CONSOMMATION("consommation", "Consommation"),
    PROFESSIONNEL("professionnel", "Professionnel");

    private final String code;
    private final String libelle;

    TypeCredit(String code, String libelle) {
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
    public static TypeCredit depuisCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String recherche = code.trim().toLowerCase();
        for (TypeCredit type : values()) {
            if (type.code.equals(recherche)) {
                return type;
            }
        }
        throw new IllegalArgumentException("type_credit inconnu : " + code);
    }
}

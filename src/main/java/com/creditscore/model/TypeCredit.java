package com.creditscore.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Type de crédit demandé — spec 001 § 5.1 (champ {@code type_credit}).
 *
 * <p>Le libellé est celui affiché dans le panneau « Votre dossier » du design
 * {@code Emocio-Chat.dc.html} (ligne « Type de crédit » → « Immobilier »).</p>
 */
public enum TypeCredit implements CodeEnum {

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
    @Override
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
        return CodeEnum.depuisCode(values(), code, "type_credit inconnu");
    }
}

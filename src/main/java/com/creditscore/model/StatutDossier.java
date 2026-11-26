package com.creditscore.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Statut du dossier — spec 001 § 4.5.
 *
 * <p>Seuls les deux statuts de l'étape « chat » sont modélisés ici. Les statuts des étapes
 * suivantes ({@code pieces_en_cours}, {@code envoye_courtier}…) relèvent des specs 002 et
 * suivantes et seront ajoutés avec elles.</p>
 */
public enum StatutDossier {

    CHAT_EN_COURS("chat_en_cours"),
    CHAT_VALIDE("chat_valide");

    private final String code;

    StatutDossier(String code) {
        this.code = code;
    }

    @JsonValue
    public String code() {
        return code;
    }

    @JsonCreator
    public static StatutDossier depuisCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String recherche = code.trim().toLowerCase();
        for (StatutDossier statut : values()) {
            if (statut.code.equals(recherche)) {
                return statut;
            }
        }
        throw new IllegalArgumentException("statut inconnu : " + code);
    }
}

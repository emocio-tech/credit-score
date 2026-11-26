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
public enum StatutDossier implements CodeEnum {

    CHAT_EN_COURS("chat_en_cours"),
    CHAT_VALIDE("chat_valide");

    private final String code;

    StatutDossier(String code) {
        this.code = code;
    }

    @Override
    @JsonValue
    public String code() {
        return code;
    }

    @JsonCreator
    public static StatutDossier depuisCode(String code) {
        return CodeEnum.depuisCode(values(), code, "statut inconnu");
    }
}

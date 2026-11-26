package com.creditscore.model;

/**
 * Énumération identifiée par un code {@code snake_case} (celui qui circule en JSON et dans les
 * arguments du LLM).
 *
 * <p>Porte la recherche par code, commune à tous les enums du modèle.</p>
 */
interface CodeEnum {

    String code();

    /**
     * Constante dont le code correspond à {@code code} (sans tenir compte de la casse ni des espaces
     * de bord).
     *
     * @param valeurs     constantes de l'enum, dans l'ordre de déclaration
     * @param messageErreur préfixe du message de l'exception si le code est inconnu
     * @return la constante, ou {@code null} si {@code code} est {@code null} ou vide
     * @throws IllegalArgumentException si le code ne correspond à aucune constante
     */
    static <E extends CodeEnum> E depuisCode(E[] valeurs, String code, String messageErreur) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String recherche = code.trim().toLowerCase();
        for (E valeur : valeurs) {
            if (valeur.code().equals(recherche)) {
                return valeur;
            }
        }
        throw new IllegalArgumentException(messageErreur + " : " + code);
    }
}

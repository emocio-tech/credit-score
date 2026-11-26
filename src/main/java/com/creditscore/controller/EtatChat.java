package com.creditscore.controller;

import java.util.List;
import java.util.Map;

/**
 * Réponse renvoyée au front à chaque tour (spec API 001 § 4.3).
 * Le dossier est construit par le code à partir de DossierService : le LLM ne produit jamais ce JSON.
 *
 * @param content        message de l'assistant (bulle)
 * @param champsAjoutes  champs ajoutés ou modifiés pendant ce tour (pastille « Ajouté au dossier »)
 * @param suggestions    boutons de réponse rapide pour la question en cours ; un clic envoie le libellé comme message
 * @param dossier        informations récoltées + montants calculés, clés en snake_case (panneau « Votre dossier »)
 * @param completude     pourcentage de champs remplis (barre de progression)
 * @param termine        true quand tous les champs du parcours sont remplis
 */
public record EtatChat(
        String conversationId,
        String content,
        List<String> champsAjoutes,
        List<String> suggestions,
        Map<String, Object> dossier,
        int completude,
        boolean termine) {
}
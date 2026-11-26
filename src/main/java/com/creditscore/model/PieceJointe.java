package com.creditscore.model;

/**
 * Pièce justificative attendue — spec 002 § 3 / CA-01.
 *
 * @param code            identifiant stable de la pièce
 * @param libelle         libellé affiché à l'écran
 * @param nombreAttendu   nombre de fichiers attendus (ex. 3 bulletins de salaire)
 * @param obligatoire     false si la pièce est facultative
 */
public record PieceJointe(String code, String libelle, int nombreAttendu, boolean obligatoire) {
}

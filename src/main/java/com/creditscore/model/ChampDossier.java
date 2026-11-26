package com.creditscore.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Catalogue des champs du dossier : code JSON, libellé d'affichage, bornes et accès à la valeur.
 *
 * <p>Point unique de vérité pour tout ce qui, sinon, serait dupliqué dans le contrôleur,
 * le service de validation, le prompt système et le front :</p>
 * <ul>
 *   <li>les libellés du panneau « Votre dossier » et des pastilles (spec 001 § 5.3) ;</li>
 *   <li>l'ordre des questions par parcours (spec 001 § 6) ;</li>
 *   <li>les bornes de validation (spec 001 § 5.1) ;</li>
 *   <li>le calcul de la complétude, des champs manquants et des champs ajoutés (spec 001 § 4.3).</li>
 * </ul>
 *
 * <p>Ajouter un champ au dossier = ajouter une constante ici et le placer dans le ou les
 * parcours concernés ; aucun autre calcul n'est à reprendre.</p>
 */
public enum ChampDossier {


    TYPE_CREDIT("type_credit", "Type de crédit", Dossier::getTypeCredit),
    SOUS_TYPE_CONSO("sous_type_conso", "Crédit choisi", Dossier::getSousTypeConso),
    MONTANT_SOUHAITE("montant_souhaite", "Montant", Dossier::getMontantSouhaite, BigDecimal.ZERO, null),
    PRIX_BIEN("prix_bien", "Prix du bien", Dossier::getPrixBien, BigDecimal.ZERO, null),
    APPORT("apport", "Apport", Dossier::getApport, BigDecimal.ZERO, null),
    NB_EMPRUNTEURS("nb_emprunteurs", "Emprunteurs", Dossier::getNbEmprunteurs,
            BigDecimal.ONE, BigDecimal.valueOf(4)),
    REVENUS_NETS_MENSUELS("revenus_nets_mensuels", "Revenus nets / mois", Dossier::getRevenusNetsMensuels,
            BigDecimal.ZERO, null),
    CREDITS_EN_COURS_MENSUELS("credits_en_cours_mensuels", "Crédits en cours", Dossier::getCreditsEnCoursMensuels,
            BigDecimal.ZERO, null),
    DUREE_MOIS("duree_mois", "Durée", Dossier::getDureeMois,
            BigDecimal.valueOf(12), BigDecimal.valueOf(300)),

    /**
     * Frais de notaire — affiché dans le panneau du design avec le badge « estimé ».
     * Absent de la spec 001 § 5.1 : <strong>calculé par le backend</strong>
     * ({@link Dossier#appliquerFraisNotaire(BigDecimal)}), jamais proposé par le LLM
     * (principe § 2.2 : le LLM ne calcule rien). Exclu des parcours, donc de la complétude
     * et des champs manquants.
     */
    FRAIS_NOTAIRE("frais_notaire", "Frais de notaire", Dossier::getFraisNotaire,
            BigDecimal.ZERO, null, true);

    private final String code;
    private final String libelle;
    private final Function<Dossier, Object> lecteur;
    private final BigDecimal minimum;
    private final BigDecimal maximum;

    private final boolean calcule;

    ChampDossier(String code, String libelle, Function<Dossier, Object> lecteur) {
        this(code, libelle, lecteur, null, null, false);
    }

    ChampDossier(String code, String libelle, Function<Dossier, Object> lecteur,
                 BigDecimal minimum, BigDecimal maximum) {
        this(code, libelle, lecteur, minimum, maximum, false);
    }

    ChampDossier(String code, String libelle, Function<Dossier, Object> lecteur,
                 BigDecimal minimum, BigDecimal maximum, boolean calcule) {
        this.code = code;
        this.libelle = libelle;
        this.lecteur = lecteur;
        this.minimum = minimum;
        this.maximum = maximum;
        this.calcule = calcule;
    }

    // ---------------------------------------------------------------- métadonnées

    /** Code {@code snake_case} du champ, tel qu'il circule en JSON (spec 001 § 4.5). */
    @JsonValue
    public String code() {
        return code;
    }

    /** Libellé affiché dans le panneau, les pastilles et les boutons (spec 001 § 5.3). */
    public String libelle() {
        return libelle;
    }

    /** Borne inférieure incluse, ou {@code null} si le champ n'en a pas. */
    public BigDecimal minimum() {
        return minimum;
    }

    /** Borne supérieure incluse, ou {@code null} si le champ n'en a pas. */
    public BigDecimal maximum() {
        return maximum;
    }

    /** {@code true} si la valeur est calculée par le backend et non collectée dans le chat. */
    public boolean estCalcule() {
        return calcule;
    }

    @JsonCreator
    public static ChampDossier depuisCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String recherche = code.trim().toLowerCase();
        for (ChampDossier champ : values()) {
            if (champ.code.equals(recherche)) {
                return champ;
            }
        }
        throw new IllegalArgumentException("champ de dossier inconnu : " + code);
    }

    // ---------------------------------------------------------------- lecture d'un dossier

    /** Valeur du champ dans ce dossier, ou {@code null} si elle n'est pas renseignée. */
    public Object valeur(Dossier dossier) {
        return dossier == null ? null : lecteur.apply(dossier);
    }

    /** {@code true} si le champ porte une valeur. */
    public boolean estRempli(Dossier dossier) {
        return valeur(dossier) != null;
    }

    /**
     * {@code true} si la valeur a réellement changé entre deux états du dossier.
     * Les montants sont comparés par valeur numérique : {@code 15000} et {@code 15000.00}
     * ne sont pas considérés comme un changement (spec 001 § 4.2, CA-12).
     */
    public boolean aChange(Dossier avant, Dossier apres) {
        return !memeValeur(valeur(avant), valeur(apres));
    }

    /**
     * {@code true} si la valeur respecte les bornes du champ (spec 001 § 5.1).
     * Une valeur {@code null} est considérée valide : c'est un champ non renseigné,
     * pas une valeur refusée.
     */
    public boolean estDansLesBornes(Object valeur) {
        if (valeur == null) {
            return true;
        }
        if (!(valeur instanceof Number nombre)) {
            return true; // enums : la validité est garantie par le type
        }
        BigDecimal valeurNumerique = new BigDecimal(nombre.toString());
        if (minimum != null && valeurNumerique.compareTo(minimum) < 0) {
            return false;
        }
        return maximum == null || valeurNumerique.compareTo(maximum) <= 0;
    }

    /**
     * Contrainte du champ en clair, pour la raison renvoyée au LLM quand une valeur est refusée
     * (spec 001 § 5.2 : {@code valeur refusée : <raison>}).
     */
    public String contrainte() {
        if (minimum != null && maximum != null) {
            return libelle + " doit être compris entre " + minimum.stripTrailingZeros().toPlainString()
                    + " et " + maximum.stripTrailingZeros().toPlainString();
        }
        if (minimum != null) {
            return libelle + " doit être supérieur ou égal à " + minimum.stripTrailingZeros().toPlainString();
        }
        if (maximum != null) {
            return libelle + " doit être inférieur ou égal à " + maximum.stripTrailingZeros().toPlainString();
        }
        return libelle + " a une valeur inattendue";
    }

    // ---------------------------------------------------------------- parcours (spec 001 § 6)

    private static final List<ChampDossier> PARCOURS_CONSO = List.of(
            TYPE_CREDIT, SOUS_TYPE_CONSO, MONTANT_SOUHAITE, DUREE_MOIS,
            NB_EMPRUNTEURS, REVENUS_NETS_MENSUELS, CREDITS_EN_COURS_MENSUELS);

    private static final List<ChampDossier> PARCOURS_IMMO = List.of(
            TYPE_CREDIT, PRIX_BIEN, APPORT, DUREE_MOIS,
            NB_EMPRUNTEURS, REVENUS_NETS_MENSUELS, CREDITS_EN_COURS_MENSUELS);

    /**
     * Champs du parcours, dans l'ordre des questions (spec 001 § 6).
     *
     * <p>Tant que {@code type_credit} est vide, et pour le parcours {@code professionnel}
     * non encore spécifié, le parcours conso sert de référence.</p>
     */
    public static List<ChampDossier> parcours(TypeCredit typeCredit) {
        return typeCredit == TypeCredit.IMMOBILIER ? PARCOURS_IMMO : PARCOURS_CONSO;
    }

    /** Champs du parcours de ce dossier, dans l'ordre des questions. */
    public static List<ChampDossier> parcours(Dossier dossier) {
        return parcours(dossier == null ? null : dossier.getTypeCredit());
    }

    // ---------------------------------------------------------------- calculs dérivés

    /** Champs du parcours restant à renseigner, dans l'ordre des questions (spec 001 § 4.5). */
    public static List<ChampDossier> champsManquants(Dossier dossier) {
        List<ChampDossier> manquants = new ArrayList<>();
        for (ChampDossier champ : parcours(dossier)) {
            if (!champ.estRempli(dossier)) {
                manquants.add(champ);
            }
        }
        return List.copyOf(manquants);
    }

    /** Premier champ vide du parcours — celui sur lequel porte la prochaine question (spec 001 § 6). */
    public static ChampDossier prochainChamp(Dossier dossier) {
        List<ChampDossier> manquants = champsManquants(dossier);
        return manquants.isEmpty() ? null : manquants.get(0);
    }

    /** Pourcentage de champs du parcours remplis, arrondi à l'entier (spec 001 § 6). */
    public static int completude(Dossier dossier) {
        List<ChampDossier> champs = parcours(dossier);
        long remplis = champs.stream().filter(champ -> champ.estRempli(dossier)).count();
        return (int) Math.round(100.0 * remplis / champs.size());
    }

    /** {@code true} quand tous les champs du parcours sont remplis (spec 001 § 4.3, {@code termine}). */
    public static boolean estComplet(Dossier dossier) {
        return champsManquants(dossier).isEmpty();
    }

    /**
     * Champs du parcours dont la valeur a changé entre deux états du dossier —
     * alimente {@code champsAjoutes} et la pastille « Ajouté au dossier » (spec 001 § 4.3).
     * Les champs calculés en sont exclus.
     */
    public static List<ChampDossier> champsAjoutes(Dossier avant, Dossier apres) {
        List<ChampDossier> changes = new ArrayList<>();
        for (ChampDossier champ : values()) {
            if (!champ.calcule && champ.aChange(avant, apres)) {
                changes.add(champ);
            }
        }
        return List.copyOf(changes);
    }

    private static boolean memeValeur(Object avant, Object apres) {
        if (avant instanceof BigDecimal premier && apres instanceof BigDecimal second) {
            return premier.compareTo(second) == 0;
        }
        return Objects.equals(avant, apres);
    }
}

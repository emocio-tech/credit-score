package com.creditscore.service;

import com.creditscore.chat.DossierCredit;
import com.creditscore.chat.TypeCredit;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Source de vérité des dossiers : validation, enregistrement, prochaine question.
 * En mémoire pour la v0 → base de données ensuite.
 */
@Service
public class DossierService {

    /** Libellés des champs, pour les messages d'erreur (le front a sa propre table, spec API § 5.3). */
    static final Map<String, String> LIBELLES = Map.ofEntries(
            Map.entry("prix_bien", "le prix du bien"),
            Map.entry("apport", "l'apport"),
            Map.entry("montant_vehicule", "le prix du véhicule"),
            Map.entry("duree_mois", "la durée (en mois)"),
            Map.entry("nb_emprunteurs", "le nombre d'emprunteurs"),
            Map.entry("revenus_nets_mensuels", "le montant des revenus"),
            Map.entry("credits_en_cours_mensuels", "le montant des crédits en cours"));

    private final Map<String, DossierCredit> dossiers = new ConcurrentHashMap<>();
    /** Dernière valeur refusée pendant le tour en cours, par conversation (lue puis effacée par EtatChatService). */
    private final Map<String, String> refus = new ConcurrentHashMap<>();

    public DossierCredit creer(String conversationId) {
        return dossiers.computeIfAbsent(conversationId, id -> new DossierCredit());
    }

    public Optional<DossierCredit> trouver(String conversationId) {
        return Optional.ofNullable(dossiers.get(conversationId));
    }

    public boolean existe(String conversationId) {
        return dossiers.containsKey(conversationId);
    }

    private DossierCredit obtenir(String conversationId) {
        DossierCredit d = dossiers.get(conversationId);
        if (d == null) {
            throw new IllegalStateException("Conversation inconnue : " + conversationId);
        }
        return d;
    }

    public void noterRefus(String conversationId, String raison) {
        refus.put(conversationId, raison);
    }

    /** true si un refus a été noté ce tour (sans l'effacer). */
    public boolean aUnRefus(String conversationId) {
        return refus.containsKey(conversationId);
    }

    /** Renvoie puis efface le refus du tour (null s'il n'y en a pas). */
    public String retirerRefus(String conversationId) {
        return refus.remove(conversationId);
    }

    // ---------- Écritures validées ----------

    /** Ouvre le dossier ou change son type. Renvoie la liste des champs modifiés. */
    public List<String> choisirType(String conversationId, TypeCredit type) {
        if (type == null) {
            throw new IllegalArgumentException("type de crédit manquant (IMMOBILIER ou AUTO)");
        }
        DossierCredit d = obtenir(conversationId);
        synchronized (d) {
            if (d.getTypeCredit() == type) {
                return List.of();
            }
            if (d.getTypeCredit() != null) {
                d.viderChampsSpecifiques();
            }
            d.setTypeCredit(type);
            return List.of("type_credit");
        }
    }

    public List<String> renseignerImmobilier(String conversationId, Double prixBien, Double apport,
                                             Boolean bienNeuf, Integer dureeMois) {
        DossierCredit d = obtenir(conversationId);
        synchronized (d) {
            boolean typeFixe = assurerType(d, TypeCredit.IMMOBILIER);
            // Valider TOUT avant d'écrire quoi que ce soit (tout ou rien)
            positif("prix_bien", prixBien);
            positif("apport", apport);
            entre("duree_mois", dureeMois, 60, 300);
            double prix = prixBien != null ? prixBien : (d.getPrixBien() != null ? d.getPrixBien() : Double.MAX_VALUE);
            if (apport != null && apport > prix) {
                throw new IllegalArgumentException("l'apport ne peut pas dépasser le prix du bien");
            }

            List<String> changes = new ArrayList<>();
            fixerType(d, TypeCredit.IMMOBILIER, typeFixe, changes);
            maj(changes, "prix_bien", prixBien, d.getPrixBien(), d::setPrixBien);
            maj(changes, "apport", apport, d.getApport(), d::setApport);
            maj(changes, "bien_neuf", bienNeuf, d.getBienNeuf(), d::setBienNeuf);
            maj(changes, "duree_mois", dureeMois, d.getDureeMois(), d::setDureeMois);
            return changes;
        }
    }

    public List<String> renseignerAuto(String conversationId, Double montantVehicule,
                                       Boolean vehiculeOccasion, Integer dureeMois) {
        DossierCredit d = obtenir(conversationId);
        synchronized (d) {
            boolean typeFixe = assurerType(d, TypeCredit.AUTO);
            positif("montant_vehicule", montantVehicule);
            if (montantVehicule != null && montantVehicule < 200) {
                throw new IllegalArgumentException("le prix du véhicule doit être d'au moins 200 €");
            }
            if (montantVehicule != null && montantVehicule > 75_000) {
                throw new IllegalArgumentException(
                        "au-delà de 75 000 €, ce n'est plus un crédit à la consommation : à voir avec le courtier");
            }
            entre("duree_mois", dureeMois, 6, 96);

            List<String> changes = new ArrayList<>();
            fixerType(d, TypeCredit.AUTO, typeFixe, changes);
            maj(changes, "montant_vehicule", montantVehicule, d.getMontantVehicule(), d::setMontantVehicule);
            maj(changes, "vehicule_occasion", vehiculeOccasion, d.getVehiculeOccasion(), d::setVehiculeOccasion);
            maj(changes, "duree_mois", dureeMois, d.getDureeMois(), d::setDureeMois);
            return changes;
        }
    }

    public List<String> renseignerEmprunteurs(String conversationId, Integer nbEmprunteurs,
                                              Double revenusNetsMensuels, Double creditsEnCoursMensuels) {
        DossierCredit d = obtenir(conversationId);
        synchronized (d) {
            entre("nb_emprunteurs", nbEmprunteurs, 1, 4);
            positif("revenus_nets_mensuels", revenusNetsMensuels);
            positif("credits_en_cours_mensuels", creditsEnCoursMensuels);

            List<String> changes = new ArrayList<>();
            maj(changes, "nb_emprunteurs", nbEmprunteurs, d.getNbEmprunteurs(), d::setNbEmprunteurs);
            maj(changes, "revenus_nets_mensuels", revenusNetsMensuels,
                    d.getRevenusNetsMensuels(), d::setRevenusNetsMensuels);
            maj(changes, "credits_en_cours_mensuels", creditsEnCoursMensuels,
                    d.getCreditsEnCoursMensuels(), d::setCreditsEnCoursMensuels);
            return changes;
        }
    }

    // ---------- Pilotage ----------

    /** Valeurs du dossier, clés en snake_case, dans l'ordre d'affichage. null = pas encore renseigné. */
    public Map<String, Object> valeurs(String conversationId) {
        DossierCredit d = obtenir(conversationId);
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("type_credit", d.codeType());
        v.put("prix_bien", d.getPrixBien());
        v.put("apport", d.getApport());
        v.put("bien_neuf", d.getBienNeuf());
        v.put("montant_vehicule", d.getMontantVehicule());
        v.put("vehicule_occasion", d.getVehiculeOccasion());
        v.put("duree_mois", d.getDureeMois());
        v.put("nb_emprunteurs", d.getNbEmprunteurs());
        v.put("revenus_nets_mensuels", d.getRevenusNetsMensuels());
        v.put("credits_en_cours_mensuels", d.getCreditsEnCoursMensuels());
        return v;
    }

    /** Champs à remplir, dans l'ordre des questions, selon le type de crédit (immobilier par défaut). */
    public List<String> parcours(String conversationId) {
        List<String> specifiques = obtenir(conversationId).estImmobilier()
                ? List.of("prix_bien", "apport", "bien_neuf")
                : List.of("montant_vehicule", "vehicule_occasion");
        List<String> p = new ArrayList<>();
        p.add("type_credit");
        p.addAll(specifiques);
        p.addAll(List.of("duree_mois", "nb_emprunteurs", "revenus_nets_mensuels", "credits_en_cours_mensuels"));
        return p;
    }

    /** Premier champ manquant du parcours, ou null si le dossier est complet. */
    public String prochainChamp(String conversationId) {
        Map<String, Object> v = valeurs(conversationId);
        return parcours(conversationId).stream().filter(c -> v.get(c) == null).findFirst().orElse(null);
    }

    /** Pourcentage de champs du parcours remplis (0 à 100). */
    public int completude(String conversationId) {
        Map<String, Object> v = valeurs(conversationId);
        List<String> p = parcours(conversationId);
        long remplis = p.stream().filter(c -> v.get(c) != null).count();
        return (int) Math.round(100.0 * remplis / p.size());
    }

    /** Résumé des champs remplis, pour le prompt système : « type_credit=immobilier, prix_bien=400000 ». */
    public String resume(String conversationId) {
        StringBuilder sb = new StringBuilder();
        valeurs(conversationId).forEach((k, val) -> {
            if (val != null) {
                sb.append(sb.isEmpty() ? "" : ", ").append(k).append('=').append(val);
            }
        });
        return sb.isEmpty() ? "vide" : sb.toString();
    }

    /** Consigne pour le LLM : quoi demander, et avec quel outil enregistrer la réponse. */
    public String consigne(String champ) {
        if (champ == null) {
            return "AUCUNE : le dossier est complet.";
        }
        return "demande " + switch (champ) {
            case "type_credit" -> "s'il s'agit d'un crédit immobilier ou d'un crédit auto — enregistre avec choisirTypeCredit";
            case "prix_bien" -> "le prix du bien — enregistre avec renseignerCreditImmobilier, paramètre prixBien";
            case "apport" -> "le montant de l'apport (0 s'il n'en a pas) — enregistre avec renseignerCreditImmobilier, paramètre apport";
            case "bien_neuf" -> "si le bien est neuf ou ancien — enregistre avec renseignerCreditImmobilier, paramètre bienNeuf";
            case "montant_vehicule" -> "le prix du véhicule — enregistre avec renseignerCreditAuto, paramètre montantVehicule";
            case "vehicule_occasion" -> "si le véhicule est neuf ou d'occasion — enregistre avec renseignerCreditAuto, paramètre vehiculeOccasion";
            case "duree_mois" -> "la durée de remboursement — l'utilisateur peut répondre en années (« 20 ans ») ou en mois : convertis toi-même en mois (années × 12 : 20 ans = 240, 25 ans = 300), ne lui demande jamais de le faire, puis enregistre avec renseignerCreditImmobilier (crédit immobilier) ou renseignerCreditAuto (crédit auto), paramètre dureeMois";
            case "nb_emprunteurs" -> "s'il emprunte seul ou à deux — enregistre avec renseignerEmprunteurs, paramètre nbEmprunteurs (1 ou 2)";
            case "revenus_nets_mensuels" -> "les revenus nets mensuels du foyer — enregistre avec renseignerEmprunteurs, paramètre revenusNetsMensuels";
            case "credits_en_cours_mensuels" -> "les mensualités de crédits en cours — enregistre avec renseignerEmprunteurs, paramètre creditsEnCoursMensuels. "
                    + "Si le client répond « Aucun crédit », « aucun », « non », « pas de crédit » ou équivalent, "
                    + "appelle OBLIGATOIREMENT renseignerEmprunteurs avec creditsEnCoursMensuels = 0 (le zéro est une valeur valide, "
                    + "ne l'omets pas) ; ne pose pas la question une seconde fois";
            default -> champ;
        } + ". N'écris jamais « Noté » si tu n'as pas appelé l'outil.";
    }

    /** Boutons de réponse rapide pour un champ (vide si saisie libre). Le libellé cliqué est envoyé comme message. */
    public List<String> boutons(String conversationId, String champ) {
        if (champ == null) {
            return List.of();
        }
        boolean immo = obtenir(conversationId).estImmobilier();
        return switch (champ) {
            case "type_credit" -> List.of("Crédit immobilier", "Crédit auto");
            case "apport" -> List.of("Pas d'apport");
            case "bien_neuf" -> List.of("Neuf", "Ancien");
            case "vehicule_occasion" -> List.of("Neuf", "D'occasion");
            case "duree_mois" -> immo ? List.of("15 ans", "20 ans", "25 ans") : List.of("2 ans", "4 ans", "6 ans");
            case "nb_emprunteurs" -> List.of("Seul", "À deux");
            case "credits_en_cours_mensuels" -> List.of("Aucun crédit");
            default -> List.of();
        };
    }

    /** Question affichée à l'utilisateur pour un champ, écrite par le code (toujours identique). */
    public String question(String champ) {
        if (champ == null) {
            return "";
        }
        return switch (champ) {
            case "type_credit" -> "S'agit-il d'un crédit immobilier ou d'un crédit auto ?";
            case "prix_bien" -> "Quel est le prix du bien ?";
            case "apport" -> "Quel est le montant de votre apport personnel ? Indiquez 0 si vous n'en avez pas.";
            case "bien_neuf" -> "Le bien est-il neuf ou ancien ?";
            case "montant_vehicule" -> "Quel est le prix du véhicule ?";
            case "vehicule_occasion" -> "Le véhicule est-il neuf ou d'occasion ?";
            case "duree_mois" -> "Sur quelle durée souhaitez-vous rembourser ?";
            case "nb_emprunteurs" -> "Empruntez-vous seul ou à deux ?";
            case "revenus_nets_mensuels" -> "Quels sont les revenus nets mensuels de votre foyer ?";
            case "credits_en_cours_mensuels" -> "Avez-vous des crédits en cours ? Si oui, quel est le total de vos mensualités ?";
            default -> "";
        };
    }

    // ---------- Règles ----------

    /**
     * Type pas encore choisi : l'outil appelé (immobilier ou auto) le fixe implicitement → true.
     * Type déjà choisi et différent : refus (un changement de projet passe par choisirTypeCredit).
     * Ne modifie rien : l'écriture n'a lieu qu'après validation de toutes les valeurs.
     */
    private static boolean assurerType(DossierCredit d, TypeCredit attendu) {
        if (d.getTypeCredit() == null) {
            return true;
        }
        if (d.getTypeCredit() != attendu) {
            throw new IllegalArgumentException("votre dossier concerne un crédit "
                    + d.codeType() + " ; pour changer de projet, précisez-le");
        }
        return false;
    }

    /** Fixe le type implicitement choisi par l'outil appelé (voir {@link #assurerType}) et note le changement. */
    private static void fixerType(DossierCredit d, TypeCredit type, boolean typeFixe, List<String> changes) {
        if (typeFixe) {
            d.setTypeCredit(type);
            changes.add("type_credit");
        }
    }

    private static void positif(String champ, Double v) {
        if (v != null && v < 0) {
            throw new IllegalArgumentException(LIBELLES.getOrDefault(champ, champ) + " ne peut pas être négatif");
        }
    }

    private static void entre(String champ, Integer v, int min, int max) {
        if (v != null && (v < min || v > max)) {
            throw new IllegalArgumentException(LIBELLES.getOrDefault(champ, champ) + " doit être entre " + min + " et " + max);
        }
    }

    /** Pose {@code nouveau} via {@code setter} et note le champ, si la valeur est renseignée et différente de l'actuelle. */
    private static <T> void maj(List<String> changes, String champ, T nouveau, T actuel, Consumer<T> setter) {
        if (nouveau != null && !nouveau.equals(actuel)) {
            setter.accept(nouveau);
            changes.add(champ);
        }
    }
}
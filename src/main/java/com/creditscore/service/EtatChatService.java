package com.creditscore.service;

import com.creditscore.chat.DossierCredit;
import com.creditscore.chat.calcul.CalculsCredit;
import com.creditscore.controller.EtatChat;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import static com.creditscore.service.FormatFrancais.euros;

/**
 * Construit la réponse du chat. Le message affiché est écrit par le CODE dès que le dossier a changé
 * ou qu'une valeur a été refusée : le LLM ne peut donc plus annoncer « Noté » sans avoir enregistré,
 * ni recopier des montants périmés. Son texte n'est utilisé que pour les questions de l'utilisateur
 * et le hors-sujet, et il est contrôlé.
 *
 * <p>Usage dans le contrôleur :</p>
 * <pre>
 *   Map&lt;String, Object&gt; avant = etatChat.instantane(id);   // avant l'appel au LLM
 *   String texteLlm = chatClient.prompt()…call().content();
 *   return etatChat.construire(id, texteLlm, avant);
 * </pre>
 */
@Service
public class EtatChatService {

    static final String FIN = "Merci, j'ai toutes les informations pour votre projet. "
            + "Vous pouvez maintenant passer à l'étape des pièces justificatives.";
    static final String NON_COMPRIS = "Je n'ai pas bien compris votre réponse. ";

    private static final String REPLI_INTERDIT =
            "C'est votre courtier qui étudiera votre dossier et vous répondra sur ce point. ";

    /** Le LLM prétend avoir enregistré ou terminé alors que rien n'a changé. */
    private static final Pattern FAUSSE_CONFIRMATION =
            Pattern.compile("(?i)(noté|enregistr|toutes les informations)");

    /** Sujets interdits (spec : pas de verdict, pas de score, pas de calcul par le LLM). */
    private static final Pattern INTERDIT = Pattern.compile(
            "(?i)(éligib|accord[ée]|refus[ée]|favorable|score|solvab|garanti|chances? d'obtenir"
                    + "|taux d'endettement|mensualité estimée)");

    /** Champs dont la modification change les montants calculés (frais de notaire, besoin de financement). */
    private static final Set<String> CHAMPS_IMPACTANT_CALCULS =
            Set.of("type_credit", "prix_bien", "apport", "bien_neuf");

    private final DossierService dossiers;
    private final CalculsCredit calculs;

    public EtatChatService(DossierService dossiers, CalculsCredit calculs) {
        this.dossiers = dossiers;
        this.calculs = calculs;
    }

    /** Copie des valeurs du dossier, à prendre avant l'appel au LLM pour détecter ce que le tour a changé. */
    public Map<String, Object> instantane(String conversationId) {
        dossiers.retirerRefus(conversationId); // repartir d'un tour propre
        return new LinkedHashMap<>(dossiers.valeurs(conversationId));
    }

    public EtatChat construire(String conversationId, String texteLlm, Map<String, Object> avant) {
        Map<String, Object> apres = dossiers.valeurs(conversationId);
        DossierCredit d = dossiers.trouver(conversationId).orElseThrow();

        List<String> champsAjoutes = new ArrayList<>();
        apres.forEach((champ, valeur) -> {
            if (valeur != null && !Objects.equals(valeur, avant.get(champ))) {
                champsAjoutes.add(champ);
            }
        });

        String prochain = dossiers.prochainChamp(conversationId);
        boolean termine = prochain == null;
        String suite = termine ? FIN : dossiers.question(prochain);
        String refus = dossiers.retirerRefus(conversationId);

        String content;
        if (!champsAjoutes.isEmpty()) {
            content = confirmation(champsAjoutes, apres, d) + suite; // écrit par le code
        } else if (refus != null) {
            content = "Je n'ai pas pu enregistrer cette information : " + refus + ". " + suite; // écrit par le code
        } else {
            content = texteControle(texteLlm, suite); // texte du LLM, contrôlé
        }

        Map<String, Object> dossier = new LinkedHashMap<>(apres);
        dossier.put("frais_notaire_estimes", calculs.fraisNotaireEstimes(d).orElse(null));
        dossier.put("besoin_financement", calculs.besoinFinancement(d).orElse(null));

        return new EtatChat(conversationId, content, champsAjoutes, dossiers.boutons(conversationId, prochain),
                dossier, dossiers.completude(conversationId), termine);
    }

    // ---------- Message écrit par le code ----------

    /** « Noté : prix du bien 500 000 €, apport 30 000 €. Frais de notaire estimés : 12 500 €, besoin de financement : 482 500 €. » */
    String confirmation(List<String> champs, Map<String, Object> valeurs, DossierCredit d) {
        List<String> morceaux = new ArrayList<>();
        for (String champ : champs) {
            String morceau = formuler(champ, valeurs.get(champ));
            if (morceau != null) {
                morceaux.add(morceau);
            }
        }
        StringBuilder sb = new StringBuilder("Noté : ").append(String.join(", ", morceaux)).append(". ");
        if (champs.stream().anyMatch(CHAMPS_IMPACTANT_CALCULS::contains)) {
            var frais = calculs.fraisNotaireEstimes(d);
            frais.ifPresent(f -> sb.append("Frais de notaire estimés : ").append(euros(f)));
            calculs.besoinFinancement(d).ifPresent(b -> sb.append(frais.isPresent() ? ", besoin" : "Besoin")
                    .append(" de financement : ").append(euros(b)).append(". "));
        }
        return sb.toString();
    }

    private static String formuler(String champ, Object valeur) {
        return switch (champ) {
            case "type_credit" -> "crédit " + valeur;
            case "prix_bien" -> "prix du bien " + euros((Number) valeur);
            case "apport" -> estZero(valeur) ? "pas d'apport" : "apport " + euros((Number) valeur);
            case "bien_neuf" -> Boolean.TRUE.equals(valeur) ? "bien neuf" : "bien ancien";
            case "montant_vehicule" -> "prix du véhicule " + euros((Number) valeur);
            case "vehicule_occasion" -> Boolean.TRUE.equals(valeur) ? "véhicule d'occasion" : "véhicule neuf";
            case "duree_mois" -> "durée " + duree((Integer) valeur);
            case "nb_emprunteurs" -> (Integer) valeur == 1 ? "vous empruntez seul" : valeur + " emprunteurs";
            case "revenus_nets_mensuels" -> "revenus nets " + euros((Number) valeur) + " par mois";
            case "credits_en_cours_mensuels" -> estZero(valeur)
                    ? "aucun crédit en cours"
                    : "crédits en cours " + euros((Number) valeur) + " par mois";
            default -> null;
        };
    }

    private static boolean estZero(Object montant) {
        return ((Number) montant).doubleValue() == 0;
    }

    private static String duree(int mois) {
        return mois % 12 == 0 ? mois / 12 + " ans" : mois + " mois";
    }

    // ---------- Texte du LLM, contrôlé ----------

    private static String texteControle(String texteLlm, String suite) {
        String t = texteLlm == null ? "" : texteLlm.replaceAll("[*#]", "").strip();
        if (t.isEmpty()) {
            return NON_COMPRIS + suite;
        }
        if (INTERDIT.matcher(t).find()) {
            return REPLI_INTERDIT + suite;
        }
        if (FAUSSE_CONFIRMATION.matcher(t).find()) {
            return NON_COMPRIS + suite; // « Noté » sans enregistrement
        }
        return t.contains("?") ? t : t + " " + suite; // toujours finir sur la question
    }
}

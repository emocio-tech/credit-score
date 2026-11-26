package com.creditscore.service.tools;

import com.creditscore.chat.calcul.CalculsCredit;
import com.creditscore.chat.control.ControleSaisie;
import com.creditscore.chat.DossierCredit;
import com.creditscore.service.DossierService;
import com.creditscore.chat.TypeCredit;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Tools donnés au LLM pour les crédits immobilier et auto.
 * - Le LLM propose des valeurs ; DossierService valide et enregistre.
 * - Le conversationId vient du ToolContext (jamais d'un paramètre que le LLM pourrait inventer).
 * - Tous les paramètres sont facultatifs (required = false) : Spring AI les rend obligatoires par défaut,
 *   ce qui pousserait le modèle à inventer des valeurs.
 * - Chaque tool renvoie un texte court : résultat + prochaine question, pour guider la réponse du modèle.
 */
@Component
public class CreditTools {

    private final DossierService dossiers;
    private final CalculsCredit calculs;

    public CreditTools(DossierService dossiers, CalculsCredit calculs) {
        this.dossiers = dossiers;
        this.calculs = calculs;
    }

    @Tool(description = """
            Ouvre le dossier ou change son type quand l'utilisateur indique son projet :
            IMMOBILIER pour l'achat, la construction ou les travaux d'un logement,
            AUTO pour l'achat d'une voiture ou d'une moto. À appeler avant les autres outils.""")
    public String choisirTypeCredit(
            @ToolParam(description = "IMMOBILIER ou AUTO") TypeCredit typeCredit,
            ToolContext toolContext) {
        return executer(toolContext, id -> {
            if (!ControleSaisie.typeMentionne(message(toolContext), typeCredit)) {
                throw new IllegalArgumentException("le type de crédit n'est pas précisé dans votre message");
            }
            return dossiers.choisirType(id, typeCredit);
        });
    }

    @Tool(description = """
            Enregistre les informations d'un crédit IMMOBILIER que l'utilisateur vient de donner explicitement.
            Ne remplis que les valeurs dites par l'utilisateur. N'invente et ne déduis rien.""")
    public String renseignerCreditImmobilier(
            @ToolParam(required = false, description = "Prix du bien en euros, sans symbole. 280 000 € = 280000") Double prixBien,
            @ToolParam(required = false, description = "Apport personnel en euros. 0 si l'utilisateur n'en a pas") Double apport,
            @ToolParam(required = false, description = "true si le bien est neuf, false s'il est ancien") Boolean bienNeuf,
            @ToolParam(required = false, description = "Durée de remboursement en mois. 25 ans = 300") Integer dureeMois,
            ToolContext toolContext) {
        return executer(toolContext, id -> {
            String msg = message(toolContext);
            exigerTypeMentionne(id, msg, TypeCredit.IMMOBILIER);
            Double prix = ControleSaisie.montantMentionne(msg, prixBien) ? prixBien : null;
            Double app = ControleSaisie.montantMentionne(msg, apport) ? apport : null;
            Boolean neuf = ControleSaisie.neufMentionne(msg, bienNeuf) ? bienNeuf : null;
            Integer duree = ControleSaisie.dureeMentionnee(msg, dureeMois) ? dureeMois : null;
            exigerAuMoinsUne(prix, app, neuf, duree);
            return dossiers.renseignerImmobilier(id, prix, app, neuf, duree);
        });
    }

    @Tool(description = """
            Enregistre les informations d'un crédit AUTO que l'utilisateur vient de donner explicitement.
            Ne remplis que les valeurs dites par l'utilisateur. N'invente et ne déduis rien.""")
    public String renseignerCreditAuto(
            @ToolParam(required = false, description = "Prix du véhicule à financer en euros, sans symbole. 15 000 € = 15000") Double montantVehicule,
            @ToolParam(required = false, description = "true si le véhicule est d'occasion, false s'il est neuf") Boolean vehiculeOccasion,
            @ToolParam(required = false, description = "Durée de remboursement en mois. 4 ans = 48") Integer dureeMois,
            ToolContext toolContext) {
        return executer(toolContext, id -> {
            String msg = message(toolContext);
            exigerTypeMentionne(id, msg, TypeCredit.AUTO);
            Double montant = ControleSaisie.montantMentionne(msg, montantVehicule) ? montantVehicule : null;
            Boolean occasion = ControleSaisie.occasionMentionnee(msg, vehiculeOccasion) ? vehiculeOccasion : null;
            Integer duree = ControleSaisie.dureeMentionnee(msg, dureeMois) ? dureeMois : null;
            exigerAuMoinsUne(montant, occasion, duree);
            return dossiers.renseignerAuto(id, montant, occasion, duree);
        });
    }

    @Tool(description = """
            Enregistre les informations sur les emprunteurs, communes à l'immobilier et à l'auto,
            que l'utilisateur vient de donner explicitement. N'invente et ne déduis rien.""")
    public String renseignerEmprunteurs(
            @ToolParam(required = false, description = "Nombre d'emprunteurs : 1 (seul) ou 2 (à deux)") Integer nbEmprunteurs,
            @ToolParam(required = false, description = "Revenus nets mensuels du foyer en euros") Double revenusNetsMensuels,
            @ToolParam(required = false, description = "Total des mensualités de crédits en cours en euros. 0 si aucun crédit") Double creditsEnCoursMensuels,
            ToolContext toolContext) {
        return executer(toolContext, id -> {
            String msg = message(toolContext);
            Integer nb = ControleSaisie.nbEmprunteursMentionne(msg, nbEmprunteurs) ? nbEmprunteurs : null;
            Double revenus = ControleSaisie.montantMentionne(msg, revenusNetsMensuels) ? revenusNetsMensuels : null;
            Double credits = ControleSaisie.montantMentionne(msg, creditsEnCoursMensuels) ? creditsEnCoursMensuels : null;
            exigerAuMoinsUne(nb, revenus, credits);
            return dossiers.renseignerEmprunteurs(id, nb, revenus, credits);
        });
    }

    // ---------- Mécanique commune aux tools ----------

    /**
     * Exécute une écriture sur le dossier de la conversation, puis renvoie au modèle :
     * les champs enregistrés, les montants calculés par le code et la prochaine question.
     * Une valeur invalide n'est pas enregistrée : le modèle reçoit la raison.
     */
    private String executer(ToolContext toolContext, Function<String, List<String>> ecriture) {
        String conversationId = conversationId(toolContext);
        try {
            List<String> changes = ecriture.apply(conversationId);
            DossierCredit d = dossiers.trouver(conversationId).orElseThrow();

            StringBuilder r = new StringBuilder(changes.isEmpty() ? "ok (rien de nouveau)" : "ok : " + String.join(", ", changes));
            calculs.fraisNotaireEstimes(d).ifPresent(f ->
                    r.append(" | frais de notaire estimés (calcul du système) : ").append(euros(f)));
            calculs.besoinFinancement(d).ifPresent(b ->
                    r.append(" | besoin de financement (calcul du système) : ").append(euros(b)));
            r.append(" | prochaine question : ").append(dossiers.consigne(dossiers.prochainChamp(conversationId)));
            return r.toString();
        } catch (IllegalArgumentException e) {
            dossiers.noterRefus(conversationId, e.getMessage());   // la réponse affichée sera écrite par le code
            return "valeur refusée : " + e.getMessage() + ". Explique-le simplement et repose la question.";
        }
    }

    /**
     * Message de l'utilisateur transmis par le contrôleur via .toolContext(..., "messageUtilisateur", ...).
     * Sert à vérifier que les valeurs proposées par le LLM y figurent vraiment. null = pas de vérification.
     */
    private static String message(ToolContext toolContext) {
        Object m = toolContext == null ? null : toolContext.getContext().get("messageUtilisateur");
        return m == null ? null : m.toString();
    }

    /** Le type n'est pas encore choisi : l'outil ne peut le fixer que si l'utilisateur l'a mentionné. */
    private void exigerTypeMentionne(String conversationId, String message, TypeCredit type) {
        DossierCredit d = dossiers.trouver(conversationId).orElseThrow();
        if (d.getTypeCredit() == null && !ControleSaisie.typeMentionne(message, type)) {
            throw new IllegalArgumentException("le type de crédit n'est pas précisé dans votre message");
        }
    }

    /** Les valeurs absentes du message ont été écartées : il doit en rester au moins une. */
    private static void exigerAuMoinsUne(Object... valeurs) {
        for (Object v : valeurs) if (v != null) return;
        throw new IllegalArgumentException("elle ne figure pas clairement dans votre message");
    }

    /** conversationId transmis par le contrôleur via .toolContext(...) — jamais fourni par le LLM. */
    private static String conversationId(ToolContext toolContext) {
        Object id = toolContext == null ? null : toolContext.getContext().get("conversationId");
        if (id == null) throw new IllegalStateException("conversationId absent du ToolContext");
        return id.toString();
    }

    /** Format français : 262 400 € (espaces simples, sans décimales). */
    private static String euros(BigDecimal montant) {
        DecimalFormatSymbols symboles = new DecimalFormatSymbols(Locale.FRANCE);
        symboles.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", symboles).format(montant) + " €";
    }
}
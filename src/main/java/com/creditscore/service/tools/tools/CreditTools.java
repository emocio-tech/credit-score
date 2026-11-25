package com.creditscore.service.tools.tools;

import com.creditscore.service.tools.calcul.CalculsCredit;
import com.creditscore.service.tools.dossier.DossierCredit;
import com.creditscore.service.tools.dossier.DossierService;
import com.creditscore.service.tools.dossier.TypeCredit;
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
        return executer(toolContext, id -> dossiers.choisirType(id, typeCredit));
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
        return executer(toolContext, id -> dossiers.renseignerImmobilier(id, prixBien, apport, bienNeuf, dureeMois));
    }

    @Tool(description = """
            Enregistre les informations d'un crédit AUTO que l'utilisateur vient de donner explicitement.
            Ne remplis que les valeurs dites par l'utilisateur. N'invente et ne déduis rien.""")
    public String renseignerCreditAuto(
            @ToolParam(required = false, description = "Prix du véhicule à financer en euros, sans symbole. 15 000 € = 15000") Double montantVehicule,
            @ToolParam(required = false, description = "true si le véhicule est d'occasion, false s'il est neuf") Boolean vehiculeOccasion,
            @ToolParam(required = false, description = "Durée de remboursement en mois. 4 ans = 48") Integer dureeMois,
            ToolContext toolContext) {
        return executer(toolContext, id -> dossiers.renseignerAuto(id, montantVehicule, vehiculeOccasion, dureeMois));
    }

    @Tool(description = """
            Enregistre les informations sur les emprunteurs, communes à l'immobilier et à l'auto,
            que l'utilisateur vient de donner explicitement. N'invente et ne déduis rien.""")
    public String renseignerEmprunteurs(
            @ToolParam(required = false, description = "Nombre d'emprunteurs : 1 (seul) ou 2 (à deux)") Integer nbEmprunteurs,
            @ToolParam(required = false, description = "Revenus nets mensuels du foyer en euros") Double revenusNetsMensuels,
            @ToolParam(required = false, description = "Total des mensualités de crédits en cours en euros. 0 si aucun crédit") Double creditsEnCoursMensuels,
            ToolContext toolContext) {
        return executer(toolContext, id -> dossiers.renseignerEmprunteurs(id, nbEmprunteurs, revenusNetsMensuels, creditsEnCoursMensuels));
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

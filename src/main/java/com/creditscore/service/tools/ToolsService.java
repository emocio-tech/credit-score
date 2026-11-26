package com.creditscore.service.tools;

import com.creditscore.model.Dossier;
import com.creditscore.model.SousTypeConso;
import com.creditscore.model.TypeCredit;
import com.creditscore.service.CreditScoreService;
import com.creditscore.service.DossierService;
import com.creditscore.service.HelloService;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class ToolsService {

    /**
     * Clé du {@code conversationId} dans le {@link ToolContext} (spec 001 § 4.2, CA-14). La valeur
     * est l'id du dossier ouvert par {@code /conversations/start}.
     */
    public static final String CLE_CONVERSATION_ID = "conversationId";

    private final HelloService helloService;
    private final CreditScoreService creditScoreService;
    private final DossierService dossierService;

    @Tool(description = "Says hello to a person by name")
    public String sayHello(String name) {
        return this.helloService.sayHello(name);
    }

    @Tool(description = "Gets the credit score for a given person")
    public Integer getScore(String name) {
        return this.creditScoreService.getCreditScore(name);
    }

    /**
     * Unique outil du parcours de demande de crédit — spec 001 § 7.3.
     *
     * <p>Les paramètres sont les 9 champs du § 5.1, <strong>tous facultatifs</strong> : sans cela le
     * modèle invente des valeurs pour satisfaire le schéma. Ils sont nommés en {@code snake_case}
     * parce que Spring AI construit le schéma JSON à partir des noms de paramètres Java — le contrat
     * vu par le modèle est ainsi exactement celui de la spec, cohérent avec le dossier réinjecté
     * dans le prompt.</p>
     *
     * <p>Le {@code conversationId} arrive par le {@link ToolContext} et non par le modèle : un tour
     * ne peut donc modifier que le dossier de sa propre conversation (CA-14).</p>
     *
     * @return {@code ok} si les valeurs sont enregistrées, sinon {@code valeur refusée : <raison>}
     */
    @Tool(name = "mettre_a_jour_dossier",
            description = "Enregistre les informations de la demande de crédit données par le client. "
                    + "N'appeler qu'avec les valeurs effectivement fournies par le client, sans rien inventer.")
    public String mettreAJourDossier(
            @ToolParam(required = false,
                    description = "Type de crédit : immobilier, consommation ou professionnel")
            String type_credit,
            @ToolParam(required = false,
                    description = "Crédit à la consommation choisi : pret_personnel, auto_moto, travaux, "
                            + "renouvelable, loa, regroupement ou etudiant")
            String sous_type_conso,
            @ToolParam(required = false, description = "Montant souhaité en euros (crédit à la consommation)")
            BigDecimal montant_souhaite,
            @ToolParam(required = false, description = "Prix du bien en euros (crédit immobilier)")
            BigDecimal prix_bien,
            @ToolParam(required = false, description = "Apport en euros, 0 si le client n'a pas d'apport")
            BigDecimal apport,
            @ToolParam(required = false, description = "Nombre d'emprunteurs, de 1 à 4")
            Integer nb_emprunteurs,
            @ToolParam(required = false, description = "Revenus nets du foyer, en euros par mois")
            BigDecimal revenus_nets_mensuels,
            @ToolParam(required = false,
                    description = "Total des mensualités des crédits en cours, 0 si le client n'en a aucun")
            BigDecimal credits_en_cours_mensuels,
            @ToolParam(required = false, description = "Durée souhaitée en mois, de 12 à 300 (4 ans = 48)")
            Integer duree_mois,
            ToolContext contexte) {

        TypeCredit typeCredit;
        SousTypeConso sousTypeConso;
        try {
            typeCredit = TypeCredit.depuisCode(type_credit);
            sousTypeConso = SousTypeConso.depuisCode(sous_type_conso);
        } catch (IllegalArgumentException codeInconnu) {
            return "valeur refusée : " + codeInconnu.getMessage();
        }

        Dossier partiel = new Dossier(typeCredit, sousTypeConso, montant_souhaite, prix_bien, apport,
                null, nb_emprunteurs, revenus_nets_mensuels, credits_en_cours_mensuels, duree_mois);

        return this.dossierService.mettreAJour(dossierId(contexte), partiel).messagePourLlm();
    }

    /**
     * Dossier visé par ce tour : le {@code conversationId} porté par le contexte d'outil, posé par
     * le contrôleur à chaque tour, qui est l'id du dossier (spec 001 § 4).
     *
     * <p>Il ne vient jamais du modèle : celui-ci ne peut donc pas écrire dans le dossier d'une autre
     * conversation (CA-14).</p>
     */
    private static Long dossierId(ToolContext contexte) {
        Object conversationId = contexte.getContext().get(CLE_CONVERSATION_ID);
        if (conversationId == null) {
            throw new IllegalStateException(
                    "conversationId absent du ToolContext : le contrôleur doit le passer à chaque tour");
        }
        if (conversationId instanceof Long id) {
            return id;
        }
        try {
            return Long.valueOf(conversationId.toString());
        } catch (NumberFormatException pasUnId) {
            throw new IllegalStateException(
                    "conversationId invalide : attendu l'id du dossier rendu par /conversations/start");
        }
    }
}

package com.creditscore.service;

import com.creditscore.chat.TypeCredit;
import com.creditscore.chat.control.ControleSaisie;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Lit directement, sans LLM, les réponses simples à la question en cours :
 * « neuf », « seul », « 400 000 », « 20 ans », « pas d'apport », « crédit immobilier »…
 * Si la réponse est claire, elle est enregistrée et le LLM n'est pas appelé (réponse fiable, instantanée,
 * zéro token). Sinon (plusieurs informations, question, phrase ambiguë), le contrôleur appelle le LLM.
 *
 *
 * <p>Usage dans le contrôleur :</p>
 * <pre>
 *   Map&lt;String, Object&gt; avant = etatChatService.instantane(id);
 *   if (saisieDirecte.traiter(id, message)) return etatChatService.construire(id, "", avant);
 *   … sinon appel au LLM …
 * </pre>
 */
@Service
public class SaisieDirecteService {

    private final DossierService dossiers;

    public SaisieDirecteService(DossierService dossiers) {
        this.dossiers = dossiers;
    }

    /** @return true si la réponse a été traitée par le code (enregistrée ou refusée), false s'il faut appeler le LLM. */
    public boolean traiter(String conversationId, String message) {
        String champ = dossiers.prochainChamp(conversationId);
        if (champ == null || message == null || message.isBlank()) {
            return false;
        }
        boolean immo = dossiers.trouver(conversationId).orElseThrow().getTypeCredit() != TypeCredit.AUTO;

        try {
            switch (champ) {
                case "type_credit" -> {
                    Optional<TypeCredit> t = ControleSaisie.lireType(message);
                    if (t.isEmpty()) {
                        return false;
                    }
                    dossiers.choisirType(conversationId, t.get());
                }
                case "bien_neuf" -> {
                    Optional<Boolean> v = ControleSaisie.lireNeuf(message);
                    if (v.isEmpty()) {
                        return false;
                    }
                    dossiers.renseignerImmobilier(conversationId, null, null, v.get(), null);
                }
                case "vehicule_occasion" -> {
                    Optional<Boolean> v = ControleSaisie.lireOccasion(message);
                    if (v.isEmpty()) {
                        return false;
                    }
                    dossiers.renseignerAuto(conversationId, null, v.get(), null);
                }
                case "nb_emprunteurs" -> {
                    Optional<Integer> v = ControleSaisie.lireNbEmprunteurs(message);
                    if (v.isEmpty()) {
                        return false;
                    }
                    dossiers.renseignerEmprunteurs(conversationId, v.get(), null, null);
                }
                case "duree_mois" -> {
                    Optional<Integer> v = ControleSaisie.lireDuree(message, immo);
                    if (v.isEmpty()) {
                        return false;
                    }
                    if (immo) {
                        dossiers.renseignerImmobilier(conversationId, null, null, null, v.get());
                    } else {
                        dossiers.renseignerAuto(conversationId, null, null, v.get());
                    }
                }
                case "prix_bien", "apport", "montant_vehicule", "revenus_nets_mensuels", "credits_en_cours_mensuels" -> {
                    if (ControleSaisie.estNegatif(message)) {
                        throw new IllegalArgumentException("le montant ne peut pas être négatif");
                    }
                    Optional<Double> v = ControleSaisie.lireMontant(message);
                    if (v.isEmpty()) {
                        return false;
                    }
                    enregistrerMontant(conversationId, champ, v.get());
                }
                default -> {
                    return false;
                }
            }
            return true;
        } catch (IllegalArgumentException e) {
            dossiers.noterRefus(conversationId, e.getMessage());   // affiché par EtatChatService
            return true;
        }
    }

    private void enregistrerMontant(String id, String champ, double v) {
        switch (champ) {
            case "prix_bien" -> dossiers.renseignerImmobilier(id, v, null, null, null);
            case "apport" -> dossiers.renseignerImmobilier(id, null, v, null, null);
            case "montant_vehicule" -> dossiers.renseignerAuto(id, v, null, null);
            case "revenus_nets_mensuels" -> dossiers.renseignerEmprunteurs(id, null, v, null);
            case "credits_en_cours_mensuels" -> dossiers.renseignerEmprunteurs(id, null, null, v);
            default -> throw new IllegalStateException(champ);
        }
    }
}

package com.creditscore.service;

import com.creditscore.model.ChampDossier;
import com.creditscore.model.Dossier;
import com.creditscore.repository.DossierRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Règles de mise à jour du dossier — spec 001 § 5.2.
 *
 * <p>« Le code pilote, le LLM formule » (§ 2) : toute valeur proposée par le modèle passe ici, est
 * validée champ par champ sur le dossier fusionné, et n'est enregistrée que si l'ensemble est
 * valide. Les valeurs calculées (frais de notaire) sont posées par le backend, jamais par le
 * modèle.</p>
 *
 * <p>Seule classe du projet sans {@code @RequiredArgsConstructor} : son constructeur porte un
 * {@code @Value}. Recopier cette annotation sur le champ ferait de celui-ci un second point
 * d'injection, et Spring écrirait le champ {@code final} par réflexion — ce que le JDK 27
 * signale déjà et bloquera.</p>
 */
@Service
public class DossierPersistenceService {

    private final DossierRepository depot;
    private final BigDecimal tauxFraisNotaire;

    public DossierPersistenceService(DossierRepository depot,
                          @Value("${creditscore.frais-notaire.taux:0.08}") BigDecimal tauxFraisNotaire) {
        this.depot = depot;
        this.tauxFraisNotaire = tauxFraisNotaire;
    }

    /**
     * Dossier de cet identifiant, vide si l'identifiant est absent ou inconnu (§ 4.7 :
     * {@code 404}).
     *
     * <p>{@code ofNullable} absorbe l'absence d'identifiant : sans lui, {@code findById(null)}
     * lèverait {@code InvalidDataAccessApiUsageException} avant même qu'un {@code Optional}
     * existe, et aucun {@code orElse} ne pourrait le rattraper. {@code flatMap} n'interroge donc
     * la base que s'il y a un identifiant.</p>
     */
    public Optional<Dossier> trouver(Long dossierId) {
        return Optional.ofNullable(dossierId).flatMap(depot::findById);
    }



    /**
     * Enregistre un dossier sans savoir s'il existe déjà : c'est l'{@code id} qu'il porte qui
     * tranche. Absent, le dossier est créé ; présent, les valeurs renseignées sont fusionnées dans
     * le dossier existant.
     *
     * <p>Même traitement dans les deux cas (§ 5.2) : les champs laissés à {@code null} ne
     * remplacent rien, les frais de notaire sont recalculés par le backend, et l'ensemble du
     * dossier est validé avant toute écriture.</p>
     *
     * <p>Pour viser un dossier existant, construire le dossier partiel puis l'identifier avec
     * {@link Dossier#avecId(Long)} — l'{@code id} n'a pas de setter, il ne s'attrape pas par
     * mégarde.</p>
     *
     * <p>Un {@code id} qui ne correspond à aucun dossier ne fait pas échouer l'appel : le dossier
     * est créé. Il reçoit alors <strong>un nouvel identifiant</strong>, généré par la base, et non
     * celui qui était demandé — c'est la contrepartie d'une clé {@code IDENTITY}. L'appelant doit
     * donc lire l'{@code id} du dossier renvoyé plutôt que réutiliser celui qu'il a transmis.</p>
     *
     * @param dossier valeurs à enregistrer, l'{@code id} désignant la cible s'il est renseigné
     * @return l'entité enregistrée, dont l'{@code id} généré par la base en cas de création
     * @throws IllegalArgumentException si une valeur viole une contrainte, avec la raison en clair
     *                                  pour message : rien n'est alors enregistré
     */
    @Transactional
    public Dossier creerOuMettreAJour(Dossier dossier) {
        Dossier cible = trouver(dossier.getId()).orElseGet(Dossier::new);
        return  fusionnerEtEnregistrer(cible, dossier);


    }

    /**
     * Fusionne les valeurs proposées pour un tour de conversation, puis valide et enregistre.
     *
     * <p>Même traitement que {@link #creerOuMettreAJour(Dossier)}, mais pour le tool : un refus
     * n'est pas une exception, c'est une réponse à formuler au client (CA-05).</p>
     *
     * <p>Un identifiant inconnu ne fait pas échouer le tour : un dossier neuf est créé. Il reçoit
     * alors un nouvel identifiant, que la conversation en cours ne connaîtra pas — le tour suivant
     * repartira donc d'un dossier vide. C'est au contrôleur de refuser une conversation inconnue
     * avant d'appeler le modèle (CA-13, § 4.7).</p>
     *
     * @param dossierId dossier concerné, c'est-à-dire la conversation en cours
     * @param partiel   valeurs proposées à ce tour, les autres champs à {@code null}
     * @return le résultat à renvoyer au modèle, avec les champs réellement modifiés
     */

    /**
     * Cœur du § 5.2, commun aux deux points d'entrée : fusion dans la cible → recalcul des frais
     * de notaire → validation de <strong>tous</strong> les champs → enregistrement.
     *
     * <p>{@link Dossier#fusionner(Dossier)} travaille sur une nouvelle instance : l'entité stockée
     * n'est touchée qu'une fois la validation passée, donc à la première valeur hors bornes rien
     * n'est enregistré.</p>
     *
     * <p>Le refus est une valeur de retour et non une exception : au tour de chat il doit devenir
     * une phrase adressée au client (CA-05), ailleurs une erreur. C'est à l'appelant de trancher.</p>
     *
     * @return la raison du refus, en clair, ou {@code null} si le dossier a été enregistré
     */
    private Dossier fusionnerEtEnregistrer(Dossier cible, Dossier partiel) {
        Dossier fusionne = cible.fusionner(partiel);
        fusionne.appliquerFraisNotaire(tauxFraisNotaire);
        cible.appliquer(fusionne);
        return depot.save(cible);

    }

    /**
     * Première contrainte violée dans le dossier fusionné, ou {@code null} s'il est valide.
     * Les bornes sont portées par {@link ChampDossier} : aucune règle n'est dupliquée ici.
     */




}

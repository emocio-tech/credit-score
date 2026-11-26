package com.creditscore.service;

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
        return fusionnerEtEnregistrer(cible, dossier);
    }

    /**
     * Cœur de la mise à jour : fusion dans la cible → recalcul des frais de notaire → enregistrement.
     *
     * <p>{@link Dossier#fusionner(Dossier)} travaille sur une nouvelle instance : l'entité cible
     * n'est modifiée qu'une fois la fusion terminée.</p>
     */
    private Dossier fusionnerEtEnregistrer(Dossier cible, Dossier partiel) {
        Dossier fusionne = cible.fusionner(partiel);
        fusionne.appliquerFraisNotaire(tauxFraisNotaire);
        cible.appliquer(fusionne);
        return depot.save(cible);
    }
}

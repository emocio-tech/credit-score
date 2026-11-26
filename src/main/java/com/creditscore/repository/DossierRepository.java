package com.creditscore.repository;

import com.creditscore.model.Dossier;
import org.springframework.data.repository.CrudRepository;

/**
 * Accès aux dossiers — Spring Data fournit l'implémentation au démarrage.
 *
 * <p>L'interface est vide : la clé du dossier est aussi l'identifiant de la conversation
 * (spec 001 § 4), donc tous les accès passent par la clé primaire et les méthodes héritées
 * suffisent — {@code save}, {@code findById}, {@code deleteById}, {@code count}.</p>
 *
 * <p>{@link CrudRepository} plutôt que {@code JpaRepository} : ni tri, ni pagination, ni écriture
 * par lot ne sont utilisés ici, et ce qui n'est pas exposé ne peut pas être appelé par erreur.</p>
 */
public interface DossierRepository extends CrudRepository<Dossier, Long> {
}

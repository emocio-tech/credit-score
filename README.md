# credit-score

Backend d'un **chat de demande de crédit** (Spring Boot 3.3 + Spring AI 1.0). L'assistante virtuelle **Marie** guide l'emprunteur question par question (crédit immobilier ou crédit auto), construit son dossier, puis l'enregistre en base H2. Un second volet permet d'**extraire le texte des pièces justificatives** (OCR par modèle de vision).

> Principe directeur : **« le code pilote, le LLM formule »**. Le code décide de la prochaine question, valide chaque valeur, calcule les montants et écrit les messages de confirmation. Le LLM sert à comprendre les réponses en langage libre, à répondre aux questions de l'utilisateur et à reformuler.

## Sommaire

1. [Prérequis et lancement](#prérequis-et-lancement)
2. [API](#api)
3. [Architecture](#architecture)
4. [Comment fonctionne l'agent conversationnel](#comment-fonctionne-lagent-conversationnel)
5. [Les tools utilisés avec l'agent](#les-tools-utilisés-avec-lagent)
6. [Parcours et validations](#parcours-et-validations)
7. [Enregistrement en base H2](#enregistrement-en-base-h2)
8. [Pièces justificatives (documents)](#pièces-justificatives-documents)
9. [Tests](#tests)
10. [Limites connues](#limites-connues)

---

## Prérequis et lancement

| Outil | Version |
|-------|---------|
| Java | 17+ (`java.version` du pom ; les tests passent aussi sur JDK 25) |
| Maven | 3.9+ |
| jq *(pour `test-llm.sh`)* | any |

| Variable d'environnement | Description |
|--------------------------|-------------|
| `LLM_KEY` | Clé d'API du fournisseur LLM |
| `LLM_BASE_PATH` | URL de base du fournisseur (ici un proxy LiteLLM → Bedrock, modèle `nova-lite`) |

**IntelliJ** : *Run → Edit Configurations… → Application*, main class `com.creditscore.CreditScoreApplication`, program arguments `--spring.profiles.active=dev`, variables `LLM_KEY=...;LLM_BASE_PATH=...`.

Le serveur démarre sur `http://localhost:8080`. Swagger UI : <http://localhost:8080/swagger-ui.html> (spec JSON : `/v3/api-docs`).

---

## API

| Méthode | Chemin | Rôle |
|---------|--------|------|
| `POST` | `/api/conversations/start` | Crée la conversation et le dossier, renvoie l'accueil de Marie |
| `POST` | `/api/conversations/{conversationId}/messages` | Envoie une réponse de l'utilisateur (corps JSON `{"message": "..."}`) |
| `GET` | `/api/documents/init` | Liste des pièces justificatives attendues, par type de crédit |
| `POST` | `/api/documents` | Upload multipart (`file` : jpeg, png ou pdf) → texte extrait (OCR) |
| `GET` | `/api/stats/tokens` | Consommation de tokens et quotas (rate limit) |

### Réponse du chat : `EtatChat`

Chaque tour renvoie le même objet, **construit par le code** (le LLM ne produit jamais ce JSON) :

```json
{
  "conversationId": "b1c2…",
  "content": "Noté : prix du bien 400 000 €. Frais de notaire estimés : 32 000 €, besoin de financement : 432 000 €. Quel est le montant de votre apport personnel ? …",
  "champsAjoutes": ["prix_bien"],
  "suggestions": ["Pas d'apport"],
  "dossier": { "type_credit": "immobilier", "prix_bien": 400000.0, "frais_notaire_estimes": 32000, "besoin_financement": 432000, "...": null },
  "completude": 20,
  "termine": false
}
```

| Champ | Usage côté front |
|-------|------------------|
| `content` | Bulle de l'assistant |
| `champsAjoutes` | Pastille « Ajouté au dossier » (champs modifiés pendant ce tour) |
| `suggestions` | Boutons de réponse rapide ; un clic **envoie le libellé comme message** |
| `dossier` | Panneau « Votre dossier » (clés en snake_case + montants calculés) |
| `completude` | Barre de progression (0–100) |
| `termine` | `true` quand tous les champs du parcours sont remplis |

### Tester en ligne de commande

```bash
./test-llm.sh "<message>" <conversationId>
```

Le script envoie un JSON sur `/api/conversations/<conversationId>/messages`. L'`id` à utiliser est le `conversationId` renvoyé par `/api/conversations/start`.

---

## Architecture

```
┌──────────┐   HTTP/JSON    ┌──────────────────────────┐
│  Front   │ ─────────────▶ │ ConversationController   │  (fin : relaie vers le service)
└──────────┘                └────────────┬─────────────┘
                                         ▼
                            ┌──────────────────────────┐
                            │   ConversationService    │  orchestration d'un tour
                            └──────────┬───────────┬───┘
                                       │           └─────────────────────┐
                                       ▼                                 ▼
                ┌───────────────────────┐          ┌─────────────────────┐
                │ ChatClient (Spring AI)│          │   EtatChatService   │
                │ + mémoire de conv.    │          │ construit EtatChat, │
                │ + tools               │          │ écrit « Noté : … »  │
                └───────────┬───────────┘          └──────────┬──────────┘
                            │ appelle                         │
                   ┌────────┴─────────┐                       │
                   ▼                  ▼                       │
           ┌─────────────┐   ┌──────────────────┐             │
           │ CreditTools │   │ PersistenceTools │             │
           │ (4 tools)   │   │ (1 tool, H2)     │             │
           └──────┬──────┘   └──────┬───────────┘             │
                  ▼                 ▼                         ▼
┌─────────────────────────────────┐  ┌────────────────────────┐  ┌──────────────┐
│ DossierService (en mémoire)     │  │ DossierPersistenceSvc  │  │CalculsCredit │
│ validation, parcours, questions │  │ JPA → H2               │  │frais notaire,│
│ boutons, consignes              │  │ (model.Dossier)        │  │besoin financ.│
└─────────────────────────────────┘  └────────────────────────┘  └──────────────┘
```

### Deux modèles de dossier parallèles

| | Dossier de **chat** | Dossier **persisté** |
|--|---------------------|----------------------|
| Classe | `chat.DossierCredit` (+ `chat.TypeCredit` : `IMMOBILIER`, `AUTO`) | `model.Dossier` (+ `model.TypeCredit` : `IMMOBILIER`, `CONSOMMATION`, `PROFESSIONNEL`, `SousTypeConso`) |
| Stockage | Mémoire (`ConcurrentHashMap` dans `DossierService`), clé = `conversationId` (UUID) | Base H2 (`DossierRepository`, table `dossier`, schéma recréé à chaque démarrage) |
| Rôle | État de la conversation en cours : source de vérité du parcours | Archivage du dossier une fois complet |
| Passerelle | Le crédit auto du chat devient `CONSOMMATION` + `sous_type_conso = auto_moto` en base | |

### Rôle de chaque classe

| Classe | Rôle |
|--------|------|
| `ConversationController` | Deux routes, aucune logique |
| `ConversationService` | Orchestre un tour : appel du LLM (toujours) → construction de la réponse → enregistrement en base si complet. Gère la mémoire de conversation et le décompte de tokens |
| `DossierService` | Source de vérité du dossier de chat : écritures **validées**, parcours, prochain champ, complétude, question affichée, boutons, consigne donnée au LLM |
| `ControleSaisie` | Vérifie qu'une valeur proposée par le LLM figure réellement dans le message de l'utilisateur |
| `EtatChatService` | Construit le `EtatChat`. Écrit lui-même la confirmation « Noté : … » et les refus ; contrôle le texte du LLM |
| `CalculsCredit` | Calculs financiers, **jamais** faits par le LLM ni exposés en tool |
| `CreditTools` | 4 tools du LLM pour remplir le dossier de chat |
| `PersistenceTools` | 1 tool du LLM (`mettre_a_jour_dossier`) pour écrire en base |
| `DossierPersistenceService` | Fusion + validation + frais de notaire + `save` JPA |
| `DocumentController` / `DocumentService` | Liste des pièces et OCR |
| `TokenUsageService`, `RateLimitInterceptor`, `TokenStatsController` | Statistiques de tokens et en-têtes de quota renvoyés par le fournisseur |
| `LlmConfiguration` | Bean `ChatClient` + intercepteur HTTP de rate limit |

---

## Comment fonctionne l'agent conversationnel

### Démarrage : `POST /api/conversations/start`

1. Un `conversationId` (UUID) est généré et un dossier vide est créé en mémoire.
2. Le LLM génère l'accueil à partir du prompt système (`src/main/resources/prompt/system-prompt.md`) : **aucun tool** n'est disponible à cette étape.
3. La réponse contient l'accueil, les boutons « Crédit immobilier » / « Crédit auto » et `completude: 0`.

### Un tour : `POST /api/conversations/{id}/messages`

```mermaid
flowchart TD
    A[Message de l'utilisateur] --> B[instantané du dossier<br/>avant le tour]
    B --> D[Appel du LLM<br/>avec CreditTools + PersistenceTools]
    D --> R{Réponse à la question en cours<br/>et rien enregistré ni refusé ?}
    R -- oui --> D2[Relance unique du LLM<br/>avec rappel d'appeler le tool]
    R -- non --> E
    D2 --> E[EtatChatService.construire<br/>compare avant / après]
    E --> F{Dossier complet<br/>et pas encore enregistré ?}
    F -- oui --> G[Appel LLM dédié :<br/>mettre_a_jour_dossier → H2]
    F -- non --> H[Réponse EtatChat]
    G --> H
```

#### Étape 1 — Appel du LLM (à chaque message)

Tout message de l'utilisateur passe **toujours** par le LLM, y compris les réponses simples (bouton, montant, durée, « Aucun crédit »). Le LLM comprend la réponse et enregistre la valeur via les tools ; le code la contrôle et la valide.

`ConversationService.demanderAuLlm` appelle le `ChatClient` avec :

- le **prompt système** + une ligne `PROCHAINE QUESTION (état actuel du dossier : …) : <consigne>`, qui indique au modèle quoi demander et **quel tool** utiliser pour enregistrer la réponse ;
- la **mémoire de conversation** (`MessageChatMemoryAdvisor` + `MessageWindowChatMemory`, en mémoire, clé = `conversationId`) ;
- les tools `CreditTools` et `PersistenceTools` ;
- un `ToolContext` contenant le `conversationId` et le message de l'utilisateur — **le LLM ne fournit jamais l'identifiant de conversation**, il ne peut donc modifier que son propre dossier.

Quand le modèle appelle un tool de `CreditTools`, la valeur proposée est d'abord **contrôlée** (`ControleSaisie` : elle doit figurer dans le message de l'utilisateur), puis **validée** par `DossierService`. Le tool renvoie au modèle un texte court : champs enregistrés, montants calculés par le code, et prochaine question ; ou `valeur refusée : <raison>`.

#### Relance du LLM s'il n'enregistre rien

Si le message répond à la question en cours (pas de `?`) et que le LLM a répondu **sans enregistrer ni valeur ni refus**, `ConversationService` le **relance une seule fois** avec un rappel explicite ajouté au prompt (« appelle maintenant l'outil indiqué… ; "pas d'apport" = 0, "aucun crédit" = 0 »). Un avertissement est écrit dans les logs. La relance n'utilise pas la mémoire (le message de l'utilisateur n'y est pas dupliqué). Le code n'enregistre jamais la valeur lui-même : si le LLM échoue encore, rien n'est enregistré et le texte du LLM est contrôlé comme d'habitude (étape suivante).

#### Étape 2 — Construction de la réponse (`EtatChatService`)

Le code compare le dossier **avant** et **après** le tour :

| Situation | Texte affiché (`content`) |
|-----------|---------------------------|
| Des champs ont changé | **Écrit par le code** : « Noté : … » + frais de notaire / besoin de financement si pertinent + question suivante |
| Une valeur a été refusée | **Écrit par le code** : « Je n'ai pas pu enregistrer cette information : <raison>. » + question |
| Rien n'a changé | Texte du LLM, **contrôlé** (voir ci-dessous) |

Contrôles sur le texte du LLM : texte vide ou « Noté / enregistré » sans enregistrement réel → « Je n'ai pas bien compris votre réponse. » ; sujets interdits (éligibilité, score, taux d'endettement, accord/refus, garantie…) → renvoi vers le courtier ; sinon le texte est conservé et complété par la question si elle manque.

Cela garantit que l'assistant **ne peut pas annoncer « Noté » sans avoir réellement enregistré**, ni recopier des montants périmés.

#### Étape 3 — Enregistrement en base (dossier complet)

Voir [Enregistrement en base H2](#enregistrement-en-base-h2).

### Garde-fous du prompt système

Le prompt interdit notamment de : annoncer qu'un crédit sera accepté/refusé, parler de score ou de solvabilité, calculer une mensualité ou un taux, recommander un produit, demander des données personnelles (nom, RIB, carte). Il impose de ne renseigner que ce que l'utilisateur vient de dire, de ne jamais juger une valeur, et de répondre par une phrase fixe quand la prochaine question vaut `AUCUNE`.

---

## Les tools utilisés avec l'agent

Il y a **5 tools** exposés au LLM, dans deux classes. Les paramètres sont tous **facultatifs** (`required = false`) : sinon Spring AI les rend obligatoires et pousse le modèle à inventer des valeurs.

### `CreditTools` — remplir le dossier de chat (en mémoire)

| Tool | Paramètres | Quand le LLM l'appelle |
|------|------------|------------------------|
| `choisirTypeCredit` | `typeCredit` (`IMMOBILIER` \| `AUTO`) | L'utilisateur indique son projet. À appeler avant les autres |
| `renseignerCreditImmobilier` | `prixBien`, `apport`, `bienNeuf`, `dureeMois` | Réponse sur le prix, l'apport (0 si « pas d'apport »), neuf/ancien, la durée (25 ans = 300) |
| `renseignerCreditAuto` | `montantVehicule`, `vehiculeOccasion`, `dureeMois` | Réponse sur le prix du véhicule, neuf/occasion, la durée |
| `renseignerEmprunteurs` | `nbEmprunteurs`, `revenusNetsMensuels`, `creditsEnCoursMensuels` | Seul/à deux, revenus nets mensuels du foyer, mensualités de crédits en cours (0 si aucun) |

Chaque appel passe par : `ControleSaisie` (la valeur est-elle dans le message ?) → `DossierService` (validation) → réponse au LLM.

### `PersistenceTools` — enregistrer en base

| Tool | Paramètres | Effet |
|------|------------|-------|
| `mettre_a_jour_dossier` | `type_credit`, `sous_type_conso`, `montant_souhaite`, `prix_bien`, `apport`, `nb_emprunteurs`, `revenus_nets_mensuels`, `credits_en_cours_mensuels`, `duree_mois` (snake_case) | Crée ou met à jour la ligne `dossier` en H2 (frais de notaire recalculés par le backend) |

### Quel tool à quel moment ?

| Moment | Tools disponibles |
|--------|-------------------|
| `start` (accueil) | Aucun |
| Chaque message de l'utilisateur (réponse simple ou question libre) | `CreditTools` + `PersistenceTools` |
| Relance (le LLM n'a rien enregistré) | `CreditTools` + `PersistenceTools`, avec un rappel dans le prompt, sans mémoire |
| Dossier complet (appel dédié, une seule fois) | `PersistenceTools` uniquement (`mettre_a_jour_dossier`) |

> Le prompt système ne demande au LLM d'utiliser que les outils de `CreditTools` pendant la conversation ; `mettre_a_jour_dossier` est destiné à l'appel d'enregistrement final.

---

## Parcours et validations

Ordre des questions (premier champ manquant du parcours) :

| Étape | Immobilier | Auto |
|-------|-----------|------|
| 1 | `type_credit` | `type_credit` |
| 2 | `prix_bien` | `montant_vehicule` |
| 3 | `apport` | `vehicule_occasion` |
| 4 | `bien_neuf` | `duree_mois` |
| 5 | `duree_mois` | `nb_emprunteurs` |
| 6 | `nb_emprunteurs` | `revenus_nets_mensuels` |
| 7 | `revenus_nets_mensuels` | `credits_en_cours_mensuels` |
| 8 | `credits_en_cours_mensuels` | |

Tant que le type n'est pas choisi, le parcours est celui de l'immobilier. `completude` = champs remplis / champs du parcours.

Règles de validation (`DossierService`) : montants non négatifs ; apport ≤ prix du bien ; durée immobilier entre 60 et 300 mois ; auto : prix entre 200 € et 75 000 €, durée entre 6 et 96 mois ; 1 à 4 emprunteurs. Toutes les valeurs d'un appel sont validées **avant** toute écriture (tout ou rien).

Calculs (`CalculsCredit`) : frais de notaire = prix × 8 % (ancien, par défaut) ou × 2,5 % (neuf) ; besoin de financement = prix + frais − apport (immobilier, minimum 0) ou prix du véhicule (auto).

---

## Enregistrement en base H2

Quand `termine` passe à `true`, `ConversationService.enregistrerSiComplet` (une seule fois par conversation) :

1. fait un **appel LLM dédié** : prompt système = état du dossier, consigne = « appelle `mettre_a_jour_dossier` en recopiant ces valeurs », `PersistenceTools` comme seul outil, sans mémoire de conversation ;
2. l'exécution automatique des tools de Spring AI est **désactivée** (`internalToolExecutionEnabled(false)`) ; c'est `executerOutils` qui exécute l'appel demandé par le LLM avec un `ToolContext` contenant le `conversationId` ;
3. `PersistenceTools.mettreAJourDossier` convertit les paramètres en `model.Dossier` et appelle `DossierPersistenceService.creerOuMettreAJour` : fusion, validation, frais de notaire, `save` JPA. Une map `conversationId → id H2` garantit qu'un nouvel appel **met à jour la même ligne** au lieu d'en créer une autre.

Si le LLM n'appelle pas l'outil ou si l'écriture échoue, l'erreur est loguée (`Enregistrement du dossier … impossible` / `le LLM n'a pas appelé l'outil …`) et **un nouvel essai a lieu au message suivant**.

> Le paramètre `tool_choice` (forcer l'appel d'un tool) n'est pas utilisé : le proxy LiteLLM / Bedrock Nova le refuse (HTTP 400). Le LLM est donc « fortement incité » mais pas contraint.

---

## Pièces justificatives (documents)

- `GET /api/documents/init` renvoie, pour `auto` et `immobilier`, la liste des pièces (`code`, libellé, nombre attendu, obligatoire ou non). Exemples : pièce d'identité, bulletins de salaire, avis d'imposition, relevés de compte, justificatif d'apport et compromis de vente (immobilier) ; RIB, justificatif de domicile, bon de commande du véhicule, carte grise (auto).
- `POST /api/documents` (multipart, champ `file`, types acceptés : `image/jpeg`, `image/png`, `application/pdf`) renvoie `{"text": "..."}`.

Fonctionnement de l'OCR (`DocumentService`) : une image est envoyée telle quelle au modèle de vision ; un PDF est rendu **page par page en PNG à 300 DPI** (PDFBox), chaque page est envoyée au modèle, et les textes sont concaténés avec un séparateur de page. Le modèle renvoie les champs en **YAML** (clés en snake_case). Cette partie n'utilise **aucun tool** : c'est un simple appel au modèle avec une image.

---

## Statistiques de tokens

`TokenUsageService.record` est appelé après chaque appel LLM du chat. `RateLimitInterceptor` lit les en-têtes `x-ratelimit-*` renvoyés par le fournisseur. Le tout est exposé par `GET /api/stats/tokens`.

---

## Tests

```bash
mvn test
```

- `ConversationControllerTest` : `ChatClient` simulé, services réels (appel LLM systématique, relance si le LLM n'enregistre rien, enregistrement en base une seule fois, mise à jour du même dossier).
- Les autres tests unitaires des services.

Le pom fixe `byte-buddy.version` à 1.17.8, nécessaire pour que Mockito simule des classes concrètes sur Java 25.

---

## Limites connues

- Les dossiers de chat et la mémoire de conversation sont **en mémoire** : ils sont perdus au redémarrage.
- `bien_neuf` et `vehicule_occasion` ne sont **pas persistés** en base (pas de colonne correspondante).
- Les frais de notaire en base sont calculés à 8 % (`creditscore.frais-notaire.taux`), alors que le chat distingue neuf (2,5 %) et ancien (8 %).
- L'`id` H2 (`Long`) n'est pas relié au `conversationId` (UUID) autrement que par la map en mémoire de `PersistenceTools`.
- Sans `tool_choice`, l'appel du tool d'enregistrement dépend du comportement du modèle (réessayé au message suivant en cas d'échec).
- Toute réponse passe par le LLM, sans saisie directe par le code : si le modèle n'appelle pas le tool, même après la relance unique, la valeur n'est pas enregistrée et la question est reposée. La fiabilité dépend du modèle configuré (voir les avertissements « relance » dans les logs).

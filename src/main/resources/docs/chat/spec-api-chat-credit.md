# Spec 001 — API backend du chat de demande de crédit

| | |
|---|---|
| Statut | Brouillon v0.2 — à valider (routes `/conversations`, API sur localhost:8080) |
| Date | 25/11/2026 |
| Périmètre | Étape 1 du parcours emprunteur : le chat avec l'assistant IA |
| Consommateur | Front Angular (`credit-score-angular`) |
| Contrat machine | `openapi.yaml` (même dossier) — fait foi en cas d'écart avec ce document |

---

## 1. Objectif

Permettre à un emprunteur de décrire sa demande de crédit en conversation avec un assistant IA.
L'API pilote la conversation, appelle le LLM, construit un **dossier structuré** et le met à disposition
du front et, à la fin de l'étape, des étapes suivantes (pièces justificatives, récap, envoi au courtier).

Le front **n'appelle jamais le LLM** : il consomme uniquement cette API.

---

## 2. Principes non négociables

1. **Le code pilote, le LLM formule.** L'ordre des questions, les boutons de réponse rapide et la complétude sont calculés par le backend. Le LLM extrait les informations des messages et rédige les réponses.
2. **Le LLM ne calcule rien et ne décide rien** : pas de mensualité, de taux, d'endettement, ni d'avis sur l'accord du crédit.
3. **Toute valeur proposée par le LLM est validée par le code** avant enregistrement (§ 5.2). Une valeur invalide n'est jamais enregistrée.
4. **La clé du LLM reste côté backend**, en variable d'environnement. Jamais dans le code, Git, les logs ou les réponses.
5. **Pas de données personnelles dans les logs.** Le raisonnement du modèle (`reasoning_content`, `thinking_blocks`) n'est jamais renvoyé au front.

---

## 3. Architecture

```
Angular (localhost:4200) ──HTTP/JSON──▶ API Chat Spring Boot + Spring AI (localhost:8080) ──▶ Proxy LiteLLM ──▶ Bedrock · nova-lite
   │                                        │
   └─ conversationId en sessionStorage      └──▶ Mémoire de conversation + dossiers (en mémoire en v0 → PostgreSQL)
```

Le front appelle uniquement l'API sur `http://localhost:8080/api`. La configuration du LLM est gérée par le backend.

---

## 4. Endpoints

Base : **`http://localhost:8080/api`**. Corps et réponses en JSON UTF-8. Les champs de premier niveau sont en `camelCase`
(comme le contrôleur Spring) ; les champs du dossier restent en `snake_case` (partagés avec le catalogue et la spec 002).

| Méthode | Route | Rôle | Appelle le LLM |
|---|---|---|---|
| `POST` | `/conversations/start` | **Initialise la conversation** : crée le `conversationId` et renvoie le **premier message de l'assistant** | Non |
| `POST` | `/conversations/{conversationId}/messages` | Envoie **chaque message suivant** de l'utilisateur, renvoie la réponse de l'assistant | Oui |
| `GET` | `/dossiers/{conversationId}` | Renvoie le dossier complet en JSON (pour les étapes suivantes) | Non |
| `POST` | `/dossiers/{conversationId}/valider-chat` | Clôture l'étape chat quand le dossier est complet | Non |

Le `conversationId` sert aussi d'identifiant du dossier : c'est la même valeur dans toutes les routes (y compris celles de la spec 002).

### 4.1 `POST /conversations/start` — initialiser la conversation

Appelé par le front **à l'arrivée sur la page du chat**, quand aucun `conversationId` n'est stocké (§ 4.4). Pas de corps.

```http
POST http://localhost:8080/api/conversations/start
```

Réponse `201` :
```json
{
  "conversationId": "6f1c2e9a-4b7d-4c1e-9a55-2d0f8e7b3c10",
  "content": "Bonjour, je suis Marie, votre assistante virtuelle. Je vais vous aider à préparer votre demande de crédit. Quel projet souhaitez-vous financer ?",
  "suggestions": ["Achat immobilier", "Crédit à la consommation", "Besoin professionnel"],
  "dossier": { "type_credit": null, "sous_type_conso": null, "montant_souhaite": null, "...": null },
  "completude": 0,
  "termine": false
}
```
Règles :
- Le backend génère le `conversationId` (UUID v4) et crée le dossier vide associé.
- `content` est le **premier message de l'assistant**, à afficher tel quel dans une bulle.
- Ce message d'accueil est **fixe** : il n'appelle pas le LLM et **n'est pas stocké dans la mémoire** de conversation, car Bedrock exige que l'historique envoyé au modèle commence par un message de l'utilisateur (§ 7.5). Le prompt système indique au modèle que l'accueil a déjà été affiché.
- L'assistant se présente explicitement comme **assistante virtuelle** (obligation de transparence de l'AI Act).

### 4.2 `POST /conversations/{conversationId}/messages` — messages suivants

Pour **chaque message** de l'utilisateur (saisie libre ou clic sur un bouton de réponse rapide, dont le libellé est envoyé comme message).

```http
POST http://localhost:8080/api/conversations/6f1c2e9a-4b7d-4c1e-9a55-2d0f8e7b3c10/messages
Content-Type: application/json

{ "message": "Je voudrais acheter une voiture d'occasion, environ 15 000 €, sur 4 ans." }
```

| Champ | Règle |
|---|---|
| `conversationId` (chemin) | obligatoire, UUID renvoyé par `/conversations/start` |
| `message` (corps JSON) | obligatoire, 1 à 2 000 caractères après suppression des espaces en début et fin |

Le corps est un **objet JSON** `{ "message": "…" }`, pas une chaîne brute.

Réponse `200` :
```json
{
  "conversationId": "6f1c2e9a-4b7d-4c1e-9a55-2d0f8e7b3c10",
  "content": "Noté : crédit auto de 15 000 € sur 4 ans. Empruntez-vous seul ou à deux ?",
  "champsAjoutes": ["sous_type_conso", "montant_souhaite", "duree_mois"],
  "suggestions": ["Seul", "À deux"],
  "dossier": { "type_credit": "consommation", "sous_type_conso": "auto_moto", "montant_souhaite": 15000, "duree_mois": 48, "...": null },
  "completude": 57,
  "termine": false
}
```
Règles :
- `conversationId` inconnu → `404` ; le front oublie l'identifiant stocké et réinitialise (§ 4.4).
- Un seul tour à la fois par conversation : un 2e appel pendant qu'un tour est en cours → `409`.
- En cas d'échec du LLM, **rien n'est enregistré** (ni le message de l'utilisateur, ni le dossier) → `502` ; le front peut renvoyer le même message.
- `champsAjoutes` ne contient que les champs dont la valeur a **réellement changé**.
- Les tools reçoivent le `conversationId` via le contexte d'outil (Spring AI `ToolContext`) : ils ne modifient que le dossier de cette conversation.
- Si `termine` vaut déjà `true`, le message est quand même traité (l'utilisateur peut corriger une information).

### 4.3 Objet de réponse du chat

| Champ | Type | Description | Usage à l'écran | Livraison |
|---|---|---|---|---|
| `conversationId` | string (UUID) | Identifiant de la conversation et du dossier | À stocker (§ 4.4) | v1 |
| `content` | string | Message de l'assistant | Bulle assistant | v1 |
| `suggestions` | string[] | 0 à 7 réponses rapides | Boutons ; un clic envoie le libellé comme message | v1.1 |
| `champsAjoutes` | string[] | Codes des champs ajoutés ou modifiés à ce tour (absent sur `start`) | Pastille « Ajouté au dossier » (libellés § 5.3) | v1.1 |
| `dossier` | `Dossier` | État complet du dossier | Panneau « Votre dossier » | v1.1 |
| `completude` | integer 0–100 | Pourcentage de champs remplis du parcours | Barre de progression | v1.1 |
| `termine` | boolean | `true` quand tous les champs du parcours sont remplis | Bouton « Continuer vers les pièces » | v1.1 |

v1 = ce que renvoie le contrôleur actuel (`conversationId`, `content`). Les champs v1.1 sont **facultatifs** pour le front tant qu'ils ne sont pas livrés : l'écran doit fonctionner sans eux (pas de boutons, pas de panneau mis à jour).

Les messages techniques (appels d'outil, résultats d'outil, raisonnement du modèle) ne sont **jamais** exposés.

### 4.4 Côté front : stockage du `conversationId` et enchaînement

**Stockage**

| | `sessionStorage` (**par défaut**) | `localStorage` |
|---|---|---|
| Durée | jusqu'à la fermeture de l'onglet | jusqu'à suppression |
| Reprise après fermeture du navigateur | non | oui |
| Ordinateur partagé | plus sûr | la conversation reste accessible au suivant |

- Clé : **`creditscore.conversationId`**. Seul l'identifiant est stocké — jamais les messages ni le dossier.
- Choix par défaut : `sessionStorage`. Passer à `localStorage` uniquement si la reprise après fermeture est demandée (le backend devra alors exposer l'historique, § 12).

**Enchaînement**

```
Arrivée sur la page du chat
  ├─ pas de conversationId stocké
  │     → POST /conversations/start
  │     → stocker conversationId · afficher content (1er message de l'assistant) · afficher suggestions
  └─ conversationId stocké (rechargement de la page dans le même onglet)
        → réutiliser l'identifiant (v1 : le fil affiché repart vide, la conversation côté serveur continue)

Chaque message de l'utilisateur (saisie ou bouton)
  → afficher la bulle utilisateur · désactiver la saisie · afficher « l'assistant écrit… »
  → POST /conversations/{conversationId}/messages   { "message": "…" }
  → 200 : afficher content (+ suggestions, pastille, panneau en v1.1) · réactiver la saisie
  → 404 : supprimer l'identifiant stocké → POST /conversations/start (nouvelle conversation)
  → 409 : ignorer (un message est déjà en cours)
  → 502 / 504 : message « L'assistant est indisponible, réessayez. », le texte reste dans le champ
```

Exemple Angular :
```ts
const CLE = 'creditscore.conversationId';

@Injectable({ providedIn: 'root' })
export class ConversationService {
  private http = inject(HttpClient);
  private api = environment.apiUrl;            // 'http://localhost:8080/api'

  get conversationId(): string | null { return sessionStorage.getItem(CLE); }

  demarrer(): Observable<ReponseChat> {
    return this.http.post<ReponseChat>(`${this.api}/conversations/start`, {}).pipe(
      tap(r => sessionStorage.setItem(CLE, r.conversationId)));
  }

  envoyer(message: string): Observable<ReponseChat> {
    return this.http.post<ReponseChat>(
      `${this.api}/conversations/${this.conversationId}/messages`, { message });
  }

  oublier(): void { sessionStorage.removeItem(CLE); }
}
```

### 4.5 `GET /dossiers/{conversationId}`

Renvoie le **dossier complet** — c'est le JSON transmis aux étapes suivantes.

Réponse `200` :
```json
{
  "conversationId": "6f1c2e9a-…",
  "statut": "chat_en_cours",
  "creeLe": "2026-11-24T10:30:00+01:00",
  "modifieLe": "2026-11-24T10:42:00+01:00",
  "chatValideLe": null,
  "dossier": {
    "type_credit": "consommation",
    "sous_type_conso": "auto_moto",
    "montant_souhaite": 15000,
    "prix_bien": null,
    "apport": null,
    "nb_emprunteurs": 1,
    "revenus_nets_mensuels": 2800,
    "credits_en_cours_mensuels": 0,
    "duree_mois": 48
  },
  "completude": 100,
  "champsManquants": [],
  "meta": { "modele": "nova-lite", "versionPrompt": "1.0" }
}
```
`statut` : `chat_en_cours` → `chat_valide` (puis, dans les specs suivantes : `pieces_en_cours`, `envoye_courtier`…).

### 4.6 `POST /dossiers/{conversationId}/valider-chat`

Appelé quand l'utilisateur clique « Continuer vers les pièces ».
- Dossier complet (`completude` = 100) → `200`, `statut` = `chat_valide`, `chatValideLe` renseigné, renvoie le même objet que § 4.5.
- Dossier incomplet → `422` avec la liste `champsManquants`.
- Après validation, le chat reste utilisable ; une modification repasse le statut à `chat_en_cours`.

### 4.7 Erreurs

Format unique :
```json
{ "code": "LLM_INDISPONIBLE", "message": "L'assistant est indisponible, réessayez.", "details": {} }
```
| HTTP | `code` | Cas |
|---|---|---|
| 400 | `REQUETE_INVALIDE` | Corps absent ou non JSON, `message` vide ou trop long |
| 404 | `CONVERSATION_INCONNUE` | `conversationId` inexistant ou expiré |
| 409 | `TOUR_EN_COURS` | Un message est déjà en cours de traitement pour cette conversation |
| 422 | `DOSSIER_INCOMPLET` | `valider-chat` sur un dossier incomplet ; `details.champsManquants` |
| 429 | `TROP_DE_REQUETES` | Limite d'appels dépassée (§ 8) |
| 502 | `LLM_INDISPONIBLE` | Erreur ou réponse inexploitable du LLM / proxy |
| 504 | `LLM_DELAI_DEPASSE` | Pas de réponse du LLM en 60 s |

---

## 5. Modèle de données `Dossier`

### 5.1 Champs

| Champ | Type | Règles | Parcours |
|---|---|---|---|
| `type_credit` | enum | `immobilier`, `consommation`, `professionnel` | tous |
| `sous_type_conso` | enum | voir § 5.3 ; uniquement si `type_credit` = `consommation` (remis à `null` sinon) | conso |
| `montant_souhaite` | number | ≥ 0, en euros | conso |
| `prix_bien` | number | ≥ 0, en euros | immo |
| `apport` | number | ≥ 0, en euros (0 = pas d'apport) | immo |
| `nb_emprunteurs` | integer | 1 à 4 | tous |
| `revenus_nets_mensuels` | number | ≥ 0, total du foyer, €/mois | tous |
| `credits_en_cours_mensuels` | number | ≥ 0, total des mensualités en cours (0 = aucun) | tous |
| `duree_mois` | integer | 12 à 300 | tous |

`professionnel` : parcours non détaillé en v0 — suit le parcours conso par défaut (à spécifier, § 12).

### 5.2 Validation

- La validation est faite **par le code** à chaque proposition du LLM, champ par champ, sur le dossier fusionné.
- Si une valeur est invalide, **aucune** valeur du même appel d'outil n'est enregistrée ; le résultat renvoyé au LLM est `valeur refusée : <raison>` et l'assistant repose la question.
- Les seuils réglementaires (taux d'endettement, durée maximale) ne sont **pas** contrôlés à cette étape (spec Récap).

### 5.3 Libellés

| Code | Libellé (pastille, panneau, boutons) |
|---|---|
| `type_credit` | Type de crédit |
| `sous_type_conso` | Crédit choisi |
| `montant_souhaite` | Montant |
| `prix_bien` | Prix du bien |
| `apport` | Apport |
| `nb_emprunteurs` | Emprunteurs |
| `revenus_nets_mensuels` | Revenus nets / mois |
| `credits_en_cours_mensuels` | Crédits en cours |
| `duree_mois` | Durée |

Crédits à la consommation (`sous_type_conso`) :

| Code | Libellé |
|---|---|
| `pret_personnel` | Prêt personnel |
| `auto_moto` | Crédit auto / moto |
| `travaux` | Prêt travaux |
| `renouvelable` | Crédit renouvelable |
| `loa` | Location avec option d'achat (LOA) |
| `regroupement` | Regroupement de crédits |
| `etudiant` | Prêt étudiant |

---

## 6. Déroulé de la conversation

Le backend pose la question du **premier champ vide** dans l'ordre du parcours ; les champs déjà remplis sont sautés.

| # | Conso | Immobilier | Boutons (`suggestions`) |
|---|---|---|---|
| 1 | `type_credit` | `type_credit` | Achat immobilier · Crédit à la consommation · Besoin professionnel |
| 2 | `sous_type_conso` | `prix_bien` | conso : les 7 libellés § 5.3 · immo : — |
| 3 | `montant_souhaite` | `apport` | immo : Pas d'apport |
| 4 | `duree_mois` | `duree_mois` | conso : 2 ans · 4 ans · 6 ans · immo : 15 ans · 20 ans · 25 ans |
| 5 | `nb_emprunteurs` | `nb_emprunteurs` | Seul · À deux |
| 6 | `revenus_nets_mensuels` | `revenus_nets_mensuels` | — |
| 7 | `credits_en_cours_mensuels` | `credits_en_cours_mensuels` | Aucun crédit · Oui, j'ai des crédits |

- `completude` = champs remplis du parcours / 7, arrondi à l'entier.
- Tant que `type_credit` est vide, le parcours conso sert de référence.
- Tous champs remplis → `termine` = `true`, `suggestions` = `[]`, l'assistant invite à passer aux pièces.

---

## 7. Contrat LLM

### 7.1 Appel

`POST {LLM_URL}`, format OpenAI `chat/completions`, `Authorization: Bearer {LLM_API_KEY}`, `temperature` = 0.3, timeout 60 s.

### 7.2 Prompt système (version 1.0)

Construit à chaque appel = texte fixe ci-dessous + contexte dynamique.

```text
Tu es l'assistant de demande de crédit d'un cabinet de courtage.

STYLE
- Français, vouvoiement, ton chaleureux et professionnel. Pas d'emoji.
- 2 phrases maximum. UNE seule question par message.
- Montants au format français : 15 000 €.
- Quand une information vient d'être enregistrée (résultat d'outil « ok »), commence par la reformuler brièvement : « Noté : … ».

MISSION
- Pose la question indiquée dans « Prochaine question », avec tes mots.
- Si l'utilisateur donne des informations, appelle mettre_a_jour_dossier avec uniquement les valeurs données. N'invente rien.
- Durées en mois : 4 ans = 48. « Aucun crédit » = credits_en_cours_mensuels 0.
- Si un résultat d'outil commence par « valeur refusée », explique simplement le problème et repose la question.
- Si l'utilisateur pose une question, réponds en une phrase simple puis reviens à la question en cours.
- Hors sujet : recentre poliment sur la demande de crédit.

LIMITES
- Ne calcule jamais de mensualité, de taux ni d'endettement.
- Ne dis jamais si le crédit sera accordé : c'est le courtier qui décide.
```
Contexte dynamique ajouté à la suite :
```text
Types de crédit à la consommation (code = libellé) : pret_personnel = Prêt personnel ; …
Dossier actuel : {…json du dossier…}
Prochaine question : <champ> — demande <consigne du champ>.
```
Le prompt est versionné (`meta.version_prompt`) ; toute modification passe par une revue et rejoue les fixtures (§ 10).

### 7.3 Outil `mettre_a_jour_dossier`

Un seul outil. Paramètres = les 9 champs du § 5.1, **tous facultatifs** (pas de `required`, sinon le modèle invente des valeurs), avec les mêmes `enum` et bornes.

### 7.4 Boucle d'un tour (Spring AI)

Avec Spring AI, `ChatClient` exécute lui-même les appels d'outil : il envoie la requête, exécute le tool demandé par le modèle, renvoie le résultat au modèle, puis récupère le texte final.

1. Le contrôleur construit le prompt système : texte fixe (§ 7.2) + accueil déjà affiché + dossier actuel + prochaine question.
2. `chatClient.prompt().system(…).user(message).advisors(mémoire, conversationId).tools(persistanceTools).toolContext({conversationId}).call()`.
3. Le tool `mettreAJourDossier` lit le `conversationId` dans le `ToolContext`, valide (§ 5.2), enregistre, renvoie `ok` ou `valeur refusée : …`.
4. Le texte final devient `content` ; le contrôleur ajoute les champs du § 4.3 à partir du dossier.

### 7.5 Contraintes du fournisseur (constatées en test le 24/11/2026)

| Contrainte | Conséquence |
|---|---|
| Bedrock exige que la conversation commence par un message `user` | Le message d'accueil n'est pas envoyé au LLM ; l'historique envoyé commence au 1er message utilisateur |
| `tool_choice` refusé par le proxy pour Nova | Ne pas l'envoyer ; gérer le cas où le modèle répond en texte |
| `tools` doit être présent dès que l'historique contient un appel d'outil | Toujours envoyer `tools` |
| `content` peut valoir `""` ou `"\n"` avec `tool_calls` | Ignorer un `content` vide ou blanc |
| `arguments` est une chaîne JSON | La décoder ; JSON invalide = `valeur refusée` |
| Champs `reasoning_content`, `thinking_blocks`, `provider_specific_fields` | Ignorés, jamais exposés ni loggés |

---

## 8. Sécurité, RGPD, exploitation

- **CORS** : seule l'origine `APP_FRONT_URL` est autorisée.
- **`conversationId`** : UUID v4 généré par le backend, non devinable ; stocké côté front en `sessionStorage` uniquement. Authentification de l'emprunteur : hors périmètre v0 (§ 12).
- **Limites** : 30 messages / dossier / 10 min, 2 000 caractères par message, 40 tours max par conversation.
- **Logs** : identifiant du dossier, durée, statut HTTP, tokens consommés (`usage`). Jamais le contenu des messages ni les valeurs du dossier.
- **Conservation** : conversation et dossier conservés [durée à définir avec le DPO] ; la conversation n'est conservée que si elle est utile au courtier.
- **Transparence** : le front affiche que les réponses sont générées par une IA et vérifiées par le courtier.

Non-fonctionnel : réponse de `/conversations/{id}/messages` < 8 s au 95e centile ; `/conversations/start` et `GET /dossiers` < 300 ms.

---

## 9. Critères d'acceptation

| # | Étant donné | Quand | Alors |
|---|---|---|---|
| CA-01 | aucun `conversationId` stocké | `POST /conversations/start` | 201, nouveau `conversationId`, `content` = message d'accueil, aucun appel LLM, rien dans la mémoire de conversation ; le front stocke l'identifiant dans `sessionStorage` |
| CA-02 | un `conversationId` stocké | l'utilisateur envoie un message | le front appelle `POST /conversations/{conversationId}/messages` avec `{ "message": "…" }` ; 200 avec `content` |
| CA-03 | `type_credit` = consommation | message « voiture d'occasion, environ 15 000 €, sur 4 ans » | `sous_type_conso` auto_moto, `montant_souhaite` 15000, `duree_mois` 48 ; `champsAjoutes` = ces 3 champs ; suggestions Seul / À deux ; `completude` 57 |
| CA-04 | question en cours `nb_emprunteurs` | message « Oui j'emprunte seul » | `nb_emprunteurs` 1 ; la réponse commence par « Noté » et porte sur les revenus |
| CA-05 | — | le LLM propose `nb_emprunteurs` 9 | rien n'est enregistré, l'assistant repose la question |
| CA-06 | — | message « C'est quoi la LOA ? » | dossier inchangé, réponse en une phrase + question en cours |
| CA-07 | `montant_souhaite` 15000 | message « finalement plutôt 12 000 € » | `montant_souhaite` 12000, `champsAjoutes` = [montant_souhaite] |
| CA-08 | le LLM répond 500 | `POST /conversations/{id}/messages` | 502 `LLM_INDISPONIBLE`, mémoire et dossier inchangés |
| CA-09 | tous les champs remplis | — | `termine` true, `completude` 100 ; `valider-chat` → 200, `statut` chat_valide |
| CA-10 | dossier incomplet | `POST /dossiers/{id}/valider-chat` | 422 `DOSSIER_INCOMPLET` avec `champs_manquants` |
| CA-11 | `type_credit` consommation + sous-type | l'utilisateur passe à l'immobilier | `sous_type_conso` remis à `null`, parcours immo |
| CA-12 | — | le LLM renvoie le même `type_credit` qu'enregistré | `type_credit` absent de `champsAjoutes` |
| CA-13 | `conversationId` stocké mais inconnu du serveur (redémarrage) | envoi d'un message | 404 `CONVERSATION_INCONNUE` ; le front supprime l'identifiant et rappelle `/conversations/start` |
| CA-14 | deux conversations en parallèle | les deux utilisateurs donnent un montant | chaque montant est enregistré dans le bon dossier (tools isolés par `conversationId`) |
| CA-15 | 12 échanges dans une conversation | nouveau message | aucune erreur Bedrock « must start with a user message » ; le modèle connaît toujours le type de crédit (dossier redonné dans le prompt) |

---

## 10. Tests

- **Unitaires** : validation `Dossier`, prochain champ, boutons, complétude, fusion et détection des changements.
- **Intégration avec faux LLM** : un serveur simulé qui renvoie des `tool_calls` / textes prédéfinis, et qui refuse (400) une conversation commençant par `assistant` — couvre CA-01 à CA-15 sans coût.
- **Fixtures réelles** (`fixtures/`) : requêtes et réponses réelles de nova-lite (`request.json` → `request4.json`). À rejouer à chaque changement de prompt, d'outil ou de modèle ; vérifier les valeurs extraites, pas le texte exact.

---

## 11. Écarts avec l'implémentation actuelle (`ConversationController`, Spring AI)

| Implémentation actuelle | Cette spec |
|---|---|
| `start()` appelle le LLM avec un faux message utilisateur « Présente-toi… » | Accueil fixe, sans LLM, non stocké en mémoire (§ 4.1) |
| `@RequestBody String message` | Corps JSON `{ "message": "…" }` validé (`@NotBlank`, `@Size(max = 2000)`) |
| `MessageWindowChatMemory` par défaut (20 messages) | Fenêtre agrandie (ex. 200) + état du dossier redonné dans le prompt à chaque tour (CA-15) |
| Tools sans contexte de conversation | `.toolContext(Map.of("conversationId", id))` (CA-14) |
| `conversationId` inconnu accepté silencieusement | `404 CONVERSATION_INCONNUE` |
| Pas de protection contre deux messages simultanés | `409 TOUR_EN_COURS` |
| Erreur LLM → 500 avec trace | `502` / `504` au format d'erreur § 4.7 |
| Réponse `{ conversationId, content }` | v1 identique ; champs v1.1 à ajouter (§ 4.3) |
| Mémoire en RAM | Accepté en v0 ; `JdbcChatMemoryRepository` avant la production |

---

## 12. Hors périmètre et questions ouvertes

Hors périmètre : pièces justificatives, récapitulatif et calculs, envoi au courtier, vue courtier, authentification.

Questions ouvertes :
1. Parcours **professionnel** : quels champs (CA, ancienneté, forme juridique…) ?
2. **Authentification** de l'emprunteur : compte, lien magique, ou `conversationId` seul ?
3. **Durée de conservation** des conversations (DPO).
4. Reprise de la conversation après fermeture du navigateur : nécessite `localStorage` et une route `GET /conversations/{conversationId}/messages` renvoyant l'historique.
5. Casse des champs : harmoniser `camelCase` (premier niveau) et `snake_case` (dossier) sur une seule convention.
6. Faut-il collecter la **situation professionnelle** (CDI, ancienneté) dès le chat ?

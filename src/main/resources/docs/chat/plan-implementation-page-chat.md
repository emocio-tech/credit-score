# Plan d'implémentation — Page 1 « Votre projet » (chat)

| | |
|---|---|
| Version | 0.1 — 25/11/2026 |
| Périmètre | Front Angular : page du chat (étape 1 du parcours) + dépendances backend nécessaires |
| Références | Spec fonctionnelle « Demande de crédit IA : parcours emprunteur » (R1–R4, R11, R12 ; T01–T09, T22–T24) · Spec API 001 v0.2 `spec-api-chat-credit.md` · `openapi.yaml` v0.5 · Design : canvas, artboard « Emocio · 1 · Chat IA de demande » |
| API | `http://localhost:8080/api` — `POST /conversations/start`, `POST /conversations/{conversationId}/messages` |

---

## 1. Ce que la page doit faire

| Règle | Comportement sur la page | Source de la donnée |
|---|---|---|
| R1 | À l'ouverture, l'assistant affiche un message d'accueil invitant à décrire le projet | `POST /conversations/start` → `content` |
| R2 | Le texte libre est interprété ; les données extraites apparaissent dans le panneau « Votre dossier » à chaque réponse | `POST …/messages` → `dossier`, `champsAjoutes` (v1.1) |
| R3 | Frais de notaire estimés affichés dans le panneau (badge « estimé ») | calculés par le **backend** (§ 2, D3) |
| R4 | Besoin de financement affiché | calculé par le **backend** (§ 2, D3) |
| R11 | « Brouillon enregistré à HH:MM » dans l'en-tête | heure de la dernière réponse `200` (§ 2, D5) |
| R12 | Barre de progression en % | `completude` (v1.1) |
| — | Boutons de réponse rapide (Entrée/Sortie n° 2) | `suggestions` (v1.1) |
| — | Mention « Réponses générées par IA, vérifiées par votre courtier » | statique (transparence AI Act) |

Hors de cette page : pièces (R5–R10), récapitulatif (R13–R19).

---

## 2. Décisions et écarts à valider avant de coder

| # | Sujet | Constat | Décision proposée |
|---|---|---|---|
| D1 | Message d'accueil (R1) | L'API renvoie un accueil **fixe**, sans LLM | Texte à faire valider : « Bonjour, je suis Marie, votre assistante virtuelle. Décrivez-moi librement votre projet : achat immobilier, véhicule, travaux… » |
| D2 | « Temps réel » (R2) | L'API répond en une fois (pas de streaming) | « Temps réel » = mise à jour du panneau à **chaque réponse** de l'assistant ; indicateur « l'assistant écrit… » pendant l'appel |
| D3 | Calculs R3 / R4 | Le LLM ne calcule jamais (principe spec API § 2) ; l'API v1 ne renvoie pas ces montants | Calcul **backend**, ajouté à `dossier` : `frais_notaire_estimes`, `besoin_financement`. Le front affiche, ne calcule pas (une seule source, réutilisée par le récap R13/R14) |
| D4 | Taux de 8 % (R3) | Les frais réels sont d'environ 7–8 % dans l'ancien et 2–3 % dans le neuf | v1 : 8 % comme la spec ; ajouter « neuf / ancien » au parcours immobilier ensuite (question ouverte) |
| D5 | Enregistrement du brouillon (R11) | Le backend enregistre à chaque message ; pas d'enregistrement « à intervalles » côté chat | Afficher l'heure de la dernière réponse `200` ; T22 adapté : « après un message envoyé avec succès » |
| D6 | Progression (R12) | `completude` de l'API couvre le **chat** ; T25 attend 92 % sur les 3 étapes | Page chat : `completude` du chat. Progression globale (chat + pièces) : à définir avec les specs 002/003 |
| D7 | Champs v1.1 | Le contrôleur actuel ne renvoie que `conversationId` et `content` | La page fonctionne en v1 (chat seul) et active boutons / panneau / progression **dès que les champs sont présents** |
| D8 | Nommage (T03, T04) | La spec fonctionnelle parle de `typeCreditImmobilier`, `prixBien` ; l'API renvoie `type_credit`, `prix_bien` | Les tests utilisent les noms de l'API ; corriger T03 / T04 |
| D9 | Zone de saisie (T02) | Le design montre un champ d'une ligne ; T02 attend un `<textarea>` | `<textarea>` 1 à 4 lignes auto : Entrée = envoyer, Maj+Entrée = nouvelle ligne |
| D10 | Stockage | Spec API § 4.4 | `sessionStorage`, clé `creditscore.conversationId` |

---

## 3. Architecture front

Angular (composants standalone, signals, `HttpClient`). Aucune bibliothèque de chat.

```
src/app/features/chat/
├── data-access/
│   ├── conversation.models.ts      types générés depuis openapi.yaml (ReponseChat, Dossier, Erreur)
│   ├── conversation.api.ts         2 appels HTTP, rien d'autre
│   ├── conversation-storage.ts     lecture / écriture / suppression du conversationId (sessionStorage)
│   └── conversation.store.ts       état de la page (signals) + enchaînements (init, envoi, erreurs)
├── ui/
│   ├── chat-page.component.ts      page : en-tête + conversation + panneau
│   ├── etapes-header.component.ts  marque, étapes 1-2-3, « Brouillon enregistré à… », lien courtier
│   ├── message-list.component.ts   fil de messages, défilement auto, aria-live
│   ├── message-bulle.component.ts  bulle assistant / utilisateur (texte brut uniquement)
│   ├── pastille-ajout.component.ts « Ajouté au dossier : … » (libellés spec API § 5.3)
│   ├── reponses-rapides.component.ts boutons de suggestions
│   ├── saisie.component.ts         textarea + bouton Joindre (désactivé en v1) + Envoyer
│   ├── ecrit-indicator.component.ts « l'assistant écrit… »
│   ├── dossier-panel.component.ts  « Votre dossier » : complétude, champs, montants estimés, bouton « Continuer »
│   └── mention-ia.component.ts     encart transparence IA
└── chat.routes.ts                  route /demande/projet
```

`environment.apiUrl = 'http://localhost:8080/api'`.

### 3.1 État de la page (store)

| Signal | Type | Rôle |
|---|---|---|
| `conversationId` | `string \| null` | identifiant courant (miroir du sessionStorage) |
| `messages` | `{ role: 'assistant' \| 'user'; contenu: string; heure: Date; statut?: 'envoi' \| 'erreur' }[]` | fil affiché |
| `suggestions` | `string[]` | boutons de la dernière réponse |
| `dossier` | `Dossier \| null` | panneau |
| `champsAjoutes` | `string[]` | pastille du dernier message assistant |
| `completude` | `number \| null` | barre de progression |
| `termine` | `boolean` | active « Continuer vers les pièces » |
| `enCours` | `boolean` | appel en cours : saisie et boutons désactivés |
| `erreur` | `string \| null` | bandeau d'erreur |
| `dernierEnregistrement` | `Date \| null` | R11 |

Calculés : `peutEnvoyer = !enCours && texte non vide`, `afficherPanneau = dossier !== null`.

### 3.2 Enchaînements

```
init()                                   (à l'arrivée sur la page)
  id = storage.lire()
  si id absent → api.start() → storage.ecrire(id) → messages = [accueil] → appliquer(réponse)
  si id présent → réutiliser ; v1 : afficher l'accueil fixe en tête de fil (pas de route d'historique)

envoyer(texte)                           (saisie ou clic sur une suggestion)
  ajouter bulle user (statut 'envoi') · enCours = true · suggestions = []
  api.envoyer(id, texte)
    200 → bulle assistant · appliquer(réponse) · dernierEnregistrement = maintenant
    404 → storage.supprimer() → init() puis renvoyer le même texte une fois
    409 → ignorer (garde-fou ; normalement impossible car saisie désactivée)
    400 → bandeau « Message trop long (2 000 caractères max) »
    502 / 504 / réseau → bulle user en 'erreur' + bouton « Réessayer » ; le texte reste disponible
  enCours = false · focus sur la saisie

appliquer(réponse)                       (ne touche qu'aux champs présents : compatibilité v1 / v1.1)
  suggestions, dossier, champsAjoutes, completude, termine ← s'ils existent dans la réponse
```

---

## 4. Dépendances backend

À livrer côté `ConversationController` pour que la page soit complète (spec API § 11).

| # | Tâche backend | Nécessaire pour | Bloquant pour |
|---|---|---|---|
| B1 | CORS : autoriser `http://localhost:4200` | tout | Lot 1 |
| B2 | Corps JSON `{ "message": "…" }` + validation (400) | envoi | Lot 3 |
| B3 | Accueil fixe dans `/conversations/start` (sans LLM, hors mémoire) + code `201` | R1, T01 | Lot 3 |
| B4 | `404 CONVERSATION_INCONNUE`, `409`, `502 / 504` au format d'erreur | gestion des erreurs | Lot 3 |
| B5 | `toolContext(conversationId)` + fenêtre mémoire agrandie | R2 fiable, multi-utilisateurs | recette |
| B6 | Réponse v1.1 : `dossier`, `champsAjoutes`, `suggestions`, `completude`, `termine` | R2 panneau, R12, boutons | Lot 4 |
| B7 | `frais_notaire_estimes` et `besoin_financement` dans `dossier` (8 %, arrondi à l'euro) | R3, R4 | Lot 4 |

---

## 5. Lots de travail

| Lot | Contenu | Règles / tests | Dépend de | Estimation |
|---|---|---|---|---|
| **0. Socle** | Route `/demande/projet`, `environment.apiUrl`, génération des types depuis `openapi.yaml` (`openapi-typescript`), polices et couleurs Emocio (Quicksand, `#00C49A`, `#22262B`…) | — | — | 0,5 j |
| **1. Accès aux données** | `conversation.api.ts`, `conversation-storage.ts`, `conversation.store.ts` (init, envoyer, appliquer, erreurs) + tests unitaires avec `HttpTestingController` | R1, R2 · CA-01, CA-02, CA-13 | B1 | 1,5 j |
| **2. Mise en page** | Composants UI statiques conformes à l'artboard : en-tête et étapes, carte de conversation, bulles, saisie, panneau, mention IA ; responsive (panneau sous le chat sur mobile) | T02 | Lot 0 | 2 j |
| **3. Conversation v1** | Branchement store ↔ UI : accueil, envoi, « l'assistant écrit… », défilement auto, Entrée / Maj+Entrée, désactivation pendant l'envoi, erreurs et « Réessayer », R11 | R1, R11 · T01, T05, T22 | Lots 1-2, B2-B4 | 1,5 j |
| **4. Enrichissements v1.1** | Boutons de réponse rapide, pastille « Ajouté au dossier », panneau alimenté (libellés, formatage `fr-FR` des montants et durées), badge « estimé » sur frais de notaire, besoin de financement, barre de progression, bouton « Continuer vers les pièces » si `termine` | R2, R3, R4, R12 · T03, T04, T06–T09, T23, T24 | B6, B7 | 2 j |
| **5. Qualité** | Accessibilité (clavier, `aria-live="polite"` sur le fil, `aria-label` des boutons icônes, contrastes), tests e2e, recette avec nova-lite | toutes | Lots 3-4 | 1,5 j |
| | | | **Total** | **≈ 9 j** |

Le lot 2 peut démarrer en parallèle du lot 1 ; le lot 4 peut être développé contre un faux backend avant la livraison de B6 / B7.

---

## 6. Plan de tests de la page

### 6.1 Tests repris de la spec fonctionnelle

| ID | Où | Mise en œuvre |
|---|---|---|
| T01 | front · unit | Store : `init()` sans id → `start()` appelé, 1 message assistant = `content` |
| T02 | front · unit | `ChatPage` rendue : `<textarea>` et bouton « Envoyer » présents |
| T03 | back · integration | « On veut acheter un appartement à Lyon, à 280 000 € » → `dossier.type_credit = 'immobilier'` (nom corrigé, D8) |
| T04 | back · integration | Même phrase → `dossier.prix_bien = 280000` |
| T05 | back · integration | « Je veux acheter une maison » → aucun montant enregistré, `content` contient une question |
| T06–T07 | back · unit | `frais_notaire_estimes` : 280 000 → 22 400 ; 150 000 → 12 000 |
| T08–T09 | back · unit | `besoin_financement` : 262 400 ; sans apport 216 000 |
| T03–T09 | front · unit | Panneau : affiche les valeurs reçues, formatées (`280 000 €`), badge « estimé » sur les frais de notaire |
| T22 | front · unit | Après une réponse `200`, l'en-tête affiche « Brouillon enregistré à HH:MM » (D5) |
| T23 | front · unit | `completude = 0` → barre à 0 % |
| T24 | front · unit | `completude = 57` → barre à 57 %, texte « 57 % » |

### 6.2 Tests ajoutés (spec API et robustesse)

| ID | Type | Scénario | Attendu |
|---|---|---|---|
| C01 | unit | id présent en sessionStorage au chargement | pas d'appel à `start()` ; l'id est réutilisé |
| C02 | unit | `start()` répond | id écrit sous la clé `creditscore.conversationId`, rien d'autre en storage |
| C03 | unit | envoi : corps de la requête | `POST …/conversations/{id}/messages` avec `{ "message": "…" }` |
| C04 | unit | réponse `404` | id supprimé, `start()` rappelé, message renvoyé une seule fois |
| C05 | unit | réponse `502` | bulle en erreur + « Réessayer » ; le clic renvoie le même texte |
| C06 | unit | pendant l'appel | textarea, « Envoyer » et suggestions désactivés ; « l'assistant écrit… » visible |
| C07 | unit | clic sur une suggestion | le libellé est envoyé comme message et affiché en bulle utilisateur |
| C08 | unit | réponse v1 (`conversationId` + `content` seulement) | pas d'erreur ; pas de boutons ; panneau inchangé |
| C09 | unit | `champsAjoutes = ['montant_souhaite']` | pastille « Ajouté au dossier : Montant » |
| C10 | unit | contenu `<img src=x onerror=alert(1)>` dans `content` | affiché comme texte, aucun HTML interprété |
| C11 | unit | Entrée / Maj+Entrée | Entrée envoie ; Maj+Entrée ajoute une ligne ; message vide non envoyé |
| C12 | e2e (faux backend) | parcours conso complet jusqu'à `termine = true` | bouton « Continuer vers les pièces » actif, lien vers l'étape 2 |
| C13 | e2e (vrai backend + nova-lite) | « Je voudrais acheter une voiture d'occasion, environ 15 000 €, sur 4 ans » | panneau : crédit auto, 15 000 €, 48 mois ; question suivante sur les emprunteurs |
| C14 | a11y | navigation clavier + lecteur d'écran | nouveau message annoncé (`aria-live`), focus rendu à la saisie |

Outils : tests unitaires Angular (Jest ou Karma selon le projet) avec `HttpTestingController` ; e2e Playwright ou Cypress, avec un faux backend (interception des routes) pour C12 et le vrai backend pour C13.

---

## 7. Règles de réalisation

- **Le front ne calcule aucun montant** et ne contient aucune règle métier de crédit : il affiche ce que renvoie l'API.
- **Texte brut uniquement** : interpolation `{{ }}`, jamais `innerHTML` (C10).
- **Rien d'autre que l'identifiant** dans `sessionStorage` ; aucun message ni donnée du dossier dans `console.log`.
- **Libellés** des champs et des pastilles : table de la spec API § 5.3, centralisée dans un seul fichier.
- **Formats** : montants `Intl.NumberFormat('fr-FR', { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 })` ; durée en mois affichée en années si multiple de 12 (« 4 ans »).
- **Design** : reprendre les couleurs, rayons, ombres et tailles de l'artboard Emocio ; boutons verts avec texte foncé (contraste), cibles tactiles de 44 px minimum.

---

## 8. Définition de « terminé » pour la page

- [ ] T01–T09, T22–T24 et C01–C14 au vert.
- [ ] Parcours v1 utilisable avec le contrôleur actuel (sans les champs v1.1).
- [ ] Parcours complet v1.1 démontré avec nova-lite (C13).
- [ ] Rendu conforme à l'artboard sur desktop (1 280 px) et mobile (390 px).
- [ ] Revue accessibilité (C14) et sécurité (C10, storage, logs) faite.
- [ ] Décisions D1–D10 validées et reportées dans les specs.

---

## 9. Questions ouvertes

1. Texte exact du message d'accueil (D1) et prénom de l'assistante.
2. Frais de notaire : distinguer neuf / ancien dès le chat (D4) ?
3. Progression globale sur les 3 étapes : quelle pondération chat / pièces / récap (D6) ?
4. Reprise après fermeture de l'onglet : faut-il passer en `localStorage` avec une route d'historique ?
5. Bouton « Joindre un document » dans le chat : désactivé en v1, ou redirige vers l'étape 2 ?

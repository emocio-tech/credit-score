# Spec 002 — API pièces justificatives : upload et vérification

| | |
|---|---|
| Statut | Brouillon v0.3 — à valider (OCR Tesseract + LLM texte, catalogue complet des pièces) |
| Date | 24/11/2026 |
| Périmètre | Étape 2 du parcours emprunteur : dépôt des pièces et vérification automatique |
| Prérequis | Spec 001 (chat) — le dossier et son `dossier_id` existent |
| Consommateur | Front Angular (`credit-score-angular`) |
| Contrat machine | `openapi.yaml` (même dossier, tag « Pièces ») |

---

## 1. Objectif

Permettre à l'emprunteur de déposer ses pièces justificatives et **vérifier automatiquement qu'il s'agit de la bonne pièce** :
une carte d'identité là où on attend une pièce d'identité, une facture ou un devis là où on attend un justificatif d'achat, etc.

La vérification répond à trois questions :
1. **Est-ce le bon type de document ?** (texte extrait par OCR Tesseract, puis classement par le LLM)
2. **Est-il exploitable ?** (lisible, complet, pas expiré, assez récent)
3. **Est-il cohérent avec le dossier ?** (montant, période, nom) — signalé, jamais bloquant seul

---

## 2. Principes

1. **Le code lit, le LLM classe, le code décide.** Le texte est extrait par le code (PDFBox / Tesseract). Le LLM, qui n'accepte que du texte, renvoie le type de document et les informations trouvées ; les règles d'acceptation (lisibilité, expiration, ancienneté, cohérence) sont appliquées par le code.
6. **Les images ne quittent pas le backend.** Seul le texte extrait, après masquage des données sensibles (§ 5.5), est envoyé au LLM.
2. **Ce contrôle ne détecte pas les faux documents.** Il vérifie le type et la cohérence, pas l'authenticité. Le courtier reste responsable de la validation finale.
3. **En cas de doute, on ne refuse pas : on transmet au courtier** (statut `a_verifier`). Un refus automatique n'a lieu que pour des motifs certains (mauvais type avec confiance élevée, illisible, expiré, format invalide).
4. **Minimisation des données** : seules les informations utiles au contrôle sont extraites. Pas de numéro de pièce d'identité, pas de bande MRZ, pas de numéro de sécurité sociale, pas d'IBAN complet.
5. **Les fichiers sont des données sensibles** : stockage chiffré, accès restreint, jamais dans les logs ni envoyés ailleurs qu'au LLM.

---

## 3. Pièces attendues

La liste est **calculée par le code** à partir du dossier et du **catalogue** `catalogue-pieces.md` / `catalogue-pieces.json`
(28 pièces, 47 types de documents, 3 types de crédit, tous les profils d'emprunteur). Le catalogue fait foi.

Il nécessite 6 informations supplémentaires collectées dans le chat (spec 001) : situation professionnelle, statut de logement,
situation familiale, nature du projet immobilier, véhicule neuf ou d'occasion, autres revenus.

---

## 4. Endpoints

Base : `/api/v1`. Fichiers envoyés en `multipart/form-data`, le reste en JSON.

| Méthode | Route | Rôle |
|---|---|---|
| `GET` | `/dossiers/{dossier_id}/pieces` | Liste des pièces attendues, leur statut et leurs fichiers |
| `POST` | `/dossiers/{dossier_id}/pieces/{piece_code}/fichiers` | Dépose un fichier **pour une pièce précise** (bouton « Ajouter » d'une ligne) |
| `POST` | `/dossiers/{dossier_id}/fichiers` | **Dépôt libre** (zone « Déposez vos fichiers ») : l'IA reconnaît la pièce et la range |
| `GET` | `/dossiers/{dossier_id}/fichiers/{fichier_id}/apercu` | Aperçu (miniature) pour l'emprunteur |
| `DELETE` | `/dossiers/{dossier_id}/fichiers/{fichier_id}` | Supprime un fichier déposé |

### 4.1 `GET /dossiers/{dossier_id}/pieces`

Réponse `200` :
```json
{
  "dossier_id": "6f1c2e9a-…",
  "resume": { "attendues": 6, "verifiees": 2, "a_verifier": 1, "manquantes": 3 },
  "pieces": [
    {
      "code": "identite",
      "libelle": "Pièce d'identité",
      "emprunteur": 1,
      "nombre_attendu": 1,
      "obligatoire": true,
      "statut": "verifiee",
      "fichiers": [
        {
          "fichier_id": "f-91a2…",
          "nom": "cni.jpg",
          "depose_le": "2026-11-24T11:02:00+01:00",
          "verification": {
            "statut": "verifie",
            "type_detecte": "carte_identite",
            "confiance": 0.97,
            "motifs": [],
            "alertes": []
          }
        }
      ]
    },
    {
      "code": "achat_vehicule",
      "libelle": "Bon de commande, devis ou facture du véhicule",
      "emprunteur": null,
      "nombre_attendu": 1,
      "obligatoire": true,
      "statut": "manquante",
      "fichiers": []
    }
  ]
}
```

Statut d'une **pièce** (calculé à partir de ses fichiers) :

| `statut` | Règle | Affichage (design) |
|---|---|---|
| `manquante` | aucun fichier accepté | « À fournir » |
| `incomplete` | moins de fichiers `verifie` / `a_verifier` que `nombre_attendu` | « Incomplet » |
| `a_verifier` | complète, au moins un fichier `a_verifier` | « À vérifier par le courtier » |
| `verifiee` | complète, tous les fichiers `verifie` | « Vérifié » |

### 4.2 `POST /dossiers/{dossier_id}/pieces/{piece_code}/fichiers`

Requête `multipart/form-data` :

| Partie | Obligatoire | Description |
|---|---|---|
| `fichier` | oui | Le document (PDF, JPEG, PNG) |
| `emprunteur` | si la pièce est « par emprunteur » | 1, 2… |

Traitement **synchrone** (v0) : la réponse arrive une fois la vérification terminée (§ 5), en 30 s maximum.
Le front affiche « Analyse en cours » pendant l'appel.

Réponse `201` : le fichier et sa vérification.
```json
{
  "fichier_id": "f-7c3d…",
  "piece_code": "identite",
  "emprunteur": 1,
  "nom": "facture-edf.pdf",
  "depose_le": "2026-11-24T11:05:00+01:00",
  "verification": {
    "statut": "refuse",
    "type_detecte": "facture_energie",
    "confiance": 0.95,
    "motifs": [
      { "code": "MAUVAIS_TYPE", "message": "Ce document semble être une facture d'énergie, pas une pièce d'identité. Déposez une carte d'identité, un passeport ou un titre de séjour." }
    ],
    "alertes": [],
    "suggestion_piece": "domicile"
  },
  "piece": { "code": "identite", "statut": "manquante" }
}
```
- `suggestion_piece` : si le document correspond à une **autre** pièce attendue, le front peut proposer « Le ranger dans Justificatif de domicile ? » (re-dépôt sur la bonne pièce, sans renvoyer le fichier : § 4.6).
- Un fichier `refuse` est conservé 24 h pour permettre ce reclassement, puis supprimé.

### 4.3 `POST /dossiers/{dossier_id}/fichiers` — dépôt libre

Même requête, sans `piece_code`. Le backend classe le document puis :
- type reconnu et correspondant à **une** pièce attendue non complète → rangé dans cette pièce ;
- plusieurs pièces possibles (ex. `releve_compte` pour `releves` et `apport`) → rangé dans la première non complète, selon l'ordre du § 3 ;
- aucune pièce correspondante → `verification.statut` = `refuse`, motif `PIECE_NON_DEMANDEE`.

Réponse `201` : même format que § 4.2, `piece_code` renseigné par le backend.

### 4.4 `GET …/fichiers/{fichier_id}/apercu`

Renvoie une miniature JPEG (largeur 320 px, première page). Jamais le fichier original.

### 4.5 `DELETE …/fichiers/{fichier_id}`

`204`. Supprime le fichier, ses images et ses données extraites. Le statut de la pièce est recalculé.

### 4.6 `POST …/fichiers/{fichier_id}/reclasser`

Corps : `{ "piece_code": "domicile", "emprunteur": null }`. Réapplique les règles du § 5.3 avec le classement déjà obtenu (sans nouvel appel au LLM). Réponse `200` : même format que § 4.2.

### 4.7 Erreurs

Format de la spec 001 (`{ code, message, details }`), codes supplémentaires :

| HTTP | `code` | Cas |
|---|---|---|
| 400 | `FICHIER_MANQUANT` | Pas de partie `fichier` |
| 400 | `EMPRUNTEUR_REQUIS` | Pièce « par emprunteur » sans `emprunteur` |
| 404 | `PIECE_INCONNUE` | `piece_code` non attendu pour ce dossier |
| 409 | `PIECE_COMPLETE` | La pièce a déjà son nombre de fichiers ; supprimer avant d'en ajouter |
| 413 | `FICHIER_TROP_GROS` | > 10 Mo |
| 415 | `FORMAT_NON_ACCEPTE` | Type réel ≠ PDF / JPEG / PNG (détecté sur le contenu, pas l'extension) |
| 422 | `FICHIER_ILLISIBLE` | PDF protégé par mot de passe, corrompu, ou > 10 pages |
| 422 | `FICHIER_INFECTE` | Détecté par l'antivirus |
| 502 / 504 | `LLM_INDISPONIBLE` / `LLM_DELAI_DEPASSE` | Analyse impossible : le fichier est **conservé** en statut `a_verifier` (pas de perte pour l'emprunteur) |

---

## 5. Vérification d'un fichier

### 5.1 Étapes

```
1. Contrôles techniques (code)   taille ≤ 10 Mo · type réel PDF/JPEG/PNG · ≤ 10 pages · non chiffré · antivirus
2. Extraction du texte (code)    PDF avec texte intégré → Apache PDFBox
                                 image ou PDF scanné → rendu 300 dpi en niveaux de gris → OCR Tesseract (Tess4J), langue « fra »
                                 3 premières pages maximum
3. Indices et masquage (code)    détection de la zone MRZ (type et pays) · masquage des données sensibles (§ 5.5)
                                 lisibilité : texte < 40 caractères ou confiance OCR moyenne < 55 → ILLISIBLE, sans appel au LLM
4. Classement (LLM, texte seul)  outil analyser_document → type, confiance, informations trouvées
5. Règles (code)                 type attendu ? confiance ? expiration ? ancienneté ? cohérence avec le dossier ?
6. Résultat                      verifie · a_verifier · refuse + motifs + alertes
```

Prérequis d'exploitation : Tesseract 5 installé sur le serveur avec les données de langue `fra` (variable `TESSDATA_PREFIX`).

### 5.2 Types de documents reconnus

Les 47 types du catalogue (§ 3 de `catalogue-pieces.md`), regroupés en familles : identité, situation familiale, domicile, patrimoine,
revenus, indépendants et entreprises, banque et crédits, projet financé. `permis_conduire` est reconnu pour pouvoir expliquer
le refus (non accepté comme pièce d'identité). L'enum de l'outil `analyser_document` et les indices ajoutés au prompt sont générés à partir du catalogue.

### 5.3 Règles de décision (code)

Appliquées dans l'ordre ; la première règle de refus qui s'applique l'emporte.

| # | Règle | Résultat |
|---|---|---|
| R1 | Lisibilité insuffisante (§ 5.1, étape 3) ou `lisible` = false | `refuse` · `ILLISIBLE` : « Le document est flou ou coupé. Reprenez la photo à plat, bien éclairée. » |
| R2 | `type_detecte` ∉ types acceptés de la pièce **et** `confiance` ≥ 0,80 | `refuse` · `MAUVAIS_TYPE` (+ `suggestion_piece` si une autre pièce correspond) |
| R3 | `type_detecte` ∉ types acceptés **et** `confiance` < 0,80 | `a_verifier` · `TYPE_INCERTAIN` |
| R4 | Pièce d'identité : `date_expiration` < aujourd'hui | `refuse` · `EXPIRE` |
| R5 | Carte d'identité : la date d'expiration n'est pas trouvée dans le texte | `a_verifier` · `EXPIRATION_NON_LUE` (le courtier contrôle, ou l'emprunteur dépose le verso) |
| R6 | Justificatif de domicile : `date_document` > 3 mois | `refuse` · `TROP_ANCIEN` |
| R7 | Bulletin de salaire : `periode` hors des 3 derniers mois | `refuse` · `PERIODE_HORS_DELAI` |
| R8 | Bulletin de salaire : même `periode` qu'un bulletin déjà déposé pour le même emprunteur | `refuse` · `DOUBLON` |
| R9 | Type accepté, `confiance` < 0,80 | `a_verifier` · `TYPE_INCERTAIN` |
| R10 | Sinon | `verifie` |

**Alertes de cohérence** (n'empêchent pas `verifie`, transmises au courtier et affichées dans « Contrôle IA ») :

| Alerte | Condition |
|---|---|
| `NOM_DIFFERENT` | Nom lu ≠ nom de l'emprunteur (si connu ; comparaison sans accents ni casse) |
| `MONTANT_ECART` | Facture / devis / bon de commande : `montant_ttc` s'écarte de plus de 20 % de `montant_souhaite` |
| `REVENU_ECART` | Bulletin : `net_a_payer` s'écarte de plus de 15 % de la part de revenus déclarée |
| `DOCUMENT_ETRANGER` | Pays du document ≠ France (information) |

### 5.4 Ce qui est extrait, par type

| Type | Informations lues | Jamais extrait |
|---|---|---|
| `carte_identite`, `passeport`, `titre_sejour` | nom, prénom, date d'expiration, pays ; indice MRZ (type, pays) calculé par le code | numéro du document, MRZ, date et lieu de naissance, photo |
| `bulletin_salaire` | période (mois), net à payer, nom du salarié, employeur | numéro de sécurité sociale |
| `avis_imposition` | année des revenus, revenu fiscal de référence, nom | numéro fiscal |
| `facture`, `devis`, `bon_commande` | émetteur, date, montant TTC, objet (ex. « véhicule ») | coordonnées bancaires |
| `facture_energie`, `facture_telecom`, `quittance_loyer` | date du document, nom, ville | numéro de client, IBAN |
| `releve_compte`, `releve_epargne` | période, nom du titulaire, banque, solde final (épargne) | IBAN, détail des opérations |

### 5.5 Masquage avant envoi au LLM

Appliqué par le code sur le texte extrait. Le texte masqué est le seul envoyé au LLM ; le texte brut n'est ni stocké ni loggé.

| Donnée | Détection | Remplacée par |
|---|---|---|
| Zone MRZ | lignes de 25 caractères ou plus en `A-Z 0-9 <` contenant `<<` | `[MASQUÉ : zone MRZ]` (après calcul de l'indice) |
| N° de document | ligne contenant « N° du document », « Document No », « N° de passeport » | fin de ligne → `[MASQUÉ]` |
| Date et lieu de naissance | ligne contenant « naissance », « Date of birth », « Né(e) le » | fin de ligne → `[MASQUÉ]` |
| N° de sécurité sociale | 13 ou 15 chiffres au format NIR | `[MASQUÉ]` |
| IBAN | code pays + 2 chiffres + 11 à 30 caractères | `[MASQUÉ]` |
| N° fiscal | ligne contenant « numéro fiscal » ou « N° fiscal » | fin de ligne → `[MASQUÉ]` |

Indice MRZ transmis au LLM : `zone MRZ détectée = oui (format carte d'identité | passeport | titre de séjour, pays XXX)` ou `non`.

---

## 6. Contrat LLM — analyse de document

### 6.1 Appel

Même endpoint et modèle que la spec 001 (`nova-lite`). **Texte uniquement** : un appel par fichier, `temperature` = 0, timeout 30 s.
Texte extrait limité à 6 000 caractères. Le message commence par un rôle `user` (contrainte Bedrock) ; pas de `tool_choice`.

```json
{
  "model": "nova-lite",
  "temperature": 0,
  "messages": [
    { "role": "system", "content": "<prompt § 6.2>" },
    { "role": "user", "content": "Pièce attendue : identite (types acceptés : carte_identite, passeport, titre_sejour).\nIndices calculés par le code : zone MRZ détectée = oui (format carte d'identité, pays FRA).\n\nTexte extrait du document :\n<<<\n…texte masqué…\n>>>" }
  ],
  "tools": [ { "type": "function", "function": { "name": "analyser_document", "…": "§ 6.3" } } ]
}
```
Si la réponse ne contient pas d'appel à `analyser_document` → fichier en `a_verifier`, motif `ANALYSE_IMPOSSIBLE`.

### 6.2 Prompt système (version 2.0)

```text
Tu analyses des pièces justificatives pour une demande de crédit. Tu reçois le TEXTE extrait du document par OCR (il peut contenir des erreurs de lecture), ainsi que des indices calculés par le code.
Appelle toujours analyser_document.

- type_document : le type qui correspond le mieux au document, parmi la liste. « autre » si aucun ne convient.
- confiance : entre 0 et 1, ta certitude sur le type. Baisse-la si le texte est très incomplet.
- lisible : false si le texte est trop pauvre ou trop déformé pour identifier le document.
- Ne remplis que les informations réellement présentes dans le texte. N'invente et ne déduis rien.
- Dates au format AAAA-MM-JJ, période de bulletin au format AAAA-MM, montants en euros sans symbole.
- Les passages [MASQUÉ] ont été retirés volontairement : ne cherche pas à les reconstituer.
- Ne juge pas l'authenticité du document.
```

### 6.3 Outil `analyser_document`

```json
{
  "name": "analyser_document",
  "description": "Renvoie le type du document et les informations lisibles utiles au contrôle.",
  "parameters": {
    "type": "object",
    "properties": {
      "type_document": { "type": "string", "enum": ["carte_identite", "passeport", "titre_sejour", "permis_conduire", "bulletin_salaire", "avis_imposition", "releve_compte", "releve_epargne", "facture_energie", "facture_telecom", "quittance_loyer", "facture", "devis", "bon_commande", "compromis_vente", "tableau_amortissement", "offre_credit", "certificat_scolarite", "autre"] },
      "confiance": { "type": "number", "minimum": 0, "maximum": 1 },
      "lisible": { "type": "boolean" },
      "pays": { "type": "string", "description": "Code ISO à 2 lettres, ex. FR" },
      "nom": { "type": "string" },
      "prenom": { "type": "string" },
      "date_document": { "type": "string", "description": "AAAA-MM-JJ" },
      "date_expiration": { "type": "string", "description": "AAAA-MM-JJ" },
      "periode": { "type": "string", "description": "AAAA-MM (bulletin, relevé)" },
      "emetteur": { "type": "string", "description": "Entreprise, employeur ou banque" },
      "montant_ttc": { "type": "number", "minimum": 0 },
      "net_a_payer": { "type": "number", "minimum": 0 },
      "revenu_fiscal_reference": { "type": "number", "minimum": 0 },
      "objet": { "type": "string", "description": "Ce qui est facturé ou commandé, en quelques mots" }
    },
    "required": ["type_document", "confiance", "lisible"]
  }
}
```
Ici `required` est volontaire et limité aux 3 champs toujours déterminables ; les autres restent facultatifs.
Le code valide les formats (dates, nombres) ; une valeur mal formée est ignorée et le fichier passe en `a_verifier`.

---

## 7. Stockage, sécurité, RGPD

- **Stockage** : objet chiffré (ex. S3 `eu-west-3`, chiffrement KMS), clé `dossiers/{dossier_id}/{fichier_id}`, accès uniquement par le backend. Aucune URL publique ; l'aperçu passe par l'API.
- **Nom de fichier** : le nom d'origine est conservé pour l'affichage uniquement ; jamais utilisé comme chemin.
- **Antivirus** : analyse avant tout traitement (ex. ClamAV).
- **Logs** : `dossier_id`, `fichier_id`, type détecté, statut, durée, tokens. Jamais l'image, ni les informations lues.
- **Fournisseur LLM** : seul le texte masqué est envoyé ; vérifier que Bedrock ne le conserve pas et ne l'utilise pas pour l'entraînement (configuration du compte et du proxy).
- **Conservation** : fichiers refusés 24 h ; fichiers acceptés [durée à définir avec le DPO], supprimés à la clôture du dossier.
- **Limites** : 10 Mo par fichier, 10 pages, 30 fichiers par dossier, 20 dépôts / dossier / 10 min.
- **Transparence** : l'écran indique que l'IA vérifie le type de document et que le courtier valide le dossier.

Non-fonctionnel : vérification d'un fichier < 15 s au 95e centile ; `GET /pieces` < 300 ms.

---

## 8. Correspondance avec l'écran « Pièces justificatives »

| Élément du design | Source |
|---|---|
| Liste des pièces, compteur « 2 / 6 pièces vérifiées » | `GET /pieces` → `pieces`, `resume` |
| Badge Vérifié / Incomplet / Analyse en cours / À fournir | `piece.statut` ; « Analyse en cours » = appel d'upload en cours côté front |
| Bouton « Ajouter » d'une ligne | `POST /pieces/{piece_code}/fichiers` |
| Puces « E2 · sept. manquant » | fichiers de la pièce `revenus_salarie` (`emprunteur`, `periode` lue) |
| Zone « Déposez vos fichiers ici » | `POST /fichiers` (dépôt libre) |
| Bloc « Contrôle IA » | `motifs` et `alertes` des fichiers, messages prêts à afficher |
| Bouton « Voir le récapitulatif » | actif quand toutes les pièces obligatoires sont `verifiee` ou `a_verifier` (le courtier peut demander la pièce manquante après) |

---

## 9. Critères d'acceptation

| # | Étant donné | Quand | Alors |
|---|---|---|---|
| CA-01 | dossier conso `auto_moto` d'occasion, 1 emprunteur salarié en CDI, locataire | `GET /pieces` | 8 pièces : identite, domicile, revenus_salarie (3), imposition, releves (3), rib, achat_vehicule, carte_grise (facultative) |
| CA-02 | pièce `identite` attendue | dépôt d'une photo nette de carte d'identité valide | 201, `verifie`, `type_detecte` carte_identite, pièce `verifiee` |
| CA-03 | pièce `identite` attendue | dépôt d'une facture EDF | 201, `refuse` · `MAUVAIS_TYPE`, `suggestion_piece` = domicile, pièce toujours `manquante` |
| CA-04 | CA-03 | `reclasser` vers `domicile` | 200, fichier rangé dans `domicile`, pas de nouvel appel LLM |
| CA-05 | pièce `achat_vehicule`, `montant_souhaite` 15 000 | dépôt d'une facture de garage de 14 500 € TTC | `verifie`, aucune alerte |
| CA-06 | idem | dépôt d'une facture de 25 000 € TTC | `verifie` + alerte `MONTANT_ECART` |
| CA-07 | pièce `identite` | carte d'identité expirée | `refuse` · `EXPIRE` |
| CA-08 | — | photo floue (OCR : moins de 40 caractères ou confiance < 55) | `refuse` · `ILLISIBLE` avec conseil de reprise, **sans appel au LLM** |
| CA-09 | — | fichier `.pdf` qui est en réalité un `.exe` | 415 `FORMAT_NON_ACCEPTE`, rien n'est envoyé au LLM |
| CA-10 | — | fichier de 12 Mo | 413 `FICHIER_TROP_GROS` |
| CA-11 | dépôt libre | un bulletin de salaire de septembre | rangé dans `revenus_salarie`, emprunteur 1, `verifie` |
| CA-12 | le LLM ne répond pas | dépôt d'un fichier | fichier conservé en `a_verifier` · `ANALYSE_IMPOSSIBLE` |
| CA-13 | — | n'importe quel dépôt | aucune information interdite (§ 5.4) n'est présente dans la réponse, la base, les logs **ni dans le texte envoyé au LLM** (§ 5.5) |
| CA-14 | PDF avec texte intégré (facture générée) | dépôt | texte lu par PDFBox, sans OCR |

---

## 10. Tests

- **Unitaires** : table des pièces attendues, règles R1 à R10, alertes, statut des pièces, contrôles techniques.
- **Faux LLM** : réponses `analyser_document` prédéfinies pour chaque règle — sans images réelles.
- **Jeu de documents de test** : **spécimens fictifs uniquement** (documents de démonstration, factures générées). Jamais de vraies pièces d'identité dans le dépôt Git ni les fixtures.
- **Validation du modèle** : avant mise en production, mesurer sur 50 à 100 documents fictifs le taux de bon classement de nova-lite, et ajuster le seuil de confiance (0,80 par défaut).

---

## 11. Hors périmètre et questions ouvertes

Hors périmètre : détection de faux documents, signature électronique, vérification d'identité par selfie, récupération des relevés par agrégation bancaire.

Questions ouvertes :
1. La **liste des pièces** (§ 3) est-elle conforme aux exigences du courtier et de ses banques partenaires ?
2. **Nom et prénom de l'emprunteur** : à demander dans le chat (spec 001) pour activer l'alerte `NOM_DIFFERENT` ?
3. **Traitement asynchrone** (file d'attente + suivi) à prévoir si les PDF longs dépassent 30 s.
4. **Qualité de l'OCR sur les photos de pièces d'identité** : à mesurer sur des spécimens ; prévoir un prétraitement (redressement, contraste) si le taux de lecture est insuffisant.
5. Durée de conservation des fichiers (DPO).

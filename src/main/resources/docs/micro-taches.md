# Micro-tâches atomiques — credit-score-angular

103 micro-tâches au total : 2 spikes, 3 initialisation, 4 modèles, 56 implémentation, 38 tests (28 Jasmine + 4 Cypress e2e).
Référence : `docs/plan-implementation.md` — 19 règles (R1–R19), 35 tests (T01–T35)

---

## Points de risque bloquants (Spikes)

### SPIKE-D1 — Valider la formule de progression (bloquant pour I10.2)

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/progress.service.ts` |
| Règle | R12 |
| Test | Calcul manuel produisant 92 % pour 5/6 pièces + étape 1 complète |
| Définition de fini | Formule pondérée arrêtée par écrit retournant 92 pour l'entrée de T25 (poids 20/80 bruts donnent 86,7 — à ajuster) |
| Complexité | S |

### SPIKE-D4 — Arrêter le contrat de données `Transaction` (bloquant pour I14.1)

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/models/transaction.model.ts` |
| Règle | R9 |
| Test | `tsc --noEmit` retourne exit 0 avec `Transaction[]` dans la signature de `detecterPrelevementsRecurrents` |
| Définition de fini | Interface `{ libelle: string; montant: number; mois: number }` exportée et compilable |
| Complexité | XS |

> **Notes documentaires (pas de spike) :** D2 — constante `DEFAULT_TAUX_ANNUEL = 3.5` avant I30.2 ; D3 — JSDoc signalant les limites mock dans I12/I13 ; D5 — HTTPS comme seul chiffrement dans I16 ; D6 — commentaire conflit multi-onglets dans I15 ; D7 — confirmer périmètre WCAG avant I25.

---

## Phase 0 — Initialisation

### I1.1 — Générer le squelette Angular 18 standalone

| Champ | Valeur |
|-------|--------|
| Fichier | Racine (`package.json`, `angular.json`, `src/main.ts`, `src/app/app.config.ts`) |
| Commande | `ng new credit-score-angular --standalone --routing --style=scss --skip-git` |
| Test | `ng build` retourne exit 0 |
| Définition de fini | `ng serve` démarre et `localhost:4200` répond avec le composant racine Angular |
| Dépend de | — |
| Complexité | S |

### I2.1 — Installer Cypress et générer `cypress.config.ts`

| Champ | Valeur |
|-------|--------|
| Fichier | `package.json`, `cypress.config.ts`, `cypress/e2e/` |
| Commande | `npm install cypress @cypress/angular --save-dev` + `npx cypress open` |
| Test | `npx cypress run --headless` s'exécute sans erreur de configuration |
| Définition de fini | `cypress/e2e/` créé, aucune erreur de module |
| Dépend de | I1.1 |
| Complexité | S |

### I3.1 — Créer l'arborescence de dossiers `src/app/`

| Champ | Valeur |
|-------|--------|
| Fichier | `core/models/`, `core/services/`, `shared/components/{header,progress-bar,stepper}/`, `features/etape1-chat/components/{chat-bubble,dossier-panel}/`, `features/etape2-documents/components/{document-category,document-upload}/`, `features/etape3-recap/components/{endettement-bar,attention-points,send-form}/` |
| Test | Tous les chemins de la section A du plan existent dans le système de fichiers |
| Définition de fini | Chaque chemin présent et `ng build` reste au vert |
| Dépend de | I1.1 |
| Complexité | XS |

---

## Groupe 1 — Modèles (Interfaces TypeScript)

### I4.1 — Créer l'interface `PieceJustificative`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/models/piece-justificative.model.ts` |
| Règle | R6, R10 |
| Test | `tsc --noEmit` exit 0 sur `{ statut: 'À fournir' }` |
| Définition de fini | Interface expose `id`, `categorie`, `emprunteurIndex`, `periode`, `statut: 'Vérifié' \| 'Incomplet' \| 'À fournir'`, `fichier?: File` sans erreur TS |
| Dépend de | I3.1 |
| Complexité | XS |

### I5.1 — Créer l'interface `Emprunteur`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/models/emprunteur.model.ts` |
| Règle | R2, R5 |
| Test | `tsc --noEmit` exit 0 sur `{ situationContractuelle: 'CDI' }` |
| Définition de fini | Interface expose `id`, `nom`, `revenuNetMensuel`, `situationContractuelle: 'CDI' \| 'CDD' \| 'Indépendant' \| 'Retraité'` sans erreur TS |
| Dépend de | I3.1 |
| Complexité | XS |

### I6.1 — Créer l'interface `DossierCredit`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/models/dossier-credit.model.ts` |
| Règle | R2–R19 |
| Test | `tsc --noEmit` exit 0 sur `{ typeCredit: 'immobilier', emprunteurs: [] }` |
| Définition de fini | Interface expose `typeCredit`, `prixBien`, `apport`, `emprunteurs: Emprunteur[]`, `creditsEnCours`, `piecesRequises: PieceJustificative[]`, `lastSavedAt?: Date`, `financingNeed`, `notaireFees` sans erreur TS |
| Dépend de | I4.1, I5.1 |
| Complexité | XS |

### I7.1 — Créer l'interface `MessageChat`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/models/message-chat.model.ts` |
| Règle | R1, R9 |
| Test | `tsc --noEmit` exit 0 sur `{ role: 'ia', quickReplies: ['Oui'] }` |
| Définition de fini | Interface expose `id`, `role: 'ia' \| 'utilisateur'`, `contenu: string`, `timestamp: Date`, `quickReplies?: string[]` sans erreur TS |
| Dépend de | I3.1 |
| Complexité | XS |

---

## Groupe 2 — Services de calcul pur

### I8.1 — `FinancementCalculatorService` + `calculerFraisNotaire`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/financement-calculator.service.ts` |
| Règle | R3 |
| Test | T06.1, T07.1 |
| Définition de fini | `calculerFraisNotaire(280000) === 22400` et `calculerFraisNotaire(150000) === 12000` |
| Dépend de | I3.1 |
| Complexité | S |

### I8.2 — Méthode `calculerBesoinFinancement`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/financement-calculator.service.ts` |
| Règle | R4 |
| Test | T08.1, T09.1 |
| Définition de fini | `calculerBesoinFinancement(280000, 22400, 40000) === 262400` |
| Dépend de | I8.1 |
| Complexité | XS |

### I8.3 — Méthode `calculerTauxEndettement`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/financement-calculator.service.ts` |
| Règle | R13 |
| Test | T26.1, T27.1 |
| Définition de fini | `calculerTauxEndettement(1480, 6200) ≈ 23.9` et `calculerTauxEndettement(1100, 3000) > 35` |
| Dépend de | I8.1 |
| Complexité | XS |

### I8.4 — Méthode `calculerMensualite`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/financement-calculator.service.ts` |
| Règle | R14 |
| Test | T28.1 |
| Définition de fini | `calculerMensualite(262400, 25, 3.5) > 0` (formule d'amortissement classique) |
| Dépend de | I8.1 |
| Complexité | S |

**Tests — `financement-calculator.service.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T06.1 | `calculerFraisNotaire_280000_egal_22400` | I8.1 | `toBe(22400)` |
| T07.1 | `calculerFraisNotaire_150000_egal_12000` | I8.1 | `toBe(12000)` |
| T08.1 | `calculerBesoinFinancement_avec_apport` | I8.2 | `toBe(262400)` |
| T09.1 | `calculerBesoinFinancement_sans_apport` | I8.2 | `toBe(216000)` |
| T26.1 | `calculerTauxEndettement_nominal_23_9` | I8.3 | `toBeCloseTo(23.9, 1)` |
| T27.1 | `calculerTauxEndettement_depasse_35` | I8.3 | `toBeGreaterThan(35)` |
| T28.1 | `calculerMensualite_retourne_valeur_positive` | I8.4 | `toBeGreaterThan(0)` |

---

### I9.1 — `PiecesRequisesService` + `genererListe`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/pieces-requises.service.ts` |
| Règle | R5 |
| Test | T10.1, T11.1 |
| Définition de fini | 2 emprunteurs CDI immobilier → pièces d'identité ×2, bulletins ×6, avis d'imposition, relevés ×3, justificatif d'apport, compromis de vente ; 1 emprunteur → pièces ×1, bulletins ×3 |
| Dépend de | I4.1, I6.1 |
| Complexité | M |

### I9.2 — Méthode `detecterManquantes`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/pieces-requises.service.ts` |
| Règle | R10 |
| Test | 3 pièces dont 1 "Vérifié" → retourne 2 |
| Définition de fini | Seules les pièces avec `statut !== 'Vérifié'` sont retournées |
| Dépend de | I9.1 |
| Complexité | XS |

### I9.3 — Méthode `messageManquante`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/pieces-requises.service.ts` |
| Règle | R10 |
| Test | T21.1 |
| Définition de fini | `messageManquante({ categorie: 'Bulletins de salaire', emprunteurIndex: 2, periode: 'septembre' })` → `"Bulletin de septembre manquant pour l'emprunteur 2"` |
| Dépend de | I9.2 |
| Complexité | XS |

**Tests — `pieces-requises.service.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T10.1 | `genererListe_2_emprunteurs_CDI_immobilier` | I9.1 | Toutes catégories attendues présentes |
| T11.1 | `genererListe_1_emprunteur_CDI` | I9.1 | 1 pièce identité + 3 bulletins |
| T21.1 | `messageManquante_bulletin_septembre_emprunteur2` | I9.3 | `toBe("Bulletin de septembre manquant pour l'emprunteur 2")` |

---

### I10.1 — `ProgressService` + `calculerProgression` (cas 0 % et > 0 %)

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/progress.service.ts` |
| Règle | R12 |
| Test | T23.1, T24.1 |
| Définition de fini | Dossier vide → `0` ; dossier avec `typeCredit` + `prixBien` + un emprunteur → valeur > 0 |
| Dépend de | I6.1, I4.1 |
| Complexité | M |

### I10.2 — Calibrer `calculerProgression` à 92 % (5/6 pièces + étape 1 complète)

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/progress.service.ts` |
| Règle | R12 |
| Test | T25.1 |
| Définition de fini | `calculerProgression` retourne exactement `92` pour étape 1 complète + 5/6 pièces vérifiées selon la formule arrêtée par SPIKE-D1 |
| Dépend de | I10.1, SPIKE-D1 |
| Complexité | S |

**Tests — `dossier.service.spec.ts` (ProgressService)**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T23.1 | `calculerProgression_dossier_vide_retourne_0` | I10.1 | `toBe(0)` |
| T24.1 | `calculerProgression_apres_etape1_superieur_0` | I10.1 | `toBeGreaterThan(0)` |
| T25.1 | `calculerProgression_5_6_pieces_etape1_complete_retourne_92` | I10.2 | `toBe(92)` |

---

## Groupe 3 — Services IA mockés

### I11.1 — `AiExtractionService` + regex `typeCredit`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/ai-extraction.service.ts` |
| Règle | R2 |
| Test | T03.1 |
| Définition de fini | `extraireStructure("appartement à 280 000 €")` émet `{ typeCredit: 'immobilier' }` après 300 ms |
| Dépend de | I6.1 |
| Complexité | M |

### I11.2 — Regex `prixBien` dans `extraireStructure`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/ai-extraction.service.ts` |
| Règle | R2 |
| Test | T04.1 |
| Définition de fini | `extraireStructure("appartement à 280 000 €")` émet `{ prixBien: 280000 }` |
| Dépend de | I11.1 |
| Complexité | S |

### I11.3 — Fallback `clarificationNeeded` dans `extraireStructure`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/ai-extraction.service.ts` |
| Règle | R2 |
| Test | T05.1 |
| Définition de fini | `extraireStructure("Je veux acheter une maison")` émet `{ clarificationNeeded: true }` |
| Dépend de | I11.1 |
| Complexité | XS |

**Tests — `ai-extraction.service.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T03.1 | `extraireStructure_detecte_typeCredit_immobilier` | I11.1 | `fakeAsync` + `tick(300)` + `typeCredit === 'immobilier'` |
| T04.1 | `extraireStructure_detecte_prixBien_280000` | I11.2 | `prixBien === 280000` |
| T05.1 | `extraireStructure_sans_montant_clarificationNeeded` | I11.3 | `clarificationNeeded === true` |

---

### I12.1 — `DocumentClassificationService` + classification document reconnu

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/document-classification.service.ts` |
| Règle | R7 |
| Test | T15.1 |
| Définition de fini | `classifier(File("bulletin septembre emprunteur 2.pdf"))` émet `{ categorie: 'Bulletins de salaire', emprunteurIndex: 2, periode: 'septembre' }` |
| Dépend de | I4.1 |
| Complexité | M |

### I12.2 — Fallback `inconnu` dans `classifier`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/document-classification.service.ts` |
| Règle | R7 |
| Test | T16.1 |
| Définition de fini | Fichier au nom non reconnu → `{ categorie: 'inconnu' }` |
| Dépend de | I12.1 |
| Complexité | XS |

**Tests — `document-classification.service.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T15.1 | `classifier_bulletin_septembre_emprunteur2` | I12.1 | `categorie`, `emprunteurIndex === 2`, `periode === 'septembre'` |
| T16.1 | `classifier_fichier_inconnu_retourne_inconnu` | I12.2 | `categorie === 'inconnu'` |

---

### I13.1 — `PayslipAnalysisService` + `verifierCoherence`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/payslip-analysis.service.ts` |
| Règle | R8 |
| Test | T17.1, T18.1 |
| Définition de fini | `verifierCoherence(6200, 6200).coherent === true` et `verifierCoherence(6200, 4000).coherent === false` (tolérance ± 50 €) |
| Dépend de | I3.1 |
| Complexité | S |

**Tests — `payslip-analysis.service.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T17.1 | `verifierCoherence_revenus_identiques_coherent` | I13.1 | `coherent === true` |
| T18.1 | `verifierCoherence_6200_vs_4000_incoherent` | I13.1 | `coherent === false` |

---

### I14.1 — `BankStatementAnalysisService` + `detecterPrelevementsRecurrents`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/bank-statement-analysis.service.ts` |
| Règle | R9 |
| Test | T19.1 |
| Définition de fini | 3 transactions "loyer" à 180 € sur mois 1, 2, 3 → liste non vide avec `{ montant: 180, libelle: 'loyer' }` |
| Dépend de | SPIKE-D4 |
| Complexité | M |

### I14.2 — Méthode `estDeclareCreditEnCours`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/bank-statement-analysis.service.ts` |
| Règle | R9 |
| Test | T20.1 |
| Définition de fini | `estDeclareCreditEnCours(180, [180]) === true` et `estDeclareCreditEnCours(180, []) === false` |
| Dépend de | I14.1 |
| Complexité | XS |

**Tests — `bank-statement-analysis.service.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T19.1 | `detecterPrelevementsRecurrents_180_3_mois_liste_non_vide` | I14.1 | `length > 0` |
| T20.1 | `estDeclareCreditEnCours_180_dans_[180]_retourne_true` | I14.2 | `toBe(true)` |

---

## Groupe 4 — Services d'état et soumission

### I15.1 — `DossierService` + `dossier$` + `mettreAJour`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/dossier.service.ts` |
| Règle | R11 |
| Test | `mettreAJour({ prixBien: 280000 })` → `dossier$.getValue().prixBien === 280000` |
| Définition de fini | `mettreAJour` merge les données partielles dans le `BehaviorSubject` et les abonnés reçoivent la nouvelle valeur |
| Dépend de | I6.1 |
| Complexité | S |

### I15.2 — `startAutoSave`, `stopAutoSave` et `lastSavedAt$`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/dossier.service.ts` |
| Règle | R11 |
| Test | T22.1 |
| Définition de fini | `startAutoSave(30000)` + `tick(30000)` → `localStorage` contient le dossier JSON et `lastSavedAt$.getValue()` non nul ; `stopAutoSave()` vide le timer |
| Dépend de | I15.1 |
| Complexité | M |

### I15.3 — Méthode `chargerBrouillon`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/dossier.service.ts` |
| Règle | R11 |
| Test | `localStorage.setItem(key, JSON.stringify(dossier))` → `chargerBrouillon()` retourne l'objet désérialisé |
| Définition de fini | `chargerBrouillon()` retourne `DossierCredit` depuis `localStorage` ou `null` si absent |
| Dépend de | I15.1 |
| Complexité | XS |

**Tests — `dossier.service.spec.ts` (DossierService)**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T22.1 | `startAutoSave_apres_30s_localStorage_non_nul_et_lastSavedAt_emis` | I15.2 | `fakeAsync` + `tick(30000)` + `localStorage.getItem(key)` non nul + `lastSavedAt$.getValue()` non nul |

---

### I16.1 — `DossierSubmissionService` + `envoyer`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/core/services/dossier-submission.service.ts` |
| Règle | R15, R16, R17, R18 |
| Test | T32.1 |
| Définition de fini | `envoyer` appelle `HttpClient.post` avec URL `https://…` et corps `FormData`, sans aucun appel vers `/banque/**` |
| Dépend de | I6.1 |
| Complexité | M |

**Tests — `dossier-submission.service.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T32.1 | `envoyer_utilise_HTTPS_et_FormData` | I16.1 | `HttpTestingController.expectOne(req => req.url.startsWith('https://') && req.body instanceof FormData)` |

---

## Groupe 5 — Routing

### I17.1 — Configurer `app.routes.ts` avec les 4 routes

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/app.routes.ts` |
| Test | `RouterTestingModule.withRoutes(routes)` + navigation `/etape/1` → `Etape1ChatComponent` activé |
| Définition de fini | `ng build` compile sans erreur et chacune des 3 routes monte le bon composant conteneur |
| Dépend de | I23.1, I26.1, I30.1 |
| Complexité | S |

---

## Groupe 6 — Composants partagés

### I19.1 — `ProgressBarComponent`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/shared/components/progress-bar/progress-bar.component.ts/.html/.scss` |
| Règle | R12 |
| Test | `pourcentage = 50` → DOM affiche "50 %" ; `pourcentage = 95` → classe CSS "complet" |
| Définition de fini | Largeur de barre proportionnelle à `pourcentage`, classe CSS distincte au-delà de 90 |
| Dépend de | I3.1 |
| Complexité | S |

### I18.1 — `HeaderComponent`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/shared/components/header/header.component.ts/.html/.scss` |
| Règle | R11 |
| Test | `lastSavedAt$.next(new Date('2026-01-01T14:30:00'))` → DOM affiche "Brouillon enregistré à 14:30" |
| Définition de fini | DOM affiche l'heure du dernier enregistrement via le pipe `async`, tiret si `null` |
| Dépend de | I15.2 |
| Complexité | S |

### I20.1 — `StepperComponent` : classe + inputs

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/shared/components/stepper/stepper.component.ts` |
| Test | `TestBed.createComponent(StepperComponent)` avec `etapeActive = 2` compile sans erreur |
| Définition de fini | `@Input() etapeActive: 1 \| 2 \| 3` et `@Input() pourcentage: number` typés correctement sans erreur TS |
| Dépend de | I3.1 |
| Complexité | XS |

### I20.2 — `StepperComponent` : template `[routerLink]` + `ProgressBarComponent`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/shared/components/stepper/stepper.component.html/.scss` |
| Test | `etapeActive = 1` → item "Étape 1" possède la classe CSS active |
| Définition de fini | 3 liens `routerLink` présents, étape active mise en évidence, `ProgressBarComponent` reçoit `[pourcentage]` |
| Dépend de | I20.1, I19.1 |
| Complexité | S |

---

## Groupe 7 — Composants étape 1 (Chat IA)

### I21.1 — `ChatBubbleComponent` : bulle IA / utilisateur

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape1-chat/components/chat-bubble/chat-bubble.component.ts/.html/.scss` |
| Règle | R1 |
| Test | `role = 'ia'` → classe CSS gauche ; `role = 'utilisateur'` → classe CSS droite |
| Définition de fini | Contenu du message affiché, classes CSS de positionnement correctement appliquées selon `role` |
| Dépend de | I7.1 |
| Complexité | S |

### I21.2 — `ChatBubbleComponent` : `quickReplies` + `@Output() quickReply`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape1-chat/components/chat-bubble/chat-bubble.component.ts/.html` |
| Règle | R9 |
| Test | `message.quickReplies = ['Oui', 'Non']` → 2 boutons dans le DOM ; clic "Oui" → `quickReply.emit('Oui')` |
| Définition de fini | Chaque bouton émet la chaîne correspondante au clic |
| Dépend de | I21.1 |
| Complexité | S |

### I22.1 — `DossierPanelComponent` : template données dossier

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape1-chat/components/dossier-panel/dossier-panel.component.ts/.html/.scss` |
| Règle | R2 |
| Test | `dossier.prixBien = 280000` → DOM affiche "280 000 €" |
| Définition de fini | Tous les champs bruts du dossier affichés dans le DOM |
| Dépend de | I6.1 |
| Complexité | S |

### I22.2 — `DossierPanelComponent` : intégration `FinancementCalculatorService`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape1-chat/components/dossier-panel/dossier-panel.component.ts/.html` |
| Règle | R3, R4 |
| Test | `prixBien = 280000`, `apport = 40000` → DOM affiche "22 400 €" (frais) et "262 400 €" (besoin) |
| Définition de fini | Valeurs calculées s'affichent dynamiquement à chaque changement de `dossier` |
| Dépend de | I22.1, I8.1, I8.2 |
| Complexité | S |

### I23.1 — `Etape1ChatComponent` : message d'accueil IA en `ngOnInit`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape1-chat/etape1-chat.component.ts/.html/.scss` |
| Règle | R1 |
| Test | T01.1 |
| Définition de fini | DOM contient le message d'accueil IA après `detectChanges()` |
| Dépend de | I21.1, I7.1 |
| Complexité | S |

### I23.2 — `Etape1ChatComponent` : `<textarea>` + bouton Envoyer

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape1-chat/etape1-chat.component.html` |
| Règle | R1 |
| Test | T02.1 |
| Définition de fini | DOM contient un `<textarea>` et un bouton avec le texte "Envoyer" |
| Dépend de | I23.1 |
| Complexité | XS |

### I23.3 — `Etape1ChatComponent` : appel `AiExtractionService` + mise à jour `DossierService`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape1-chat/etape1-chat.component.ts` |
| Règle | R2 |
| Test | Saisie "appartement 280 000 €" + clic → `dossier$.getValue().prixBien === 280000` |
| Définition de fini | Envoi d'un message met à jour le dossier réactif et une bulle IA de réponse apparaît dans le DOM |
| Dépend de | I23.2, I11.1, I11.2, I15.1 |
| Complexité | M |

### I23.4 — `Etape1ChatComponent` : lancement `startAutoSave` + gestion clarification

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape1-chat/etape1-chat.component.ts` |
| Règle | R2, R11 |
| Test | `ngOnInit` → `startAutoSave` appelé ; `clarificationNeeded: true` → bulle IA de relance dans le DOM |
| Définition de fini | `startAutoSave` lancé à l'initialisation, réponse de relance apparaît quand `clarificationNeeded === true` |
| Dépend de | I23.3, I15.2, I11.3 |
| Complexité | S |

### I23.5 — `Etape1ChatComponent` : calcul et propagation de la progression

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape1-chat/etape1-chat.component.ts` |
| Règle | R12 |
| Test | Après extraction données étape 1, `ProgressService.calculerProgression` appelé et retourne > 0 |
| Définition de fini | Progression recalculée après chaque message, `ProgressBarComponent` reflète la nouvelle valeur |
| Dépend de | I23.3, I10.1 |
| Complexité | S |

**Tests — `etape1-chat.component.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T01.1 | `ngOnInit_affiche_message_accueil_IA` | I23.1 | DOM contient le texte du message d'accueil après `detectChanges()` |
| T02.1 | `DOM_contient_textarea_et_bouton_envoyer` | I23.2 | `querySelector('textarea')` non nul + `querySelector('button')` texte "Envoyer" |

---

## Groupe 8 — Composants étape 2 (Documents)

### I24.1 — `DocumentCategoryComponent` : badge coloré selon statut

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/components/document-category/document-category.component.ts/.html/.scss` |
| Règle | R6 |
| Test | T12.1, T13.1, T14.1 |
| Définition de fini | Chacun des 3 statuts applique la bonne classe CSS au badge (vert/orange/gris) |
| Dépend de | I4.1 |
| Complexité | S |

### I24.2 — `DocumentCategoryComponent` : message pièce manquante

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/components/document-category/document-category.component.html` |
| Règle | R10 |
| Test | `piece.statut = 'À fournir'` → DOM contient le message de pièce manquante |
| Définition de fini | Message affiché pour "Incomplet" et "À fournir", absent pour "Vérifié" |
| Dépend de | I24.1, I9.3 |
| Complexité | S |

**Tests — `document-category.component.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T12.1 | `statut_Verifie_badge_vert` | I24.1 | Classe CSS "verifie" présente sur le badge |
| T13.1 | `statut_Incomplet_badge_orange` | I24.1 | Classe CSS "incomplet" présente sur le badge |
| T14.1 | `statut_A_fournir_badge_gris` | I24.1 | Classe CSS "a-fournir" présente sur le badge |

---

### I25.1 — `DocumentUploadComponent` : `<input type="file">` + drag-and-drop

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/components/document-upload/document-upload.component.ts/.html/.scss` |
| Règle | R7 |
| Test | Événement `drop` avec un fichier → `fichierSelectionne` non nul |
| Définition de fini | Fichier récupérable via `<input>` ou événement drop |
| Dépend de | I3.1 |
| Complexité | M |

### I25.2 — `DocumentUploadComponent` : appel `DocumentClassificationService` + `@Output`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/components/document-upload/document-upload.component.ts` |
| Règle | R7 |
| Test | Dépôt "bulletin septembre emprunteur 2.pdf" → `documentClassifie.emit(...)` avec `categorie === 'Bulletins de salaire'` |
| Définition de fini | Résultat de `classifier()` émis via `@Output` pour tout fichier reconnu |
| Dépend de | I25.1, I12.1 |
| Complexité | S |

### I25.3 — `DocumentUploadComponent` : message d'erreur inline pour fichier inconnu

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/components/document-upload/document-upload.component.html` |
| Règle | R7 |
| Test | Dépôt fichier inconnu → DOM affiche "Fichier non reconnu — veuillez sélectionner manuellement la catégorie" |
| Définition de fini | Message d'erreur s'affiche uniquement pour `categorie === 'inconnu'` |
| Dépend de | I25.2, I12.2 |
| Complexité | XS |

### I26.1 — `Etape2DocumentsComponent` : affichage liste pièces

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/etape2-documents.component.ts/.html/.scss` |
| Règle | R5 |
| Test | Dossier 2 emprunteurs CDI → DOM liste toutes les catégories de pièces |
| Définition de fini | Liste des pièces requises s'affiche dynamiquement selon le dossier courant |
| Dépend de | I9.1, I24.1, I15.1 |
| Complexité | M |

### I26.2 — `Etape2DocumentsComponent` : mise à jour statut après dépôt

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/etape2-documents.component.ts` |
| Règle | R6 |
| Test | Événement `documentClassifie` bulletin E2 septembre → pièce correspondante passe à "Vérifié" |
| Définition de fini | Statut de la pièce mis à jour dans `DossierService` après chaque dépôt reconnu |
| Dépend de | I26.1, I25.2, I15.1 |
| Complexité | S |

### I26.3 — `Etape2DocumentsComponent` : intégration `PayslipAnalysisService`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/etape2-documents.component.ts` |
| Règle | R8 |
| Test | Dépôt bulletin avec `montantBulletin ≠ revenusDeclares` → alerte affichée dans le DOM |
| Définition de fini | Alerte d'incohérence visible uniquement quand l'écart dépasse ± 50 € |
| Dépend de | I26.2, I13.1 |
| Complexité | S |

### I26.4 — `Etape2DocumentsComponent` : intégration `BankStatementAnalysisService`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/etape2-documents.component.ts` |
| Règle | R9 |
| Test | Relevé avec prélèvement 180 €/mois non déclaré → bulle IA "S'agit-il d'un crédit en cours ?" dans le DOM |
| Définition de fini | Question de confirmation IA apparaît uniquement pour les prélèvements non déclarés |
| Dépend de | I26.3, I14.1, I14.2, I21.2 |
| Complexité | M |

### I26.5 — `Etape2DocumentsComponent` : mise à jour progression

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape2-documents/etape2-documents.component.ts` |
| Règle | R12 |
| Test | Avant dépôt → X % ; après dépôt → X + delta % |
| Définition de fini | `calculerProgression` appelé après chaque mise à jour de statut, barre de progression reflète la nouvelle valeur |
| Dépend de | I26.2, I10.1 |
| Complexité | S |

---

## Groupe 9 — Composants étape 3 (Récapitulatif)

### I27.1 — `EndettementBarComponent` : barre visuelle + marqueur 35 %

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape3-recap/components/endettement-bar/endettement-bar.component.ts/.html/.scss` |
| Règle | R13 |
| Test | T26.2 |
| Définition de fini | DOM affiche le taux en % avec le libellé "Plafond usuel : 35 %" et une barre dont la largeur est proportionnelle au taux |
| Dépend de | I3.1 |
| Complexité | S |

### I27.2 — `EndettementBarComponent` : classe CSS rouge si > 35 %

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape3-recap/components/endettement-bar/endettement-bar.component.ts/.html` |
| Règle | R13 |
| Test | T27.2 |
| Définition de fini | Classe "depassement" présente pour `tauxEndettement = 36.7`, absente pour `tauxEndettement = 23.9` |
| Dépend de | I27.1 |
| Complexité | XS |

**Tests — `endettement-bar` (spec ad hoc)**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T26.2 | `tauxEndettement_23_9_affiche_libelle_plafond_35` | I27.1 | DOM contient "23,9 %" et "Plafond usuel : 35 %" |
| T27.2 | `tauxEndettement_36_7_applique_classe_depassement` | I27.2 | Élément barre possède la classe CSS "depassement" |

---

### I28.1 — `AttentionPointsComponent` : points forts

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape3-recap/components/attention-points/attention-points.component.ts/.html/.scss` |
| Règle | R19 |
| Test | T34.1 |
| Définition de fini | `apport = 40000`, `prixBien = 280000` → DOM affiche "Votre apport couvre les frais de notaire" |
| Dépend de | I6.1, I4.1, I8.1 |
| Complexité | M |

### I28.2 — `AttentionPointsComponent` : points à compléter + `[routerLink]`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape3-recap/components/attention-points/attention-points.component.ts/.html` |
| Règle | R19 |
| Test | T35.1 |
| Définition de fini | Chaque pièce non vérifiée génère un élément DOM avec le message et un lien `routerLink` vers `/etape/2` |
| Dépend de | I28.1, I9.2, I9.3 |
| Complexité | S |

**Tests — `attention-points.component.spec.ts`**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T34.1 | `apport_suffisant_affiche_point_fort` | I28.1 | DOM contient texte sur apport couvrant les frais de notaire |
| T35.1 | `piece_manquante_affiche_lien_etape2` | I28.2 | DOM contient `[routerLink]` pointant vers `/etape/2` |

---

### I29.1 — `SendFormComponent` : 2 checkboxes + bouton conditionnel

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape3-recap/components/send-form/send-form.component.ts/.html/.scss` |
| Règle | R15 |
| Test | T29.1, T30.1 (e2e) |
| Définition de fini | Bouton `disabled` si 0 ou 1 case cochée, cliquable quand les 2 cases sont cochées |
| Dépend de | I3.1 |
| Complexité | S |

### I29.2 — `SendFormComponent` : avertissement pièce manquante

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape3-recap/components/send-form/send-form.component.ts/.html` |
| Règle | R16 |
| Test | T31.1 (e2e) |
| Définition de fini | Message "Vous pourrez ajouter la pièce manquante après l'envoi" visible avant/pendant envoi si au moins une pièce non vérifiée, sans bloquer l'envoi |
| Dépend de | I29.1, I9.2 |
| Complexité | S |

### I29.3 — `SendFormComponent` : appel `DossierSubmissionService` + `@Output`

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape3-recap/components/send-form/send-form.component.ts` |
| Règle | R15, R18 |
| Test | T33.1 (e2e) |
| Définition de fini | Clic sur le bouton déclenche `DossierSubmissionService.envoyer()` et émet `dossierEnvoye`, sans aucun appel vers `/banque/**` |
| Dépend de | I29.2, I16.1 |
| Complexité | S |

**Tests e2e — `cypress/e2e/parcours-emprunteur.cy.ts`**

| ID | Description | Dépend de | Assertion |
|----|-------------|-----------|-----------|
| T29.1 | `bouton_envoyer_disabled_sans_case_cochee` | I29.1 | `/etape/3` → `[data-cy="btn-envoyer"]` a attribut `disabled` |
| T30.1 | `bouton_envoyer_actif_avec_2_cases_cochees` | I29.1 | Cocher 2 cases → `disabled` absent du bouton |
| T31.1 | `envoi_avec_piece_manquante_affiche_avertissement` | I29.2 | 5/6 pièces + 2 cases + clic → texte "Vous pourrez ajouter la pièce manquante après l'envoi" visible |
| T33.1 | `aucun_appel_banque_apres_envoi` | I29.3 | `cy.intercept('**/banque**').as('bankCall')` + clic → `@bankCall` jamais déclenché |

---

### I30.1 — `Etape3RecapComponent` : structure + intégration sous-composants

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape3-recap/etape3-recap.component.ts/.html/.scss` |
| Règle | R13, R19, R15, R16 |
| Test | Composant monte sans erreur et affiche les 3 sous-composants |
| Définition de fini | Compile et monte `EndettementBarComponent`, `AttentionPointsComponent` et `SendFormComponent` avec les données du dossier |
| Dépend de | I27.1, I28.1, I29.1, I15.1, I8.3 |
| Complexité | M |

### I30.2 — `Etape3RecapComponent` : mensualité paramétrable + mention "hors assurance"

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/features/etape3-recap/etape3-recap.component.ts/.html` |
| Règle | R14 |
| Test | T28.2 |
| Définition de fini | Mensualité affichée > 0 avec valeurs par défaut (`DEFAULT_TAUX_ANNUEL = 3.5`), recalcul à chaque modification des champs durée/taux, texte "hors assurance" visible |
| Dépend de | I30.1, I8.4 |
| Complexité | S |

**Tests — `etape3-recap` (spec ad hoc)**

| ID | Méthode de test | Dépend de | Assertion |
|----|-----------------|-----------|-----------|
| T28.2 | `mensualite_affichee_superieure_0_avec_mention_hors_assurance` | I30.2 | DOM contient mensualité > 0 et texte "hors assurance" |

---

## Groupe 10 — AppComponent et intégration finale

### I31.1 — `AppComponent` : template Header + Stepper + router-outlet

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/app.component.ts/.html/.scss` |
| Test | `TestBed.createComponent(AppComponent)` → DOM contient `<app-header>`, `<app-stepper>`, `<router-outlet>` |
| Définition de fini | `ng build` compile sans erreur et les 3 éléments présents dans le DOM racine |
| Dépend de | I18.1, I20.2, I17.1 |
| Complexité | S |

### I31.2 — `AppComponent` : abonnement `dossier$` + progression vers Stepper

| Champ | Valeur |
|-------|--------|
| Fichier | `src/app/app.component.ts` |
| Règle | R12 |
| Test | `mettreAJour(...)` → `StepperComponent` reçoit une valeur `pourcentage` > 0 |
| Définition de fini | Chaque changement du dossier recalcule la progression et met à jour la `ProgressBarComponent` via le Stepper |
| Dépend de | I31.1, I15.1, I10.1 |
| Complexité | S |

---

## Tableau récapitulatif — Ordre d'exécution recommandé

| Ordre | ID | Titre court | Fichier | Complexité | Dépend de | Test |
|-------|----|-------------|---------|------------|-----------|------|
| 1 | I1.1 | Générer squelette Angular 18 | racine | S | — | — |
| 2 | I2.1 | Installer Cypress | `package.json`, `cypress.config.ts` | S | I1.1 | — |
| 3 | I3.1 | Créer arborescence dossiers | `src/app/**` | XS | I1.1 | — |
| 4 | I4.1 | Interface `PieceJustificative` | `models/piece-justificative.model.ts` | XS | I3.1 | — |
| 5 | I5.1 | Interface `Emprunteur` | `models/emprunteur.model.ts` | XS | I3.1 | — |
| 6 | I6.1 | Interface `DossierCredit` | `models/dossier-credit.model.ts` | XS | I4.1, I5.1 | — |
| 7 | I7.1 | Interface `MessageChat` | `models/message-chat.model.ts` | XS | I3.1 | — |
| 8 | SPIKE-D1 | Valider formule progression 92 % | `progress.service.ts` | S | I6.1, I4.1 | — |
| 9 | SPIKE-D4 | Interface `Transaction` | `models/transaction.model.ts` | XS | I3.1 | — |
| 10 | I8.1 | `calculerFraisNotaire` | `financement-calculator.service.ts` | S | I3.1 | T06.1, T07.1 |
| 11 | T06.1 | Test frais notaire 280 000 € | `financement-calculator.service.spec.ts` | XS | I8.1 | — |
| 12 | T07.1 | Test frais notaire 150 000 € | `financement-calculator.service.spec.ts` | XS | I8.1 | — |
| 13 | I8.2 | `calculerBesoinFinancement` | `financement-calculator.service.ts` | XS | I8.1 | T08.1, T09.1 |
| 14 | T08.1 | Test besoin financement avec apport | `financement-calculator.service.spec.ts` | XS | I8.2 | — |
| 15 | T09.1 | Test besoin financement sans apport | `financement-calculator.service.spec.ts` | XS | I8.2 | — |
| 16 | I8.3 | `calculerTauxEndettement` | `financement-calculator.service.ts` | XS | I8.1 | T26.1, T27.1 |
| 17 | T26.1 | Test taux endettement nominal | `financement-calculator.service.spec.ts` | XS | I8.3 | — |
| 18 | T27.1 | Test taux endettement > 35 % | `financement-calculator.service.spec.ts` | XS | I8.3 | — |
| 19 | I8.4 | `calculerMensualite` | `financement-calculator.service.ts` | S | I8.1 | T28.1 |
| 20 | T28.1 | Test mensualité > 0 | `financement-calculator.service.spec.ts` | XS | I8.4 | — |
| 21 | I9.1 | `genererListe` | `pieces-requises.service.ts` | M | I4.1, I6.1 | T10.1, T11.1 |
| 22 | T10.1 | Test liste 2 emprunteurs CDI | `pieces-requises.service.spec.ts` | S | I9.1 | — |
| 23 | T11.1 | Test liste 1 emprunteur CDI | `pieces-requises.service.spec.ts` | XS | I9.1 | — |
| 24 | I9.2 | `detecterManquantes` | `pieces-requises.service.ts` | XS | I9.1 | — |
| 25 | I9.3 | `messageManquante` | `pieces-requises.service.ts` | XS | I9.2 | T21.1 |
| 26 | T21.1 | Test message pièce manquante | `pieces-requises.service.spec.ts` | XS | I9.3 | — |
| 27 | I10.1 | `calculerProgression` (0 % et > 0 %) | `progress.service.ts` | M | I6.1, I4.1 | T23.1, T24.1 |
| 28 | T23.1 | Test progression 0 % dossier vide | `dossier.service.spec.ts` | XS | I10.1 | — |
| 29 | T24.1 | Test progression > 0 % après étape 1 | `dossier.service.spec.ts` | XS | I10.1 | — |
| 30 | I10.2 | Calibrer `calculerProgression` à 92 % | `progress.service.ts` | S | I10.1, SPIKE-D1 | T25.1 |
| 31 | T25.1 | Test progression 92 % (5/6 pièces) | `dossier.service.spec.ts` | XS | I10.2 | — |
| 32 | I11.1 | `extraireStructure` + regex typeCredit | `ai-extraction.service.ts` | M | I6.1 | T03.1 |
| 33 | T03.1 | Test extraction typeCredit immobilier | `ai-extraction.service.spec.ts` | S | I11.1 | — |
| 34 | I11.2 | Regex `prixBien` dans `extraireStructure` | `ai-extraction.service.ts` | S | I11.1 | T04.1 |
| 35 | T04.1 | Test extraction prixBien 280 000 | `ai-extraction.service.spec.ts` | XS | I11.2 | — |
| 36 | I11.3 | Fallback `clarificationNeeded` | `ai-extraction.service.ts` | XS | I11.1 | T05.1 |
| 37 | T05.1 | Test clarification sans montant | `ai-extraction.service.spec.ts` | XS | I11.3 | — |
| 38 | I12.1 | `classifier` document reconnu | `document-classification.service.ts` | M | I4.1 | T15.1 |
| 39 | T15.1 | Test classification bulletin E2 septembre | `document-classification.service.spec.ts` | S | I12.1 | — |
| 40 | I12.2 | Fallback `inconnu` dans `classifier` | `document-classification.service.ts` | XS | I12.1 | T16.1 |
| 41 | T16.1 | Test fichier non reconnu → inconnu | `document-classification.service.spec.ts` | XS | I12.2 | — |
| 42 | I13.1 | `verifierCoherence` | `payslip-analysis.service.ts` | S | I3.1 | T17.1, T18.1 |
| 43 | T17.1 | Test cohérence revenus identiques | `payslip-analysis.service.spec.ts` | XS | I13.1 | — |
| 44 | T18.1 | Test incohérence 6 200 vs 4 000 | `payslip-analysis.service.spec.ts` | XS | I13.1 | — |
| 45 | I14.1 | `detecterPrelevementsRecurrents` | `bank-statement-analysis.service.ts` | M | SPIKE-D4 | T19.1 |
| 46 | T19.1 | Test prélèvement 180 €/mois × 3 | `bank-statement-analysis.service.spec.ts` | S | I14.1 | — |
| 47 | I14.2 | `estDeclareCreditEnCours` | `bank-statement-analysis.service.ts` | XS | I14.1 | T20.1 |
| 48 | T20.1 | Test crédit déclaré → pas d'alerte | `bank-statement-analysis.service.spec.ts` | XS | I14.2 | — |
| 49 | I15.1 | `dossier$` + `mettreAJour` | `dossier.service.ts` | S | I6.1 | — |
| 50 | I15.2 | `startAutoSave` + `stopAutoSave` + `lastSavedAt$` | `dossier.service.ts` | M | I15.1 | T22.1 |
| 51 | T22.1 | Test auto-save fakeAsync 30 s | `dossier.service.spec.ts` | S | I15.2 | — |
| 52 | I15.3 | `chargerBrouillon` | `dossier.service.ts` | XS | I15.1 | — |
| 53 | I16.1 | `envoyer` HTTPS + FormData | `dossier-submission.service.ts` | M | I6.1 | T32.1 |
| 54 | T32.1 | Test envoi HTTPS + FormData | `dossier-submission.service.spec.ts` | S | I16.1 | — |
| 55 | I19.1 | `ProgressBarComponent` | `shared/components/progress-bar/` | S | I3.1 | — |
| 56 | I18.1 | `HeaderComponent` | `shared/components/header/` | S | I15.2 | — |
| 57 | I20.1 | `StepperComponent` classe + inputs | `shared/components/stepper/stepper.component.ts` | XS | I3.1 | — |
| 58 | I20.2 | `StepperComponent` template + routerLink | `shared/components/stepper/stepper.component.html` | S | I20.1, I19.1 | — |
| 59 | I21.1 | `ChatBubbleComponent` bulle IA/utilisateur | `features/etape1-chat/components/chat-bubble/` | S | I7.1 | — |
| 60 | I21.2 | `ChatBubbleComponent` quickReplies + @Output | `features/etape1-chat/components/chat-bubble/` | S | I21.1 | — |
| 61 | I22.1 | `DossierPanelComponent` template données brutes | `features/etape1-chat/components/dossier-panel/` | S | I6.1 | — |
| 62 | I22.2 | `DossierPanelComponent` + FinancementCalculatorService | `features/etape1-chat/components/dossier-panel/` | S | I22.1, I8.1, I8.2 | — |
| 63 | I23.1 | `Etape1ChatComponent` message d'accueil | `features/etape1-chat/etape1-chat.component.ts` | S | I21.1, I7.1 | T01.1 |
| 64 | T01.1 | Test DOM contient message d'accueil | `etape1-chat.component.spec.ts` | XS | I23.1 | — |
| 65 | I23.2 | `Etape1ChatComponent` textarea + bouton | `features/etape1-chat/etape1-chat.component.html` | XS | I23.1 | T02.1 |
| 66 | T02.1 | Test DOM textarea + bouton Envoyer | `etape1-chat.component.spec.ts` | XS | I23.2 | — |
| 67 | I23.3 | `Etape1ChatComponent` appel AiExtractionService | `features/etape1-chat/etape1-chat.component.ts` | M | I23.2, I11.1, I11.2, I15.1 | — |
| 68 | I23.4 | `Etape1ChatComponent` startAutoSave + clarification | `features/etape1-chat/etape1-chat.component.ts` | S | I23.3, I15.2, I11.3 | — |
| 69 | I23.5 | `Etape1ChatComponent` propagation progression | `features/etape1-chat/etape1-chat.component.ts` | S | I23.3, I10.1 | — |
| 70 | I24.1 | `DocumentCategoryComponent` badge coloré | `features/etape2-documents/components/document-category/` | S | I4.1 | T12.1, T13.1, T14.1 |
| 71 | T12.1 | Test badge "Vérifié" | `document-category.component.spec.ts` | XS | I24.1 | — |
| 72 | T13.1 | Test badge "Incomplet" | `document-category.component.spec.ts` | XS | I24.1 | — |
| 73 | T14.1 | Test badge "À fournir" | `document-category.component.spec.ts` | XS | I24.1 | — |
| 74 | I24.2 | `DocumentCategoryComponent` message pièce manquante | `features/etape2-documents/components/document-category/` | S | I24.1, I9.3 | — |
| 75 | I25.1 | `DocumentUploadComponent` file input + drag-and-drop | `features/etape2-documents/components/document-upload/` | M | I3.1 | — |
| 76 | I25.2 | `DocumentUploadComponent` + DocumentClassificationService | `features/etape2-documents/components/document-upload/` | S | I25.1, I12.1 | — |
| 77 | I25.3 | `DocumentUploadComponent` message erreur inconnu | `features/etape2-documents/components/document-upload/` | XS | I25.2, I12.2 | — |
| 78 | I26.1 | `Etape2DocumentsComponent` liste pièces | `features/etape2-documents/etape2-documents.component.ts` | M | I9.1, I24.1, I15.1 | — |
| 79 | I26.2 | `Etape2DocumentsComponent` mise à jour statut | `features/etape2-documents/etape2-documents.component.ts` | S | I26.1, I25.2, I15.1 | — |
| 80 | I26.3 | `Etape2DocumentsComponent` + PayslipAnalysisService | `features/etape2-documents/etape2-documents.component.ts` | S | I26.2, I13.1 | — |
| 81 | I26.4 | `Etape2DocumentsComponent` + BankStatementAnalysisService | `features/etape2-documents/etape2-documents.component.ts` | M | I26.3, I14.1, I14.2, I21.2 | — |
| 82 | I26.5 | `Etape2DocumentsComponent` mise à jour progression | `features/etape2-documents/etape2-documents.component.ts` | S | I26.2, I10.1 | — |
| 83 | I27.1 | `EndettementBarComponent` barre + marqueur 35 % | `features/etape3-recap/components/endettement-bar/` | S | I3.1 | T26.2 |
| 84 | T26.2 | Test taux nominal affiché + libellé 35 % | `endettement-bar.component.spec.ts` | XS | I27.1 | — |
| 85 | I27.2 | `EndettementBarComponent` classe rouge > 35 % | `features/etape3-recap/components/endettement-bar/` | XS | I27.1 | T27.2 |
| 86 | T27.2 | Test classe CSS "depassement" > 35 % | `endettement-bar.component.spec.ts` | XS | I27.2 | — |
| 87 | I28.1 | `AttentionPointsComponent` points forts | `features/etape3-recap/components/attention-points/` | M | I6.1, I4.1, I8.1 | T34.1 |
| 88 | T34.1 | Test point fort apport suffisant | `attention-points.component.spec.ts` | XS | I28.1 | — |
| 89 | I28.2 | `AttentionPointsComponent` points à compléter + routerLink | `features/etape3-recap/components/attention-points/` | S | I28.1, I9.2, I9.3 | T35.1 |
| 90 | T35.1 | Test lien routerLink vers /etape/2 | `attention-points.component.spec.ts` | XS | I28.2 | — |
| 91 | I29.1 | `SendFormComponent` 2 checkboxes + bouton conditionnel | `features/etape3-recap/components/send-form/` | S | I3.1 | T29.1, T30.1 |
| 92 | I29.2 | `SendFormComponent` avertissement pièce manquante | `features/etape3-recap/components/send-form/` | S | I29.1, I9.2 | T31.1 |
| 93 | I29.3 | `SendFormComponent` appel `envoyer` + @Output | `features/etape3-recap/components/send-form/` | S | I29.2, I16.1 | T33.1 |
| 94 | I30.1 | `Etape3RecapComponent` structure + sous-composants | `features/etape3-recap/etape3-recap.component.ts` | M | I27.1, I28.1, I29.1, I15.1, I8.3 | — |
| 95 | I30.2 | `Etape3RecapComponent` mensualité paramétrable | `features/etape3-recap/etape3-recap.component.ts/.html` | S | I30.1, I8.4 | T28.2 |
| 96 | T28.2 | Test mensualité > 0 + "hors assurance" | `etape3-recap.component.spec.ts` | XS | I30.2 | — |
| 97 | I17.1 | Configurer routes dans `app.routes.ts` | `src/app/app.routes.ts` | S | I23.1, I26.1, I30.1 | — |
| 98 | I31.1 | `AppComponent` template Header + Stepper + outlet | `src/app/app.component.ts/.html` | S | I18.1, I20.2, I17.1 | — |
| 99 | I31.2 | `AppComponent` abonnement dossier$ + progression | `src/app/app.component.ts` | S | I31.1, I15.1, I10.1 | — |
| 100 | T29.1 | e2e bouton Envoyer disabled sans case | `cypress/e2e/parcours-emprunteur.cy.ts` | S | I29.1 | — |
| 101 | T30.1 | e2e bouton actif avec 2 cases cochées | `cypress/e2e/parcours-emprunteur.cy.ts` | S | I29.1 | — |
| 102 | T31.1 | e2e envoi + avertissement pièce manquante | `cypress/e2e/parcours-emprunteur.cy.ts` | S | I29.2 | — |
| 103 | T33.1 | e2e aucun appel /banque après envoi | `cypress/e2e/parcours-emprunteur.cy.ts` | S | I29.3 | — |

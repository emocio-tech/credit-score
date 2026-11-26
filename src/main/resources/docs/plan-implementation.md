# Plan d'implémentation — Demande de crédit IA : parcours emprunteur

Projet : `credit-score-angular` — Angular 18, standalone components, Jasmine/Karma (unit/integration), Cypress (e2e)
Référence spec : `docs/specification.md` — 19 règles (R1–R19), 35 tests (T01–T35)

---

## A. Fichiers impactés

### Infrastructure du projet

| Chemin | Nature | Raison |
|--------|--------|--------|
| `package.json` | CREATE | Bootstrap Angular 18 + Cypress |
| `angular.json` | CREATE | Configuration workspace Angular CLI |
| `tsconfig.json` / `tsconfig.app.json` / `tsconfig.spec.json` | CREATE | Compilation TypeScript |
| `src/main.ts` | CREATE | Point d'entrée de l'application |
| `src/app/app.config.ts` | CREATE | Configuration standalone (provideRouter, provideHttpClient) |
| `src/app/app.routes.ts` | CREATE | Routes vers les 3 étapes |
| `src/app/app.component.ts/.html/.scss` | CREATE | Composant racine avec header + router-outlet |
| `cypress.config.ts` | CREATE | Configuration Cypress |

### Modèles (core/models)

| Chemin | Nature | Raison |
|--------|--------|--------|
| `src/app/core/models/dossier-credit.model.ts` | CREATE | Interface centrale du dossier (R2 à R19) |
| `src/app/core/models/emprunteur.model.ts` | CREATE | Données d'un emprunteur (revenus, statut) |
| `src/app/core/models/piece-justificative.model.ts` | CREATE | Pièce avec statut Vérifié/Incomplet/À fournir (R6) |
| `src/app/core/models/message-chat.model.ts` | CREATE | Message IA ou utilisateur (R1, R2) |

### Services (core/services)

| Chemin | Nature | Raison |
|--------|--------|--------|
| `src/app/core/services/dossier.service.ts` | CREATE | État central du dossier + auto-save (R11) |
| `src/app/core/services/financement-calculator.service.ts` | CREATE | Frais notaire, besoin financement, mensualité, taux d'endettement (R3, R4, R13, R14) |
| `src/app/core/services/pieces-requises.service.ts` | CREATE | Génération liste pièces + détection manquantes (R5, R10) |
| `src/app/core/services/ai-extraction.service.ts` | CREATE | Extraction NLP simulée depuis texte libre (R2) |
| `src/app/core/services/document-classification.service.ts` | CREATE | Classification automatique de documents (R7) |
| `src/app/core/services/payslip-analysis.service.ts` | CREATE | Contrôle cohérence revenus vs bulletins (R8) |
| `src/app/core/services/bank-statement-analysis.service.ts` | CREATE | Détection prélèvements récurrents (R9) |
| `src/app/core/services/progress.service.ts` | CREATE | Calcul taux de complétion (R12) |
| `src/app/core/services/dossier-submission.service.ts` | CREATE | Envoi sécurisé au courtier, stub HTTPS (R15, R16, R17, R18) |

### Composants partagés (shared/components)

| Chemin | Nature | Raison |
|--------|--------|--------|
| `src/app/shared/components/header/header.component.ts/.html/.scss` | CREATE | Affichage heure dernier enregistrement (R11) |
| `src/app/shared/components/progress-bar/progress-bar.component.ts/.html/.scss` | CREATE | Barre de progression numérique (R12) |
| `src/app/shared/components/stepper/stepper.component.ts/.html/.scss` | CREATE | Navigation entre les 3 étapes |

### Étape 1 — Chat IA (features/etape1-chat)

| Chemin | Nature | Raison |
|--------|--------|--------|
| `src/app/features/etape1-chat/etape1-chat.component.ts/.html/.scss` | CREATE | Conteneur étape 1 : chat + panneau dossier (R1, R2) |
| `src/app/features/etape1-chat/components/chat-bubble/chat-bubble.component.ts/.html/.scss` | CREATE | Bulle de message IA ou utilisateur |
| `src/app/features/etape1-chat/components/dossier-panel/dossier-panel.component.ts/.html/.scss` | CREATE | Panneau "Votre dossier" mis à jour en temps réel (R2, R3, R4) |

### Étape 2 — Documents (features/etape2-documents)

| Chemin | Nature | Raison |
|--------|--------|--------|
| `src/app/features/etape2-documents/etape2-documents.component.ts/.html/.scss` | CREATE | Conteneur étape 2 (R5–R10) |
| `src/app/features/etape2-documents/components/document-category/document-category.component.ts/.html/.scss` | CREATE | Catégorie de pièce avec badge statut (R6, R10) |
| `src/app/features/etape2-documents/components/document-upload/document-upload.component.ts/.html/.scss` | CREATE | Zone de dépôt fichier avec callback classement (R7) |

### Étape 3 — Récapitulatif (features/etape3-recap)

| Chemin | Nature | Raison |
|--------|--------|--------|
| `src/app/features/etape3-recap/etape3-recap.component.ts/.html/.scss` | CREATE | Conteneur étape 3 (R13, R14, R15, R16, R19) |
| `src/app/features/etape3-recap/components/endettement-bar/endettement-bar.component.ts/.html/.scss` | CREATE | Affichage visuel taux endettement vs 35 % (R13) |
| `src/app/features/etape3-recap/components/attention-points/attention-points.component.ts/.html/.scss` | CREATE | Points forts + points à compléter avec liens (R19) |
| `src/app/features/etape3-recap/components/send-form/send-form.component.ts/.html/.scss` | CREATE | 2 cases à cocher + bouton envoi (R15, R16) |

### Fichiers de tests

| Chemin | Nature | Raison |
|--------|--------|--------|
| `src/app/core/services/financement-calculator.service.spec.ts` | CREATE | T06, T07, T08, T09, T26, T27, T28 |
| `src/app/core/services/pieces-requises.service.spec.ts` | CREATE | T10, T11, T21 |
| `src/app/core/services/ai-extraction.service.spec.ts` | CREATE | T03, T04, T05 |
| `src/app/core/services/document-classification.service.spec.ts` | CREATE | T15, T16 |
| `src/app/core/services/payslip-analysis.service.spec.ts` | CREATE | T17, T18 |
| `src/app/core/services/bank-statement-analysis.service.spec.ts` | CREATE | T19, T20 |
| `src/app/core/services/dossier.service.spec.ts` | CREATE | T22, T23, T24, T25 |
| `src/app/core/services/dossier-submission.service.spec.ts` | CREATE | T32 |
| `src/app/features/etape1-chat/etape1-chat.component.spec.ts` | CREATE | T01, T02 |
| `src/app/features/etape2-documents/components/document-category/document-category.component.spec.ts` | CREATE | T12, T13, T14 |
| `src/app/features/etape3-recap/components/attention-points/attention-points.component.spec.ts` | CREATE | T34, T35 |
| `cypress/e2e/parcours-emprunteur.cy.ts` | CREATE | T29, T30, T31, T33 |

---

## B. Étapes d'implémentation

### Phase 0 — Initialisation du projet

**I1 — Générer le projet Angular**
- Quoi : `ng new credit-score-angular --standalone --routing --style=scss --skip-git`
- Où : racine du dépôt
- Pourquoi : le projet n'a aucun fichier Angular (aucun `package.json`, `angular.json`, ni `src/`)
- Dépendances : aucune

**I2 — Installer Cypress**
- Quoi : `npm install cypress @cypress/angular --save-dev` + `npx cypress open` pour générer `cypress.config.ts`
- Où : racine
- Pourquoi : T29, T30, T31, T33 sont des tests e2e
- Dépendances : I1

**I3 — Créer l'arborescence des dossiers**
- Quoi : créer `src/app/core/models/`, `src/app/core/services/`, `src/app/shared/components/`, `src/app/features/etape1-chat/`, `etape2-documents/`, `etape3-recap/` avec leurs sous-dossiers `components/`
- Où : `src/app/`
- Pourquoi : structure Feature-based pour respecter le principe de séparation des responsabilités
- Dépendances : I1

---

### Phase 1 — Modèles de données

**I4 — Créer `PieceJustificative` interface**
- Quoi : interface avec champs `id`, `categorie`, `emprunteurIndex`, `periode` (mois/année), `statut: 'Vérifié' | 'Incomplet' | 'À fournir'`, `fichier?: File`
- Où : `src/app/core/models/piece-justificative.model.ts`
- Pourquoi : R6 — statuts dynamiques ; R10 — identification précise de la pièce manquante
- Dépendances : I3

**I5 — Créer `Emprunteur` interface**
- Quoi : interface avec `id`, `nom`, `revenuNetMensuel`, `situationContractuelle: 'CDI' | 'CDD' | 'Indépendant' | 'Retraité'`
- Où : `src/app/core/models/emprunteur.model.ts`
- Pourquoi : R2 — données structurées extraites de la conversation ; R5 — génération de la liste de pièces
- Dépendances : I3

**I6 — Créer `DossierCredit` interface**
- Quoi : interface principale avec `typeCredit: 'immobilier' | 'vehicule' | 'consommation'`, `prixBien`, `apport`, `emprunteurs: Emprunteur[]`, `creditsEnCours`, `piecesRequises: PieceJustificative[]`, `lastSavedAt?: Date`, `financingNeed`, `notaireFees`
- Où : `src/app/core/models/dossier-credit.model.ts`
- Pourquoi : modèle central référencé par tous les services (R2–R19)
- Dépendances : I4, I5

**I7 — Créer `MessageChat` interface**
- Quoi : interface avec `id`, `role: 'ia' | 'utilisateur'`, `contenu: string`, `timestamp: Date`, `quickReplies?: string[]`
- Où : `src/app/core/models/message-chat.model.ts`
- Pourquoi : R1 — message d'accueil ; R9 — questions de confirmation IA
- Dépendances : I3

---

### Phase 2 — Services de calcul pur (sans HTTP)

**I8 — Créer `FinancementCalculatorService`**
- Quoi : service avec 4 méthodes :
  - `calculerFraisNotaire(prixBien: number): number` → `prixBien * 0.08`
  - `calculerBesoinFinancement(prix, notaire, apport): number` → `prix + notaire - apport`
  - `calculerTauxEndettement(charges, revenus): number` → `(charges / revenus) * 100`
  - `calculerMensualite(capital, dureeAns, tauxAnnuel): number` → formule d'amortissement classique
- Où : `src/app/core/services/financement-calculator.service.ts`
- Pourquoi : R3 (T06, T07), R4 (T08, T09), R13 (T26, T27), R14 (T28)
- Dépendances : I3

**I9 — Créer `PiecesRequisesService`**
- Quoi : service avec méthodes :
  - `genererListe(dossier: DossierCredit): PieceJustificative[]` → génère la liste selon type, nombre d'emprunteurs, statut professionnel
  - `detecterManquantes(pieces: PieceJustificative[]): PieceJustificative[]` → filtre les pièces dont le statut n'est pas "Vérifié"
  - `messageManquante(piece: PieceJustificative): string` → formatte le message ex. "Bulletin de septembre manquant pour l'emprunteur 2"
- Où : `src/app/core/services/pieces-requises.service.ts`
- Pourquoi : R5 (T10, T11), R10 (T21)
- Dépendances : I4, I6

**I10 — Créer `ProgressService`**
- Quoi : service avec méthode `calculerProgression(dossier: DossierCredit, pieces: PieceJustificative[]): number`
  - Poids : étape 1 données = 20 points ; pièces justificatives = 80 points
  - Retourne un entier entre 0 et 100
  - ⚠️ La calibration précise doit être validée contre T25 (5/6 pièces + étape 1 complète = 92 %) — voir point D1
- Où : `src/app/core/services/progress.service.ts`
- Pourquoi : R12 (T23, T24, T25)
- Dépendances : I6, I4

---

### Phase 3 — Services IA simulés (mocks)

**I11 — Créer `AiExtractionService`**
- Quoi : méthode `extraireStructure(texte: string): Observable<Partial<DossierCredit>>` ; mock basé sur RegExp pour détecter montants, mots-clés de type de crédit, nombre d'emprunteurs ; retourne `Observable` via `of(...)` avec `delay(300)` ; si aucun montant exploitable → `clarificationNeeded: true`
- Où : `src/app/core/services/ai-extraction.service.ts`
- Pourquoi : R2 (T03, T04, T05)
- Dépendances : I6, I7

**I12 — Créer `DocumentClassificationService`**
- Quoi : méthode `classifier(fichier: File): Observable<{ categorie: string, emprunteurIndex: number, periode?: string }>` ; mock basé sur le nom du fichier ; pour un fichier non reconnu retourne `{ categorie: 'inconnu' }`
- Où : `src/app/core/services/document-classification.service.ts`
- Pourquoi : R7 (T15, T16)
- Dépendances : I4

**I13 — Créer `PayslipAnalysisService`**
- Quoi : méthode `verifierCoherence(revenusDeclares: number, montantBulletin: number): { coherent: boolean, ecart?: number }` ; tolérance ± 50 €
- Où : `src/app/core/services/payslip-analysis.service.ts`
- Pourquoi : R8 (T17, T18)
- Dépendances : I3

**I14 — Créer `BankStatementAnalysisService`**
- Quoi :
  - `detecterPrelevementsRecurrents(transactions: { libelle: string, montant: number, mois: number }[]): { montant: number, libelle: string }[]` → regroupe par libellé similaire ≥ 2 mois consécutifs
  - `estDeclareCreditEnCours(montant: number, creditsEnCours: number[]): boolean`
- Où : `src/app/core/services/bank-statement-analysis.service.ts`
- Pourquoi : R9 (T19, T20)
- Dépendances : I3

---

### Phase 4 — Service d'état central et soumission

**I15 — Créer `DossierService`**
- Quoi : service singleton (`providedIn: 'root'`) avec :
  - `dossier$: BehaviorSubject<DossierCredit>` — état central
  - `mettreAJour(partial: Partial<DossierCredit>): void`
  - `startAutoSave(intervalMs = 30000): void` — `setInterval` + `localStorage.setItem(...)` + émission `lastSavedAt$`
  - `stopAutoSave(): void` — `clearInterval`
  - `chargerBrouillon(): DossierCredit | null`
- Où : `src/app/core/services/dossier.service.ts`
- Pourquoi : R11 (T22) ; état réactif partagé entre tous les composants
- Dépendances : I6

**I16 — Créer `DossierSubmissionService`**
- Quoi : méthode `envoyer(dossier: DossierCredit): Observable<{ success: boolean, message: string }>` via `HttpClient` + `FormData` ; URL cible en `https://` ; aucun appel vers un endpoint bancaire
- Où : `src/app/core/services/dossier-submission.service.ts`
- Pourquoi : R15, R16, R17 (T32), R18 (T33)
- Dépendances : I6

---

### Phase 5 — Routing

**I17 — Configurer les routes**
- Quoi :
  - `{ path: '', redirectTo: 'etape/1', pathMatch: 'full' }`
  - `{ path: 'etape/1', component: Etape1ChatComponent }`
  - `{ path: 'etape/2', component: Etape2DocumentsComponent }`
  - `{ path: 'etape/3', component: Etape3RecapComponent }`
- Où : `src/app/app.routes.ts`
- Dépendances : I21, I26, I30

---

### Phase 6 — Composants partagés

**I18 — Créer `HeaderComponent`**
- Quoi : affiche le titre + "Brouillon enregistré à [heure]" lié à `DossierService.lastSavedAt$` via `async` pipe
- Où : `src/app/shared/components/header/`
- Pourquoi : R11 (T22)
- Dépendances : I15

**I19 — Créer `ProgressBarComponent`**
- Quoi : `@Input() pourcentage: number` ; barre CSS + chiffre en % ; `[ngClass]` si > 90 %
- Où : `src/app/shared/components/progress-bar/`
- Pourquoi : R12 (T23, T24, T25)
- Dépendances : I3

**I20 — Créer `StepperComponent`**
- Quoi : `@Input() etapeActive: 1 | 2 | 3` ; 3 étapes numérotées avec `[routerLink]` ; intègre `ProgressBarComponent`
- Où : `src/app/shared/components/stepper/`
- Dépendances : I19, I17

---

### Phase 7 — Étape 1 : Chat IA

**I21 — Créer `ChatBubbleComponent`**
- Quoi : `@Input() message: MessageChat` ; bulle gauche (IA) ou droite (utilisateur) ; `quickReplies` → boutons avec `@Output() quickReply: EventEmitter<string>`
- Où : `src/app/features/etape1-chat/components/chat-bubble/`
- Pourquoi : R1, R9
- Dépendances : I7

**I22 — Créer `DossierPanelComponent`**
- Quoi : `@Input() dossier: DossierCredit` ; affiche données structurées (type, prix, frais notaire, besoin financement, apport, emprunteurs) via `FinancementCalculatorService`
- Où : `src/app/features/etape1-chat/components/dossier-panel/`
- Pourquoi : R2 (T03, T04), R3 (T06, T07), R4 (T08, T09)
- Dépendances : I6, I8

**I23 — Créer `Etape1ChatComponent`**
- Quoi :
  - Message d'accueil IA en `ngOnInit()` (R1)
  - `<textarea>` + bouton "Envoyer" (R1)
  - À l'envoi : `AiExtractionService.extraireStructure()` → mise à jour `DossierService` → réponse IA ; si clarification nécessaire, message de relance (R2)
  - Lance `DossierService.startAutoSave()` (R11)
  - Calcule et propage la progression via `ProgressService` (R12)
- Où : `src/app/features/etape1-chat/etape1-chat.component.ts`
- Pourquoi : R1 (T01, T02), R2 (T03–T05), R11 (T22), R12 (T23, T24)
- Dépendances : I11, I15, I10, I21, I22, I20

---

### Phase 8 — Étape 2 : Documents

**I24 — Créer `DocumentCategoryComponent`**
- Quoi : `@Input() piece: PieceJustificative` ; badge coloré (vert/orange/gris) selon statut ; message pièce manquante si statut non "Vérifié"
- Où : `src/app/features/etape2-documents/components/document-category/`
- Pourquoi : R6 (T12, T13, T14), R10 (T21)
- Dépendances : I4, I9

**I25 — Créer `DocumentUploadComponent`**
- Quoi : drag-and-drop + `<input type="file">` ; appelle `DocumentClassificationService.classifier()` ; `@Output() documentClassifie` si reconnu ; message d'erreur inline si `'inconnu'`
- Où : `src/app/features/etape2-documents/components/document-upload/`
- Pourquoi : R7 (T15, T16)
- Dépendances : I12, I4

**I26 — Créer `Etape2DocumentsComponent`**
- Quoi :
  - Affiche la liste des pièces via `PiecesRequisesService` (R5)
  - À chaque dépôt : met à jour le statut dans `DossierService` (R6)
  - Après bulletin : `PayslipAnalysisService.verifierCoherence()` → alerte si incohérence (R8)
  - Après relevé : `BankStatementAnalysisService.detecterPrelevementsRecurrents()` → question de confirmation IA si prélèvement suspect (R9)
  - Met à jour la progression (R12)
- Où : `src/app/features/etape2-documents/etape2-documents.component.ts`
- Pourquoi : R5 (T10, T11), R6 (T12–T14), R7 (T15, T16), R8 (T17, T18), R9 (T19, T20), R10 (T21), R12 (T25)
- Dépendances : I9, I13, I14, I24, I25, I15

---

### Phase 9 — Étape 3 : Récapitulatif

**I27 — Créer `EndettementBarComponent`**
- Quoi : `@Input() tauxEndettement: number` ; barre visuelle avec curseur vs seuil 35 % ; classe CSS rouge si > 35
- Où : `src/app/features/etape3-recap/components/endettement-bar/`
- Pourquoi : R13 (T26, T27)
- Dépendances : I3

**I28 — Créer `AttentionPointsComponent`**
- Quoi : `@Input() dossier` + `@Input() pieces` ; calcule :
  - Points forts : ex. "Votre apport couvre les frais de notaire" si `apport >= fraisNotaire`
  - Points à compléter : pour chaque pièce non "Vérifié" → message + bouton `[routerLink]="['/etape/2']"` "Ajouter la pièce"
- Où : `src/app/features/etape3-recap/components/attention-points/`
- Pourquoi : R19 (T34, T35)
- Dépendances : I6, I4, I8

**I29 — Créer `SendFormComponent`**
- Quoi :
  - 2 checkboxes obligatoires : autorisation transmission + certification exactitude (R15)
  - Bouton "Envoyer au courtier" `[disabled]` tant que les 2 cases non cochées
  - Si pièces manquantes : avertissement avant envoi + envoi autorisé quand même (R16)
  - Appelle `DossierSubmissionService.envoyer()` ; `@Output() dossierEnvoye`
- Où : `src/app/features/etape3-recap/components/send-form/`
- Pourquoi : R15 (T29, T30), R16 (T31), R18 (T33)
- Dépendances : I16

**I30 — Créer `Etape3RecapComponent`**
- Quoi :
  - Résumé complet du dossier (données étape 1)
  - `EndettementBarComponent` avec `FinancementCalculatorService.calculerTauxEndettement()` (R13)
  - Mensualité estimée via `calculerMensualite()` + champ durée/taux paramétrable + mention "hors assurance" (R14)
  - `AttentionPointsComponent` (R19)
  - `SendFormComponent` (R15, R16)
- Où : `src/app/features/etape3-recap/etape3-recap.component.ts`
- Pourquoi : R13 (T26, T27), R14 (T28), R15 (T29, T30), R16 (T31), R18 (T33), R19 (T34, T35)
- Dépendances : I8, I15, I27, I28, I29, I20

---

### Phase 10 — AppComponent

**I31 — Finaliser `AppComponent`**
- Quoi : composant racine standalone incluant `HeaderComponent`, `StepperComponent`, `<router-outlet>` ; s'abonne à `DossierService.dossier$` pour passer la progression au `StepperComponent`
- Où : `src/app/app.component.ts`
- Dépendances : I18, I20, I17, I15

---

## C. Couverture des tests

### Tests unitaires — FinancementCalculatorService

| Test | Règle | Méthode | Assertion |
|------|-------|---------|-----------|
| T06 | R3 | `calculerFraisNotaire(280000)` | = `22400` |
| T07 | R3 | `calculerFraisNotaire(150000)` | ≈ `12000` |
| T08 | R4 | `calculerBesoinFinancement(280000, 22400, 40000)` | = `262400` |
| T09 | R4 | `calculerBesoinFinancement(200000, 16000, 0)` | = `216000` |
| T26 | R13 | `calculerTauxEndettement(1480, 6200)` | ≈ `23.9` |
| T27 | R13 | `calculerTauxEndettement(1100, 3000)` | > `35` |
| T28 | R14 | `calculerMensualite(262400, 25, tauxAnnuel)` | > `0` |

### Tests unitaires — PiecesRequisesService

| Test | Règle | Assertion |
|------|-------|-----------|
| T10 | R5 | Liste immobilier 2 emprunteurs CDI contient : pièces d'identité ×2, bulletins ×6, avis d'imposition, relevés, justificatif d'apport, compromis de vente |
| T11 | R5 | Liste 1 emprunteur : pièces d'identité ×1, bulletins ×3 |
| T21 | R10 | `messageManquante(piece)` = `"Bulletin de septembre manquant pour l'emprunteur 2"` |

### Tests unitaires — DossierService / ProgressService

| Test | Règle | Assertion |
|------|-------|-----------|
| T22 | R11 | `fakeAsync` + `tick(30000)` → `lastSavedAt$` non nul + `localStorage` non nul |
| T23 | R12 | `calculerProgression(dossierVide, [])` = `0` |
| T24 | R12 | Résultat > `0` après extraction étape 1 |
| T25 | R12 | Résultat = `92` pour 5/6 pièces + étape 1 complète ⚠️ voir D1 |

### Tests unitaires — Composants

| Test | Règle | Fichier spec | Assertion |
|------|-------|--------------|-----------|
| T01 | R1 | `etape1-chat.component.spec.ts` | DOM contient le message d'accueil IA |
| T02 | R1 | `etape1-chat.component.spec.ts` | DOM contient `<textarea>` + bouton "Envoyer" |
| T12 | R6 | `document-category.component.spec.ts` | Badge = "Vérifié" |
| T13 | R6 | `document-category.component.spec.ts` | Badge = "Incomplet" |
| T14 | R6 | `document-category.component.spec.ts` | Badge = "À fournir" |
| T34 | R19 | `attention-points.component.spec.ts` | DOM contient texte sur apport suffisant |
| T35 | R19 | `attention-points.component.spec.ts` | DOM contient lien `[routerLink]` vers étape 2 |

### Tests d'intégration

| Test | Règle | Service | Entrée → Résultat attendu |
|------|-------|---------|--------------------------|
| T03 | R2 | `AiExtractionService` | "On veut acheter un appartement à Lyon, à 280 000 €" → `typeCredit = 'immobilier'` |
| T04 | R2 | `AiExtractionService` | même phrase → `prixBien = 280000` |
| T05 | R2 | `AiExtractionService` | "Je veux acheter une maison" → `clarificationNeeded: true` |
| T15 | R7 | `DocumentClassificationService` | fichier "bulletin septembre emprunteur 2.pdf" → catégorie = "Bulletins de salaire", emprunteurIndex = 2, periode = "septembre" |
| T16 | R7 | `DocumentClassificationService` | fichier aléatoire → catégorie = "inconnu" |
| T17 | R8 | `PayslipAnalysisService` | `verifierCoherence(6200, 6200).coherent` = `true` |
| T18 | R8 | `PayslipAnalysisService` | `verifierCoherence(6200, 4000).coherent` = `false` |
| T19 | R9 | `BankStatementAnalysisService` | prélèvement 180 €/mois × 3 + aucun crédit déclaré → liste non vide |
| T20 | R9 | `BankStatementAnalysisService` | même + `estDeclareCreditEnCours(180, [180])` = `true` → aucune alerte |
| T32 | R17 | `DossierSubmissionService` | URL commence par `https://` ; corps = `FormData` |

### Tests e2e (Cypress) — `cypress/e2e/parcours-emprunteur.cy.ts`

| Test | Règle | Flux |
|------|-------|------|
| T29 | R15 | Naviguer `/etape/3` → `[data-cy="btn-envoyer"]` a l'attribut `disabled` |
| T30 | R15 | Cocher 2 cases → bouton n'a plus `disabled` |
| T31 | R16 | Dossier 5/6 pièces + 2 cases + clic "Envoyer" → texte "Vous pourrez ajouter la pièce manquante après l'envoi" visible |
| T33 | R18 | `cy.intercept('**/banque**').as('bankCall')` + clic "Envoyer" → `@bankCall` jamais appelé |

---

## D. Points de risque

| # | Risque | Impact | Action requise |
|---|--------|--------|----------------|
| D1 | Formule de progression (T25 cible 92 %) — poids 20/80 donnent 86,7 % | Bloquant pour `ProgressService` | Valider la formule exacte avant I10 |
| D2 | Taux annuel par défaut pour la mensualité (T28 : "taux = X %") non spécifié | UX étape 3 | Définir une valeur par défaut (ex. 3,5 %) |
| D3 | Mocks basés sur le nom de fichier, pas le contenu (R7, R8, R9) | Écart mock/prod | Documenter les limites dans les specs des services |
| D4 | Format structuré des transactions pour R9 non spécifié | Interface à trancher | Définir le contrat de données avant I14 |
| D5 | R17 : chiffrement applicatif vs simple HTTPS — périmètre à confirmer | Hors scope mock ? | Trancher avant implémentation réelle |
| D6 | Auto-save via `localStorage` : conflits si plusieurs onglets | Hors périmètre spécifié | Documenter la limitation |
| D7 | Accessibilité WCAG du drag-and-drop (R7) | Accessibilité | Confirmer si WCAG s'applique |

---

## E. Résumé de couverture

| Règle | Tests couverts | Phase |
|-------|---------------|-------|
| R1 | T01, T02 | 7 |
| R2 | T03, T04, T05 | 3, 7 |
| R3 | T06, T07 | 2 |
| R4 | T08, T09 | 2 |
| R5 | T10, T11 | 2, 8 |
| R6 | T12, T13, T14 | 8 |
| R7 | T15, T16 | 3, 8 |
| R8 | T17, T18 | 3, 8 |
| R9 | T19, T20 | 3, 8 |
| R10 | T21 | 2, 8 |
| R11 | T22 | 4, 6 |
| R12 | T23, T24, T25 | 2, 7, 8 |
| R13 | T26, T27 | 2, 9 |
| R14 | T28 | 2, 9 |
| R15 | T29, T30 | 9 |
| R16 | T31 | 9 |
| R17 | T32 | 4 |
| R18 | T33 | 9 |
| R19 | T34, T35 | 9 |

**Total : 19 règles couvertes / 35 tests planifiés**

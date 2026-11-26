# Micro-tâches par écran de maquette — credit-score-angular

Source maquettes : `Demande de crédit IA — parcours emprunteur-selection.pdf`
Référence spec : `docs/specification.md` — 19 règles (R1–R19), 35 tests (T01–T35)
Référence micro-tâches complètes : `docs/micro-taches.md`

---

## Infrastructure commune (bloquants)

### Spikes

| ID | Tâche | Bloque | Complexité |
|----|-------|--------|------------|
| SPIKE-D1 | Valider la formule de progression (cible 92 % pour T25) | I10.2 | S |
| SPIKE-D4 | Interface `Transaction` `{ libelle, montant, mois }` | I14.1 | XS |

### Initialisation Angular

| ID | Tâche | Fichier | Complexité |
|----|-------|---------|------------|
| I1.1 | `ng new credit-score-angular --standalone --routing --style=scss --skip-git` | racine | S |
| I2.1 | Installer Cypress + générer `cypress.config.ts` | `package.json`, `cypress/e2e/` | S |
| I3.1 | Créer l'arborescence `core/models/`, `core/services/`, `shared/`, `features/` | `src/app/` | XS |

### Modèles TypeScript (prérequis de tous les écrans)

| ID | Interface | Champs clés | Complexité |
|----|-----------|-------------|------------|
| I4.1 | `PieceJustificative` | `id`, `categorie`, `emprunteurIndex`, `periode`, `statut: 'Vérifié' \| 'Incomplet' \| 'À fournir'`, `fichier?` | XS |
| I5.1 | `Emprunteur` | `id`, `nom`, `revenuNetMensuel`, `situationContractuelle` | XS |
| I6.1 | `DossierCredit` | `typeCredit`, `prixBien`, `apport`, `emprunteurs[]`, `creditsEnCours`, `piecesRequises[]`, `notaireFees`, `financingNeed`, `lastSavedAt?` | XS |
| I7.1 | `MessageChat` | `id`, `role: 'ia' \| 'utilisateur'`, `contenu`, `timestamp`, `quickReplies?` | XS |

### Routing (prérequis navigation stepper)

| ID | Tâche | Définition de fini |
|----|-------|--------------------|
| I17.1 | Configurer `app.routes.ts` : `'' → etape/1`, `etape/1`, `etape/2`, `etape/3` | `ng build` compile + chaque route monte le bon composant |

---

## Composants transversaux — Header + Stepper (présents sur les 3 écrans)

Maquette : barre supérieure `[Nom de l'app] · Brouillon enregistré à 10:24 · Parler au courtier`
Stepper Emocio : `1. Votre projet | 2. Pièces justificatives | 3. Récap et envoi` + `Dossier complété 45 %`

| ID | Tâche | Règle | Fichier | Test | Complexité |
|----|-------|-------|---------|------|------------|
| I15.1 | `DossierService` : `dossier$: BehaviorSubject` + `mettreAJour()` | R11 | `dossier.service.ts` | — | S |
| I15.2 | `startAutoSave(30000)` + `stopAutoSave()` + `lastSavedAt$` | R11 | `dossier.service.ts` | T22.1 | M |
| T22.1 | Test auto-save `fakeAsync` + `tick(30000)` → `localStorage` non nul | R11 | `dossier.service.spec.ts` | — | S |
| I15.3 | `chargerBrouillon(): DossierCredit \| null` | R11 | `dossier.service.ts` | — | XS |
| I18.1 | `HeaderComponent` : titre + "Brouillon enregistré à [heure]" via `async` pipe sur `lastSavedAt$` | R11 | `shared/header/` | — | S |
| I19.1 | `ProgressBarComponent` : `@Input() pourcentage` + barre CSS + classe CSS si > 90 | R12 | `shared/progress-bar/` | — | S |
| I10.1 | `ProgressService.calculerProgression()` : dossier vide → 0, après étape 1 → > 0 | R12 | `progress.service.ts` | T23.1, T24.1 | M |
| T23.1 | Test progression 0 % — dossier vide | R12 | `dossier.service.spec.ts` | — | XS |
| T24.1 | Test progression > 0 % — après extraction étape 1 | R12 | `dossier.service.spec.ts` | — | XS |
| I10.2 | Calibrer `calculerProgression` à 92 % (5/6 pièces + étape 1 complète) | R12 | `progress.service.ts` | T25.1 | S |
| T25.1 | Test progression = 92 % — 5/6 pièces + étape 1 complète | R12 | `dossier.service.spec.ts` | — | XS |
| I20.1 | `StepperComponent` : `@Input() etapeActive: 1\|2\|3` + `@Input() pourcentage` | — | `shared/stepper/` | — | XS |
| I20.2 | `StepperComponent` template : 3 items `[routerLink]` + étape active + `ProgressBarComponent` | — | `shared/stepper/` | — | S |
| I31.1 | `AppComponent` : `<app-header>` + `<app-stepper>` + `<router-outlet>` | — | `app.component.ts/.html` | — | S |
| I31.2 | `AppComponent` : abonnement `dossier$` → `ProgressService` → `[pourcentage]` vers Stepper | R12 | `app.component.ts` | — | S |

---

## Écran 1 — Chat IA de demande

### Section 1.1 — Assistant crédit (zone de chat)

Maquette :
- Message IA d'accueil : *"Décrivez votre projet, je prépare le dossier pour votre courtier."*
- Bulles utilisateur / IA alternées
- Boutons de réponse rapide : **Aucun crédit | Crédit auto | Crédit conso | Prêt immobilier**
- Zone de saisie : `Votre réponse` + bouton **Envoyer**
- Confirmation inline : *"Ajouté au dossier : type, prix, apport"*

| ID | Tâche | Règle | Fichier | Test | Complexité |
|----|-------|-------|---------|------|------------|
| I7.1 | Interface `MessageChat` | R1, R9 | `models/message-chat.model.ts` | — | XS |
| I11.1 | `AiExtractionService` : regex `typeCredit` + `of(...).pipe(delay(300))` | R2 | `ai-extraction.service.ts` | T03.1 | M |
| T03.1 | Test extraction `typeCredit = 'immobilier'` depuis phrase libre | R2 | `ai-extraction.service.spec.ts` | — | S |
| I11.2 | Regex `prixBien` dans `extraireStructure` | R2 | `ai-extraction.service.ts` | T04.1 | S |
| T04.1 | Test extraction `prixBien = 280000` | R2 | `ai-extraction.service.spec.ts` | — | XS |
| I11.3 | Fallback `clarificationNeeded: true` quand aucun montant détecté | R2 | `ai-extraction.service.ts` | T05.1 | XS |
| T05.1 | Test "Je veux acheter une maison" → `clarificationNeeded === true` | R2 | `ai-extraction.service.spec.ts` | — | XS |
| I21.1 | `ChatBubbleComponent` : bulle gauche (IA) / droite (utilisateur) | R1 | `etape1-chat/components/chat-bubble/` | — | S |
| I21.2 | `ChatBubbleComponent` : `quickReplies` + `@Output() quickReply` → boutons de réponse rapide | R9 | `etape1-chat/components/chat-bubble/` | — | S |
| I23.1 | `Etape1ChatComponent` : message d'accueil IA en `ngOnInit()` | R1 | `etape1-chat.component.ts` | T01.1 | S |
| T01.1 | Test DOM contient le message d'accueil IA après `detectChanges()` | R1 | `etape1-chat.component.spec.ts` | — | XS |
| I23.2 | `Etape1ChatComponent` : `<textarea>` + bouton **Envoyer** | R1 | `etape1-chat.component.html` | T02.1 | XS |
| T02.1 | Test DOM contient `<textarea>` + bouton texte "Envoyer" | R1 | `etape1-chat.component.spec.ts` | — | XS |
| I23.3 | `Etape1ChatComponent` : `envoyerMessage()` → `AiExtractionService` → `DossierService.mettreAJour()` → bulle IA réponse | R2 | `etape1-chat.component.ts` | — | M |
| I23.4 | `Etape1ChatComponent` : `startAutoSave()` en `ngOnInit()` + branche `clarificationNeeded` → message de relance | R2, R11 | `etape1-chat.component.ts` | — | S |
| I23.5 | `Etape1ChatComponent` : recalcul `ProgressService` après chaque message → `ProgressBarComponent` | R12 | `etape1-chat.component.ts` | — | S |

### Section 1.2 — Votre dossier (panneau droit)

Maquette :
- *"Rempli au fil de la conversation."*
- Champs : **Type de crédit | Prix du bien | Apport | Frais de notaire (estimé) | Emprunteurs | Revenus nets / mois | Crédits en cours | Durée souhaitée**
- Bouton **Continuer vers les pièces**

| ID | Tâche | Règle | Fichier | Test | Complexité |
|----|-------|-------|---------|------|------------|
| I8.1 | `FinancementCalculatorService.calculerFraisNotaire(prixBien)` → `prixBien * 0.08` | R3 | `financement-calculator.service.ts` | T06.1, T07.1 | S |
| T06.1 | Test `calculerFraisNotaire(280000) === 22400` | R3 | `financement-calculator.service.spec.ts` | — | XS |
| T07.1 | Test `calculerFraisNotaire(150000) === 12000` | R3 | `financement-calculator.service.spec.ts` | — | XS |
| I8.2 | `calculerBesoinFinancement(prix, notaire, apport)` → `prix + notaire - apport` | R4 | `financement-calculator.service.ts` | T08.1, T09.1 | XS |
| T08.1 | Test `calculerBesoinFinancement(280000, 22400, 40000) === 262400` | R4 | `financement-calculator.service.spec.ts` | — | XS |
| T09.1 | Test `calculerBesoinFinancement(200000, 16000, 0) === 216000` | R4 | `financement-calculator.service.spec.ts` | — | XS |
| I22.1 | `DossierPanelComponent` : `@Input() dossier` + affichage des champs bruts | R2 | `etape1-chat/components/dossier-panel/` | — | S |
| I22.2 | `DossierPanelComponent` : injection `FinancementCalculatorService` → affichage frais notaire + besoin de financement | R3, R4 | `etape1-chat/components/dossier-panel/` | — | S |

---

## Écran 2 — Pièces justificatives

### Section 2.1 — Pièces demandées (liste + upload)

Maquette :
- Sous-titre : *"Liste établie d'après votre projet : prêt immobilier, 2 emprunteurs salariés."*
- Compteur : `X pièces vérifiées`
- Catégories avec badge coloré :
  - **Pièces d'identité** — Emprunteur 1 et emprunteur 2 · 2 fichiers → `Vérifié` (vert)
  - **Bulletins de salaire — 3 derniers mois** — 5/6 reçus · il manque septembre pour l'emprunteur 2 → `Incomplet` (orange) + bouton **Ajouter** + puces `E1·juil. | E1·août | E1·sept. | E2·juil. | E2·août | E2·sept. manquant`
  - **Dernier avis d'imposition** — Foyer fiscal commun · 1 fichier
  - **Relevés de compte — 3 derniers mois** — Compte joint · 3 fichiers · lecture par l'IA → `Analyse en cours`
  - **Justificatif d'apport** — Relevé d'épargne montrant 40 000 € → `À fournir` (gris)
  - **Compromis de vente** — Dès qu'il est signé · facultatif pour une première étude
- Zone de dépôt : *"Déposez vos fichiers ici · PDF, JPG ou photo. L'IA reconnaît la pièce et la range au bon endroit."* + bouton **Parcourir mes fichiers**

| ID | Tâche | Règle | Fichier | Test | Complexité |
|----|-------|-------|---------|------|------------|
| I4.1 | Interface `PieceJustificative` | R6, R10 | `models/piece-justificative.model.ts` | — | XS |
| I9.1 | `PiecesRequisesService.genererListe(dossier)` : pièces d'identité ×N, bulletins ×(3×N), avis d'imposition, relevés ×3, justificatif d'apport, compromis de vente | R5 | `pieces-requises.service.ts` | T10.1, T11.1 | M |
| T10.1 | Test liste 2 emprunteurs CDI immobilier → toutes catégories attendues | R5 | `pieces-requises.service.spec.ts` | — | S |
| T11.1 | Test liste 1 emprunteur CDI → pièce d'identité ×1, bulletins ×3 | R5 | `pieces-requises.service.spec.ts` | — | XS |
| I9.2 | `detecterManquantes(pieces)` → filtre `statut !== 'Vérifié'` | R10 | `pieces-requises.service.ts` | — | XS |
| I9.3 | `messageManquante(piece)` → `"Bulletin de septembre manquant pour l'emprunteur 2"` | R10 | `pieces-requises.service.ts` | T21.1 | XS |
| T21.1 | Test `messageManquante` → chaîne attendue | R10 | `pieces-requises.service.spec.ts` | — | XS |
| I24.1 | `DocumentCategoryComponent` : `@Input() piece` + badge coloré selon `statut` (vert/orange/gris) | R6 | `etape2-documents/components/document-category/` | T12.1, T13.1, T14.1 | S |
| T12.1 | Test badge "Vérifié" → classe CSS verte | R6 | `document-category.component.spec.ts` | — | XS |
| T13.1 | Test badge "Incomplet" → classe CSS orange | R6 | `document-category.component.spec.ts` | — | XS |
| T14.1 | Test badge "À fournir" → classe CSS grise | R6 | `document-category.component.spec.ts` | — | XS |
| I24.2 | `DocumentCategoryComponent` : message pièce manquante si `statut !== 'Vérifié'` | R10 | `etape2-documents/components/document-category/` | — | S |
| I12.1 | `DocumentClassificationService.classifier(fichier)` : parsing nom de fichier → `{ categorie, emprunteurIndex, periode? }` | R7 | `document-classification.service.ts` | T15.1 | M |
| T15.1 | Test `"bulletin septembre emprunteur 2.pdf"` → `categorie='Bulletins de salaire'`, `emprunteurIndex=2`, `periode='septembre'` | R7 | `document-classification.service.spec.ts` | — | S |
| I12.2 | Fallback `{ categorie: 'inconnu' }` pour fichier non reconnu | R7 | `document-classification.service.ts` | T16.1 | XS |
| T16.1 | Test fichier aléatoire → `categorie === 'inconnu'` | R7 | `document-classification.service.spec.ts` | — | XS |
| I25.1 | `DocumentUploadComponent` : `<input type="file">` + handlers drag-and-drop (`dragover`/`dragleave`/`drop`) | R7 | `etape2-documents/components/document-upload/` | — | M |
| I25.2 | `DocumentUploadComponent` : appel `DocumentClassificationService.classifier()` + `@Output() documentClassifie` | R7 | `etape2-documents/components/document-upload/` | — | S |
| I25.3 | `DocumentUploadComponent` : message d'erreur inline si `categorie === 'inconnu'` | R7 | `etape2-documents/components/document-upload/` | — | XS |
| I26.1 | `Etape2DocumentsComponent` : liste des pièces via `PiecesRequisesService` → `DocumentCategoryComponent[]` | R5 | `etape2-documents.component.ts` | — | M |
| I26.2 | `Etape2DocumentsComponent` : handler `(documentClassifie)` → mise à jour `statut` dans `DossierService` | R6 | `etape2-documents.component.ts` | — | S |
| I26.5 | `Etape2DocumentsComponent` : recalcul `ProgressService` après chaque changement de statut | R12 | `etape2-documents.component.ts` | — | S |

### Section 2.2 — Contrôle IA

Maquette :
- *"Revenus des bulletins cohérents avec vos réponses : [montant] net / mois."*
- *"Prélèvement mensuel de [montant] vers un organisme de crédit sur les relevés. S'agit-il d'un crédit en cours ?"*
- Boutons : **Oui, à ajouter | Non, autre chose**
- Bas de page : *"Documents chiffrés, partagés uniquement avec votre courtier, conservés [durée de conservation]."*
- Bouton **Voir le récapitulatif**

| ID | Tâche | Règle | Fichier | Test | Complexité |
|----|-------|-------|---------|------|------------|
| I13.1 | `PayslipAnalysisService.verifierCoherence(revenusDeclares, montantBulletin)` → `{ coherent, ecart? }` (tolérance ± 50 €) | R8 | `payslip-analysis.service.ts` | T17.1, T18.1 | S |
| T17.1 | Test `verifierCoherence(6200, 6200).coherent === true` | R8 | `payslip-analysis.service.spec.ts` | — | XS |
| T18.1 | Test `verifierCoherence(6200, 4000).coherent === false` | R8 | `payslip-analysis.service.spec.ts` | — | XS |
| I14.1 | `BankStatementAnalysisService.detecterPrelevementsRecurrents(transactions[])` → liste libellés ≥ 2 mois consécutifs | R9 | `bank-statement-analysis.service.ts` | T19.1 | M |
| T19.1 | Test prélèvement 180 €/mois × 3 → liste non vide `{ montant: 180 }` | R9 | `bank-statement-analysis.service.spec.ts` | — | S |
| I14.2 | `estDeclareCreditEnCours(montant, creditsEnCours[])` → `boolean` | R9 | `bank-statement-analysis.service.ts` | T20.1 | XS |
| T20.1 | Test `estDeclareCreditEnCours(180, [180]) === true` → aucune alerte | R9 | `bank-statement-analysis.service.spec.ts` | — | XS |
| I16.1 | `DossierSubmissionService.envoyer(dossier)` : `HttpClient.post` + `FormData` sur URL `https://` (pas de `/banque/**`) | R17, R18 | `dossier-submission.service.ts` | T32.1 | M |
| T32.1 | Test URL `https://` + corps `FormData` via `HttpTestingController` | R17 | `dossier-submission.service.spec.ts` | — | S |
| I26.3 | `Etape2DocumentsComponent` : après dépôt bulletin → `verifierCoherence()` → alerte si incohérence | R8 | `etape2-documents.component.ts` | — | S |
| I26.4 | `Etape2DocumentsComponent` : après dépôt relevé → `detecterPrelevementsRecurrents()` → bulle IA avec `quickReplies` si prélèvement suspect | R9 | `etape2-documents.component.ts` | — | M |

---

## Écran 3 — Récapitulatif et envoi

### Bloc financement (en-tête de l'écran)

Maquette :
- **Besoin de financement** : `Prix + notaire − apport`
- **Durée souhaitée** : `25 ans · 300 mensualités`
- **Mensualité estimée** : `estimation — Hypothèse [taux] %, hors assurance`
- **Taux d'endettement** : `Confortable — Plafond usuel : 35 %`

| ID | Tâche | Règle | Fichier | Test | Complexité |
|----|-------|-------|---------|------|------------|
| I8.3 | `calculerTauxEndettement(charges, revenus)` → `(charges / revenus) * 100` | R13 | `financement-calculator.service.ts` | T26.1, T27.1 | XS |
| T26.1 | Test `calculerTauxEndettement(1480, 6200) ≈ 23.9` | R13 | `financement-calculator.service.spec.ts` | — | XS |
| T27.1 | Test `calculerTauxEndettement(1100, 3000) > 35` | R13 | `financement-calculator.service.spec.ts` | — | XS |
| I8.4 | `calculerMensualite(capital, dureeAns, tauxAnnuel)` — formule d'amortissement | R14 | `financement-calculator.service.ts` | T28.1 | S |
| T28.1 | Test `calculerMensualite(262400, 25, 3.5) > 0` | R14 | `financement-calculator.service.spec.ts` | — | XS |
| I27.1 | `EndettementBarComponent` : `@Input() tauxEndettement` + barre CSS proportionnelle + libellé "Plafond usuel : 35 %" | R13 | `etape3-recap/components/endettement-bar/` | T26.2 | S |
| T26.2 | Test taux `23.9` → libellé "Plafond usuel : 35 %" affiché | R13 | `endettement-bar.component.spec.ts` | — | XS |
| I27.2 | `EndettementBarComponent` : classe CSS "depassement" si `tauxEndettement > 35` | R13 | `etape3-recap/components/endettement-bar/` | T27.2 | XS |
| T27.2 | Test taux `36.7` → classe CSS "depassement" présente | R13 | `endettement-bar.component.spec.ts` | — | XS |
| I30.2 | `Etape3RecapComponent` : champs `<input>` durée + taux (`DEFAULT_TAUX_ANNUEL = 3.5`) + mensualité recalculée + mention "hors assurance" | R14 | `etape3-recap.component.ts/.html` | T28.2 | S |
| T28.2 | Test mensualité > 0 avec valeurs par défaut + texte "hors assurance" | R14 | `etape3-recap.component.spec.ts` | — | XS |

### Section 3.1 — Projet

Maquette : **Type | Localisation | Prix du bien | Frais de notaire (est.) | Apport** + bouton **Modifier**

| ID | Tâche | Règle | Fichier | Test | Complexité |
|----|-------|-------|---------|------|------------|
| I30.1 | `Etape3RecapComponent` : structure + souscription `DossierService.dossier$` + intégration `EndettementBarComponent`, `AttentionPointsComponent`, `SendFormComponent` | R13, R15, R16, R19 | `etape3-recap.component.ts/.html` | — | M |

### Section 3.2 — Emprunteurs et charges

Maquette : **Emprunteur 1 · CDI 4 ans · 3 400 €/mois | Emprunteur 2 · CDI · 2 800 €/mois | Revenus du foyer 6 200 €/mois | Crédit en cours −180 €/mois | Pièces fournies**

> Rendu par `Etape3RecapComponent` via souscription `DossierService.dossier$` (inclus dans I30.1)

### Section 3.3 — Points d'attention pour le courtier

Maquette :
- **À compléter** : *"Bulletin de septembre de l'emprunteur 2 manquant."* + bouton **Ajouter la pièce**
- **Point fort** : *"Votre apport couvre les frais de notaire"* (si apport ≥ fraisNotaire)
- Champ texte facultatif : *"Message pour votre courtier"*

| ID | Tâche | Règle | Fichier | Test | Complexité |
|----|-------|-------|---------|------|------------|
| I28.1 | `AttentionPointsComponent` : point fort "Votre apport couvre les frais de notaire" si `apport >= fraisNotaire` | R19 | `etape3-recap/components/attention-points/` | T34.1 | M |
| T34.1 | Test `apport = 40000`, `prixBien = 280000` → texte point fort dans le DOM | R19 | `attention-points.component.spec.ts` | — | XS |
| I28.2 | `AttentionPointsComponent` : points à compléter → `PiecesRequisesService.detecterManquantes()` + bouton `[routerLink]="/etape/2"` "Ajouter la pièce" | R19 | `etape3-recap/components/attention-points/` | T35.1 | S |
| T35.1 | Test pièce manquante → lien `routerLink` pointant vers `/etape/2` dans le DOM | R19 | `attention-points.component.spec.ts` | — | XS |

### Bloc envoi au courtier

Maquette :
- Infos courtier : **[Nom du courtier] · [Cabinet] · ORIAS n° [numéro]**
- Case à cocher : *"Je certifie l'exactitude des informations déclarées."*
- *(et case implicite : "J'autorise la transmission au courtier" — R15 spec)*
- Bouton **Envoyer au courtier** (désactivé si cases non cochées)
- Message si pièce manquante : *"Vous pourrez ajouter la pièce manquante après l'envoi."*
- État post-envoi : *"Dossier envoyé · Votre courtier a reçu le dossier et 5 pièces. Vous serez prévenu dès qu'il l'aura relu."* + bouton **Revoir le dossier**

| ID | Tâche | Règle | Fichier | Test | Complexité |
|----|-------|-------|---------|------|------------|
| I29.1 | `SendFormComponent` : 2 checkboxes obligatoires + bouton `[disabled]` tant que les 2 cases non cochées | R15 | `etape3-recap/components/send-form/` | T29.1, T30.1 | S |
| T29.1 | e2e `/etape/3` → `[data-cy="btn-envoyer"]` a attribut `disabled` sans case cochée | R15 | `cypress/e2e/parcours-emprunteur.cy.ts` | — | S |
| T30.1 | e2e Cocher 2 cases → `disabled` absent du bouton | R15 | `cypress/e2e/parcours-emprunteur.cy.ts` | — | S |
| I29.2 | `SendFormComponent` : message *"Vous pourrez ajouter la pièce manquante après l'envoi."* si pièces manquantes (sans bloquer l'envoi) | R16 | `etape3-recap/components/send-form/` | T31.1 | S |
| T31.1 | e2e 5/6 pièces + 2 cases + clic "Envoyer" → message pièce manquante visible | R16 | `cypress/e2e/parcours-emprunteur.cy.ts` | — | S |
| I29.3 | `SendFormComponent` : clic "Envoyer au courtier" → `DossierSubmissionService.envoyer()` + `@Output() dossierEnvoye` | R15, R18 | `etape3-recap/components/send-form/` | T33.1 | S |
| T33.1 | e2e `cy.intercept('**/banque**').as('bankCall')` + clic → `@bankCall` jamais déclenché | R18 | `cypress/e2e/parcours-emprunteur.cy.ts` | — | S |

---

## Tableau de couverture par écran

| Écran / Section | Règles couvertes | Tests Jasmine | Tests Cypress |
|-----------------|-----------------|---------------|---------------|
| Transversal (Header + Stepper) | R11, R12 | T22.1, T23.1, T24.1, T25.1 | — |
| Écran 1 — Section 1.1 Chat IA | R1, R2 | T01.1, T02.1, T03.1, T04.1, T05.1 | — |
| Écran 1 — Section 1.2 Votre dossier | R3, R4 | T06.1, T07.1, T08.1, T09.1 | — |
| Écran 2 — Section 2.1 Pièces demandées | R5, R6, R7, R10 | T10.1, T11.1, T12.1, T13.1, T14.1, T15.1, T16.1, T21.1 | — |
| Écran 2 — Section 2.2 Contrôle IA | R8, R9, R17, R18 | T17.1, T18.1, T19.1, T20.1, T32.1 | — |
| Écran 3 — Bloc financement | R13, R14 | T26.1, T26.2, T27.1, T27.2, T28.1, T28.2 | — |
| Écran 3 — Section 3.3 Points d'attention | R19 | T34.1, T35.1 | — |
| Écran 3 — Bloc envoi | R15, R16, R18 | — | T29.1, T30.1, T31.1, T33.1 |
| **Total** | **19 règles** | **31 tests Jasmine** | **4 tests Cypress** |

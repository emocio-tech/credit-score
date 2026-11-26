# Spécification — Demande de crédit IA : parcours emprunteur

## 1. Contexte et objectif

Le parcours traditionnel de demande de crédit impose à l'emprunteur de remplir manuellement de longs formulaires et de rassembler lui-même ses pièces justificatives, ce qui génère erreurs, oublis et abandons.

**Personnes concernées :**
- Emprunteurs particuliers (seuls ou en couple) souhaitant financer un projet immobilier, un véhicule ou un besoin de consommation
- Courtier en crédit chargé d'instruire et de soumettre le dossier aux banques

**Bénéfice attendu :** un parcours guidé en trois étapes (description du projet par chat IA → dépôt et contrôle des pièces → récapitulatif et envoi) qui structure automatiquement les données et les documents fournis par l'emprunteur, afin de remettre au courtier un dossier pré-rempli, cohérent et prêt à être présenté aux établissements bancaires partenaires.

---

## 2. Règles de comportement attendu

**R1** — L'assistant IA affiche un message d'accueil invitant l'emprunteur à décrire librement son projet de financement dès l'ouverture de l'étape 1.

**R2** — Le système extrait automatiquement les données structurées du texte libre saisi par l'emprunteur (type de crédit, prix du bien, apport, nombre d'emprunteurs, revenus nets mensuels, situation contractuelle) et les affiche en temps réel dans le panneau "Votre dossier".

**R3** — Le système calcule automatiquement une estimation des frais de notaire à partir du prix du bien déclaré (environ 8 % — ex. : 22 400 € pour 280 000 €).

**R4** — Le système calcule le besoin de financement selon la formule : prix du bien + frais de notaire estimés − apport.

**R5** — Le système génère automatiquement la liste des pièces justificatives requises en fonction du profil du dossier (type de crédit, nombre d'emprunteurs, statut professionnel déclaré).

**R6** — Chaque pièce justificative se voit attribuer l'un des statuts suivants : "Vérifié", "Incomplet" ou "À fournir", mis à jour dynamiquement à chaque dépôt.

**R7** — L'IA reconnaît le type de document déposé (PDF, JPG, photo) et le classe automatiquement dans la catégorie et la sous-rubrique correspondantes (emprunteur + période).

**R8** — L'IA réalise un contrôle de cohérence entre les revenus déclarés par l'emprunteur en conversation et les montants figurant sur les bulletins de salaire déposés.

**R9** — L'IA analyse les relevés de compte et détecte les prélèvements récurrents non déclarés comme crédits en cours ; elle soumet alors une question de confirmation à l'emprunteur avec proposition de mise à jour du dossier.

**R10** — Le système identifie et signale précisément chaque pièce manquante, en indiquant l'emprunteur concerné et la période manquante.

**R11** — Le brouillon du dossier est enregistré automatiquement à intervalles réguliers, avec l'heure du dernier enregistrement affichée en en-tête.

**R12** — Une barre de progression numérique (en %) indique le taux de complétion du dossier tout au long des trois étapes.

**R13** — Le récapitulatif calcule et affiche le taux d'endettement du foyer, avec comparaison visuelle au plafond usuel de 35 %.

**R14** — Le récapitulatif calcule et affiche la mensualité estimée sur la base d'une hypothèse de taux et de la durée souhaitée, hors assurance.

**R15** — L'emprunteur doit cocher deux cases obligatoires avant de pouvoir envoyer le dossier : autorisation de transmission au courtier et certification de l'exactitude des informations déclarées.

**R16** — L'emprunteur peut envoyer le dossier même lorsqu'une pièce est manquante ; le système l'informe qu'il pourra la compléter ultérieurement.

**R17** — Les documents déposés sont chiffrés et partagés exclusivement avec le courtier désigné, pour une durée de conservation spécifiée.

**R18** — Le courtier relit et valide le dossier avant tout envoi aux banques partenaires ; aucune transmission directe aux banques n'est effectuée par le système.

**R19** — Le récapitulatif identifie et présente les points d'attention du dossier : points forts (ex. apport couvrant les frais de notaire) et points à compléter (ex. pièce manquante), avec un lien d'action pour chacun.

---

## 3. Hors périmètre

- Le système ne soumet pas directement le dossier aux banques ; cette responsabilité appartient entièrement au courtier.
- La décision d'octroi ou de refus de crédit par les banques.
- La négociation du taux d'intérêt avec les banques.
- La gestion du compte utilisateur (inscription, authentification, profil personnel).
- La gestion simultanée de plusieurs dossiers de crédit par un même emprunteur.
- Le suivi post-envoi (réponses des banques, offre de prêt, signature).

---

## 4. Entrées / Sorties attendues

| # | Entrée | Sortie attendue | Condition / remarque |
|---|--------|-----------------|----------------------|
| 1 | Texte libre de l'emprunteur décrivant le projet | Données structurées affichées dans le panneau "Votre dossier" + réponse conversationnelle de l'IA | L'IA interprète le langage naturel sans formulaire |
| 2 | Réponse sur les crédits en cours | Mise à jour du champ "Crédits en cours" dans le dossier | Boutons de réponse rapide : "Aucun crédit", "Crédit auto", "Crédit conso" |
| 3 | Prix du bien | Frais de notaire estimés + besoin de financement calculés | Formule : frais ≈ 8 % du prix ; besoin = prix + frais − apport |
| 4 | Dépôt d'un fichier (PDF, JPG, photo) | Classement automatique + mise à jour du statut de la pièce | L'IA identifie le type de document et l'emprunteur concerné |
| 5 | Dépôt des relevés de compte (3 mois) | Contrôle IA : détection d'anomalies + question de confirmation | Ex. : prélèvement 180 €/mois → "S'agit-il d'un crédit en cours ?" |
| 6 | Dépôt des bulletins de salaire | Contrôle IA : vérification de cohérence entre revenus déclarés et montants des bulletins | Alerte si incohérence détectée |
| 7 | Réponse de confirmation sur un prélèvement détecté | Mise à jour du champ "Crédits en cours" avec le montant détecté | |
| 8 | Revenus foyer + charges | Taux d'endettement affiché en % avec comparaison au seuil de 35 % | Calculé dans l'étape récap |
| 9 | Capital à financer + durée souhaitée + hypothèse de taux | Mensualité estimée affichée (hors assurance) | Hypothèse de taux paramétrable |
| 10 | Validation des 2 cases + clic "Envoyer au courtier" | Transmission sécurisée du dossier et des pièces au courtier désigné | Envoi possible même avec une pièce manquante |

---

## 5. Plan de tests (35 tests)

| ID | Règle | Description | Entrée | Résultat attendu | Type |
|----|-------|-------------|--------|------------------|------|
| T01 | R1 | Affichage du message d'accueil à l'ouverture de l'étape 1 | Chargement de la page "Votre projet" | Message d'accueil affiché | unit |
| T02 | R1 | Rendu de la zone de saisie texte | Ouverture étape 1 | `<textarea>` et bouton Envoyer présents dans le DOM | unit |
| T03 | R2 | Extraction du type de crédit depuis une phrase libre | "On veut acheter un appartement à Lyon, à 280 000 €" | `typeCreditImmobilier = 'immobilier'` | integration |
| T04 | R2 | Extraction du prix du bien | "On veut acheter un appartement à Lyon, à 280 000 €" | `prixBien = 280 000 €` | integration |
| T05 | R2 | Texte ne contenant aucun montant exploitable | "Je veux acheter une maison" | L'IA pose une question de clarification | integration |
| T06 | R3 | Calcul des frais de notaire pour 280 000 € | Prix = 280 000 € | Frais estimés = 22 400 € | unit |
| T07 | R3 | Calcul des frais de notaire pour un prix différent | Prix = 150 000 € | Frais estimés ≈ 12 000 € | unit |
| T08 | R4 | Calcul du besoin de financement standard | Prix = 280 000 €, notaire = 22 400 €, apport = 40 000 € | Besoin = 262 400 € | unit |
| T09 | R4 | Calcul du besoin de financement sans apport | Prix = 200 000 €, notaire = 16 000 €, apport = 0 € | Besoin = 216 000 € | unit |
| T10 | R5 | Génération de la liste pour prêt immobilier, 2 emprunteurs salariés | Type = Immobilier, emprunteurs = 2, statut = CDI | Liste contient pièces d'identité (x2), bulletins de salaire 3 mois (x2), avis d'imposition, relevés de compte, justificatif d'apport, compromis de vente | integration |
| T11 | R5 | Génération de la liste pour 1 emprunteur | Type = Immobilier, emprunteurs = 1, statut = CDI | Pièces d'identité (x1), bulletins de salaire 3 mois (x1) | integration |
| T12 | R6 | Statut "Vérifié" lorsque tous les fichiers d'une catégorie sont fournis | Dépôt des 2 pièces d'identité | Statut "Pièces d'identité" = "Vérifié" | unit |
| T13 | R6 | Statut "Incomplet" lorsqu'un fichier est manquant dans une catégorie | 5 bulletins sur 6 fournis | Statut "Bulletins de salaire" = "Incomplet" | unit |
| T14 | R6 | Statut "À fournir" pour une catégorie non encore alimentée | Aucun fichier déposé pour "Justificatif d'apport" | Statut = "À fournir" | unit |
| T15 | R7 | Classement automatique d'un bulletin de salaire | Dépôt d'un PDF "bulletin septembre emprunteur 2" | Classé dans "Bulletins de salaire — E2 — septembre" ; statut mis à jour | integration |
| T16 | R7 | Dépôt d'un document non reconnu par l'IA | Fichier aléatoire sans contenu identifiable | Message d'erreur ou demande de confirmation manuelle | integration |
| T17 | R8 | Cohérence entre revenus déclarés et bulletins | Revenus déclarés = 6 200 €, bulletins = 6 200 € | Contrôle IA : "Revenus cohérents" | integration |
| T18 | R8 | Incohérence entre revenus déclarés et bulletins | Revenus déclarés = 6 200 €, bulletins = 4 000 € | Contrôle IA signale une incohérence | integration |
| T19 | R9 | Détection d'un prélèvement récurrent non déclaré | Relevés avec prélèvement de 180 €/mois + "Aucun crédit" déclaré | Alerte : "Prélèvement mensuel de 180 € — s'agit-il d'un crédit en cours ?" | integration |
| T20 | R9 | Pas d'alerte quand le prélèvement correspond à un crédit déclaré | Prélèvement 180 €/mois + crédit déclaré à 180 € | Aucune alerte générée | integration |
| T21 | R10 | Identification précise d'une pièce manquante | 5/6 bulletins fournis, septembre E2 absent | Message : "Bulletin de septembre manquant pour l'emprunteur 2" | unit |
| T22 | R11 | Enregistrement automatique du brouillon après saisie | Interaction utilisateur suivie d'une pause | Message "Brouillon enregistré à [heure]" affiché | unit |
| T23 | R12 | Progression à 0% avant saisie | Dossier vide | Barre de progression = 0 % | unit |
| T24 | R12 | Progression augmente après extraction données | Données extraites de l'étape 1 | Barre de progression > 0 % | unit |
| T25 | R12 | Progression à 92 % en étape récapitulatif (5/6 pièces) | Dossier quasi-complet, 1 pièce manquante | Barre de progression = 92 % | unit |
| T26 | R13 | Calcul du taux d'endettement nominal | Revenus = 6 200 €, charges = 180 € + 1 300 € | Taux ≈ 23,9 % affiché avec libellé "Plafond usuel : 35 %" | unit |
| T27 | R13 | Taux d'endettement dépassant 35 % | Revenus = 3 000 €, charges = 1 100 € | Taux > 35 % affiché avec indicateur visuel de dépassement | unit |
| T28 | R14 | Calcul de la mensualité estimée | Capital = 262 400 €, durée = 25 ans, taux = X % | Mensualité estimée affichée avec mention "hors assurance" | unit |
| T29 | R15 | Bouton "Envoyer" inactif si aucune case cochée | 0 case cochée | Bouton "Envoyer au courtier" désactivé | e2e |
| T30 | R15 | Bouton "Envoyer" actif avec les 2 cases cochées | 2 cases cochées | Bouton "Envoyer au courtier" cliquable | e2e |
| T31 | R16 | Envoi possible avec une pièce manquante | 5/6 pièces + 2 cases cochées + clic "Envoyer" | Dossier transmis ; message "Vous pourrez ajouter la pièce manquante après l'envoi" affiché | e2e |
| T32 | R17 | Chiffrement des documents lors du dépôt | Inspection du trafic réseau pendant un dépôt de fichier | Documents transmis via HTTPS ; aucune donnée en clair | integration |
| T33 | R18 | Absence de transmission directe aux banques après envoi | Clic "Envoyer au courtier", dossier complet | Dossier en attente de relecture courtier ; aucun appel API vers une banque déclenché | e2e |
| T34 | R19 | Point fort "apport" affiché dans le récapitulatif | Apport = 40 000 € ≥ frais de notaire (22 400 €) | Section "Points d'attention" affiche le point fort apport | unit |
| T35 | R19 | Point à compléter "pièce manquante" affiché avec lien d'action | Septembre E2 non fourni | Section "Points d'attention" affiche la pièce manquante avec lien "Ajouter la pièce" | unit |

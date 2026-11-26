package com.creditscore.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.StringJoiner;

/**
 * Dossier de crédit construit au fil de la conversation — spec 001 § 5.1.
 *
 * <p>Entité JPA de la table {@code dossier}. Sa clé, générée par la base à la création, est aussi
 * l'identifiant de la conversation qui le remplit : {@code POST /conversations/start} crée le
 * dossier et renvoie cet id comme {@code conversationId} (spec 001 § 4, « le {@code conversationId}
 * sert aussi d'identifiant du dossier »).</p>
 *
 * <p>C'est l'objet affiché dans le panneau « 1.2 Votre dossier » du design
 * {@code Emocio-Chat.dc.html}, chaque ligne du panneau correspondant à un champ ci-dessous. Un champ
 * à {@code null} est un champ non encore renseigné — le front en déduit les états « En attente » /
 * « À préciser » du design ; les codes et libellés des lignes viennent de {@link ChampDossier}.</p>
 *
 * <p>C'est une entité de persistance, pas un objet d'échange : elle ne porte aucune annotation de
 * sérialisation. Le contrat JSON de la spec 001 § 4.5 ({@code snake_case}, champs métier seuls)
 * sera porté par un DTO dédié le jour où une réponse exposera le dossier ; les codes de ce contrat
 * sont déjà centralisés dans {@link ChampDossier}.</p>
 *
 * <p>Les accesseurs sont générés par Lombok : ils posent la valeur sans rien arbitrer, pour rester
 * utilisables par un ORM qui hydrate l'entité champ par champ. Les règles métier sont portées par
 * {@link #fusionner(Dossier)} et par {@link ChampDossier}. {@code equals}, {@code hashCode} et
 * {@code toString} restent écrits à la main : les versions générées par {@code @Data} seraient
 * fausses ici (identité d'entité) ou dangereuses (valeurs du dossier dans les logs, § 8).</p>
 */
@Entity
@Table(name = "dossier")
@Getter
@Setter

public class Dossier {

    /**
     * Identifiant du dossier, généré par la base, et identifiant de la conversation qui le
     * construit : la spec 001 § 4 n'en prévoit qu'un seul pour les deux. Le tour de chat le reçoit
     * par le {@code ToolContext}, il ne peut donc écrire que dans ce dossier (CA-14).
     *
     * <p>Pas de setter : la valeur vient de la base à l'insertion et ne change jamais ensuite.</p>
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    private Long id;


    /**
     * Taux de frais de notaire par défaut, appliqué au prix du bien.
     *
     * <p>8 % — valeur de l'ancien, cohérente avec le design : 280 000 € → 22 400 €. Le neuf se situe
     * plutôt autour de 2 à 3 %. Surchargeable par la propriété {@code creditscore.frais-notaire.taux}
     * ; reste à distinguer neuf / ancien le jour où le parcours demande l'état du bien.</p>
     */
    public static final BigDecimal TAUX_FRAIS_NOTAIRE_ANCIEN = new BigDecimal("0.08");

    @Enumerated(EnumType.STRING)
    private TypeCredit typeCredit;

    @Enumerated(EnumType.STRING)
    private SousTypeConso sousTypeConso;

    @Column(precision = 12, scale = 2)
    private BigDecimal montantSouhaite;

    @Column(precision = 12, scale = 2)
    private BigDecimal prixBien;

    @Column(precision = 12, scale = 2)
    private BigDecimal apport;

    /** Calculé par le backend à partir du prix du bien — jamais renseigné par le LLM. */
    @Column(precision = 12, scale = 2)
    private BigDecimal fraisNotaire;

    private Integer nbEmprunteurs;

    @Column(precision = 12, scale = 2)
    private BigDecimal revenusNetsMensuels;

    @Column(precision = 12, scale = 2)
    private BigDecimal creditsEnCoursMensuels;

    private Integer dureeMois;

    /** Dossier vide : état initial, et constructeur sans argument exigé par l'ORM. */
    public Dossier() {
    }

    /**
     * Construit un dossier complet ou partiel.
     *
     * <p>Le sous-type n'est écarté que si le type est renseigné <strong>et</strong> différent de la
     * consommation (spec 001 § 5.1) : un dossier <strong>partiel</strong> ne portant qu'un sous-type
     * (question 2 du parcours conso, le type ayant été enregistré au tour précédent) conserve sa
     * valeur jusqu'à la fusion, où {@link #fusionner(Dossier)} tranche sur le type résultant.</p>
     */
    public Dossier(TypeCredit typeCredit, SousTypeConso sousTypeConso, BigDecimal montantSouhaite,
                   BigDecimal prixBien, BigDecimal apport, BigDecimal fraisNotaire,
                   Integer nbEmprunteurs, BigDecimal revenusNetsMensuels,
                   BigDecimal creditsEnCoursMensuels, Integer dureeMois) {
        this.typeCredit = typeCredit;
        this.sousTypeConso = typeCredit == null || typeCredit == TypeCredit.CONSOMMATION ? sousTypeConso : null;
        this.montantSouhaite = montantSouhaite;
        this.prixBien = prixBien;
        this.apport = apport;
        this.fraisNotaire = fraisNotaire;
        this.nbEmprunteurs = nbEmprunteurs;
        this.revenusNetsMensuels = revenusNetsMensuels;
        this.creditsEnCoursMensuels = creditsEnCoursMensuels;
        this.dureeMois = dureeMois;
    }

    // ---------------------------------------------------------------- mise à jour

    /**
     * Fusionne un dossier partiel dans celui-ci et renvoie le résultat dans une
     * <strong>nouvelle instance</strong> : chaque valeur renseignée du partiel remplace celle de ce
     * dossier, les valeurs {@code null} du partiel laissent l'existant en place.
     *
     * <p>Ni ce dossier ni le partiel ne sont modifiés : la validation du § 5.2 porte sur le dossier
     * fusionné et, si une valeur est refusée, l'entité enregistrée doit rester intacte.</p>
     *
     * <p>Le sous-type est arbitré sur le <strong>type résultant</strong> : un passage à l'immobilier
     * ou au professionnel vide {@code sous_type_conso} même si le partiel ne parle que du type
     * (CA-11), tandis qu'un partiel ne portant que le sous-type conserve le type déjà enregistré et
     * sa valeur.</p>
     *
     * @param partiel valeurs proposées à ce tour ; {@code null} équivaut à aucune modification
     * @return une nouvelle instance portant le résultat de la fusion
     */
    public Dossier fusionner(Dossier partiel) {
        if (partiel == null) {
            return copie();
        }
        TypeCredit typeFusionne = premierNonNul(partiel.typeCredit, typeCredit);
        SousTypeConso sousTypeFusionne = typeFusionne == null || typeFusionne == TypeCredit.CONSOMMATION
                ? premierNonNul(partiel.sousTypeConso, sousTypeConso)
                : null;
        return new Dossier(
                typeFusionne,
                sousTypeFusionne,
                premierNonNul(partiel.montantSouhaite, montantSouhaite),
                premierNonNul(partiel.prixBien, prixBien),
                premierNonNul(partiel.apport, apport),
                premierNonNul(partiel.fraisNotaire, fraisNotaire),
                premierNonNul(partiel.nbEmprunteurs, nbEmprunteurs),
                premierNonNul(partiel.revenusNetsMensuels, revenusNetsMensuels),
                premierNonNul(partiel.creditsEnCoursMensuels, creditsEnCoursMensuels),
                premierNonNul(partiel.dureeMois, dureeMois));
    }

    /**
     * Copie des seuls champs métier, sans la clé : sert à photographier un état pour le comparer,
     * ou à préparer un candidat à valider, sans jamais risquer d'écrire une seconde ligne.
     */
    public Dossier copie() {
        return new Dossier(typeCredit, sousTypeConso, montantSouhaite, prixBien, apport, fraisNotaire,
                nbEmprunteurs, revenusNetsMensuels, creditsEnCoursMensuels, dureeMois);
    }

    /**
     * Copie de ce dossier portant l'identifiant donné : sert à désigner le dossier visé quand on
     * transmet des valeurs sans transmettre d'identifiant à part.
     *
     * <p>Ni l'instance d'origine ni l'entité ciblée ne sont modifiées : l'{@code id} n'a pas de
     * setter, il ne peut donc pas être changé par mégarde sur un dossier déjà enregistré.</p>
     */
    public Dossier avecId(Long id) {
        Dossier copie = copie();
        copie.id = id;
        return copie;
    }

    /**
     * Recopie les champs métier de {@code source} dans cette entité, sans toucher à son identité.
     *
     * <p>C'est l'étape d'écriture : on valide d'abord un candidat issu de {@link #fusionner(Dossier)},
     * puis on l'applique à l'entité gérée par l'ORM, qui reste la même ligne.</p>
     */
    public void appliquer(Dossier source) {
        this.typeCredit = source.typeCredit;
        this.sousTypeConso = source.sousTypeConso;
        this.montantSouhaite = source.montantSouhaite;
        this.prixBien = source.prixBien;
        this.apport = source.apport;
        this.fraisNotaire = source.fraisNotaire;
        this.nbEmprunteurs = source.nbEmprunteurs;
        this.revenusNetsMensuels = source.revenusNetsMensuels;
        this.creditsEnCoursMensuels = source.creditsEnCoursMensuels;
        this.dureeMois = source.dureeMois;
    }

    // ---------------------------------------------------------------- valeurs calculées

    /**
     * Frais de notaire estimés : {@code prix du bien × taux}, arrondis au centime.
     * Renvoie {@code null} si le prix du bien n'est pas encore connu.
     */
    public static BigDecimal calculerFraisNotaire(BigDecimal prixBien, BigDecimal taux) {
        if (prixBien == null || taux == null) {
            return null;
        }
        return prixBien.multiply(taux).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calcule et enregistre les frais de notaire de ce dossier depuis son prix du bien.
     *
     * <p>À appeler par le backend après toute mise à jour du prix du bien. Le LLM ne doit jamais
     * fournir cette valeur (spec 001 § 2.2 : le LLM ne calcule rien).</p>
     *
     * @param taux taux appliqué au prix du bien, par ex. {@link #TAUX_FRAIS_NOTAIRE_ANCIEN}
     * @return la valeur calculée, ou {@code null} si le prix du bien est inconnu
     */
    public BigDecimal appliquerFraisNotaire(BigDecimal taux) {
        this.fraisNotaire = calculerFraisNotaire(prixBien, taux);
        return this.fraisNotaire;
    }

    /**
     * Besoin de financement d'un projet immobilier :
     * {@code prix du bien + frais de notaire − apport}.
     *
     * <p>Valeur affichée dans la conversation du design (« environ 262 400 € » pour 280 000 € de
     * bien, 22 400 € de frais et 40 000 € d'apport). Calculée à la demande par le backend : elle
     * n'est pas stockée, puisqu'elle se déduit des trois champs ci-dessus.</p>
     *
     * @return le besoin de financement, ou {@code null} si le prix du bien est inconnu
     */
    public BigDecimal getBesoinFinancement() {
        if (prixBien == null) {
            return null;
        }
        BigDecimal besoin = prixBien;
        if (fraisNotaire != null) {
            besoin = besoin.add(fraisNotaire);
        }
        if (apport != null) {
            besoin = besoin.subtract(apport);
        }
        return besoin;
    }

    // ---------------------------------------------------------------- identité

    /**
     * Identité d'entité : deux dossiers sont le même s'ils portent la même clé technique.
     *
     * <p>Deux dossiers non encore enregistrés ({@code id} à {@code null}) ne sont jamais égaux, sauf
     * à être la même instance — une entité sans clé n'a pas d'identité. Pour comparer des
     * <em>valeurs</em> de champs, passer par {@link ChampDossier#aChange(Dossier, Dossier)}, qui
     * compare les montants numériquement.</p>
     */
    @Override
    public boolean equals(Object autre) {
        if (this == autre) {
            return true;
        }
        if (!(autre instanceof Dossier dossier)) {
            return false;
        }
        return id != null && id.equals(dossier.id);
    }

    /**
     * Constant par classe : l'identité peut apparaître après coup (clé générée à l'insertion), et un
     * {@code hashCode} qui changerait alors casserait l'entité déjà rangée dans un {@code HashSet}.
     */
    @Override
    public int hashCode() {
        return Dossier.class.hashCode();
    }

    /**
     * Représentation sans aucune valeur de dossier : seuls les codes des champs remplis.
     *
     * <p>Les valeurs du dossier ne doivent jamais apparaître dans les logs (spec 001 § 8, RGPD).</p>
     */
    @Override
    public String toString() {
        StringJoiner remplis = new StringJoiner(", ", "Dossier[champsRemplis=", "]");
        for (ChampDossier champ : ChampDossier.values()) {
            if (champ.estRempli(this)) {
                remplis.add(champ.code());
            }
        }
        return remplis.toString();
    }

    private static <T> T premierNonNul(T prefere, T repli) {
        return prefere != null ? prefere : repli;
    }
}

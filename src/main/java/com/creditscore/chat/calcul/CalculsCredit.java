package com.creditscore.chat.calcul;

import com.creditscore.chat.DossierCredit;
import com.creditscore.chat.TypeCredit;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Calculs financiers du parcours (spec fonctionnelle R3, R4).
 * À compléter au récapitulatif : mensualité estimée (R14) et taux d'endettement (R13).
 * - Code uniquement : jamais exposé comme tool, jamais fait par le LLM.
 * - Sans état, sans dépendance : testable seul.
 * - BigDecimal pour les montants ; arrondi à l'euro (montants) ou à 0,1 % (taux).
 * - Résultat vide (Optional.empty) tant qu'une donnée nécessaire manque.
 */
@Component
public class CalculsCredit {

    /** Taux forfaitaires des frais de notaire (à valider avec le courtier ; à externaliser en configuration). */
    public static final BigDecimal TAUX_NOTAIRE_ANCIEN = new BigDecimal("0.08");
    public static final BigDecimal TAUX_NOTAIRE_NEUF = new BigDecimal("0.025");

    /** R3 — Frais de notaire estimés : prix × 8 % (ancien) ou × 2,5 % (neuf). Ancien par défaut si inconnu. */
    public Optional<BigDecimal> fraisNotaireEstimes(DossierCredit d) {
        if (d.getTypeCredit() != TypeCredit.IMMOBILIER || d.getPrixBien() == null) {
            return Optional.empty();
        }
        BigDecimal taux = Boolean.TRUE.equals(d.getBienNeuf()) ? TAUX_NOTAIRE_NEUF : TAUX_NOTAIRE_ANCIEN;
        return Optional.of(euros(bd(d.getPrixBien()).multiply(taux)));
    }

    /** R4 — Besoin de financement : immo = prix + frais de notaire − apport (minimum 0) ; auto = prix du véhicule. */
    public Optional<BigDecimal> besoinFinancement(DossierCredit d) {
        if (d.getTypeCredit() == TypeCredit.AUTO) {
            return Optional.ofNullable(d.getMontantVehicule()).map(m -> euros(bd(m)));
        }
        if (d.getTypeCredit() != TypeCredit.IMMOBILIER || d.getPrixBien() == null) {
            return Optional.empty();
        }
        BigDecimal apport = d.getApport() == null ? BigDecimal.ZERO : bd(d.getApport());
        BigDecimal besoin = bd(d.getPrixBien()).add(fraisNotaireEstimes(d).orElseThrow()).subtract(apport);
        return Optional.of(euros(besoin.max(BigDecimal.ZERO)));
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v);
    }

    private static BigDecimal euros(BigDecimal v) {
        return v.setScale(0, RoundingMode.HALF_UP);
    }
}

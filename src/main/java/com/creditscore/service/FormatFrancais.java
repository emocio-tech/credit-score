package com.creditscore.service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Formats d'affichage français partagés par les messages du chat et les retours d'outils. */
public final class FormatFrancais {

    private FormatFrancais() {
    }

    /** Montant en euros : 262 400 € (espaces simples, sans décimales). */
    public static String euros(Number montant) {
        DecimalFormatSymbols symboles = new DecimalFormatSymbols(Locale.FRANCE);
        symboles.setGroupingSeparator(' ');
        BigDecimal valeur = montant instanceof BigDecimal b ? b : BigDecimal.valueOf(montant.doubleValue());
        // DecimalFormat n'est pas thread-safe : une instance par appel.
        return new DecimalFormat("#,##0", symboles).format(valeur) + " €";
    }
}

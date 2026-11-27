package com.creditscore.chat.control;

import com.creditscore.chat.TypeCredit;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vérifie qu'une valeur proposée par le LLM figure réellement dans le message de l'utilisateur.
 * Empêche le modèle d'inventer une information (ex. « crédit immobilier » déduit de « je veux un crédit »).
 * Si le message n'est pas fourni (null), aucune vérification n'est faite.
 */
public final class ControleSaisie {

    private static final Pattern MOTS_IMMOBILIER = Pattern.compile(
            "immo|maison|appartement|logement|residence|terrain|construction|construire|bien immobilier|achat immobilier|pret immobilier|studio|villa|t[1-6]\\b|f[1-6]\\b");
    private static final Pattern MOTS_AUTO = Pattern.compile(
            "auto|voiture|vehicule|moto|scooter|camping|utilitaire|4x4|berline|citadine");

    private static final Pattern ANS = Pattern.compile("\\b(an|ans|annee|annees)\\b");
    private static final Pattern MOT_NON = Pattern.compile("(?s).*\\bnon\\b.*");
    private static final Pattern NOMBRE = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(k\\b|keur|mille|millions?|m\\b)?");

    private ControleSaisie() {
    }

    // ---------- Type de crédit ----------

    public static boolean typeMentionne(String message, TypeCredit type) {
        if (message == null || type == null) {
            return true;
        }
        String m = normaliser(message);
        return switch (type) {
            case IMMOBILIER -> MOTS_IMMOBILIER.matcher(m).find();
            case AUTO -> MOTS_AUTO.matcher(m).find();
        };
    }

    // ---------- Montants ----------

    /** Montant en euros présent dans le message : « 400 000 », « 400000 », « 400k », « 400 mille », « 1,2 million ». 0 accepté si « aucun », « pas de », « non »… */
    public static boolean montantMentionne(String message, Double valeur) {
        if (message == null || valeur == null) {
            return true;
        }
        if (valeur == 0) {
            return zeroMentionne(message);
        }
        return nombres(message).stream().anyMatch(n -> Math.abs(n - valeur) < 0.5);
    }

    /** Durée en mois présente dans le message : « 300 mois », « 300 », « 25 ans » (= 300). */
    public static boolean dureeMentionnee(String message, Integer mois) {
        if (message == null || mois == null) {
            return true;
        }
        String m = normaliser(message);
        for (double n : nombres(message)) {
            if (Math.abs(n - mois) < 0.5) {
                return true;
            }
            if (ANS.matcher(m).find() && Math.abs(n * 12 - mois) < 0.5) {
                return true;
            }
        }
        return false;
    }

    // ---------- Réponses fermées ----------

    public static boolean nbEmprunteursMentionne(String message, Integer nb) {
        if (message == null || nb == null) {
            return true;
        }
        String m = normaliser(message);
        if (nb == 1) {
            return contient(m, "seul", "seule", "moi uniquement", "un emprunteur", "1 emprunteur")
                    || m.strip().equals("1");
        }
        if (nb == 2) {
            return contient(m, "deux", "2", "couple", "conjoint", "conjointe", "epoux", "epouse", "mari", "femme",
                    "compagne", "compagnon", "partenaire", "co-emprunteur", "coemprunteur", "avec mon", "avec ma");
        }
        return nombres(message).stream().anyMatch(n -> n.doubleValue() == nb);
    }

    public static boolean neufMentionne(String message, Boolean neuf) {
        if (message == null || neuf == null) {
            return true;
        }
        String m = normaliser(message);
        return neuf
                ? contient(m, "neuf", "neuve", "vefa", "construction", "programme")
                : contient(m, "ancien", "ancienne", "existant");
    }

    public static boolean occasionMentionnee(String message, Boolean occasion) {
        if (message == null || occasion == null) {
            return true;
        }
        String m = normaliser(message);
        return occasion
                ? contient(m, "occasion", "occaz", "seconde main", "deja immatricule")
                : contient(m, "neuf", "neuve", "zero km");
    }

    // ---------- Outils ----------

    private static boolean zeroMentionne(String message) {
        String m = normaliser(message);
        return contient(m, "aucun", "aucune", "pas de", "pas d'", "rien", "zero", "sans") || MOT_NON.matcher(m).matches()
                || nombres(message).contains(0.0);
    }

    /** Extrait les nombres du message en gérant les espaces de milliers, la virgule décimale, « k », « mille », « million ». */
    static List<Double> nombres(String message) {
        String m = normaliser(message)
                .replaceAll("(\\d)[ \\u00a0\\u202f.](?=\\d{3}\\b)", "$1")   // 400 000 / 400.000 → 400000
                .replace(',', '.');
        List<Double> resultat = new ArrayList<>();
        Matcher x = NOMBRE.matcher(m);
        while (x.find()) {
            double n = Double.parseDouble(x.group(1));
            String unite = x.group(2);
            if (unite != null) {
                if (unite.startsWith("k") || unite.equals("mille")) n *= 1_000;
                else n *= 1_000_000;   // million(s), m
            }
            resultat.add(n);
        }
        return resultat;
    }

    private static boolean contient(String m, String... mots) {
        for (String mot : mots) {
            if (m.contains(mot)) {
                return true;
            }
        }
        return false;
    }

    /** Minuscules, sans accents. */
    private static String normaliser(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.FRENCH);
    }
}
package com.fm.assman.ui;

/**
 * Génère les chaînes de style JavaFX CSS inline.
 * Toutes les couleurs sont lues depuis {@link Theme} — aucune valeur hex en dur ici.
 */
public final class Styles {

    private Styles() {}

    private static final String BADGE_BASE = "-fx-font-weight: 600; -fx-font-size: 11px;"
            + "-fx-background-radius: 4; -fx-padding: 2 8 2 8;";

    private static final String ROLE_BASE = "-fx-font-weight: 600; -fx-font-size: 10px;"
            + "-fx-background-radius: 4; -fx-padding: 2 6 2 6;";

    // ─── Badges d'équipe ─────────────────────────────────────────────────────────

    public static String teamBadgeStyle(String team) {
        return switch (team) {
            case "Seniors"             -> bg(Theme.SENIORS_BG)      + fg(Theme.SENIORS_TEXT) + BADGE_BASE;
            case "U21"                 -> bg(Theme.U21_BG)          + fg(Theme.U21_TEXT)     + BADGE_BASE;
            case "U19"                 -> bg(Theme.U19_BG)          + fg(Theme.U19_TEXT)     + BADGE_BASE;
            case "Centre de Formation" -> bg(Theme.CENTRE_BG)       + fg(Theme.CENTRE_TEXT)  + BADGE_BASE;
            default                    -> bg(Theme.TEAM_DEFAULT_BG) + fg(Theme.TEAM_DEFAULT_TEXT) + BADGE_BASE;
        };
    }

    // ─── Badges de profil ────────────────────────────────────────────────────────

    /** Couleur de texte associée à un profil (rôle), ou {@code null} si aucun. */
    public static String roleColor(String profile) {
        return switch (profile) {
            case "CLE" -> Theme.PROFILE_CLE_TEXT;
            case "SEC" -> Theme.PROFILE_SEC_TEXT;
            case "DEV" -> Theme.PROFILE_DEV_TEXT;
            case "GK"  -> Theme.PROFILE_GK_TEXT;
            default    -> null;
        };
    }

    public static String roleBadgeStyle(String profile) {
        return switch (profile) {
            case "CLE" -> bg(Theme.PROFILE_CLE_BG) + fg(Theme.PROFILE_CLE_TEXT) + ROLE_BASE;
            case "SEC" -> bg(Theme.PROFILE_SEC_BG) + fg(Theme.PROFILE_SEC_TEXT) + ROLE_BASE;
            case "DEV" -> bg(Theme.PROFILE_DEV_BG) + fg(Theme.PROFILE_DEV_TEXT) + ROLE_BASE;
            case "GK"  -> bg(Theme.PROFILE_GK_BG)  + fg(Theme.PROFILE_GK_TEXT)  + ROLE_BASE;
            default    -> "";
        };
    }

    // ─── Badge temps de jeu ──────────────────────────────────────────────────────

    public static String playingTimeBadgeStyle(String pt) {
        String base = "-fx-font-weight: 600; -fx-font-size: 11px;"
                + "-fx-background-radius: 4; -fx-padding: 2 8 2 8;";
        return switch (pt) {
            case "Vedette"    -> bg(Theme.TDJ_VEDETTE_BG)    + fg(Theme.TDJ_VEDETTE_TEXT)    + base;
            case "Important"  -> bg(Theme.TDJ_IMPORTANT_BG)  + fg(Theme.TDJ_IMPORTANT_TEXT)  + base;
            case "Régulier"   -> bg(Theme.TDJ_REGULIER_BG)   + fg(Theme.TDJ_REGULIER_TEXT)   + base;
            case "Rotation"   -> bg(Theme.TDJ_ROTATION_BG)   + fg(Theme.TDJ_ROTATION_TEXT)   + base;
            case "Supersub"   -> bg(Theme.TDJ_SUPERSUB_BG)   + fg(Theme.TDJ_SUPERSUB_TEXT)   + base;
            case "Espoir"     -> bg(Theme.TDJ_ESPOIR_BG)     + fg(Theme.TDJ_ESPOIR_TEXT)     + base;
            case "Prometteur" -> bg(Theme.TDJ_PROMETTEUR_BG) + fg(Theme.TDJ_PROMETTEUR_TEXT) + base;
            case "Jeune"      -> bg(Theme.TDJ_JEUNE_BG)      + fg(Theme.TDJ_JEUNE_TEXT)      + base;
            case "Goal Titu"  -> bg(Theme.TDJ_GOALTITU_BG)   + fg(Theme.TDJ_GOALTITU_TEXT)   + base;
            case "Goal Coupe" -> bg(Theme.TDJ_GOALCOUPE_BG)  + fg(Theme.TDJ_GOALCOUPE_TEXT)  + base;
            case "Remplaçant" -> bg(Theme.BG_PRIMARY)         + fg(Theme.TEXT_SECONDARY)      + base;
            case "Secondaire" -> bg(Theme.BG_ELEVATED)        + fg(Theme.TEXT_SECONDARY)      + base;
            case "Pas utile"  -> bg(Theme.BG_ELEVATED)        + fg(Theme.TDJ_INUTILE_TEXT)    + base;
            case "Crise"      -> bg(Theme.RED_BG)              + fg(Theme.RED)                + base;
            default           -> bg(Theme.BG_ELEVATED)         + fg(Theme.TEXT_SECONDARY)     + base;
        };
    }

    // ─── Score global ────────────────────────────────────────────────────────────

    public static String scoreColor(double score) {
        if (score >= 300)  return Theme.SCORE_GREAT;
        if (score >= 100)  return Theme.SCORE_GOOD;
        if (score >=   0)  return Theme.SCORE_NEUTRAL;
        if (score >= -150) return Theme.SCORE_BELOW;
        return Theme.SCORE_BAD;
    }

    // ─── Rating FMRTE (1-100) : 5 niveaux, palette score ─────────────────────────

    /** Rating 1-100 → 6 niveaux, couleurs de la palette attribut (+ vert foncé / gris aux extrêmes). */
    public static String ratingScoreColor(double rating) {
        if (rating >= 78) return Theme.GREEN_DARK;                // vert foncé
        if (rating >= 64) return Theme.RATING_EXCELLENT_BORDER;   // vert
        if (rating >= 50) return Theme.RATING_BON_BORDER;         // jaune-vert (lime)
        if (rating >= 36) return Theme.RATING_PASSABLE_BORDER;    // orange
        if (rating >= 22) return Theme.RATING_MAUVAIS_BORDER;     // rouge
        return Theme.TEXT_SECONDARY;                               // gris
    }

    // ─── Notes d'attribut (1-20) : 4 niveaux ─────────────────────────────────────

    public static String ratingTextColor(Integer val) {
        if (val == null || val <= 0) return Theme.TEXT_MUTED;
        if (val >= 16) return Theme.RATING_EXCELLENT_BORDER;
        if (val >= 11) return Theme.RATING_BON_BORDER;
        if (val >= 6)  return Theme.RATING_PASSABLE_BORDER;
        return Theme.RATING_MAUVAIS_BORDER;
    }

    public static String ratingBgColor(Integer val) {
        if (val == null || val <= 0) return Theme.BG_SECONDARY;
        if (val >= 16) return Theme.RATING_EXCELLENT_BG;
        if (val >= 11) return Theme.RATING_BON_BG;
        if (val >= 6)  return Theme.RATING_PASSABLE_BG;
        return Theme.RATING_MAUVAIS_BG;
    }

    public static String ratingBorderColor(Integer val) {
        if (val == null || val <= 0) return "transparent";
        if (val >= 16) return Theme.RATING_EXCELLENT_BORDER;
        if (val >= 11) return Theme.RATING_BON_BORDER;
        if (val >= 6)  return Theme.RATING_PASSABLE_BORDER;
        return Theme.RATING_MAUVAIS_BORDER;
    }

    // ─── Agressivité / Méchanceté (danger combiné) ──────────────────────────────

    /**
     * Niveau de "sécurité" (1-20, haut = sûr) de l'agressivité d'un joueur en fonction
     * de sa méchanceté (dirtiness).
     *
     * <p>Logique méta : une forte agressivité n'est dangereuse que si la méchanceté
     * est élevée (cartons rouges). Une faible agressivité atténue le risque, même
     * avec une méchanceté élevée. Le danger est donc piloté par la méchanceté,
     * pondérée par l'agressivité.</p>
     *
     * <ul>
     *   <li>AGR forte + Dirtiness forte → tier bas → rouge (danger)</li>
     *   <li>AGR forte + Dirtiness faible → tier haut → vert (agressivité saine)</li>
     *   <li>AGR faible → danger atténué → vert quelle que soit la méchanceté</li>
     * </ul>
     *
     * @return tier 1-20 à passer aux {@code ratingXColor}, ou la valeur d'agressivité
     *         elle-même si la méchanceté est inconnue
     */
    public static int aggressionSafetyTier(Integer aggression, Integer dirtiness) {
        if (aggression == null) return 0;
        if (dirtiness == null)  return aggression;
        double effectiveDirt = dirtiness * (aggression / 20.0); // 0-20, haut = dangereux
        int tier = (int) Math.round(20 - effectiveDirt);        // inversion : haut = sûr
        return Math.max(1, Math.min(20, tier));
    }

    /**
     * Niveau de danger inversé (1-20, haut = bon) pour un attribut où une valeur
     * élevée est néfaste (ex. méchanceté). Valeur 20 → tier 1 (rouge), valeur 1 → tier 20 (vert).
     */
    public static int dangerTier(Integer val) {
        if (val == null) return 0;
        return Math.max(1, Math.min(20, 21 - val));
    }

    /**
     * Tier de couleur (1-20) pour la marge de progression PA-CA (échelle 0-200).
     * Plus l'écart est grand, plus la couleur est verte.
     *
     * <ul>
     *   <li>≥ 40 → excellent (vert)</li>
     *   <li>≥ 25 → bon (lime)</li>
     *   <li>≥ 10 → passable (orange)</li>
     *   <li>&lt; 10 → faible (rouge)</li>
     * </ul>
     */
    public static int growthTier(Integer diff) {
        if (diff == null) return 0;
        if (diff >= 40) return 18;
        if (diff >= 25) return 13;
        if (diff >= 10) return 8;
        return 3;
    }

    // ─── Badge de poste naturel (note 20) — fond foncé teinté + texte coloré ─────

    /** Couleur dédiée d'un poste principal (texte du badge). */
    public static String posColor(String pos) {
        return switch (pos) {
            case "BU"                     -> Theme.POS_BG_BU;
            case "AG", "AD", "MOC"        -> Theme.POS_BG_WING;
            case "MDC", "MC"              -> Theme.POS_BG_MID;
            case "DG", "DD", "DLG", "DLD" -> Theme.POS_BG_LAT;
            case "DC"                     -> Theme.POS_BG_DC;
            case "GB"                     -> Theme.POS_BG_GB;
            default                       -> Theme.TEXT_SECONDARY;
        };
    }

    /** Style du badge poste : fond foncé teinté + texte de la couleur du poste. */
    public static String posBadgeStyle(String pos) {
        return posBadgeStyleColor(posColor(pos));
    }

    /** Variante avec une couleur libre (ex. orange pour un poste de repli). */
    public static String posBadgeStyleColor(String color) {
        return "-fx-background-color: " + color + "2b; -fx-text-fill: " + color + ";"
                + "-fx-border-color: " + color + "66; -fx-border-width: 1;"
                + "-fx-background-radius: 4; -fx-border-radius: 4;"
                + "-fx-font-weight: 700; -fx-font-size: 9px; -fx-padding: 1 6 1 6;";
    }

    // ─── Notes de poste (1-20) ───────────────────────────────────────────────────

    public static String posTextColor(Integer val) {
        if (val == null || val <= 1) return Theme.POS_NONE_TEXT;
        if (val >= 16) return Theme.RATING_EXCELLENT_BORDER;
        if (val >= 11) return Theme.RATING_BON_BORDER;
        if (val >= 6)  return Theme.RATING_PASSABLE_BORDER;
        return Theme.RATING_MAUVAIS_BORDER;
    }

    public static String posBgColor(Integer val) {
        if (val == null || val <= 1) return "transparent";
        if (val >= 16) return Theme.RATING_EXCELLENT_BG;
        if (val >= 11) return Theme.RATING_BON_BG;
        if (val >= 6)  return Theme.RATING_PASSABLE_BG;
        return Theme.RATING_MAUVAIS_BG;
    }

    public static String posBorderColor(Integer val) {
        if (val == null || val <= 1) return "transparent";
        return posTextColor(val);
    }

    // ─── Tags Inf (Blessé / Regen) ──────────────────────────────────────────────

    private static final String TAG_BASE = "-fx-font-weight: 700; -fx-font-size: 10px;"
            + "-fx-background-radius: 3; -fx-padding: 1 5 1 5;";

    public static String infTagBleStyle() {
        return bg(Theme.TAG_BLE_BG) + fg(Theme.TAG_BLE_TEXT) + TAG_BASE;
    }

    public static String infTagNxgStyle() {
        return bg(Theme.TAG_NXG_BG) + fg(Theme.TAG_NXG_TEXT) + TAG_BASE;
    }

    // ─── Helpers CSS ─────────────────────────────────────────────────────────────

    /** Génère {@code -fx-background-color: <color>; } */
    public static String bg(String color)     { return "-fx-background-color: " + color + "; "; }
    /** Génère {@code -fx-text-fill: <color>; } */
    public static String fg(String color)     { return "-fx-text-fill: "        + color + "; "; }
    /** Génère {@code -fx-border-color: <color>; } */
    public static String border(String color) { return "-fx-border-color: "     + color + "; "; }
}

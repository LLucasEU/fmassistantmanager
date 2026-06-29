package com.fm.assman.ui;

/**
 * Palette de couleurs centralisée de l'application FM Scouting Tool.
 * Style : dark minimal, inspiré FM26 redesign — fond charcoal, zéro bordure,
 * séparation par couleur de fond, accent violet sobre.
 */
public final class Theme {

    private Theme() {}

    // ─── Backgrounds — 3 niveaux distincts, pas de bordure nécessaire ─────────────

    /** Niveau 0 : barre de navigation (le plus sombre). */
    public static final String BG_TOOLBAR   = "#0d0e13";
    /** Niveau 1 : fond principal de la fenêtre. */
    public static final String BG_WINDOW    = "#131318";
    /** Niveau 1 bis : tableaux / zones de contenu (identique à la fenêtre). */
    public static final String BG_PRIMARY   = "#131318";
    /** Niveau 1 bis : lignes alternées (pas d'alternance = identique). */
    public static final String BG_SECONDARY = "#131318";
    /** Niveau 2 : cartes, panneaux élevés, popups. */
    public static final String BG_ELEVATED  = "#1c1d27";
    /** Niveau 2 bis : popup fiche joueur (identique à elevated). */
    public static final String BG_POPUP     = "#1c1d27";

    // ─── Texte ───────────────────────────────────────────────────────────────────

    /** Texte principal — données, noms, valeurs. */
    public static final String TEXT_PRIMARY   = "#eceef8";
    /** Texte secondaire — labels, métadonnées. Contraste ≥ 4.5:1 sur tous les fonds. */
    public static final String TEXT_SECONDARY = "#8487a0";
    /** Texte décoratif — éléments graphiques non-textuels (cercles vides, séparateurs). */
    public static final String TEXT_MUTED     = "#2e3146";
    /** Titres, noms joueurs — blanc pur. */
    public static final String TEXT_WHITE     = "#ffffff";
    /** Texte placeholder dans les champs — lisible, même hue que TEXT_SECONDARY. */
    public static final String TEXT_PROMPT    = "#8487a0";

    // ─── Accent ──────────────────────────────────────────────────────────────────

    /** Accent par défaut (avant import d'une couleur de club). */
    public static final String DEFAULT_ACCENT = "#6c72e8";
    /** Accent principal — boutons actifs, focus, titres app. Surchargeable (couleur du club). */
    public static String ACCENT        = DEFAULT_ACCENT;
    /** Fond sombre teinté accent. */
    public static final String ACCENT_DARK   = "#16144a";
    /** Bordure accent — utilisée uniquement pour les éléments de saisie (focus). */
    public static String BORDER_ACCENT = "#6c72e840";

    /**
     * Remplace l'accent par la couleur du club et recalcule les valeurs dérivées.
     * À appeler au tout début du démarrage, avant la construction de l'UI (les styles
     * inline capturent ACCENT à la construction).
     */
    public static void setAccent(String hex) {
        String h = (hex != null && !hex.isBlank()) ? hex : DEFAULT_ACCENT;
        ACCENT         = h;
        BORDER_ACCENT  = h + "40";
        BTN_PRIMARY    = h;
        SLOT_PLUS_TEXT = h;
    }

    // ─── Bordures — quasiment invisibles, séparation via couleur de fond ─────────

    /** Séparateur standard : blanc à 6 % d'opacité. */
    public static final String BORDER = "rgba(255,255,255,0.06)";

    // ─── Couleurs fonctionnelles ─────────────────────────────────────────────────

    public static final String GREEN      = "#4ade80";
    public static final String GREEN_DARK = "#16a34a"; // vert foncé (meilleur rating)
    public static final String GREEN_BG   = "#0d2918";
    public static final String LIME       = "#a3e635";
    public static final String YELLOW    = "#facc15";
    public static final String YELLOW_BG = "#1e1a06";
    public static final String ORANGE    = "#fb923c";
    public static final String ORANGE_BG = "#1e1006";
    public static final String RED       = "#f87171";
    public static final String RED_BG    = "#1e0808";

    /** Terrain/badge « Coupe » : gris neutre (distinct des profils colorés). */
    public static final String CUP       = "#94a3b8";
    public static final String CUP_BG    = "#181a22";

    // ─── Score global ────────────────────────────────────────────────────────────

    public static final String SCORE_GREAT   = "#4ade80";
    public static final String SCORE_GOOD    = "#facc15";
    public static final String SCORE_NEUTRAL = "#94a3b8";
    public static final String SCORE_BELOW   = "#fb923c";
    public static final String SCORE_BAD     = "#f87171";

    // ─── Notes d'attribut (1-20) : 4 niveaux ─────────────────────────────────────

    public static final String RATING_EXCELLENT_BG     = "#0c2a22";
    public static final String RATING_EXCELLENT_BORDER = "#4ade80";
    public static final String RATING_BON_BG           = "#1e2a0e";
    public static final String RATING_BON_BORDER       = "#a3e635";
    public static final String RATING_PASSABLE_BG      = "#271a0c";
    public static final String RATING_PASSABLE_BORDER  = "#fb923c";
    public static final String RATING_MAUVAIS_BG       = "#200c0c";
    public static final String RATING_MAUVAIS_BORDER   = "#f87171";

    // ─── Notes de poste (1-20) ────────────────────────────────────────────────────

    /** Texte pour un poste non joué (valeur ≤ 1). */
    public static final String POS_NONE_TEXT = "#1e1e2a";

    // ─── Badges de poste naturel (note 20) ────────────────────────────────────────

    public static final String POS_BG_BU   = "#8d1463"; // BU
    public static final String POS_BG_WING = "#5f0f84"; // AG, AD
    public static final String POS_BG_MID  = "#08397d"; // MDC
    public static final String POS_BG_LAT  = "#0d7741"; // DG, DD
    public static final String POS_BG_DC   = "#02796f"; // DC
    public static final String POS_BG_GB   = "#3d3d5a"; // GB

    // ─── Profils CLE / SEC / DEV / GK ─────────────────────────────────────────────

    public static final String PROFILE_CLE_BG   = "#271f00";
    public static final String PROFILE_CLE_TEXT = "#facc15";
    public static final String PROFILE_SEC_BG   = "#0e1d38";
    public static final String PROFILE_SEC_TEXT = "#60a5fa";
    public static final String PROFILE_DEV_BG   = "#0d2518";
    public static final String PROFILE_DEV_TEXT = "#4ade80";
    public static final String PROFILE_GK_BG    = "#1a1030";
    public static final String PROFILE_GK_TEXT  = "#c084fc";

    // ─── Badges d'équipe — couleurs distinctes des profils ───────────────────────

    /** Seniors : cyan (≠ SEC bleu #60a5fa). */
    public static final String SENIORS_BG        = "#062630";
    public static final String SENIORS_TEXT       = "#22d3ee";
    /** U21 : lime-jaune (≠ DEV vert #4ade80). */
    public static final String U21_BG            = "#142200";
    public static final String U21_TEXT          = "#bef264";
    /** U19 : orange — unique dans les trois systèmes. */
    public static final String U19_BG            = "#271506";
    public static final String U19_TEXT          = "#fb923c";
    /** Centre : rose/pink (≠ GK violet #c084fc). */
    public static final String CENTRE_BG         = "#2a0d1c";
    public static final String CENTRE_TEXT       = "#f472b6";
    public static final String TEAM_DEFAULT_BG   = "#18192a";
    public static final String TEAM_DEFAULT_TEXT = "#8487a0";

    // ─── Tags Inf (Blessé / Regen) ───────────────────────────────────────────────

    public static final String TAG_BLE_BG   = "#2a0e0e";
    public static final String TAG_BLE_TEXT = "#f87171";
    public static final String TAG_NXG_BG   = "#0c1a36";
    public static final String TAG_NXG_TEXT = "#60a5fa";

    // ─── Temps de jeu — couleurs distinctes des profils ET des équipes ──────────
    // Vedette/Régulier/Espoir/GoalTitu ne réutilisent plus les couleurs CLE/SEC/DEV/GK.

    /** Vedette : ambre chaud (≠ CLE or froid #facc15). */
    public static final String TDJ_VEDETTE_BG     = "#241900";
    public static final String TDJ_VEDETTE_TEXT    = "#fbbf24";
    /** Important : cuivre/orange profond. */
    public static final String TDJ_IMPORTANT_BG   = "#201006";
    public static final String TDJ_IMPORTANT_TEXT  = "#f97316";
    /** Régulier : indigo (≠ SEC bleu ciel #60a5fa, ≠ Seniors cyan #22d3ee). */
    public static final String TDJ_REGULIER_BG    = "#131240";
    public static final String TDJ_REGULIER_TEXT   = "#818cf8";
    /** Rotation : teal unique. */
    public static final String TDJ_ROTATION_BG    = "#062420";
    public static final String TDJ_ROTATION_TEXT   = "#34c8d8";
    /** Supersub : bleu ciel pâle (≠ SEC, ≠ Supersub Seniors). */
    public static final String TDJ_SUPERSUB_BG    = "#071c30";
    public static final String TDJ_SUPERSUB_TEXT   = "#7dd3fc";
    /** Espoir : sage vert (≠ DEV émeraude #4ade80, ≠ U21 lime). */
    public static final String TDJ_ESPOIR_BG      = "#0a2018";
    public static final String TDJ_ESPOIR_TEXT     = "#6ee7b7";
    /** Prometteur : vert menthe. */
    public static final String TDJ_PROMETTEUR_BG  = "#0b2416";
    public static final String TDJ_PROMETTEUR_TEXT = "#a7f3d0";
    /** Jeune : vert très pâle. */
    public static final String TDJ_JEUNE_BG       = "#0c2014";
    public static final String TDJ_JEUNE_TEXT      = "#d1fae5";
    /** Goal Titu : violet (≠ GK lilas #c084fc, ≠ Centre rose). */
    public static final String TDJ_GOALTITU_BG    = "#1c1040";
    public static final String TDJ_GOALTITU_TEXT   = "#a78bfa";
    /** Goal Coupe : magenta (≠ GK, ≠ Centre rose). */
    public static final String TDJ_GOALCOUPE_BG   = "#250d2c";
    public static final String TDJ_GOALCOUPE_TEXT  = "#e879f9";
    /** Pas utile : ardoise très atténuée. */
    public static final String TDJ_INUTILE_TEXT    = "#6b6e88";

    // ─── Boutons ─────────────────────────────────────────────────────────────────

    public static String BTN_PRIMARY = ACCENT;
    public static final String BTN_DANGER  = "#3a1010";
    public static final String BTN_NEUTRAL = "#1e2040";

    // ─── Terrain (pitch) ─────────────────────────────────────────────────────────

    public static final String PITCH_DARK    = "#1e5c1a";
    public static final String PITCH_LIGHT   = "#1a5416";
    public static final String PITCH_INSIDE  = "#0d433a"; // intérieur des lignes
    public static final String PITCH_OUTSIDE = "#146456"; // extérieur des lignes
    public static final String PITCH_LINE    = "rgba(255,255,255,0.55)";

    // ─── Slots composition (Onze) ────────────────────────────────────────────────

    public static final String SLOT_EMPTY_BG     = "rgba(0,0,0,0.40)";
    public static final String SLOT_EMPTY_BORDER = "rgba(255,255,255,0.12)";
    public static final String PICKER_CURRENT_BG = "#0e1c30";
    public static final String PICKER_HOVER_BG   = "#131e2e";
    public static final String SLOT_DROP_BG      = "rgba(108,114,232,0.18)";
    public static final String SLOT_POSLBL_BG    = "rgba(0,0,0,0.50)";
    public static final String SLOT_POSLBL_TEXT  = "#4ade80";
    public static String SLOT_PLUS_TEXT    = ACCENT;
    public static final String SLOT_GK_BORDER    = PROFILE_GK_TEXT;
    public static final String SLOT_CLE_BORDER   = PROFILE_CLE_TEXT;
    public static final String SLOT_SEC_BORDER   = PROFILE_SEC_TEXT;
    public static final String SLOT_DEV_BORDER   = PROFILE_DEV_TEXT;
    public static final String SLOT_OVER_BORDER  = RED;

    // ─── Statuts de sélection (panneau Onze) ─────────────────────────────────────

    public static final String STATUS_OK_COLOR    = GREEN;
    public static final String STATUS_OVER_COLOR  = YELLOW;
    public static final String STATUS_UNDER_COLOR = RED;
}

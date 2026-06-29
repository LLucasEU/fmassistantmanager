package com.fm.assman.services;

import com.fm.assman.entities.Player;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Calcule le score global d'un joueur à partir du tableau de pondération FMRTE.
 *
 * Structure du tableau (Google Sheet "Weight") :
 * - Pour chaque attribut, un vecteur de 20 valeurs donne le score pour chaque niveau 1-20.
 * - La valeur 8 est le baseline (score = 0), en dessous = malus, au-dessus = bonus.
 * - Deux profils : Outfield (joueurs de champ) et Goalkeeper.
 *
 * Le score total = somme des scores de tous les attributs applicables.
 */
public class PlayerScorer {

    // ─── Tables Outfield (index 0 = valeur 1 … index 19 = valeur 20) ───────────

    private static final double[] PACE = {
        -219.98, -185.68, -149.14, -119.31, -85.01, -55.18, -27.59, 0.00,
          18.64,   37.29,   55.93,   74.57,  93.21, 111.86, 130.50, 149.14,
         167.78,  186.43,  205.07,  223.71
    };
    private static final double[] ACCELERATION = {
        -218.58, -184.49, -148.19, -118.55, -84.47, -54.83, -27.41, 0.00,
          18.52,   37.05,   55.57,   74.09,  92.62, 111.14, 129.66, 148.19,
         166.71,  185.24,  203.76,  222.28
    };
    private static final double[] STAMINA = {
        -62.15, -52.46, -42.14, -33.71, -24.02, -15.59, -7.79, 0.00,
          5.27,  10.53,  15.80,  21.07,  26.33,  31.60,  36.87, 42.14,
         47.40,  52.67,  57.94,  63.20
    };
    private static final double[] JUMPING = {
        -54.41, -45.93, -36.89, -29.51, -21.03, -13.65, -6.82, 0.00,
          4.61,   9.22,  13.83,  18.44,  23.06,  27.67,  32.28, 36.89,
         41.50,  46.11,  50.72,  55.33
    };
    private static final double[] BALANCE = {
        -43.62, -36.82, -29.57, -23.66, -16.86, -10.94, -5.47, 0.00,
          3.70,   7.39,  11.09,  14.79,  18.48,  22.18,  25.88, 29.57,
         33.27,  36.97,  40.66,  44.36
    };
    private static final double[] STRENGTH = {
        -32.36, -27.32, -21.94, -17.55, -12.51, -8.12, -4.06, 0.00,
          2.74,   5.49,   8.23,  10.97,  13.71, 16.46,  19.20, 21.94,
         24.68,  27.43,  30.17,  32.91
    };
    private static final double[] AGILITY = {
        -27.20, -22.96, -18.44, -14.76, -10.51, -6.82, -3.41, 0.00,
          2.31,   4.61,   6.92,   9.22,  11.53, 13.83,  16.14, 18.44,
         20.75,  23.06,  25.36,  27.67
    };
    private static final double[] NATURAL_FITNESS = {
        -7.50, -6.33, -5.09, -4.07, -2.90, -1.88, -0.94, 0.00,
         0.64,  1.27,  1.91,  2.54,  3.18,  3.82,  4.45,  5.09,
         5.72,  6.36,  7.00,  7.63
    };
    private static final double[] ANTICIPATION = {
        -60.98, -51.47, -41.34, -33.07, -23.56, -15.30, -7.65, 0.00,
          5.17,  10.34,  15.50,  20.67,  25.84,  31.01,  36.17, 41.34,
         46.51,  51.68,  56.84,  62.01
    };
    private static final double[] WORKRATE = {
        -38.46, -32.46, -26.08, -20.86, -14.86, -9.65, -4.82, 0.00,
          3.26,   6.52,   9.78,  13.04,  16.30, 19.56,  22.82, 26.08,
         29.34,  32.60,  35.85,  39.11
    };
    private static final double[] CONCENTRATION = {
        -28.61, -24.15, -19.40, -15.52, -11.06, -7.18, -3.59, 0.00,
          2.42,   4.85,   7.27,   9.70,  12.12, 14.55,  16.97, 19.40,
         21.82,  24.25,  26.67,  29.10
    };
    private static final double[] DETERMINATION = {
        -20.17, -17.02, -13.67, -10.94, -7.79, -5.06, -2.53, 0.00,
          1.71,   3.42,   5.13,   6.84,  8.55, 10.26,  11.96, 13.67,
         15.38,  17.09,  18.80,  20.51
    };
    private static final double[] DECISIONS = {
        -4.22, -3.56, -2.86, -2.29, -1.63, -1.06, -0.53, 0.00,
         0.36,  0.72,  1.07,  1.43,  1.79,  2.15,  2.50,  2.86,
         3.22,  3.58,  3.94,  4.29
    };
    private static final double[] COMPOSURE = {
        -4.22, -3.56, -2.86, -2.29, -1.63, -1.06, -0.53, 0.00,
         0.36,  0.72,  1.07,  1.43,  1.79,  2.15,  2.50,  2.86,
         3.22,  3.58,  3.94,  4.29
    };
    private static final double[] DRIBBLING = {
        -69.42, -58.59, -47.06, -37.65, -26.83, -17.41, -8.71, 0.00,
          5.88,  11.77,  17.65,  23.53,  29.42,  35.30,  41.18, 47.06,
         52.95,  58.83,  64.71,  70.60
    };
    private static final double[] FINISHING = {
        -26.74, -22.57, -18.13, -14.50, -10.33, -6.71, -3.35, 0.00,
          2.27,   4.53,   6.80,   9.06,  11.33, 13.59,  15.86, 18.13,
         20.39,  22.66,  24.92,  27.19
    };
    private static final double[] LONGSHOTS = {
        -20.64, -17.42, -13.99, -11.19, -7.98, -5.18, -2.59, 0.00,
          1.75,   3.50,   5.25,   7.00,  8.75, 10.49,  12.24, 13.99,
         15.74,  17.49,  19.24,  20.99
    };
    private static final double[] HEADING = {
        -16.89, -14.25, -11.45, -9.16, -6.53, -4.24, -2.12, 0.00,
          1.43,   2.86,   4.29,  5.72,  7.16,  8.59, 10.02, 11.45,
         12.88,  14.31,  15.74, 17.17
    };
    private static final double[] CROSSING = {
        -14.07, -11.88, -9.54, -7.63, -5.44, -3.53, -1.76, 0.00,
          1.19,   2.39,  3.58,  4.77,  5.96,  7.16,  8.35,  9.54,
         10.73,  11.93, 12.12, 14.31
    };
    private static final double[] FIRST_TOUCH = {
        -9.85, -8.31, -6.68, -5.34, -3.81, -2.47, -1.24, 0.00,
         0.83,  1.67,  2.50,  3.34,  4.17,  5.01,  5.84,  6.68,
         7.51,  8.35,  9.18, 10.02
    };
    private static final double[] PASSING = {
        -8.44, -7.13, -5.72, -4.58, -3.26, -2.12, -1.06, 0.00,
         0.72,  1.43,  2.15,  2.86,  3.58,  4.29,  5.01,  5.72,
         6.44,  7.16,  7.87,  8.59
    };
    private static final double[] TECHNIQUE = {
        -4.22, -3.56, -2.86, -2.29, -1.63, -1.06, -0.53, 0.00,
         0.36,  0.72,  1.07,  1.43,  1.79,  2.15,  2.50,  2.86,
         3.22,  3.58,  3.94,  4.29
    };
    private static final double[] TACKLING = {
        -4.22, -3.56, -2.86, -2.29, -1.63, -1.06, -0.53, 0.00,
         0.36,  0.72,  1.07,  1.43,  1.79,  2.15,  2.50,  2.86,
         3.22,  3.58,  3.94,  4.29
    };
    private static final double[] CORNERS = {
        -2.11, -1.78, -1.43, -1.14, -0.82, -0.53, -0.26, 0.00,
         0.18,  0.36,  0.54,  0.72,  0.89,  1.07,  1.25,  1.43,
         1.61,  1.79,  1.97,  2.15
    };
    private static final double[] FREEKICKS = {
        -2.11, -1.78, -1.43, -1.14, -0.82, -0.08, -0.04, 0.00,
         0.18,  0.36,  0.54,  0.72,  0.89,  1.07,  1.25,  1.43,
         1.61,  1.79,  1.97,  2.15
    };
    private static final double[] CONSISTENCY = {
        -34.71, -29.30, -23.53, -18.83, -13.41, -8.71, -4.35, 0.00,
          2.94,   5.88,   8.82,  11.77,  14.71,  17.65,  20.59, 23.53,
         26.47,  29.42,  32.36,  35.30
    };

    // ─── Tables Goalkeeper ────────────────────────────────────────────────────

    private static final double[] GK_REFLEXES = {
        -41.30, -34.86, -28.00, -22.40, -15.96, -10.36, -5.18, 0.00,
          3.50,   7.00,  10.50,  14.00,  17.50,  21.00,  24.50, 28.00,
         31.50,  35.00,  38.50,  42.00
    };
    private static final double[] GK_ONE_ON_ONES = {
        -2.41, -2.03, -1.63, -1.31, -0.93, -0.60, -0.30, 0.00,
         0.20,  0.41,  0.61,  0.82,  1.02,  1.23,  1.43,  1.63,
         1.84,  2.04,  2.25,  2.45
    };
    private static final double[] GK_MINOR = {  // Aerial Reach, CoA, Communication, Handling, Positioning, Anticipation, Concentration
        -0.69, -0.58, -0.47, -0.37, -0.27, -0.17, -0.09, 0.00,
         0.06,  0.12,  0.18,  0.23,  0.29,  0.35,  0.41,  0.47,
         0.53,  0.58,  0.64,  0.70
    };
    private static final double[] GK_AGILITY = {
        -31.66, -26.73, -21.47, -17.17, -12.24, -7.94, -3.97, 0.00,
          2.68,   5.37,   8.05,  10.73,  13.42, 16.10,  18.78, 21.47,
         24.15,  26.83,  29.52,  32.20
    };
    private static final double[] GK_ACCELERATION = {
        -11.01, -9.30, -7.47, -5.97, -4.26, -2.76, -1.38, 0.00,
          0.93,  1.87,  2.80,  3.73,  4.67,  5.60,  6.53,  7.47,
          8.40,  9.33, 10.27, 11.20
    };
    private static final double[] GK_CONSISTENCY = {
        -4.54, -3.83, -3.08, -2.46, -1.76, -1.14, -0.57, 0.00,
         0.39,  0.77,  1.16,  1.54,  1.93,  2.31,  2.70,  3.08,
         3.47,  3.85,  4.24,  4.62
    };

    // ─── API publique ──────────────────────────────────────────────────────────

    /** Score global du joueur (positif = bon, négatif = faible). */
    public double score(Player p) {
        return isGoalkeeper(p) ? gkScore(p) : outfieldScore(p);
    }

    // ─── Calcul Outfield ──────────────────────────────────────────────────────

    private double outfieldScore(Player p) {
        return lookup(PACE,           p.pace)
             + lookup(ACCELERATION,   p.acceleration)
             + lookup(STAMINA,        p.stamina)
             + lookup(JUMPING,        p.jumping)
             + lookup(BALANCE,        p.balance)
             + lookup(STRENGTH,       p.strength)
             + lookup(AGILITY,        p.agility)
             + lookup(NATURAL_FITNESS,p.naturalFitness)
             + lookup(ANTICIPATION,   p.anticipation)
             + lookup(WORKRATE,       p.workrate)
             + lookup(CONCENTRATION,  p.concentration)
             + lookup(DETERMINATION,  p.determination)
             + lookup(DECISIONS,      p.decisions)
             + lookup(COMPOSURE,      p.composure)
             + lookup(DRIBBLING,      p.dribbling)
             + lookup(FINISHING,      p.finishing)
             + lookup(LONGSHOTS,      p.longshots)
             + lookup(HEADING,        p.heading)
             + lookup(CROSSING,       p.crossing)
             + lookup(FIRST_TOUCH,    p.firstTouch)
             + lookup(PASSING,        p.passing)
             + lookup(TECHNIQUE,      p.technique)
             + lookup(TACKLING,       p.tackling)
             + lookup(CORNERS,        p.corners)
             + lookup(FREEKICKS,      p.freekicks)
             + lookup(CONSISTENCY,    p.consistency);
    }

    // ─── Calcul Goalkeeper ────────────────────────────────────────────────────

    private double gkScore(Player p) {
        return lookup(GK_REFLEXES,    p.reflexes)
             + lookup(GK_ONE_ON_ONES, p.oneOnOnes)
             + lookup(GK_MINOR,       p.aerialAbility)
             + lookup(GK_MINOR,       p.commandOfArea)
             + lookup(GK_MINOR,       p.communication)
             + lookup(GK_MINOR,       p.handling)
             + lookup(GK_AGILITY,     p.agility)
             + lookup(GK_ACCELERATION,p.acceleration)
             + lookup(GK_MINOR,       p.anticipation)
             + lookup(GK_MINOR,       p.concentration)
             + lookup(GK_CONSISTENCY, p.consistency);
    }

    // ─── Tables groupées ──────────────────────────────────────────────────────

    private static final String[] OUTFIELD_ATTR_NAMES = {
        "Vitesse", "Accélération", "Endurance", "Détente", "Équilibre", "Force",
        "Agilité", "Condition", "Anticipation", "Volume de jeu", "Concentration",
        "Détermination", "Décisions", "Sang-froid", "Dribble", "Finition",
        "Frappe lointaine", "Jeu de tête", "Centres", "Contrôle", "Passes",
        "Technique", "Tacle", "Corners", "Coups francs", "Consistance"
    };

    private static final double[][] OUTFIELD_TABLES = {
        PACE, ACCELERATION, STAMINA, JUMPING, BALANCE, STRENGTH, AGILITY, NATURAL_FITNESS,
        ANTICIPATION, WORKRATE, CONCENTRATION, DETERMINATION, DECISIONS, COMPOSURE,
        DRIBBLING, FINISHING, LONGSHOTS, HEADING, CROSSING, FIRST_TOUCH, PASSING,
        TECHNIQUE, TACKLING, CORNERS, FREEKICKS, CONSISTENCY
    };

    private static final String[] GK_ATTR_NAMES = {
        "Réflexes", "Arrêts 1c1", "Portée aérienne", "Commandement",
        "Communication", "Mains", "Agilité", "Accélération",
        "Anticipation", "Concentration", "Consistance"
    };

    private static final double[][] GK_TABLES = {
        GK_REFLEXES, GK_ONE_ON_ONES, GK_MINOR, GK_MINOR, GK_MINOR, GK_MINOR,
        GK_AGILITY, GK_ACCELERATION, GK_MINOR, GK_MINOR, GK_CONSISTENCY
    };

    // ─── Valeurs minimales pour un score cible ────────────────────────────────

    /** Pour chaque attribut outfield, valeur min (1-20) pour atteindre {@code target} de façon proportionnelle. */
    public Map<String, Integer> outfieldMinValues(double target) {
        return computeMinValues(OUTFIELD_ATTR_NAMES, OUTFIELD_TABLES, target);
    }

    /** Pour chaque attribut gardien, valeur min (1-20) pour atteindre {@code target} de façon proportionnelle. */
    public Map<String, Integer> gkMinValues(double target) {
        return computeMinValues(GK_ATTR_NAMES, GK_TABLES, target);
    }

    private static Map<String, Integer> computeMinValues(String[] names, double[][] tables, double target) {
        double totalMax = 0;
        for (double[] t : tables) totalMax += t[19];
        Map<String, Integer> result = new LinkedHashMap<>();
        for (int i = 0; i < names.length; i++) {
            double propTarget = totalMax > 0 ? target * (tables[i][19] / totalMax) : 0;
            result.put(names[i], minValueForContrib(tables[i], propTarget));
        }
        return result;
    }

    private static int minValueForContrib(double[] table, double propTarget) {
        for (int v = 1; v <= 20; v++) {
            if (table[v - 1] >= propTarget) return v;
        }
        return 20;
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private static double lookup(double[] table, Integer value) {
        if (value == null || value < 1 || value > 20) return 0.0;
        return table[value - 1];
    }

    public boolean isGoalkeeper(Player p) {
        int gk = p.goalKeeper != null ? p.goalKeeper : 0;
        return gk > 0 && gk >= maxOutfield(p);
    }

    private int maxOutfield(Player p) {
        int max = 0;
        if (p.defenderLeft   != null) max = Math.max(max, p.defenderLeft);
        if (p.wingbackLeft   != null) max = Math.max(max, p.wingbackLeft);
        if (p.defenderCenter != null) max = Math.max(max, p.defenderCenter);
        if (p.defenderRight  != null) max = Math.max(max, p.defenderRight);
        if (p.wingbackRight  != null) max = Math.max(max, p.wingbackRight);
        if (p.defensiveMidfielder != null) max = Math.max(max, p.defensiveMidfielder);
        if (p.midfielderLeft != null) max = Math.max(max, p.midfielderLeft);
        if (p.midfielderCenter != null) max = Math.max(max, p.midfielderCenter);
        if (p.midfielderRight != null) max = Math.max(max, p.midfielderRight);
        if (p.attackingMidLeft   != null) max = Math.max(max, p.attackingMidLeft);
        if (p.attackingMidCenter != null) max = Math.max(max, p.attackingMidCenter);
        if (p.attackingMidRight  != null) max = Math.max(max, p.attackingMidRight);
        if (p.striker != null) max = Math.max(max, p.striker);
        return max;
    }
}

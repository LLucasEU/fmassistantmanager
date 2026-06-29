package com.fm.assman.services;

import com.fm.assman.entities.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Parse le format d'export TSV de FMRTE (Football Manager Real-Time Editor).
 *
 * <h3>Format attendu</h3>
 * <p>Chaque ligne correspond à un joueur avec au minimum 72 colonnes séparées par
 * des tabulations. Les lignes de moins de 72 colonnes sont silencieusement ignorées
 * (en-têtes FMRTE, lignes vides, exports partiels).</p>
 *
 * <h3>Valeurs monétaires</h3>
 * <p>Les valeurs sont nettoyées des espaces insécables, du symbole € et des guillemets
 * avant parsing. Les erreurs de format retournent {@code null} (attributs) ou {@code 0}
 * (montants).</p>
 */
public class FmrteParser {

    // ─── Traduction temps de jeu FMRTE → français ────────────────────────────────

    private static final Map<String, String> PLAYING_TIME = Map.ofEntries(
        Map.entry("Star",                   "Vedette"),
        Map.entry("ImportantPlayer",        "Important"),
        Map.entry("RegularStarter",         "Régulier"),
        Map.entry("SquadPlayer",            "Rotation"),
        Map.entry("ImpactSub",              "Supersub"),
        Map.entry("FringePlayer",           "Secondaire"),
        Map.entry("BreakthroughProspect",   "Espoir"),
        Map.entry("FutureProspect",         "Prometteur"),
        Map.entry("Youngster",              "Jeune"),
        Map.entry("EmergencyBackup",        "Crise"),
        Map.entry("EmergencyBackup2",       "Crise"),
        Map.entry("SurplusToRequirements",  "Pas utile"),
        Map.entry("Backup",                 "Remplaçant"),
        Map.entry("FirstChoiceGoalkeeper",  "Goal Titu"),
        Map.entry("CupGoalkeeper",          "Goal Coupe")
    );

    // ─── API publique ──────────────────────────────────────────────────────────────

    /**
     * Parse le texte brut copié depuis FMRTE et retourne la liste des joueurs reconnus.
     *
     * @param rawText texte TSV (peut être {@code null} ou vide)
     * @return liste non-{@code null} de joueurs (vide si aucun reconnu)
     */
    public List<Player> parse(String rawText) {
        List<Player> players = new ArrayList<>();
        if (rawText == null || rawText.isBlank()) {
            return players;
        }

        for (String line : rawText.split("\\r?\\n")) {
            if (line == null || line.isBlank()) continue;

            List<String> cols = parseTsvLine(line);
            // Supprimer la première colonne vide si présente (copie FMRTE avec numéro de ligne)
            if (!cols.isEmpty() && cols.get(0).isBlank()) cols.remove(0);

            if (cols.size() < 72) continue;   // +1 colonne id club (après le nom de club)

            players.add(map(cols));
        }

        return players;
    }

    // ─── Mapping colonnes → Player ─────────────────────────────────────────────────

    /**
     * Mappe les 71+ colonnes d'une ligne TSV vers un objet {@link Player}.
     * L'ordre des colonnes est défini par le format d'export FMRTE.
     */
    private Player map(List<String> c) {
        Player p = new Player();
        int i = 0;

        p.name               = text(c.get(i++));
        p.age                = number(c.get(i++));
        p.nationalities      = text(c.get(i++));
        p.club               = text(c.get(i++));
        p.clubId             = text(c.get(i++));   // Id du club (après le nom de club) — logo « <clubId>.png »
        p.height             = text(c.get(i++));
        p.agreedPlayingTime  = translatePlayingTime(text(c.get(i++)));
        p.wages              = money(c.get(i++));
        p.askingPrice        = money(c.get(i++));
        p.injured            = bool(c.get(i++));
        p.regen              = bool(c.get(i++));
        p.professionalism    = number(c.get(i++));
        p.pressure           = number(c.get(i++));
        p.ambition           = number(c.get(i++));
        p.consistency        = number(c.get(i++));
        p.injuryProneness    = number(c.get(i++));
        p.importantMatches   = number(c.get(i++));
        p.adaptability       = number(c.get(i++));
        p.dirtiness          = number(c.get(i++));
        p.aggression         = number(c.get(i++));
        p.versatility        = number(c.get(i++));
        p.expireDate         = text(c.get(i++));
        p.goalKeeper         = number(c.get(i++));
        p.defenderLeft       = number(c.get(i++));
        p.wingbackLeft       = number(c.get(i++));
        p.defenderCenter     = number(c.get(i++));
        p.defenderRight      = number(c.get(i++));
        p.wingbackRight      = number(c.get(i++));
        p.defensiveMidfielder= number(c.get(i++));
        p.midfielderLeft     = number(c.get(i++));
        p.midfielderCenter   = number(c.get(i++));
        p.midfielderRight    = number(c.get(i++));
        p.attackingMidLeft   = number(c.get(i++));
        p.attackingMidCenter = number(c.get(i++));
        p.attackingMidRight  = number(c.get(i++));
        p.striker            = number(c.get(i++));
        p.pace               = number(c.get(i++));
        p.acceleration       = number(c.get(i++));
        p.stamina            = number(c.get(i++));
        p.jumping            = number(c.get(i++));
        p.balance            = number(c.get(i++));
        p.strength           = number(c.get(i++));
        p.agility            = number(c.get(i++));
        p.naturalFitness     = number(c.get(i++));
        p.anticipation       = number(c.get(i++));
        p.workrate           = number(c.get(i++));
        p.concentration      = number(c.get(i++));
        p.determination      = number(c.get(i++));
        p.decisions          = number(c.get(i++));
        p.composure          = number(c.get(i++));
        p.dribbling          = number(c.get(i++));
        p.finishing          = number(c.get(i++));
        p.longshots          = number(c.get(i++));
        p.heading            = number(c.get(i++));
        p.crossing           = number(c.get(i++));
        p.firstTouch         = number(c.get(i++));
        p.passing            = number(c.get(i++));
        p.technique          = number(c.get(i++));
        p.tackling           = number(c.get(i++));
        p.corners            = number(c.get(i++));
        p.freekicks          = number(c.get(i++));
        p.reflexes           = number(c.get(i++));
        p.oneOnOnes          = number(c.get(i++));
        p.aerialAbility      = number(c.get(i++));
        p.commandOfArea      = number(c.get(i++));
        p.communication      = number(c.get(i++));
        p.handling           = number(c.get(i++));
        p.marking            = number(c.get(i++));
        p.born               = text(c.get(i++));
        p.ca                 = number(c.get(i++));
        p.pa                 = number(c.get(i++));
        p.rating             = text(c.get(i++));
        // 3 dernières colonnes optionnelles : Number, Left Foot, Right Foot
        if (c.size() > i) p.number    = number(c.get(i++));
        if (c.size() > i) p.leftFoot  = number(c.get(i++));
        if (c.size() > i) p.rightFoot = number(c.get(i));
        return p;
    }

    // ─── Parsing TSV ──────────────────────────────────────────────────────────────

    /**
     * Découpe une ligne TSV en tenant compte des guillemets doubles (valeurs encadrées).
     *
     * @param line ligne brute
     * @return liste des valeurs (sans les guillemets de délimitation)
     */
    private List<String> parseTsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                inQuotes = !inQuotes;
            } else if (ch == '\t' && !inQuotes) {
                values.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }

        values.add(current.toString());
        return values;
    }

    // ─── Convertisseurs de type ───────────────────────────────────────────────────

    /** Nettoie et retourne le texte, ou {@code null} si vide après nettoyage. */
    private String text(String raw) {
        if (raw == null) return null;
        String cleaned = raw.replace('"', ' ').trim();
        return cleaned.isEmpty() ? null : cleaned;
    }

    /**
     * Convertit une chaîne en entier. Retourne {@code null} en cas de valeur
     * absente, vide ou non parseable (robustesse face aux exports malformés).
     */
    private Integer number(String raw) {
        String cleaned = sanitizeNumeric(raw);
        if (cleaned == null || cleaned.isBlank()) return null;
        try {
            return Integer.parseInt(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Convertit une chaîne monétaire en entier. Retourne {@code 0} si absente,
     * vide ou non parseable (pas de valeur nulle pour les montants).
     */
    private Integer money(String raw) {
        String cleaned = sanitizeNumeric(raw);
        if (cleaned == null || cleaned.isBlank()) return 0;
        try {
            return Integer.parseInt(cleaned);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Parse un booléen textuel ("true"/"false"). */
    private Boolean bool(String raw) {
        String t = text(raw);
        if (t == null) return null;
        return Boolean.parseBoolean(t);
    }

    /**
     * Traduit le code FMRTE du temps de jeu convenu vers son libellé français.
     * Retourne la valeur brute si le code n'est pas reconnu.
     */
    private String translatePlayingTime(String raw) {
        if (raw == null) return null;
        return PLAYING_TIME.getOrDefault(raw, raw);
    }

    /**
     * Supprime les caractères parasites des valeurs numériques FMRTE :
     * espaces insécables (U+202F, U+00A0), symbole €, guillemets, espaces.
     */
    private String sanitizeNumeric(String raw) {
        if (raw == null) return null;
        return raw.replace(" ", "")
                  .replace(" ", "")
                  .replace("€", "")
                  .replace("\"", "")
                  .replace(" ", "")
                  .trim();
    }
}

package com.fm.assman.services;

import com.fm.assman.entities.Player;

import java.util.HashMap;
import java.util.Map;

/**
 * Fournit les constantes de formation/matchs et les méthodes utilitaires
 * sur les postes et les profils des joueurs.
 *
 * <h3>Postes et éligibilité</h3>
 * <ul>
 *   <li>{@link #rawPosValue} — note brute d'un joueur sur un type de poste.</li>
 *   <li>{@link #posRating} — note effective (0 si &lt; 12, seuil d'éligibilité).</li>
 * </ul>
 *
 * <h3>Profils de rotation</h3>
 * <ul>
 *   <li><b>CLE</b> — joueur clé (≥ 3 apparitions sur 4 matchs).</li>
 *   <li><b>SEC</b> — secondaire (= 2 apparitions).</li>
 *   <li><b>DEV</b> — développement (= 1 apparition).</li>
 *   <li><b>GK</b>  — gardien titulaire.</li>
 * </ul>
 */
public final class LineupService {

    // ─── Compositions ─────────────────────────────────────────────────────────────

    /** Emplacement d'une composition : type de poste + position relative (y : 0 attaque → 1 gardien). */
    public record Slot(String posType, double x, double y) {}

    /** Une composition : 11 emplacements et l'ensemble de ses postes « utiles ». */
    public static final class Formation {
        public final String name;
        public final java.util.List<Slot> slots;
        public final java.util.Set<String> mains;   // postes présents dans la compo

        private Formation(String name, String[] types, double[][] xy) {
            this.name = name;
            var s = new java.util.ArrayList<Slot>();
            var m = new java.util.LinkedHashSet<String>();
            for (int i = 0; i < types.length; i++) {
                s.add(new Slot(types[i], xy[i][0], xy[i][1]));
                m.add(types[i]);
            }
            this.slots = java.util.List.copyOf(s);
            this.mains = java.util.Set.copyOf(m);
        }

        private Formation(String name, java.util.List<Slot> slots) {
            this.name = name;
            this.slots = java.util.List.copyOf(slots);
            var m = new java.util.LinkedHashSet<String>();
            for (Slot s : slots) m.add(s.posType());
            this.mains = java.util.Set.copyOf(m);
        }

        /** Construit une composition à partir d'une liste d'emplacements (édition). */
        public static Formation of(String name, java.util.List<Slot> slots) {
            return new Formation(name, slots);
        }
    }

    /** Compositions disponibles (la 1ère = active par défaut). */
    public static final java.util.List<Formation> FORMATIONS = java.util.List.of(
        new Formation("4-2-2-2", new String[]{"GB","DG","DC","DC","DD","MDC","MDC","AG","AD","BU","BU"},
            new double[][]{{0.50,0.88},{0.10,0.70},{0.37,0.70},{0.63,0.70},{0.90,0.70},{0.37,0.51},{0.63,0.51},{0.13,0.32},{0.87,0.32},{0.35,0.12},{0.65,0.12}}),
        new Formation("4-3-3", new String[]{"GB","DG","DC","DC","DD","MC","MC","MC","AG","BU","AD"},
            new double[][]{{0.50,0.88},{0.10,0.70},{0.37,0.70},{0.63,0.70},{0.90,0.70},{0.30,0.50},{0.50,0.53},{0.70,0.50},{0.16,0.22},{0.50,0.12},{0.84,0.22}}),
        new Formation("4-2-3-1", new String[]{"GB","DG","DC","DC","DD","MDC","MDC","AG","MOC","AD","BU"},
            new double[][]{{0.50,0.88},{0.10,0.70},{0.37,0.70},{0.63,0.70},{0.90,0.70},{0.38,0.55},{0.62,0.55},{0.16,0.33},{0.50,0.33},{0.84,0.33},{0.50,0.13}}),
        new Formation("4-4-2", new String[]{"GB","DG","DC","DC","DD","MG","MC","MC","MD","BU","BU"},
            new double[][]{{0.50,0.88},{0.10,0.70},{0.37,0.70},{0.63,0.70},{0.90,0.70},{0.12,0.48},{0.38,0.50},{0.62,0.50},{0.88,0.48},{0.35,0.14},{0.65,0.14}}),
        new Formation("4-5-1", new String[]{"GB","DLG","DC","DC","DLD","MG","MC","MC","MC","MD","BU"},
            new double[][]{{0.50,0.88},{0.10,0.70},{0.37,0.70},{0.63,0.70},{0.90,0.70},{0.10,0.46},{0.33,0.50},{0.50,0.52},{0.67,0.50},{0.90,0.46},{0.50,0.14}}),
        new Formation("3-5-2", new String[]{"GB","DC","DC","DC","DLG","MC","MDC","MC","DLD","BU","BU"},
            new double[][]{{0.50,0.88},{0.25,0.72},{0.50,0.72},{0.75,0.72},{0.08,0.46},{0.32,0.50},{0.50,0.56},{0.68,0.50},{0.92,0.46},{0.35,0.14},{0.65,0.14}}),
        new Formation("5-3-2", new String[]{"GB","DLG","DC","DC","DC","DLD","MC","MC","MC","BU","BU"},
            new double[][]{{0.50,0.88},{0.08,0.68},{0.30,0.72},{0.50,0.72},{0.70,0.72},{0.92,0.68},{0.30,0.48},{0.50,0.50},{0.70,0.48},{0.35,0.15},{0.65,0.15}})
    );

    /** Compositions effectives (copie modifiable de {@link #FORMATIONS}, avec personnalisations). */
    private final java.util.List<Formation> formations = new java.util.ArrayList<>(FORMATIONS);
    private Formation active = formations.get(0);

    /** Liste des compositions (incluant les versions personnalisées). */
    public java.util.List<Formation> formations() { return formations; }

    /** Composition par nom (ou {@code null}). */
    public Formation formationByName(String name) {
        for (Formation f : formations) if (f.name.equals(name)) return f;
        return null;
    }

    /** Remplace une composition de même nom, ou l'ajoute si elle n'existe pas ; met à jour l'active. */
    public void replaceFormation(Formation f) {
        if (f == null) return;
        for (int i = 0; i < formations.size(); i++)
            if (formations.get(i).name.equals(f.name)) {
                formations.set(i, f);
                if (active != null && active.name.equals(f.name)) active = f;
                return;
            }
        formations.add(f);   // nouvelle composition
    }

    /** Retire une composition (ex. compo personnalisée supprimée). */
    public void removeFormation(String name) {
        formations.removeIf(x -> x.name.equals(name));
        if (!formations.isEmpty() && (active == null || active.name.equals(name)))
            active = formations.get(0);
    }

    /** Composition actuellement sélectionnée. */
    public Formation activeFormation() { return active; }

    /** Change la composition active (n'a d'effet qu'après reconstruction des vues). */
    public void setActiveFormation(Formation f) { if (f != null) active = f; }

    /** {@code true} si le poste fait partie de la composition active (poste « utile »). */
    public boolean isMainPos(String pos) { return active.mains.contains(pos); }

    /**
     * Les 4 matchs d'un cycle : {identifiant, sous-titre affiché}.
     * Ordre d'affichage : H1, H2, E1, E2.
     */
    public static final String[][] LINEUPS = {
        {"H1", "Domicile · Haut de tableau"},
        {"H2", "Domicile · Bas de tableau"},
        {"E1", "Extérieur · Haut de tableau"},
        {"E2", "Extérieur · Bas de tableau"}
    };

    /**
     * Clé du 5e terrain « Coupe » : composition annexe stockée dans {@code ctx.squads}
     * mais exclue du décompte des sélections (profils CLE/SEC/DEV, pool).
     */
    public static final String CUP_KEY = "CUP";

    private final PlayerScorer scorer;

    /** @param scorer instance du scorer pour la détection GB */
    public LineupService(PlayerScorer scorer) {
        this.scorer = scorer;
    }

    /**
     * Recalcule les profils CLE/SEC/DEV/GK à partir du nombre d'apparitions
     * dans les compositions actuelles.
     *
     * @param squads map nom du match → tableau de 11 joueurs
     * @return map joueur → profil ("CLE", "SEC", "DEV" ou "GK")
     */
    public Map<Player, String> recomputeProfiles(Map<String, Player[]> squads) {
        Map<Player, Integer> appearances = new HashMap<>();
        for (Map.Entry<String, Player[]> e : squads.entrySet()) {
            if (CUP_KEY.equals(e.getKey())) continue;   // le terrain Coupe ne compte pas
            Player[] squad = e.getValue();
            if (squad == null) continue;
            for (Player p : squad) {
                if (p != null) appearances.merge(p, 1, Integer::sum);
            }
        }
        Map<Player, String> profiles = new HashMap<>();
        for (Map.Entry<Player, Integer> e : appearances.entrySet()) {
            Player p   = e.getKey();
            int    cnt = e.getValue();
            if (scorer.isGoalkeeper(p))  profiles.put(p, "GK");
            else if (cnt >= 3)           profiles.put(p, "CLE");
            else if (cnt == 2)           profiles.put(p, "SEC");
            else                         profiles.put(p, "DEV");
        }
        return profiles;
    }

    /**
     * Retourne la note brute du joueur pour le type de poste donné, sans seuil.
     * Retourne 0 si la note est absente ou nulle.
     *
     * @param p       joueur évalué
     * @param posType abréviation du poste (ex. "GB", "DC", "BU")
     * @return note entre 0 et 20
     */
    public int rawPosValue(Player p, String posType) {
        Integer v = switch (posType) {
            case "GB"  -> p.goalKeeper;
            case "DG"  -> p.defenderLeft;
            case "DC"  -> p.defenderCenter;
            case "DD"  -> p.defenderRight;
            case "DLG" -> p.wingbackLeft;
            case "DLD" -> p.wingbackRight;
            case "MDC" -> p.defensiveMidfielder;
            case "MG"  -> p.midfielderLeft;
            case "MC"  -> p.midfielderCenter;
            case "MD"  -> p.midfielderRight;
            case "AG"  -> p.attackingMidLeft;
            case "MOC" -> p.attackingMidCenter;
            case "AD"  -> p.attackingMidRight;
            case "BU"  -> p.striker;
            default    -> null;
        };
        return v != null ? v : 0;
    }

    /**
     * Retourne la note effective du joueur sur un poste, 0 si sous le seuil
     * d'éligibilité (12) ou inconnue.
     *
     * @param p       joueur évalué
     * @param posType abréviation du poste
     * @return note ≥ 12 ou 0
     */
    public int posRating(Player p, String posType) {
        int v = rawPosValue(p, posType);
        return v >= 12 ? v : 0;
    }
}

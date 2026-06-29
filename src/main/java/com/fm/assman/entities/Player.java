package com.fm.assman.entities;

/**
 * Représente un joueur tel qu'exporté par FMRTE (Football Manager Real-Time Editor).
 *
 * <p>Tous les champs sont publics et mutables, conformément aux exigences de la
 * sérialisation Jackson. Les valeurs entières suivent l'échelle FMRTE (1-20 pour
 * les attributs, 1-20 pour les notes de poste). Les valeurs monétaires sont en
 * livres sterling par semaine ({@link #wages}) ou en livres ({@link #askingPrice}).</p>
 *
 * <p><b>Identité :</b> le champ {@link #name} sert de clé de persistance (cache JSON).
 * La comparaison d'identité ({@code ==}) est intentionnellement utilisée dans le
 * gestionnaire de compositions pour distinguer deux objets représentant un même
 * joueur importé depuis des équipes différentes.</p>
 */
public class Player {

    // ─── Appartenance ────────────────────────────────────────────────────────────

    /** Équipe du club : "Seniors", "U21", "U19", "Centre de Formation", ou {@code null} (Scouting). */
    public String team;

    // ─── Identité ────────────────────────────────────────────────────────────────

    /** Nom complet du joueur. */
    public String name;

    /**
     * Nom d'affichage : si le nom comporte 3 mots ou plus, ne garde que les 2 derniers
     * (ex. "Taishi Brandon Nozawa" → "Brandon Nozawa"). Sinon, le nom complet.
     */
    public String displayName() {
        if (name == null) return null;
        String[] parts = name.trim().split("\\s+");
        return parts.length >= 3
                ? parts[parts.length - 2] + " " + parts[parts.length - 1]
                : name;
    }

    /** Nom compact « P. Nom » : initiale du prénom + nom de famille (gain de place). */
    public String compactName() {
        if (name == null) return null;
        String[] parts = name.trim().split("\\s+");
        if (parts.length < 2 || parts[0].isEmpty()) return name;
        return parts[0].charAt(0) + ". " + parts[parts.length - 1];
    }

    /** Taille, format brut FMRTE (ex. "180", "1,85 m" ou "185 cm"). */
    public String height;

    /**
     * Taille en centimètres, extraite de {@link #height} (chiffres uniquement),
     * ou {@code null} si absente / non parseable.
     * Ex. "180" → 180, "180 cm" → 180, "1,85 m" → 185.
     */
    public Integer heightCm() {
        if (height == null) return null;
        String digits = height.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return null;
        try { return Integer.parseInt(digits); }
        catch (NumberFormatException e) { return null; }
    }

    /** Âge en années. */
    public Integer age;

    /** Date de naissance, format brut FMRTE (ex. "12/03/2001"). */
    public String born;

    /** Nationalité(s) en français, séparées par une virgule (ex. "France, Maroc"). */
    public String nationalities;

    /** Nom du club actuel. */
    public String club;

    /** Identifiant du club (export FMRTE) — nom de fichier du logo « <clubId>.png ». */
    public String clubId;

    /** Temps de jeu convenu, traduit en français (ex. "Vedette", "Régulier"). */
    public String agreedPlayingTime;

    // ─── Contrat ─────────────────────────────────────────────────────────────────

    /** Salaire hebdomadaire en livres sterling (£). Multiplier par 52 pour l'annuel. */
    public Integer wages;

    /** Prix demandé par le club en livres sterling (£). */
    public Integer askingPrice;

    /** Nombre de mois restants au contrat (export FMRTE « Fin dans … »). */
    public String expireDate;

    // ─── Statuts spéciaux ────────────────────────────────────────────────────────

    /** {@code true} si le joueur est actuellement blessé. */
    public Boolean injured;

    /** {@code true} si le joueur est un régénéré (newgen). */
    public Boolean regen;

    // ─── Attributs cachés ────────────────────────────────────────────────────────

    /** Régularité des performances (1-20). */
    public Integer consistency;

    /** Résistance aux blessures inverse — valeur élevée = sujet aux blessures. */
    public Integer injuryProneness;

    /** Performance dans les grands matchs (1-20). */
    public Integer importantMatches;

    /** Facilité d'adaptation à un nouveau club/pays (1-20). */
    public Integer adaptability;

    /** Propension aux comportements antisportifs (1-20). */
    public Integer dirtiness;

    /** Agressivité (1-20). */
    public Integer aggression;

    /** Polyvalence positionnelle (1-20). */
    public Integer versatility;

    /** Professionnalisme (1-20) — clé pour la croissance. */
    public Integer professionalism;

    /** Pression / résistance au stress (1-20). */
    public Integer pressure;

    /** Ambition (1-20). */
    public Integer ambition;

    // ─── Notes de poste (1-20) ───────────────────────────────────────────────────

    /** Note en tant que gardien de but. */
    public Integer goalKeeper;
    /** Note en défenseur gauche. */
    public Integer defenderLeft;
    /** Note en piston gauche (wingback). */
    public Integer wingbackLeft;
    /** Note en défenseur central. */
    public Integer defenderCenter;
    /** Note en défenseur droit. */
    public Integer defenderRight;
    /** Note en piston droit (wingback). */
    public Integer wingbackRight;
    /** Note en milieu défensif central. */
    public Integer defensiveMidfielder;
    /** Note en milieu gauche. */
    public Integer midfielderLeft;
    /** Note en milieu central. */
    public Integer midfielderCenter;
    /** Note en milieu droit. */
    public Integer midfielderRight;
    /** Note en milieu offensif gauche / ailier gauche. */
    public Integer attackingMidLeft;
    /** Note en milieu offensif central. */
    public Integer attackingMidCenter;
    /** Note en milieu offensif droit / ailier droit. */
    public Integer attackingMidRight;
    /** Note en avant-centre. */
    public Integer striker;

    // ─── Attributs physiques (1-20) ──────────────────────────────────────────────

    public Integer pace;
    public Integer acceleration;
    public Integer stamina;
    public Integer jumping;
    public Integer balance;
    public Integer strength;
    public Integer agility;
    public Integer naturalFitness;

    // ─── Attributs mentaux (1-20) ────────────────────────────────────────────────

    public Integer anticipation;
    public Integer workrate;
    public Integer concentration;
    public Integer determination;
    public Integer decisions;
    public Integer composure;

    // ─── Attributs techniques (1-20) ─────────────────────────────────────────────

    public Integer dribbling;
    public Integer finishing;
    public Integer longshots;
    public Integer heading;
    public Integer crossing;
    public Integer firstTouch;
    public Integer passing;
    public Integer technique;
    public Integer tackling;
    public Integer corners;
    public Integer freekicks;

    // ─── Attributs gardien (1-20) ────────────────────────────────────────────────

    public Integer reflexes;
    public Integer oneOnOnes;
    public Integer aerialAbility;
    public Integer commandOfArea;
    public Integer communication;
    public Integer handling;
    /** Utilisé comme "positionnement" du gardien dans la popup de stats. */
    public Integer marking;

    // ─── Évaluation FM (0-200) ───────────────────────────────────────────────────

    /** Current Ability — niveau actuel (0-200). */
    public Integer ca;

    /** Potential Ability — potentiel (0-200). */
    public Integer pa;

    /** Rating FMRTE — colonne de l'export (format brut, entier ou décimal). */
    public String rating;

    /** Numéro de maillot ({@code -1} ou {@code null} = pas de numéro). */
    public Integer number;

    /** Aisance du pied gauche (1-20). */
    public Integer leftFoot;

    /** Aisance du pied droit (1-20). */
    public Integer rightFoot;
}

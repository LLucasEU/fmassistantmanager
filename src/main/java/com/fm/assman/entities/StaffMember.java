package com.fm.assman.entities;

/**
 * Représente un membre du staff tel qu'exporté par FMRTE.
 *
 * <p>Les 38 colonnes du format FMRTE sont mappées dans l'ordre :
 * 7 champs texte, 16 attributs (en Double pour gérer les demi-points),
 * puis 15 capacités de rôle (0-20).</p>
 *
 * <p>Les capacités de rôle indiquent l'efficacité calculée par FM pour
 * chaque fonction de staff (ex. {@code capManager} = score comme Entraîneur).</p>
 */
public class StaffMember {

    // ─── Source (non importé du TSV) ──────────────────────────────────────────────

    /** "MON CLUB" si importé depuis Mon Staff, sinon {@code null}. */
    public String source;

    // ─── Identité ────────────────────────────────────────────────────────────────

    public String name;
    public String nationality;
    public String diploma;
    public String role;
    public String team;
    /** Identifiant du club (export FMRTE) — nom de fichier du logo « <clubId>.png ». */
    public String clubId;
    public String wages;
    public String contractExpiry;

    // ─── Attributs coaching ───────────────────────────────────────────────────────

    public Double youthManagement;
    public Double judgingCA;
    public Double judgingPA;
    public Double physioAttr;
    public Double sportsScienceAttr;
    public Double attackingTactical;
    public Double attackingTechnical;
    public Double possessionTactical;
    public Double possessionTechnical;
    public Double defensiveTactical;
    public Double defensiveTechnical;
    public Double physicalFitnessQuickness;
    public Double physicalFitnessStrength;
    public Double gkHandling;
    public Double gkShotStopping;
    public Double cpa;

    // ─── Capacités de rôle (0–20) ─────────────────────────────────────────────────

    public Double capChairman;
    public Double capAsstManager;
    public Double capCoach;
    public Double capDataAnalyst;
    public Double capDirectorOfFootball;
    public Double capGKCoach;
    public Double capFitnessCoach;
    public Double capLoanManager;
    public Double capHOYD;
    public Double capManager;
    public Double capPhysio;
    public Double capScout;
    public Double capSetPieceCoach;
    public Double capSportsScientist;
    public Double capTechnicalDirector;

    /** Dernière colonne FMRTE — « Professionnel » (personnalité, 0–20). */
    public Double professional;

    /** Réputation (colonne 39, optionnelle). Null si non exportée depuis FMRTE. */
    public Integer reputation;

    /** Vrai si ce staffeur figure dans la liste « Intéressés » importée séparément. */
    public boolean interested;

    /**
     * Libellé français de la fonction (Job FM) pour l'affichage :
     * Manager → Entraîneur, Coach → Préparateur, GK Coach → Entraîneur des GB,
     * Fitness Coach → Préparateur Physique, Ast. Manager → Entraîneur Adjoint.
     * Les autres rôles sont renvoyés tels quels.
     */
    public String roleDisplay() {
        if (role == null) return null;
        return switch (role.trim().toLowerCase()) {
            case "manager"                             -> "Entraîneur";
            case "coach"                               -> "Préparateur";
            case "gk coach", "goalkeeper coach"        -> "Entraîneur des GB";
            case "fitness coach"                       -> "Préparateur Physique";
            case "ast. manager", "assistant manager"   -> "Entraîneur Adjoint";
            default                                    -> role;
        };
    }
}

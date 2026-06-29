package com.fm.assman.services;

import com.fm.assman.entities.StaffMember;

import java.util.ArrayList;
import java.util.List;

/**
 * Parse le format TSV d'export staff FMRTE (38 colonnes).
 *
 * <p>Format attendu (0-indexed) — les 38 premières colonnes sont fixes ; la fin
 * varie selon l'export (la BDD a une colonne « Technical Director » que Mon Club n'a pas) :</p>
 * <ul>
 *   <li>0-7  : Name, Nation Name, License, Job, Club Name, Club Id, Wages, Expire Date</li>
 *   <li>6-21 : attributs coaching (Working With Youngsters, Judging CA/PA,
 *              Physiotherapy, Sports science, Attacking/Possession/Defending Tac+Tech,
 *              Quickness, Strength, GK Handling, GK Shot Stopping, Set Pieces Overall)</li>
 *   <li>22-35 : capacités (Chairperson … Set Piece Coach, Sports Scientist)</li>
 *   <li>fin   : [Technical Director ?] Professional [Team ?]
 *               — Mon Club : 37 col, BDD : 38 col, +Team si présente</li>
 * </ul>
 *
 * <p>Les valeurs décimales utilisent la virgule française ("2,5") — remplacée avant parse.</p>
 */
public class StaffParser {

    private static final int MIN_COLS = 39;   // +2 colonnes : nom du club + id du club (après Job)

    public List<StaffMember> parse(String rawText) {
        List<StaffMember> result = new ArrayList<>();
        if (rawText == null || rawText.isBlank()) return result;

        for (String line : rawText.split("\\r?\\n")) {
            if (line == null || line.isBlank()) continue;

            List<String> cols = parseTsvLine(line);
            if (!cols.isEmpty() && cols.get(0).isBlank()) cols.remove(0);
            if (cols.size() < MIN_COLS) continue;

            result.add(map(cols));
        }
        return result;
    }

    private StaffMember map(List<String> c) {
        StaffMember s = new StaffMember();
        int i = 0;

        s.name            = text(c.get(i++));   // Name
        s.nationality     = text(c.get(i++));   // Nation Name
        s.diploma         = text(c.get(i++));   // License
        s.role            = text(c.get(i++));   // Job
        s.team            = text(c.get(i++));   // Club Name (nouvelle colonne)
        s.clubId          = text(c.get(i++));   // Club Id (nouvelle colonne) — logo « <clubId>.png »
        s.wages           = text(c.get(i++));   // Wages
        s.contractExpiry  = text(c.get(i++));   // Expire Date

        s.youthManagement           = decimal(c.get(i++));   // Working With Youngsters
        s.judgingCA                 = decimal(c.get(i++));   // Judging CA
        s.judgingPA                 = decimal(c.get(i++));   // Judging PA
        s.physioAttr                = decimal(c.get(i++));   // Physiotherapy
        s.sportsScienceAttr         = decimal(c.get(i++));   // Sports science
        s.attackingTactical         = decimal(c.get(i++));   // Attacking - Tactical
        s.attackingTechnical        = decimal(c.get(i++));   // Attacking - Technical
        s.possessionTactical        = decimal(c.get(i++));   // Possession - Tactical
        s.possessionTechnical       = decimal(c.get(i++));   // Possession - Technical
        s.defensiveTactical         = decimal(c.get(i++));   // Defending - Tactical
        s.defensiveTechnical        = decimal(c.get(i++));   // Defending - Technical
        s.physicalFitnessQuickness  = decimal(c.get(i++));   // Quickness
        s.physicalFitnessStrength   = decimal(c.get(i++));   // Strength
        s.gkHandling                = decimal(c.get(i++));   // GK - Handling & Distribution
        s.gkShotStopping            = decimal(c.get(i++));   // GK - Shot Stopping
        s.cpa                       = decimal(c.get(i++));   // Set Pieces - Overall

        s.capChairman          = decimal(c.get(i++));   // Chairperson
        s.capAsstManager       = decimal(c.get(i++));   // Assistant Manager
        s.capCoach             = decimal(c.get(i++));   // Coach
        s.capDataAnalyst       = decimal(c.get(i++));   // Data Analyst
        s.capDirectorOfFootball= decimal(c.get(i++));   // Director Of Football
        s.capGKCoach           = decimal(c.get(i++));   // Goalkeeping Coach
        s.capFitnessCoach      = decimal(c.get(i++));   // Fitness Coach
        s.capLoanManager       = decimal(c.get(i++));   // Loan Manager
        s.capHOYD              = decimal(c.get(i++));   // Head Of Youth Development
        s.capManager           = decimal(c.get(i++));   // Manager
        s.capPhysio            = decimal(c.get(i++));   // Physio
        s.capScout             = decimal(c.get(i++));   // Scout
        s.capSetPieceCoach     = decimal(c.get(i++));   // Set Piece Coach
        s.capSportsScientist   = decimal(c.get(i++));   // Sports Scientist

        // Fin variable selon l'export : [Technical Director?] Professional [Team?].
        // On distingue par le CONTENU (pas la position) : Team est une colonne texte,
        // Professional / Technical Director sont numériques.
        //   Mon Club : … Professional, Team        (team = texte en dernier)
        //   BDD      : … Technical Director, Professional
        List<String> tail = new ArrayList<>(c.subList(i, c.size()));
        if (s.team == null && !tail.isEmpty() && !isNumeric(tail.get(tail.size() - 1))) {
            s.team = text(tail.remove(tail.size() - 1));     // Team de fin (si pas déjà rempli en tête)
        }
        if (tail.size() >= 2) {                              // Technical Director + Professional
            s.capTechnicalDirector = decimal(tail.get(0));
            s.professional         = decimal(tail.get(1));
        } else if (tail.size() == 1) {                       // Professional seul
            s.professional         = decimal(tail.get(0));
        }

        return s;
    }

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

    private Integer integer(String raw) {
        if (raw == null) return null;
        String cleaned = raw.replace('"', ' ').replace(",", "").trim();
        if (cleaned.isEmpty()) return null;
        try { return Integer.parseInt(cleaned); } catch (NumberFormatException e) { return null; }
    }

    private String text(String raw) {
        if (raw == null) return null;
        String s = raw.replace('"', ' ').trim();
        return s.isEmpty() ? null : s;
    }

    /** {@code true} si la valeur est numérique (sert à distinguer une colonne Team d'une note). */
    private boolean isNumeric(String raw) {
        return decimal(raw) != null;
    }

    private Double decimal(String raw) {
        if (raw == null) return null;
        String cleaned = raw.replace('"', ' ')
                            .replace(" ", "").replace(" ", "")
                            .replace("€", "").replace(" ", "")
                            .replace(",", ".")
                            .trim();
        if (cleaned.isEmpty()) return null;
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

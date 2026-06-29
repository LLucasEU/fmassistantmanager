package com.fm.assman.services;

import com.fm.assman.entities.StaffMember;

import java.util.*;
import java.util.function.Function;

/**
 * Calcule l'affectation optimale des coachs de Mon Club aux 11 domaines d'entraînement.
 *
 * <p>Jobs FM éligibles (les U18 sont toujours exclus) :</p>
 * <ul>
 *   <li>Manager, Ast. Manager, Coach, GK Coach, Fitness Coach : équipe première
 *       <b>ou</b> 2e équipe (réserve, ou U21 s'il n'y a pas de réserve)</li>
 *   <li>Set Piece Coach : équipe première uniquement</li>
 * </ul>
 *
 * <p>Mapping vers les pools : GK Coach → GB, Fitness Coach → PHYSIQUE,
 * le reste → GENERAL (att/pos/déf/CPA).</p>
 *
 * <p>Règle : un staff = un domaine maximum. Algorithme glouton maximin.</p>
 */
public class StaffOptimizer {

    // ─── Types publics ────────────────────────────────────────────────────────────

    public enum SlotType { GENERAL, GB, PHYSIQUE }

    public enum TrainingDomain {
        ATTAQUE_TAC    ("Attaque Tactique",       s -> val(s.attackingTactical),        SlotType.GENERAL),
        ATTAQUE_TECH   ("Attaque Technique",      s -> val(s.attackingTechnical),       SlotType.GENERAL),
        POSSESSION_TAC ("Possession Tactique",    s -> val(s.possessionTactical),       SlotType.GENERAL),
        POSSESSION_TECH("Possession Technique",   s -> val(s.possessionTechnical),      SlotType.GENERAL),
        DEFENSE_TAC    ("Défense Tactique",       s -> val(s.defensiveTactical),        SlotType.GENERAL),
        DEFENSE_TECH   ("Défense Technique",      s -> val(s.defensiveTechnical),       SlotType.GENERAL),
        CPA            ("CPA",                    s -> val(s.cpa),                      SlotType.GENERAL),
        PHYSIQUE_VIT   ("Physique Vitesse",       s -> val(s.physicalFitnessQuickness), SlotType.PHYSIQUE),
        PHYSIQUE_PUIS  ("Physique Puissance",     s -> val(s.physicalFitnessStrength),  SlotType.PHYSIQUE),
        GB_PRISE       ("GB Prise de balle",      s -> val(s.gkHandling),               SlotType.GB),
        GB_ARRETS      ("GB Arrêts sur la ligne", s -> val(s.gkShotStopping),           SlotType.GB);

        public final String label;
        public final Function<StaffMember, Double> attr;
        public final SlotType slotType;

        TrainingDomain(String label, Function<StaffMember, Double> attr, SlotType slotType) {
            this.label    = label;
            this.attr     = attr;
            this.slotType = slotType;
        }
    }

    public enum Status { OK, BELOW_TARGET, HEAD_BELOW_TARGET, UNCOVERED, NO_CANDIDATE }

    public record DomainResult(
            TrainingDomain domain,
            StaffMember    assigned,
            double         score,
            StaffMember    dbCandidate,
            Status         status
    ) {}

    public record OptimizationResult(List<DomainResult> results) {
        public boolean allMet() { return results.stream().allMatch(r -> r.status() == Status.OK); }
    }

    // ─── API publique ─────────────────────────────────────────────────────────────

    /**
     * @param myStaff staff actuel du club (seul pool utilisé pour l'affectation)
     * @param dbStaff base de données pour les recommandations de recrutement
     * @param target  note cible par domaine (0–5)
     */
    public OptimizationResult optimize(
            List<StaffMember> myStaff,
            List<StaffMember> dbStaff,
            double target) {

        String  baseClub   = detectBaseClub(myStaff);
        boolean hasReserve = hasReserveTeam(myStaff);

        List<StaffMember> gbPool      = new ArrayList<>();
        List<StaffMember> physPool    = new ArrayList<>();
        List<StaffMember> generalPool = new ArrayList<>();

        for (StaffMember s : myStaff) {
            if (!isEligible(s, baseClub, hasReserve)) continue;
            switch (poolTypeOf(s)) {
                case GB       -> gbPool.add(s);
                case PHYSIQUE -> physPool.add(s);
                default       -> generalPool.add(s);
            }
        }

        List<DomainResult> results = new ArrayList<>();
        results.addAll(assignPool(SlotType.GENERAL,  generalPool, dbStaff, target));
        results.addAll(assignPool(SlotType.GB,        gbPool,      dbStaff, target));
        results.addAll(assignPool(SlotType.PHYSIQUE,  physPool,    dbStaff, target));

        results.sort(Comparator.comparingInt(r -> r.domain().ordinal()));
        return new OptimizationResult(Collections.unmodifiableList(results));
    }

    /**
     * Catégorie d'équipe d'un membre pour l'affichage : {@code "Senior"}, {@code "Réserve"},
     * {@code "U21"}, {@code "U18"}, le nom d'équipe brut, ou {@code "—"} si inconnu.
     */
    public String teamCategory(StaffMember s, List<StaffMember> myStaff) {
        String baseClub = detectBaseClub(myStaff);
        String team = s.team != null ? s.team.trim() : "";
        if (team.isEmpty()) return "—";
        if (isU18(team))    return "U18";
        boolean isMain = baseClub != null
                ? team.equalsIgnoreCase(baseClub)
                : stripSuffix(team).equalsIgnoreCase(team);
        if (isMain)         return "Senior";
        if (isReserve(team)) return "Réserve";
        if (isU21(team))    return "U21";
        return team;
    }

    /** Sous-ensemble du staff éligible aux affectations d'entraînement (mêmes règles que {@link #optimize}). */
    public List<StaffMember> eligibleStaff(List<StaffMember> myStaff) {
        String  baseClub   = detectBaseClub(myStaff);
        boolean hasReserve = hasReserveTeam(myStaff);
        List<StaffMember> out = new ArrayList<>();
        for (StaffMember s : myStaff)
            if (isEligible(s, baseClub, hasReserve)) out.add(s);
        return out;
    }

    // ─── Détection du pool éligible ───────────────────────────────────────────────

    /** Suffixes d'équipes « jeunes » / annexes (réserve, U18-U23, équipe B). */
    private static final java.util.regex.Pattern TEAM_SUFFIX = java.util.regex.Pattern.compile(
            "\\s+(Reserves?|U\\d{2}|B|II)\\s*$", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** Nom d'équipe sans suffixe annexe (ex. « X U18 » → « X », « X Reserves » → « X »). */
    private static String stripSuffix(String team) {
        return team == null ? "" : TEAM_SUFFIX.matcher(team.trim()).replaceFirst("").trim();
    }

    /**
     * Nom de l'équipe première : l'équipe sans suffixe annexe. À défaut (toutes les
     * équipes ont un suffixe), le radical de la première équipe rencontrée.
     */
    private static String detectBaseClub(List<StaffMember> staff) {
        List<String> teams = staff.stream()
                .map(s -> s.team)
                .filter(t -> t != null && !t.isBlank())
                .map(String::trim)
                .toList();
        return teams.stream()
                .filter(t -> stripSuffix(t).equalsIgnoreCase(t))   // aucun suffixe → équipe 1
                .findFirst()
                .orElseGet(() -> teams.stream().map(StaffOptimizer::stripSuffix)
                        .filter(b -> !b.isBlank()).findFirst().orElse(null));
    }

    /** {@code true} si une équipe réserve (Reserves/B/II) figure dans le staff. */
    private static boolean hasReserveTeam(List<StaffMember> staff) {
        return staff.stream().map(s -> s.team).filter(Objects::nonNull)
                .map(String::trim).anyMatch(StaffOptimizer::isReserve);
    }

    private static boolean isReserve(String team) {
        String t = team.toLowerCase();
        return t.endsWith(" reserves") || t.endsWith(" reserve")
                || t.endsWith(" b") || t.endsWith(" ii");
    }

    private static boolean isU18(String team) { return team.toLowerCase().endsWith(" u18"); }
    private static boolean isU21(String team) { return team.toLowerCase().endsWith(" u21"); }

    /**
     * Un staffeur est éligible si son Job FM est autorisé et son équipe convient :
     * <ul>
     *   <li>les U18 sont toujours exclus ;</li>
     *   <li>Set Piece Coach : équipe première uniquement ;</li>
     *   <li>Manager / Ast. Manager / Coach / GK Coach / Fitness Coach : équipe première
     *       ou 2e équipe (réserve, ou U21 s'il n'y a pas de réserve).</li>
     * </ul>
     */
    private static boolean isEligible(StaffMember s, String baseClub, boolean hasReserve) {
        String team = s.team != null ? s.team.trim() : "";
        String r    = s.role != null ? s.role.trim().toLowerCase() : "";

        boolean roleOk = r.equals("manager")
                || r.equals("ast. manager") || r.equals("assistant manager")
                || r.equals("coach")
                || r.equals("set piece coach") || r.equals("set pieces coach")
                || r.equals("fitness coach")
                || r.equals("gk coach") || r.equals("goalkeeper coach");
        if (!roleOk) return false;

        if (isU18(team)) return false;   // jamais les U18

        boolean isMain = baseClub != null
                ? team.equalsIgnoreCase(baseClub)
                : stripSuffix(team).equalsIgnoreCase(team);

        // Set Piece Coach : équipe première uniquement
        if (r.equals("set piece coach") || r.equals("set pieces coach"))
            return isMain;

        // Autres rôles : équipe première OU 2e équipe (réserve, sinon U21)
        boolean isSecond = hasReserve ? isReserve(team) : isU21(team);
        return isMain || isSecond;
    }

    private static SlotType poolTypeOf(StaffMember s) {
        String r = s.role != null ? s.role.trim().toLowerCase() : "";
        if (r.equals("gk coach") || r.equals("goalkeeper coach")) return SlotType.GB;
        if (r.equals("fitness coach")) return SlotType.PHYSIQUE;
        return SlotType.GENERAL;
    }

    // ─── Algorithme d'affectation ─────────────────────────────────────────────────

    private List<DomainResult> assignPool(
            SlotType slotType,
            List<StaffMember> pool,
            List<StaffMember> dbStaff,
            double target) {

        List<TrainingDomain> domains = Arrays.stream(TrainingDomain.values())
                .filter(d -> d.slotType == slotType)
                .toList();

        Map<TrainingDomain, StaffMember> assignment = greedyAssign(domains, pool);

        List<DomainResult> results = new ArrayList<>();
        for (TrainingDomain domain : domains) {
            StaffMember assigned = assignment.get(domain);
            double score         = assigned != null ? domain.attr.apply(assigned) : 0;
            StaffMember dbRec    = null;
            Status status;

            if (assigned == null) {
                dbRec  = findDbCandidate(domain, dbStaff, target);
                status = dbRec != null ? Status.UNCOVERED : Status.NO_CANDIDATE;
            } else if (score >= target) {
                status = Status.OK;
            } else {
                dbRec  = findDbCandidate(domain, dbStaff, target);
                status = dbRec != null ? Status.BELOW_TARGET : Status.NO_CANDIDATE;
            }

            results.add(new DomainResult(domain, assigned, score, dbRec, status));
        }
        return results;
    }

    /**
     * Affectation gloutonne maximin :
     * à chaque étape, choisit le domaine le plus difficile (best coach le plus faible),
     * lui assigne le meilleur coach disponible.
     */
    private Map<TrainingDomain, StaffMember> greedyAssign(
            List<TrainingDomain> domains, List<StaffMember> pool) {

        Map<TrainingDomain, StaffMember> assignment = new LinkedHashMap<>();
        Set<StaffMember>   available = new LinkedHashSet<>(pool);
        Set<TrainingDomain> remaining = new LinkedHashSet<>(domains);

        while (!remaining.isEmpty() && !available.isEmpty()) {
            TrainingDomain hardest = remaining.stream()
                    .min(Comparator.comparingDouble(d ->
                            available.stream().mapToDouble(c -> d.attr.apply(c)).max().orElse(0)))
                    .orElseThrow();

            StaffMember best = available.stream()
                    .max(Comparator.comparingDouble(c -> hardest.attr.apply(c)))
                    .orElseThrow();

            assignment.put(hardest, best);
            available.remove(best);
            remaining.remove(hardest);
        }

        return assignment;
    }

    // ─── Utilitaires ─────────────────────────────────────────────────────────────

    private StaffMember findDbCandidate(TrainingDomain domain,
                                         List<StaffMember> dbStaff,
                                         double target) {
        return dbStaff.stream()
                .filter(s -> domain.attr.apply(s) >= target)
                .min(Comparator.comparingInt(s ->
                        s.reputation != null ? s.reputation : Integer.MAX_VALUE))
                .orElse(null);
    }

    private static double val(Double d) { return d != null ? d : 0.0; }
}

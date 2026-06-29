package com.fm.assman.view;

import com.fm.assman.entities.StaffMember;
import com.fm.assman.services.CacheService;
import com.fm.assman.services.CountryFlags;
import com.fm.assman.services.StaffOptimizer;
import com.fm.assman.services.StaffOptimizer.*;
import com.fm.assman.ui.Styles;
import com.fm.assman.ui.Theme;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;

import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Vue Entraînement : grille de domaines 3×2, affectation optimale du staff de Mon Club.
 *
 * Chaque carte de domaine affiche :
 *  - le coach assigné (nom, note, équipe)
 *  - un sélecteur de remplaçants parmi les staffeurs « intéressés »
 *  - une recommandation DB si la note est sous la cible
 */
public class TrainingView {

    private static final String CACHE_TARGET  = "training";
    private static final String CACHE_CUSTOM  = "training-custom";

    // ─── Sections ────────────────────────────────────────────────────────────────

    private record Section(int col, int row, String icon, String title,
                           TrainingDomain[] domains) {}

    private static final Section[] SECTIONS = {
        new Section(0, 0, "", "Défense",    new TrainingDomain[]{
            TrainingDomain.DEFENSE_TECH, TrainingDomain.DEFENSE_TAC }),
        new Section(1, 0, "", "Possession", new TrainingDomain[]{
            TrainingDomain.POSSESSION_TECH, TrainingDomain.POSSESSION_TAC }),
        new Section(2, 0, "", "Attaque",    new TrainingDomain[]{
            TrainingDomain.ATTAQUE_TECH, TrainingDomain.ATTAQUE_TAC }),
        new Section(0, 1, "", "Gardien",    new TrainingDomain[]{
            TrainingDomain.GB_ARRETS, TrainingDomain.GB_PRISE }),
        new Section(1, 1, "", "Physique",   new TrainingDomain[]{
            TrainingDomain.PHYSIQUE_PUIS, TrainingDomain.PHYSIQUE_VIT }),
        new Section(2, 1, "", "CPA",        new TrainingDomain[]{
            TrainingDomain.CPA }),
    };

    // ─── Services / données ───────────────────────────────────────────────────────

    private final StaffOptimizer    optimizer;
    private final List<StaffMember> myStaff;
    private final List<StaffMember> dbStaff;
    private final CacheService      cache;

    // ─── État UI ──────────────────────────────────────────────────────────────────

    private Spinner<Double> targetSp;
    private GridPane        domainGrid;
    private ScrollPane      domainScroll;
    private VBox            domainHolder;   // conteneur en mode compact (taille = contenu, pas de scroll étirant)

    // ─── État calcul ──────────────────────────────────────────────────────────────

    /** Dernier résultat de l'optimizer (club-only). */
    private OptimizationResult lastResult = null;

    /** Surcharges manuelles : remplaçant choisi par l'utilisateur pour un domaine. */
    private final Map<TrainingDomain, StaffMember> customAssignments = new LinkedHashMap<>();

    /** Domaines explicitement vidés par l'utilisateur (staff retiré du bloc). */
    private final Set<TrainingDomain> clearedDomains = new LinkedHashSet<>();

    /** Domaine dont le sélecteur de remplaçants est ouvert (null = tous fermés). */
    private TrainingDomain expandedSelector = null;

    /** Mode compact (tuile de la vue Club) — réduit padding, espacement, police. */
    private boolean compact = false;

    // ─── État vue agrandie ──────────────────────────────────────────────────────────

    /** Conteneur de la vue agrandie (null si fermée) — permet le rafraîchissement in-place. */
    private VBox expandedRoot;

    /** Mode « vue agrandie » : active le clic-sur-bloc et le glisser-déposer sur les cartes. */
    private boolean expandedMode = false;

    /** Domaine de filtrage du tableau (null = tous les éligibles ; sinon top 10 du bloc). */
    private TrainingDomain tableDomain = null;

    /** Seuil minimum dans la fonction du bloc filtré (0 = désactivé, sinon 1–20). */
    private int roleMin = 0;

    // ─── Construction ─────────────────────────────────────────────────────────────

    public TrainingView(StaffOptimizer optimizer,
                        List<StaffMember> myStaff,
                        List<StaffMember> dbStaff,
                        CacheService cache) {
        this.optimizer = optimizer;
        this.myStaff   = myStaff;
        this.dbStaff   = dbStaff;
        this.cache     = cache;
    }

    public Node build() {
        compact = false;
        VBox root = new VBox(0);
        root.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");
        root.getChildren().addAll(buildConfigBar(), buildDomainArea());
        return root;
    }

    /**
     * Mode compact pour la tuile de la vue Club : pas de barre de config (bouton /
     * cible) — les postes se colorent automatiquement selon le score du coach assigné.
     */
    public Node buildCompact() {
        compact = true;
        VBox root = new VBox(0);
        root.setStyle("-fx-background-color: transparent;");   // hérite du fond élevé de la tuile
        root.getChildren().add(buildDomainArea());
        VBox.setVgrow(root.getChildren().get(0), Priority.ALWAYS);
        return root;
    }

    /**
     * Vue agrandie (overlay) : les blocs d'entraînement (style badges) suivis d'un
     * tableau récapitulatif de tout le staff de Mon Club (diplôme, fonction,
     * dispositions par fonction, notes par bloc). Reconstruite à chaque ouverture —
     * indépendante de la tuile compacte (n'altère pas ses mises à jour automatiques).
     */
    public Node buildExpanded() {
        tableDomain = null;
        roleMin = 0;
        expandedRoot = new VBox(12);
        expandedRoot.setPadding(new Insets(12));
        expandedRoot.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");

        // Lâcher hors d'un bloc (sur le tableau / la zone) = retirer le staff de son bloc
        expandedRoot.setOnDragOver(e -> {
            String s = e.getDragboard().hasString() ? e.getDragboard().getString() : null;
            if (s != null && s.startsWith("B|")) e.acceptTransferModes(TransferMode.MOVE);
            e.consume();
        });
        expandedRoot.setOnDragDropped(e -> {
            boolean ok = false;
            String payload = e.getDragboard().hasString() ? e.getDragboard().getString() : null;
            if (payload != null && payload.startsWith("B|")) {
                String[] p = payload.split("\\|", 3);
                TrainingDomain src = parseDomain(p.length > 1 ? p[1] : null);
                if (src != null) { clearDomain(src); saveCustomAssignments(); ok = true; }
            }
            e.setDropCompleted(ok);
            e.consume();
            if (ok) { rebuildGrid(); populateExpanded(); }
        });

        populateExpanded();

        ScrollPane scroll = new ScrollPane(expandedRoot);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: " + Theme.BG_WINDOW
                + "; -fx-background-color: " + Theme.BG_WINDOW + ";");
        return scroll;
    }

    /** (Re)remplit la vue agrandie : blocs interactifs (clic = top 5, drop = affectation) + tableau. */
    private void populateExpanded() {
        if (expandedRoot == null) return;
        double target = targetSp != null ? targetSp.getValue() : 5.0;
        Map<TrainingDomain, DomainResult> resultMap = computeResultMap(target);

        boolean prevC = compact, prevE = expandedMode;
        compact = true; expandedMode = true;     // blocs en style badge + interactions
        GridPane blocks = buildGrid(resultMap, target);
        compact = prevC; expandedMode = prevE;

        if (tableDomain != null) {
            expandedRoot.getChildren().setAll(blocks, buildRoleMinControl(), buildStaffTable(resultMap));
        } else {
            expandedRoot.getChildren().setAll(blocks, buildStaffTable(resultMap));
        }
    }

    /** Compteur « Min <fonction> : [−] valeur [+] » — 0 = filtre désactivé. */
    private HBox buildRoleMinControl() {
        Label lbl = new Label("Min " + roleNameFor(tableDomain) + " :");
        lbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 11px;");

        Button minus = stepButton("−");
        minus.setOnAction(e -> { roleMin = Math.max(0, roleMin - 1); populateExpanded(); });

        boolean active = roleMin > 0;
        Label val = new Label(active ? String.valueOf(roleMin) : "—");
        val.setMinWidth(26); val.setAlignment(Pos.CENTER);
        val.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: "
                + (active ? Theme.ACCENT : Theme.TEXT_MUTED) + ";");

        Button plus = stepButton("+");
        plus.setOnAction(e -> { roleMin = Math.min(20, roleMin + 1); populateExpanded(); });

        HBox box = new HBox(6, lbl, minus, val, plus);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(2, 0, 0, 4));
        return box;
    }

    private static Button stepButton(String text) {
        Button b = new Button(text);
        b.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + "; -fx-text-fill: " + Theme.TEXT_PRIMARY
                + "; -fx-font-size: 12px; -fx-font-weight: bold; -fx-cursor: hand; -fx-padding: 1 8 1 8;"
                + "-fx-background-radius: 4; -fx-border-color: " + Theme.BORDER + "; -fx-border-radius: 4;");
        return b;
    }

    /**
     * Active sur une carte de bloc : clic (filtre top 5), source de glisser (staff assigné,
     * pour swap / retrait) et cible de drop (assignation depuis le tableau ou échange).
     */
    private void attachBlockInteractions(VBox card, TrainingDomain domain, StaffMember assigned) {
        boolean selected = (domain == tableDomain);
        String base = card.getStyle() + "-fx-cursor: hand;"
                + (selected ? "-fx-border-color: " + Theme.ACCENT + "; -fx-border-width: 2; -fx-border-radius: 4;" : "");
        card.setStyle(base);

        card.setOnMouseClicked(e -> { tableDomain = selected ? null : domain; populateExpanded(); });

        // Source : on glisse le staff actuellement assigné à ce bloc
        if (assigned != null && assigned.name != null && !assigned.name.isBlank()) {
            card.setOnDragDetected(e -> {
                Dragboard db = card.startDragAndDrop(TransferMode.MOVE);
                ClipboardContent cc = new ClipboardContent();
                cc.putString("B|" + domain.name() + "|" + assigned.name);
                db.setContent(cc);
                Image icon = dragIcon();
                db.setDragView(icon, icon.getWidth() / 2, icon.getHeight() / 2);
                e.consume();
            });
        }

        // Cible : assignation / échange
        card.setOnDragOver(e -> {
            if (e.getGestureSource() != card && e.getDragboard().hasString())
                e.acceptTransferModes(TransferMode.MOVE);
            e.consume();
        });
        card.setOnDragEntered(e -> {
            if (e.getDragboard().hasString())
                card.setStyle(base + "-fx-border-color: " + Theme.GREEN + "; -fx-border-width: 2; -fx-border-radius: 4;");
            e.consume();
        });
        card.setOnDragExited(e -> { card.setStyle(base); e.consume(); });
        card.setOnDragDropped(e -> {
            boolean ok = applyDropOnDomain(domain, e.getDragboard().getString());
            e.setDropCompleted(ok);
            e.consume();
            if (ok) { rebuildGrid(); populateExpanded(); }   // met aussi à jour la tuile compacte
        });
    }

    /** Affecte / échange le staff glissé vers {@code target}. Retourne {@code true} si appliqué. */
    private boolean applyDropOnDomain(TrainingDomain target, String payload) {
        if (payload == null) return false;
        String[] p = payload.split("\\|", 3);
        boolean fromBlock = "B".equals(p[0]);
        String name = fromBlock ? (p.length > 2 ? p[2] : null) : (p.length > 1 ? p[1] : null);
        StaffMember x = findStaffByName(name);
        if (x == null) return false;

        double tgt = targetSp != null ? targetSp.getValue() : 5.0;
        Map<TrainingDomain, DomainResult> result = computeResultMap(tgt);
        StaffMember y = result.containsKey(target) ? result.get(target).assigned() : null;
        if (y != null && x.name.equals(y.name)) return false;   // déjà sur ce bloc

        // Retire x de tout bloc où il figure (évite les doublons)
        for (Map.Entry<TrainingDomain, DomainResult> en : result.entrySet()) {
            if (en.getKey() == target) continue;
            StaffMember a = en.getValue().assigned();
            if (a != null && x.name.equals(a.name)) clearDomain(en.getKey());
        }

        assignToDomain(target, x);

        // Échange : x venait d'un bloc et la cible était occupée → on y renvoie l'ancien
        if (fromBlock && y != null) {
            TrainingDomain src = parseDomain(p.length > 1 ? p[1] : null);
            if (src != null && src != target) assignToDomain(src, y);
        }
        saveCustomAssignments();
        return true;
    }

    private void assignToDomain(TrainingDomain d, StaffMember s) {
        clearedDomains.remove(d);
        customAssignments.put(d, s);
    }

    private void clearDomain(TrainingDomain d) {
        customAssignments.remove(d);
        clearedDomains.add(d);
    }

    private static TrainingDomain parseDomain(String n) {
        if (n == null) return null;
        try { return TrainingDomain.valueOf(n); }
        catch (IllegalArgumentException e) { return null; }
    }

    private StaffMember findStaffByName(String name) {
        if (name == null) return null;
        for (StaffMember s : myStaff) if (name.equals(s.name)) return s;
        return null;
    }

    /** Rend une cellule du tableau « saisissable » pour démarrer un glisser de ce membre. */
    private static void makeDraggable(Node cell, StaffMember s) {
        cell.setOnDragDetected(e -> {
            if (s.name == null || s.name.isBlank()) return;
            Dragboard db = cell.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent cc = new ClipboardContent();
            cc.putString("T|" + s.name);
            db.setContent(cc);
            Image icon = dragIcon();
            db.setDragView(icon, icon.getWidth() / 2, icon.getHeight() / 2);
            e.consume();
        });
    }

    /** Icône de glisser : un calepin d'entraîneur (remplace l'icône fichier par défaut). */
    private static Image DRAG_ICON;
    private static Image dragIcon() {
        if (DRAG_ICON != null) return DRAG_ICON;
        double s = 36;
        Canvas c = new Canvas(s, s);
        GraphicsContext g = c.getGraphicsContext2D();
        g.setFont(Font.font(28));
        g.fillText("📋", 4, 28);
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.TRANSPARENT);
        DRAG_ICON = c.snapshot(sp, null);
        return DRAG_ICON;
    }

    // ─── Barre de configuration ───────────────────────────────────────────────────

    private Node buildConfigBar() {
        HBox bar = new HBox(compact ? 8 : 14);
        bar.setPadding(compact ? new Insets(5, 10, 5, 10) : new Insets(10, 14, 10, 14));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + "; " +
                     "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");

        targetSp = new Spinner<>(0.5, 5.0, 5.0, 0.5);
        targetSp.setPrefWidth(70);
        targetSp.getEditor().setStyle(
                "-fx-background-color: " + Theme.BG_WINDOW
                + "; -fx-text-fill: " + Theme.TEXT_PRIMARY + ";");

        Map<String, String> saved = cache.loadSettings(CACHE_TARGET);
        if (!saved.isEmpty()) {
            try { targetSp.getValueFactory().setValue(
                    Double.parseDouble(saved.getOrDefault("target", "5.0")));
            } catch (NumberFormatException ignored) {}
        }

        Button btn = new Button("Recalculer");
        btn.setStyle("-fx-background-color: " + Theme.ACCENT + "; -fx-text-fill: white; " +
                     "-fx-font-weight: bold; -fx-padding: 6 14 6 14; -fx-cursor: hand;");
        btn.setOnAction(e -> compute());

        Label info = new Label("Pool : Manager/Ast/Coach/GK/Fitness (1 + réserve ou U21) · Set Pieces (1 seul)");
        info.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 10px;");

        if (compact) {
            bar.getChildren().addAll(labeled("Cible", targetSp), vSep(), btn);
        } else {
            bar.getChildren().addAll(labeled("Note cible", targetSp), vSep(), btn, vSep(), info);
        }
        return bar;
    }

    // ─── Zone domaines ────────────────────────────────────────────────────────────

    private Node buildDomainArea() {
        domainGrid = buildGrid(Map.of(), 5.0);
        if (compact) {
            // Mode compact (tuile Club) : conteneur à la taille du contenu — la tuile
            // Entraînement n'occupe que la hauteur de ses blocs (pas d'espace vide en bas).
            domainHolder = new VBox(domainGrid);
            domainHolder.setStyle("-fx-background-color: transparent;");
            return domainHolder;
        }
        domainScroll = new ScrollPane(domainGrid);
        domainScroll.setFitToWidth(true);
        domainScroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        VBox.setVgrow(domainScroll, Priority.ALWAYS);
        return domainScroll;
    }

    /** {@code true} si la zone des domaines est prête (selon le mode compact ou non). */
    private boolean domainAreaReady() {
        return compact ? domainHolder != null : domainScroll != null;
    }

    // ─── API publique ─────────────────────────────────────────────────────────────

    /** Recalcul explicite (bouton) : efface les remplaçants manuels. */
    public void compute() {
        if (!domainAreaReady() || myStaff.isEmpty()) return;
        innerCompute(false);
    }

    /** Recalcul automatique (import/cache) : restaure les remplaçants manuels. */
    public void tryAutoCompute() {
        if (!domainAreaReady() || myStaff.isEmpty()) return;
        innerCompute(true);
    }

    // ─── Calcul interne ───────────────────────────────────────────────────────────

    private void innerCompute(boolean restoreCustom) {
        double target = targetSp != null ? targetSp.getValue() : 5.0;
        saveTarget(target);

        lastResult = optimizer.optimize(myStaff, dbStaff, target);
        customAssignments.clear();
        clearedDomains.clear();
        expandedSelector = null;

        if (restoreCustom) restoreCustomAssignments();
        else clearCustomCache();

        rebuildGrid();
    }

    /** Reconstruit la grille avec l'état courant (lastResult + customAssignments). */
    private void rebuildGrid() {
        if (!domainAreaReady()) return;
        double target = targetSp != null ? targetSp.getValue() : 5.0;
        domainGrid = buildGrid(computeResultMap(target), target);
        if (compact) domainHolder.getChildren().setAll(domainGrid);
        else         domainScroll.setContent(domainGrid);
    }

    /** DomainResult effectifs (custom appliqué) indexés par domaine, sans doublon de staff. */
    private Map<TrainingDomain, DomainResult> computeResultMap(double target) {
        Map<TrainingDomain, DomainResult> resultMap = new HashMap<>();
        if (lastResult == null) return resultMap;
        for (DomainResult dr : lastResult.results())
            resultMap.put(dr.domain(), effectiveDomainResult(dr, target));

        // Un staff ne peut pas occuper 2 blocs : en cas de doublon on garde l'affectation
        // custom (sinon la meilleure note) et on vide les autres.
        Map<String, List<TrainingDomain>> byName = new LinkedHashMap<>();
        for (DomainResult dr : lastResult.results()) {
            StaffMember a = resultMap.get(dr.domain()).assigned();
            if (a != null && a.name != null)
                byName.computeIfAbsent(a.name, k -> new ArrayList<>()).add(dr.domain());
        }
        for (List<TrainingDomain> doms : byName.values()) {
            if (doms.size() < 2) continue;
            TrainingDomain keep = doms.get(0);
            for (TrainingDomain d : doms) {
                boolean ck = customAssignments.containsKey(keep), cd = customAssignments.containsKey(d);
                if (cd && !ck) keep = d;
                else if (cd == ck && resultMap.get(d).score() > resultMap.get(keep).score()) keep = d;
            }
            for (TrainingDomain d : doms)
                if (d != keep) resultMap.put(d, emptyDomainResult(resultMap.get(d)));
        }
        return resultMap;
    }

    /** Variante « non couvert » d'un domaine (staff retiré pour éviter un doublon). */
    private static DomainResult emptyDomainResult(DomainResult dr) {
        return new DomainResult(dr.domain(), null, 0, dr.dbCandidate(),
                dr.dbCandidate() != null ? Status.UNCOVERED : Status.NO_CANDIDATE);
    }

    // ─── Construction de la grille ────────────────────────────────────────────────

    private GridPane buildGrid(Map<TrainingDomain, DomainResult> results, double target) {
        GridPane grid = new GridPane();
        grid.setHgap(compact ? 6 : 12); grid.setVgap(compact ? 6 : 12);
        grid.setPadding(compact ? new Insets(6) : new Insets(14));
        grid.setStyle("-fx-background-color: transparent;");   // hérite du fond du conteneur (tuile élevée en mode compact)
        for (int i = 0; i < 3; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setHgrow(Priority.ALWAYS);
            cc.setPercentWidth(33.33);
            grid.getColumnConstraints().add(cc);
        }
        for (Section s : SECTIONS)
            grid.add(buildSectionCard(s, results, target), s.col(), s.row());
        return grid;
    }

    private Node buildSectionCard(Section section,
                                   Map<TrainingDomain, DomainResult> results,
                                   double target) {
        VBox card = new VBox(compact ? 3 : 8);
        card.setPadding(compact ? new Insets(6) : new Insets(12));
        card.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + "; " +
                      "-fx-background-radius: 6; -fx-border-color: " + Theme.BORDER
                      + "; -fx-border-radius: 6; -fx-border-width: 1;");

        Label header = new Label(section.icon().isBlank()
                ? section.title().toUpperCase()
                : section.icon() + "  " + section.title().toUpperCase());
        header.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY
                + "; -fx-font-size: " + (compact ? "9" : "10") + "px; -fx-font-weight: bold;");
        card.getChildren().add(header);
        Separator sep = new Separator();
        sep.setStyle("-fx-background-color: " + Theme.BORDER + ";");
        card.getChildren().add(sep);

        for (TrainingDomain domain : section.domains())
            card.getChildren().add(buildDomainCard(domain, results.get(domain), target));
        return card;
    }

    private Node buildDomainCard(TrainingDomain domain, DomainResult dr, double target) {
        VBox card = new VBox(compact ? 2 : 5);
        card.setPadding(compact ? new Insets(4, 6, 4, 6) : new Insets(8, 10, 8, 10));

        String bg, border, accent;
        if (compact) {
            // Tuile Club : mise en forme « badge poste » — texte/ronds à la couleur du
            // score du coach, fond de la même couleur en plus sombre (transparent si non pourvu).
            String c = posScoreColor(dr);
            boolean assigned = dr != null && dr.assigned() != null;
            bg     = assigned ? c + "2b" : "transparent";
            border = assigned ? c + "66" : Theme.BORDER;
            accent = assigned ? c : Theme.TEXT_MUTED;
        } else {
            bg = dr == null ? Theme.BG_WINDOW : switch (dr.status()) {
                case OK                -> Theme.GREEN_BG;
                case BELOW_TARGET,
                     HEAD_BELOW_TARGET -> Theme.YELLOW_BG;
                case UNCOVERED,
                     NO_CANDIDATE      -> Theme.RED_BG;
            };
            border = dr == null ? Theme.BORDER : switch (dr.status()) {
                case OK                -> Theme.GREEN  + "44";
                case BELOW_TARGET,
                     HEAD_BELOW_TARGET -> Theme.YELLOW + "44";
                case UNCOVERED,
                     NO_CANDIDATE      -> Theme.RED    + "44";
            };
            accent = Theme.TEXT_WHITE;
        }
        card.setStyle("-fx-background-color: " + bg + "; -fx-background-radius: 4; " +
                      "-fx-border-color: " + border + "; -fx-border-radius: 4; -fx-border-width: 1;");

        // Ligne titre
        double score = dr != null ? dr.score() : 0;
        HBox titleRow = new HBox(8);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        titleRow.getChildren().addAll(scoreDots(score, accent), domainLabel(domain.label, accent));
        card.getChildren().add(titleRow);

        // Ligne coach
        card.getChildren().add(coachLine(dr, accent));

        // Recommandation DB — masquée en mode compact
        if (!compact && dr != null && dr.dbCandidate() != null && dr.status() != Status.OK)
            card.getChildren().add(dbRecommendation(dr));

        // Sélecteur de remplaçants — masqué en mode compact
        List<StaffMember> candidates = getInterestedCandidates(domain);
        if (!compact && !candidates.isEmpty()) {
            boolean expanded = domain == expandedSelector;
            Button toggleBtn = new Button(expanded ? "▲ Fermer" : "▾ " + candidates.size() + " remplaçant(s)");
            toggleBtn.setStyle("-fx-background-color: transparent; " +
                    "-fx-text-fill: " + (expanded ? Theme.TEXT_SECONDARY : Theme.ACCENT) + "; " +
                    "-fx-font-size: 9px; -fx-cursor: hand; -fx-padding: 2 4 2 0;");
            toggleBtn.setOnAction(e -> {
                expandedSelector = expanded ? null : domain;
                rebuildGrid();
            });
            card.getChildren().add(toggleBtn);

            if (expanded)
                card.getChildren().add(buildSelectorPanel(domain, candidates, target));
        }

        // Vue agrandie : clic = top 5, source de glisser, drop = affectation/échange
        if (expandedMode) attachBlockInteractions(card, domain, dr != null ? dr.assigned() : null);

        return card;
    }

    // ─── Sélecteur de remplaçants ─────────────────────────────────────────────────

    private VBox buildSelectorPanel(TrainingDomain domain,
                                     List<StaffMember> candidates,
                                     double target) {
        VBox panel = new VBox(2);
        panel.setPadding(new Insets(4, 0, 2, 0));
        panel.setStyle("-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 1 0 0 0;");

        // Noms déjà utilisés dans TOUS les domaines (pour détection "déjà assigné")
        Map<String, TrainingDomain> usedByDomain = buildUsedByDomainMap(domain);
        StaffMember currentCustom = customAssignments.get(domain);

        for (StaffMember candidate : candidates) {
            final StaffMember c = candidate;
            double score = domain.attr.apply(c);

            boolean isSelected  = currentCustom != null
                    && Objects.equals(currentCustom.name, c.name);
            TrainingDomain usedIn = c.name != null ? usedByDomain.get(c.name) : null;
            boolean usedElsewhere = usedIn != null;

            HBox row = new HBox(6);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(3, 6, 3, 6));

            // Coche si sélectionné
            if (isSelected) {
                Label check = new Label("✓");
                check.setStyle("-fx-text-fill: " + Theme.ACCENT
                        + "; -fx-font-weight: bold; -fx-font-size: 10px;");
                row.getChildren().add(check);
            }

            // Note
            Label scoreLbl = new Label(formatScore(score));
            scoreLbl.setMinWidth(24);
            scoreLbl.setAlignment(Pos.CENTER_RIGHT);
            scoreLbl.setStyle("-fx-font-weight: bold; -fx-font-size: 10px; -fx-text-fill: "
                    + noteColor(score) + ";");

            // Nom (clic = copier dans le presse-papier)
            String nameText = c.name != null ? c.name : "?";
            String nameColor = isSelected ? Theme.ACCENT
                             : usedElsewhere ? Theme.TEXT_MUTED
                             : Theme.TEXT_PRIMARY;
            Label nameLbl = new Label(nameText);
            nameLbl.setStyle("-fx-font-size: 10px; -fx-text-fill: " + nameColor + "; -fx-cursor: hand;");
            nameLbl.setOnMouseEntered(ev ->
                    nameLbl.setStyle("-fx-font-size: 10px; -fx-text-fill: " + Theme.TEXT_WHITE + "; -fx-cursor: hand;"));
            nameLbl.setOnMouseExited(ev ->
                    nameLbl.setStyle("-fx-font-size: 10px; -fx-text-fill: " + nameColor + "; -fx-cursor: hand;"));
            nameLbl.setOnMouseClicked(ev -> {
                if (c.name != null && !c.name.isEmpty()) {
                    ClipboardContent cc = new ClipboardContent();
                    cc.putString(c.name);
                    Clipboard.getSystemClipboard().setContent(cc);
                }
                ev.consume();  // ne pas déclencher la sélection
            });

            // Salaire et fin de contrat
            VBox nameBox = new VBox(1, nameLbl);
            String infoLine = buildInfoLine(c);
            if (infoLine != null) {
                Label infoLbl = new Label(infoLine);
                infoLbl.setStyle("-fx-font-size: 9px; -fx-text-fill: " + Theme.TEXT_MUTED + ";");
                nameBox.getChildren().add(infoLbl);
            }

            row.getChildren().addAll(scoreLbl, nameBox);

            // Équipe (source)
            String teamText = teamBadgeText(c);
            if (teamText != null) {
                Label teamLbl = new Label("· " + teamText);
                teamLbl.setStyle("-fx-font-size: 9px; -fx-text-fill: " + Theme.TEXT_MUTED + ";");
                row.getChildren().add(teamLbl);
            }

            // "déjà assigné à X"
            if (usedElsewhere) {
                Label usedLbl = new Label("· " + shortDomain(usedIn));
                usedLbl.setStyle("-fx-font-size: 9px; -fx-text-fill: " + Theme.TEXT_MUTED
                        + "; -fx-font-style: italic;");
                row.getChildren().add(usedLbl);
            }

            // Style de ligne + hover
            final String normalBg = isSelected
                    ? Theme.ACCENT_DARK + "; -fx-background-radius: 3;"
                    : "transparent;";
            row.setStyle("-fx-background-color: " + normalBg + " -fx-cursor: hand;");
            row.setOnMouseEntered(ev -> row.setStyle(
                    "-fx-background-color: " + Theme.BG_ELEVATED
                    + "; -fx-background-radius: 3; -fx-cursor: hand;"));
            row.setOnMouseExited(ev -> row.setStyle(
                    "-fx-background-color: " + normalBg + " -fx-cursor: hand;"));

            // Clic : sélectionner / désélectionner
            final boolean finalIsSelected = isSelected;
            row.setOnMouseClicked(ev -> {
                if (finalIsSelected) customAssignments.remove(domain);
                else customAssignments.put(domain, c);
                expandedSelector = null;
                saveCustomAssignments();
                rebuildGrid();
            });

            panel.getChildren().add(row);
        }
        return panel;
    }

    // ─── Composants de carte ─────────────────────────────────────────────────────

    private HBox scoreDots(double score, String color) {
        HBox dots = new HBox(3);
        dots.setAlignment(Pos.CENTER_LEFT);

        double s = Math.max(0, Math.min(5, score));
        int full = (int) Math.floor(s + 1e-9);
        double frac = s - full;
        boolean half = frac >= 0.25 && frac < 0.75;   // 3,5 → 3 pleins + 1 demi
        if (frac >= 0.75) full++;                       // 3,8 → 4 pleins

        for (int i = 1; i <= 5; i++) {
            char st = i <= full ? 'F' : (i == full + 1 && half) ? 'H' : 'E';
            dots.getChildren().add(dotNode(st, color));
        }
        return dots;
    }

    private static final double DOT_R = 4.5;   // rayon commun à tous les ronds

    /**
     * Rond de notation dessiné (taille identique), à la couleur du poste : 'F' plein,
     * 'H' demi, 'E' vide (contour atténué).
     */
    private static Node dotNode(char state, String color) {
        double r = DOT_R, d = 2 * r;
        Color full = Color.web(color);
        Pane p = new Pane();
        p.setMinSize(d, d); p.setPrefSize(d, d); p.setMaxSize(d, d);
        if (state == 'F') {
            p.getChildren().add(new Circle(r, r, r, full));
        } else if (state == 'E') {
            Circle ring = new Circle(r, r, r - 0.6);
            ring.setFill(Color.TRANSPARENT);
            ring.setStroke(Color.web(color + "66"));
            ring.setStrokeWidth(1.2);
            p.getChildren().add(ring);
        } else { // 'H' : demi-disque rempli + contour plein du cercle
            Arc half = new Arc(r, r, r, r, 90, 180);
            half.setType(ArcType.ROUND);
            half.setFill(full);
            Circle ring = new Circle(r, r, r - 0.6);
            ring.setFill(Color.TRANSPARENT);
            ring.setStroke(full);
            ring.setStrokeWidth(1.2);
            p.getChildren().addAll(half, ring);
        }
        return p;
    }


    /**
     * Couleur de fond d'un poste selon le score du coach assigné (transparent si non
     * pourvu) : gris &lt; 1,5 · rouge &lt; 2,5 · orange &lt; 3,5 · lime &lt; 4,5 · vert ≥ 4,5.
     */
    private static String posScoreColor(DomainResult dr) {
        if (dr == null || dr.assigned() == null) return "transparent";
        return noteColor(dr.score());
    }

    private Label domainLabel(String text, String color) {
        Label lbl = new Label(text);
        lbl.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + color + ";");
        lbl.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(lbl, Priority.ALWAYS);
        return lbl;
    }

    private Node coachLine(DomainResult dr, String color) {
        if (dr == null || dr.assigned() == null) {
            Label lbl = new Label("— Non couvert");
            lbl.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 10px;");
            return lbl;
        }
        HBox line = new HBox(5);
        line.setAlignment(Pos.CENTER_LEFT);

        StaffMember s = dr.assigned();

        Label nameLbl = new Label(s.name != null ? s.name : "?");
        nameLbl.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 10px; -fx-font-weight: bold;");

        line.getChildren().add(nameLbl);

        // Équipe : catégorie (Senior / Réserve / U21 / U18)
        String team = optimizer.teamCategory(s, myStaff);
        if (team != null && !team.isBlank() && !"—".equals(team)) {
            Label teamLbl = new Label("· " + team);
            teamLbl.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 9px;");
            line.getChildren().add(teamLbl);
        }

        return line;
    }

    private Node dbRecommendation(DomainResult dr) {
        HBox rec = new HBox(6);
        rec.setAlignment(Pos.CENTER_LEFT);
        StaffMember db = dr.dbCandidate();

        Label arrowLbl = new Label(dr.status() == Status.UNCOVERED ? "+" : "↗");
        arrowLbl.setStyle("-fx-text-fill: " + Theme.GREEN
                + "; -fx-font-size: 10px; -fx-font-weight: bold;");

        double s = dr.domain().attr.apply(db);
        Label scoreLbl = new Label(formatScore(s));
        scoreLbl.setStyle("-fx-text-fill: " + Theme.GREEN
                + "; -fx-font-size: 10px; -fx-font-weight: bold;");

        Label nameLbl = new Label(db.name != null ? db.name : "?");
        nameLbl.setStyle("-fx-text-fill: " + Theme.GREEN + "; -fx-font-size: 10px;");

        rec.getChildren().addAll(arrowLbl, scoreLbl, nameLbl);

        if (db.reputation != null) {
            Label repLbl = new Label("rep:" + db.reputation);
            repLbl.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 9px; " +
                    "-fx-background-color: " + Theme.BG_WINDOW
                    + "; -fx-background-radius: 3; -fx-padding: 1 4 1 4;");
            rec.getChildren().add(repLbl);
        }
        return rec;
    }

    // ─── Helpers état ─────────────────────────────────────────────────────────────

    /** Candidats intéressés pour un domaine, triés par score décroissant. */
    private List<StaffMember> getInterestedCandidates(TrainingDomain domain) {
        return Stream.concat(myStaff.stream(), dbStaff.stream())
                .filter(s -> s.interested)
                .filter(s -> isEligibleCandidate(s, domain))
                .sorted(Comparator.comparingDouble(s -> -domain.attr.apply(s)))
                .limit(6)
                .collect(Collectors.toList());
    }

    /**
     * Un candidat est éligible si son rôle FM correspond au type de domaine
     * et s'il a au moins 1 point dans l'attribut de ce domaine.
     *
     * <ul>
     *   <li>GENERAL (att/pos/def/CPA) : Coach, Set Piece Coach</li>
     *   <li>GB                        : GK Coach / Goalkeeper Coach</li>
     *   <li>PHYSIQUE                  : Fitness Coach</li>
     * </ul>
     */
    private static boolean isEligibleCandidate(StaffMember s, TrainingDomain domain) {
        if (domain.attr.apply(s) < 1.0) return false;
        String r = s.role != null ? s.role.trim().toLowerCase() : "";
        return switch (domain.slotType) {
            case GB       -> r.equals("gk coach") || r.equals("goalkeeper coach");
            case PHYSIQUE -> r.equals("fitness coach");
            case GENERAL  -> r.equals("coach")
                          || r.equals("set piece coach")
                          || r.equals("set pieces coach");
        };
    }

    /**
     * Retourne une map nom→domaine des staffeurs actuellement assignés,
     * en excluant le domaine {@code excludeDomain} (pour ne pas se marquer soi-même).
     */
    private Map<String, TrainingDomain> buildUsedByDomainMap(TrainingDomain excludeDomain) {
        Map<String, TrainingDomain> map = new HashMap<>();
        if (lastResult == null) return map;
        double target = targetSp != null ? targetSp.getValue() : 5.0;

        for (DomainResult dr : lastResult.results()) {
            if (dr.domain() == excludeDomain) continue;
            DomainResult eff = effectiveDomainResult(dr, target);
            if (eff.assigned() != null && eff.assigned().name != null)
                map.put(eff.assigned().name, dr.domain());
        }
        return map;
    }

    /** DomainResult effectif : custom si présent, vidé si retiré, sinon résultat optimizer. */
    private DomainResult effectiveDomainResult(DomainResult computed, double target) {
        TrainingDomain d = computed.domain();
        StaffMember custom = customAssignments.get(d);
        if (custom == null) {
            // domaine explicitement vidé par l'utilisateur → aucun staff
            if (clearedDomains.contains(d))
                return new DomainResult(d, null, 0, computed.dbCandidate(),
                        computed.dbCandidate() != null ? Status.UNCOVERED : Status.NO_CANDIDATE);
            return computed;
        }

        double score = d.attr.apply(custom);
        Status status = score >= target ? Status.OK : Status.BELOW_TARGET;
        return new DomainResult(d, custom, score, computed.dbCandidate(), status);
    }

    // ─── Helpers affichage ────────────────────────────────────────────────────────

    /** Ligne d'info compacte : rôle + salaire + fin de contrat (null si rien). */
    private static String buildInfoLine(StaffMember s) {
        List<String> parts = new ArrayList<>();
        if (s.role           != null && !s.role.isBlank())           parts.add(s.roleDisplay());
        if (s.wages          != null && !s.wages.isBlank())          parts.add(s.wages);
        if (s.contractExpiry != null && !s.contractExpiry.isBlank()) {
            Integer mo = PlayerTableView.contractMonths(s.contractExpiry);
            parts.add(mo != null ? (mo < 0 ? "FIN" : mo + " mois") : s.contractExpiry);
        }
        return parts.isEmpty() ? null : String.join("  ·  ", parts);
    }

    private static String teamBadgeText(StaffMember s) {
        String team = s.team;
        if (team == null || team.isBlank()) return null;
        if (team.endsWith(" U21")) return "U21";
        if (team.endsWith(" U19")) return "U19";
        if ("MON CLUB".equals(s.source)) return "1ère";
        // Équipe externe : on tronque si trop long
        return team.length() > 14 ? team.substring(0, 13) + "…" : team;
    }

    private static String shortDomain(TrainingDomain d) {
        String lbl = d.label;
        return lbl.length() > 14 ? lbl.substring(0, 13) + "…" : lbl;
    }

    // ─── Cache ───────────────────────────────────────────────────────────────────

    private void saveTarget(double target) {
        Map<String, String> cfg = new LinkedHashMap<>();
        cfg.put("target", String.valueOf(target));
        cache.saveSettings(CACHE_TARGET, cfg);
    }

    private void saveCustomAssignments() {
        Map<String, String> data = new LinkedHashMap<>();
        customAssignments.forEach((domain, staff) -> {
            if (staff.name != null) data.put(domain.name(), staff.name);
        });
        // domaine vidé : sentinelle chaîne vide
        clearedDomains.forEach(domain -> data.putIfAbsent(domain.name(), ""));
        cache.saveSettings(CACHE_CUSTOM, data);
    }

    private void clearCustomCache() {
        cache.saveSettings(CACHE_CUSTOM, Map.of());
    }

    private void restoreCustomAssignments() {
        Map<String, String> cached = cache.loadSettings(CACHE_CUSTOM);
        if (cached.isEmpty()) return;

        Map<String, StaffMember> byName = Stream.concat(myStaff.stream(), dbStaff.stream())
                .filter(s -> s.name != null)
                .collect(Collectors.toMap(s -> s.name, s -> s, (a, b) -> a));

        boolean any = false;
        for (TrainingDomain domain : TrainingDomain.values()) {
            String name = cached.get(domain.name());
            if (name == null) continue;
            if (name.isEmpty()) {                       // sentinelle « vidé »
                clearedDomains.add(domain); any = true;
            } else {
                StaffMember staff = byName.get(name);
                if (staff != null) { customAssignments.put(domain, staff); any = true; }
            }
        }
        if (any) rebuildGrid();
    }

    // ─── Tableau du staff (vue agrandie) ──────────────────────────────────────────

    // Répartition de la largeur (en %) : identité large, notes resserrées.
    private static final double PCT_NAME = 10, PCT_NAT = 5, PCT_DIPLOMA = 8, PCT_ROLE = 12,
                               PCT_TEAM = 13, PCT_WAGE = 7, PCT_PRO = 4, PCT_POSTES = 13;

    /** Séparateur de ligne (bordure basse), comme la table de la vue Joueurs. */
    private static final String ROW_BORDER =
            "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;";

    /** Un bloc d'entraînement = en-tête groupé (image + titre) + ses sous-colonnes (TAC/TEC…). */
    private record BlockGroup(String title, String image, TrainingDomain[] domains, String[] subLabels) {}

    private static final BlockGroup[] BLOCK_GROUPS = {
        new BlockGroup("Gardien",            "GB.png",         new TrainingDomain[]{TrainingDomain.GB_ARRETS,      TrainingDomain.GB_PRISE},        new String[]{"ASL", "PDB"}),
        new BlockGroup("En défense",         "Défense.png",    new TrainingDomain[]{TrainingDomain.DEFENSE_TAC,    TrainingDomain.DEFENSE_TECH},    new String[]{"TAC", "TEC"}),
        new BlockGroup("Jeu offensif",       "Attaque.png",    new TrainingDomain[]{TrainingDomain.ATTAQUE_TAC,    TrainingDomain.ATTAQUE_TECH},    new String[]{"TAC", "TEC"}),
        new BlockGroup("Possession",         "Possession.png", new TrainingDomain[]{TrainingDomain.POSSESSION_TAC, TrainingDomain.POSSESSION_TECH}, new String[]{"TAC", "TEC"}),
        new BlockGroup("Physique", "Physique.png", new TrainingDomain[]{TrainingDomain.PHYSIQUE_PUIS, TrainingDomain.PHYSIQUE_VIT}, new String[]{"PUI", "VIV"}),
        new BlockGroup("CPA",      "CPA.png",      new TrainingDomain[]{TrainingDomain.CPA},                                       new String[]{"CPA"}),
    };

    /**
     * Lignes du tableau : sans filtre, les éligibles de Mon Staff (triés par fonction) ;
     * avec un bloc sélectionné, les 10 meilleurs à ce poste parmi Mon Staff <b>et</b> la BDD.
     */
    private List<StaffMember> tableRows() {
        if (tableDomain != null) {
            Map<String, StaffMember> uniq = new LinkedHashMap<>();
            for (StaffMember s : myStaff) if (s.name != null) uniq.putIfAbsent(s.name, s);
            for (StaffMember s : dbStaff) if (s.name != null) uniq.putIfAbsent(s.name, s);
            final TrainingDomain dom = tableDomain;
            var stream = uniq.values().stream();
            if (roleMin > 0)   // seuil minimum dans la fonction du bloc
                stream = stream.filter(s -> roleCapFor(dom, s) >= roleMin);
            return stream
                    .sorted(Comparator.comparingDouble((StaffMember s) -> -dom.attr.apply(s)))
                    .limit(10)
                    .collect(Collectors.toList());
        }
        return optimizer.eligibleStaff(myStaff).stream()
                .sorted(Comparator.comparing((StaffMember s) -> roleRank(s.role))
                        .thenComparing(s -> s.name != null ? s.name : ""))
                .collect(Collectors.toList());
    }

    /** Capacité de fonction requise pour un bloc (GB→GK Coach, CPA→Set Piece, physique→Fitness, sinon Coach). */
    private static double roleCapFor(TrainingDomain d, StaffMember s) {
        Double v = switch (d.slotType) {
            case GB       -> s.capGKCoach;
            case PHYSIQUE -> s.capFitnessCoach;
            case GENERAL  -> (d == TrainingDomain.CPA) ? s.capSetPieceCoach : s.capCoach;
        };
        return v != null ? v : 0;
    }

    /** Nom de la fonction requise pour un bloc (pour le libellé de l'option). */
    private static String roleNameFor(TrainingDomain d) {
        return switch (d.slotType) {
            case GB       -> "Entraîneur des GB";
            case PHYSIQUE -> "Préparateur Physique";
            case GENERAL  -> (d == TrainingDomain.CPA) ? "Set Piece Coach" : "Préparateur";
        };
    }

    /** Tableau du staff éligible : identité + équipe + notes par bloc. Lignes glissables. */
    private Node buildStaffTable(Map<TrainingDomain, DomainResult> resultMap) {
        GridPane g = new GridPane();
        g.setMaxWidth(Double.MAX_VALUE);
        g.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");
        g.setPadding(new Insets(0, 4, 0, 4));

        // Groupes de blocs : le groupe contenant le bloc filtré passe en tête
        List<BlockGroup> groups = new ArrayList<>(Arrays.asList(BLOCK_GROUPS));
        if (tableDomain != null) {
            for (int gi = 0; gi < groups.size(); gi++) {
                if (Arrays.asList(groups.get(gi).domains()).contains(tableDomain)) {
                    groups.add(0, groups.remove(gi));
                    break;
                }
            }
        }
        // Liste plate des domaines (et sous-libellés) dans l'ordre d'affichage
        List<TrainingDomain> domOrder = new ArrayList<>();
        List<String>         subOrder = new ArrayList<>();
        for (BlockGroup bg : groups)
            for (int j = 0; j < bg.domains().length; j++) {
                domOrder.add(bg.domains()[j]);
                subOrder.add(bg.subLabels()[j]);
            }

        int idCols = 8;   // Nom · Pays · Diplôme · Fonction · Équipe · Salaire · Pro · Postes
        int blkCount = domOrder.size();

        // Colonnes : remplissent toute la largeur disponible
        double blkPct = (100 - PCT_NAME - PCT_NAT - PCT_DIPLOMA - PCT_ROLE
                - PCT_TEAM - PCT_WAGE - PCT_PRO - PCT_POSTES) / blkCount;
        double[] pct = new double[idCols + blkCount];
        pct[0] = PCT_NAME; pct[1] = PCT_NAT; pct[2] = PCT_DIPLOMA; pct[3] = PCT_ROLE;
        pct[4] = PCT_TEAM; pct[5] = PCT_WAGE; pct[6] = PCT_PRO; pct[7] = PCT_POSTES;
        for (int i = 0; i < blkCount; i++) pct[idCols + i] = blkPct;
        for (double p : pct) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(p); cc.setHgrow(Priority.ALWAYS); cc.setFillWidth(true);
            g.getColumnConstraints().add(cc);
        }

        // Bandeaux de groupe : "" sur l'identité, puis un en-tête par bloc (col-span)
        g.add(groupCell(""), 0, 0, idCols, 1);
        int gcol = idCols;
        for (BlockGroup bg : groups) {
            g.add(groupCell(bg.title().toUpperCase()), gcol, 0, bg.domains().length, 1);
            gcol += bg.domains().length;
        }

        // En-têtes : identité, puis sous-colonnes (TAC/TEC, ASL/PDB, VIV/PUI, CPA)
        int c = 0;
        g.add(headCell("Nom",         Pos.CENTER_LEFT), c++, 1);
        g.add(headCell("Pays",        Pos.CENTER_LEFT), c++, 1);
        g.add(headCell("Diplôme",     Pos.CENTER_LEFT), c++, 1);
        g.add(headCell("Fonction",    Pos.CENTER_LEFT), c++, 1);
        g.add(headCell("Équipe",      Pos.CENTER_LEFT), c++, 1);
        g.add(headCell("Salaire",     Pos.CENTER_LEFT), c++, 1);
        g.add(headCell("Pro",         Pos.CENTER),      c++, 1);
        g.add(headCell("Postes",      Pos.CENTER_LEFT), c++, 1);
        for (int i = 0; i < domOrder.size(); i++)
            g.add(headCell(subOrder.get(i), Pos.CENTER, domOrder.get(i) == tableDomain), c++, 1);

        // Lignes : éligibles de Mon Staff, ou le top 10 du bloc cliqué (Mon Staff + BDD)
        List<StaffMember> staff = tableRows();

        int row = 2;
        for (StaffMember s : staff) {
            String rowBg = "transparent";
            List<Node> cells = new ArrayList<>();
            cells.add(nameCell(s, rowBg));
            cells.add(flagCell(s.nationality, rowBg));
            cells.add(diplomaCell(s.diploma, rowBg));
            cells.add(roleBadgeCell(s, rowBg));
            cells.add(clubLogoCell(s.clubId, s.team, rowBg));   // logo du club (repli sur l'id)
            cells.add(textCell(wageMillions(s.wages), Pos.CENTER_LEFT, Theme.TEXT_SECONDARY, rowBg));
            cells.add(proCell(s.professional, rowBg));
            cells.add(postesCell(s, rowBg));
            for (TrainingDomain d : domOrder) cells.add(scoreCell(d.attr.apply(s), rowBg));

            int cc = 0;
            for (Node cell : cells) { makeDraggable(cell, s); g.add(cell, cc++, row); }
            row++;
        }
        return g;
    }

    /** Rang de tri : coachs pertinents d'abord, reste ensuite. */
    private static int roleRank(String role) {
        String r = role != null ? role.trim().toLowerCase() : "";
        return switch (r) {
            case "manager"                              -> 0;
            case "ast. manager", "assistant manager"    -> 1;
            case "coach"                                -> 2;
            case "set piece coach", "set pieces coach"  -> 3;
            case "gk coach", "goalkeeper coach"         -> 4;
            case "fitness coach"                        -> 5;
            default                                     -> 9;
        };
    }

    private static Label groupCell(String text) {
        Label l = new Label(text);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(Pos.CENTER);
        l.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 10px; -fx-font-weight: bold;"
                + "-fx-padding: 2 0 5 0; -fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");
        return l;
    }

    private static final Map<String, Image> BADGE_CACHE = new HashMap<>();
    private static Image badgeImage(String file) {
        if (file == null) return null;
        return BADGE_CACHE.computeIfAbsent(file, f -> {
            var is = TrainingView.class.getResourceAsStream("/img/badges/" + f);
            if (is == null) return null;
            try (is) { return new Image(is); } catch (Exception e) { return null; }
        });
    }

    private static Label headCell(String text, Pos align) {
        return headCell(text, align, false);
    }

    private static Label headCell(String text, Pos align, boolean highlight) {
        Label l = new Label(text);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(align);
        l.setStyle("-fx-text-fill: " + (highlight ? Theme.ACCENT : Theme.TEXT_SECONDARY)
                + "; -fx-font-size: 11px; -fx-font-weight: bold;"
                + "-fx-padding: 5 6 5 6; -fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");
        return l;
    }

    /** Cellule nom : clic = copie le nom dans le presse-papier (utile pour le top 10). */
    private static Label nameCell(StaffMember s, String bg) {
        Label l = textCell(s.name, Pos.CENTER_LEFT, Theme.TEXT_PRIMARY, bg);
        String name = s.name;
        if (name == null || name.isBlank()) return l;
        String base = l.getStyle() + "-fx-cursor: hand;";
        l.setStyle(base);
        l.setOnMouseEntered(e -> l.setStyle(base + "-fx-text-fill: " + Theme.TEXT_WHITE + ";"));
        l.setOnMouseExited(e  -> l.setStyle(base));
        l.setOnMouseClicked(e -> {
            ClipboardContent cc = new ClipboardContent();
            cc.putString(name);
            Clipboard.getSystemClipboard().setContent(cc);
            e.consume();
        });
        return l;
    }

    /** Cellule Équipe : logo du club (repli sur l'id en texte), même fond de ligne. */
    private static Node clubLogoCell(String clubId, String clubName, String bg) {
        HBox box = new HBox(com.fm.assman.services.ClubLogos.cellNode(clubId, clubName, 20));
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setStyle("-fx-padding: 4 6 4 6; -fx-background-color: " + bg + ";" + ROW_BORDER);
        return box;
    }

    private static Label textCell(String text, Pos align, String color, String bg) {
        Label l = new Label(text != null && !text.isBlank() ? text : "—");
        l.setMaxWidth(Double.MAX_VALUE);
        l.setMaxHeight(Double.MAX_VALUE);
        l.setAlignment(align);
        l.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 12px; -fx-padding: 10 6 10 6;"
                + "-fx-background-color: " + bg + ";" + ROW_BORDER);
        return l;
    }

    /** Cellule « Fonction » : badge coloré selon le métier. */
    private static Node roleBadgeCell(StaffMember s, String bg) {
        HBox box = new HBox();
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setStyle("-fx-padding: 6 6 6 6; -fx-background-color: " + bg + ";" + ROW_BORDER);
        String label = s.roleDisplay();
        if (label != null && !label.isBlank()) {
            String col = roleBadgeColor(s.role);
            Label chip = new Label(label);
            chip.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + col + ";"
                    + "-fx-background-color: " + col + "22; -fx-border-color: " + col + "77;"
                    + "-fx-border-width: 1; -fx-border-radius: 4; -fx-background-radius: 4; -fx-padding: 1 8 1 8;");
            box.getChildren().add(chip);
        }
        return box;
    }

    private static String roleBadgeColor(String role) {
        String r = role != null ? role.trim().toLowerCase() : "";
        return switch (r) {
            case "manager"                             -> Theme.ACCENT;
            case "ast. manager", "assistant manager"   -> Theme.LIME;
            case "coach"                               -> Theme.GREEN;
            case "set piece coach", "set pieces coach" -> Theme.CUP;
            case "gk coach", "goalkeeper coach"        -> Theme.YELLOW;
            case "fitness coach"                       -> Theme.ORANGE;
            default                                    -> Theme.TEXT_MUTED;
        };
    }

    /** Badge « Diplôme » nu (sans fond de ligne), réutilisable hors table d'entraînement. */
    public static Node diplomaBadge(String raw) {
        String v = formatDiploma(raw);
        if (v == null || v.isBlank()) return null;
        Label badge = new Label(v);
        badge.setStyle("-fx-text-fill: " + Theme.TEXT_WHITE + "; -fx-background-color: rgba(255,255,255,0.08);"
                + "-fx-font-size: 10px; -fx-background-radius: 3; -fx-padding: 2 6 2 6;");
        return badge;
    }

    /** Chip « Fonction » nu (coloré selon le métier), réutilisable hors table d'entraînement. */
    public static Node roleBadge(StaffMember s) {
        String label = s.roleDisplay();
        if (label == null || label.isBlank()) return null;
        String col = roleBadgeColor(s.role);
        Label chip = new Label(label);
        chip.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + col + ";"
                + "-fx-background-color: " + col + "22; -fx-border-color: " + col + "77;"
                + "-fx-border-width: 1; -fx-border-radius: 4; -fx-background-radius: 4; -fx-padding: 1 8 1 8;");
        return chip;
    }

    /** Salaire formaté en millions (« 0,17 M€ »), ou {@code null} si illisible. */
    public static String wageText(String raw) { return wageMillions(raw); }

    /** Cellule « Postes » : notes de capacité Prépa / Prépa Physique / Prépa GB / Prépa CPA. */
    private static Node postesCell(StaffMember s, String bg) {
        HBox box = new HBox(3);
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setStyle("-fx-padding: 6 4 6 4; -fx-background-color: " + bg + ";" + ROW_BORDER);
        box.getChildren().addAll(
                funcBox("PRÉ", s.capCoach),          // Préparateur
                funcBox("PHY", s.capFitnessCoach),   // Préparateur Physique
                funcBox("GB",  s.capGKCoach),        // Préparateur GB
                funcBox("CPA", s.capSetPieceCoach)); // Préparateur CPA
        return box;
    }

    /** Mini-box d'une capacité (libellé en haut, note colorée en bas) — style onglet Staff. */
    private static VBox funcBox(String label, Double raw) {
        boolean active = raw != null && raw > 1;
        int val = active ? (int) Math.round(raw) : 0;

        Label lblTop = new Label(label);
        lblTop.setStyle("-fx-font-size: 9px; -fx-text-fill: "
                + (active ? Theme.TEXT_SECONDARY : Theme.TEXT_MUTED) + ";");
        Label lblVal = new Label(active ? String.valueOf(val) : "–");
        lblVal.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: "
                + (active ? Styles.posTextColor(val) : "#444444") + ";");

        VBox box = new VBox(0, lblTop, lblVal);
        box.setAlignment(Pos.CENTER);
        box.setPrefWidth(30);
        if (active) {
            box.setStyle("-fx-background-color: " + Styles.posBgColor(val)
                    + "; -fx-border-color: " + Styles.posBorderColor(val)
                    + "; -fx-border-width: 1; -fx-border-radius: 3; -fx-background-radius: 3; -fx-padding: 1 0 1 0;");
        } else {
            box.setStyle("-fx-background-color: transparent; -fx-padding: 1 0 1 0;");
        }
        return box;
    }

    /** Cellule « Pays » : drapeau(x) de la/les nationalité(s). */
    private static final Map<String, Image> FLAG_CACHE = new HashMap<>();
    private static Node flagCell(String nationality, String bg) {
        HBox box = new HBox(3);
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setStyle("-fx-padding: 6 6 6 6; -fx-background-color: " + bg + ";" + ROW_BORDER);
        for (String path : CountryFlags.toImagePaths(nationality)) {
            Image img = FLAG_CACHE.computeIfAbsent(path, p -> {
                var is = TrainingView.class.getResourceAsStream("/img/nations/" + p);
                if (is == null) return null;
                try (is) { return new Image(is); } catch (Exception e) { return null; }
            });
            if (img == null) continue;
            ImageView iv = new ImageView(img);
            iv.setFitWidth(20); iv.setFitHeight(15);
            iv.setPreserveRatio(true); iv.setSmooth(true);
            box.getChildren().add(iv);
        }
        return box;
    }

    /** Salaire converti en millions (2 décimales), ex. « 0,17 M€ ». Null si illisible. */
    private static String wageMillions(String raw) {
        if (raw == null) return null;
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return null;
        try {
            long v = Long.parseLong(digits);
            return String.format(java.util.Locale.FRANCE, "%.2f M€", v / 1_000_000.0);
        } catch (NumberFormatException e) { return null; }
    }

    /** Cellule « Diplôme » : badge gris, même mise en forme que l'onglet Staff. */
    private static Node diplomaCell(String raw, String bg) {
        HBox box = new HBox();
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setStyle("-fx-padding: 9 6 9 6; -fx-background-color: " + bg + ";" + ROW_BORDER);
        String v = formatDiploma(raw);
        if (v != null && !v.isBlank()) {
            Label badge = new Label(v);
            badge.setStyle("-fx-text-fill: " + Theme.TEXT_WHITE
                    + "; -fx-background-color: rgba(255,255,255,0.08);"
                    + "-fx-font-size: 10px; -fx-background-radius: 3; -fx-padding: 2 6 2 6;");
            box.getChildren().add(badge);
        }
        return box;
    }

    /** Abréviation lisible d'un diplôme (mêmes libellés que l'onglet Staff). */
    private static String formatDiploma(String raw) {
        if (raw == null) return null;
        return switch (raw) {
            case "ContinentalPro"                        -> "Continental Pro";
            case "ContinentalA"                          -> "Continental A";
            case "ContinentalB"                          -> "Continental B";
            case "ContinentalC"                          -> "Continental C";
            case "ContinentalBToContinentalA"            -> "B → A";
            case "ContinentalCToContinentalB"            -> "C → B";
            case "ContinetalAToPro", "ContinentalAToPro" -> "A → Pro";
            case "NationalA"                             -> "Nat. A";
            case "NationalB"                             -> "Nat. B";
            case "NationalC"                             -> "Nat. C";
            case "None"                                  -> null;
            default                                      -> raw;
        };
    }

    /** Cellule « Professionnel » : badge image selon la note (rouge ≤7 · orange 8-12 · lime 13-15 · vert ≥16). */
    private static Node proCell(Double v, String bg) {
        HBox box = new HBox();
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setAlignment(Pos.CENTER);
        box.setStyle("-fx-padding: 4 2 4 2; -fx-background-color: " + bg + ";" + ROW_BORDER);
        if (v != null && v > 0) {
            Image img = badgeImage(proBadgeFile((int) Math.round(v)));
            if (img != null) {
                ImageView iv = new ImageView(img);
                iv.setFitWidth(18); iv.setFitHeight(18);
                iv.setPreserveRatio(true); iv.setSmooth(true);
                box.getChildren().add(iv);
            }
        }
        return box;
    }

    /** Fichier badge professionnalisme : rouge ≤7 · orange 8-12 · lime 13-14 · vert ≥15. */
    private static String proBadgeFile(int v) {
        if (v < 8)  return "professionel07.png";
        if (v < 13) return "professionnel8-13.png";
        if (v < 15) return "professionnel13-15.png";
        return "professionnel1620.png";
    }

    /** Cellule note d'un bloc d'entraînement (0–5) sous forme de badge. */
    private static Node scoreCell(double v, String bg) {
        HBox box = new HBox();
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setAlignment(Pos.CENTER);
        box.setStyle("-fx-padding: 8 2 8 2; -fx-background-color: " + bg + ";" + ROW_BORDER);
        if (v >= 0.5) {
            Label badge = new Label(formatScore(v));
            badge.setMinWidth(28); badge.setAlignment(Pos.CENTER);
            badge.setStyle("-fx-background-color: " + domainBg(v) + "; -fx-text-fill: " + domainFg(v)
                    + "; -fx-border-color: " + domainFg(v) + "; -fx-border-width: 1; -fx-border-radius: 3;"
                    + " -fx-background-radius: 3; -fx-font-size: 11px; -fx-font-weight: bold; -fx-padding: 1 5 1 5;");
            box.getChildren().add(badge);
        }
        return box;
    }

    /** Fond badge bloc (échelle 0–5) — même palette que l'onglet Staff. */
    private static String domainBg(double v) {
        if (v >= 4.5) return Theme.RATING_EXCELLENT_BG;
        if (v >= 3.0) return Theme.RATING_BON_BG;
        if (v >= 2.0) return Theme.RATING_PASSABLE_BG;
        return Theme.RATING_MAUVAIS_BG;
    }

    /** Texte/bordure badge bloc (échelle 0–5) — même palette que l'onglet Staff. */
    private static String domainFg(double v) {
        if (v >= 4.5) return Theme.RATING_EXCELLENT_BORDER;
        if (v >= 3.0) return Theme.RATING_BON_BORDER;
        if (v >= 2.0) return Theme.RATING_PASSABLE_BORDER;
        return Theme.RATING_MAUVAIS_BORDER;
    }

    // ─── Utilitaires UI ──────────────────────────────────────────────────────────

    /** Barème de couleur commun aux blocs et aux notes du tableau d'entraînement. */
    private static String noteColor(double v) {
        if (v < 1.5) return Theme.RED;        // 0 – 1,5
        if (v < 2.5) return Theme.ORANGE;     // 1,5 – 2,5
        if (v < 3.5) return Theme.LIME;       // 2,5 – 3,5 (note à 3)
        if (v < 5.0) return Theme.GREEN;      // 3,5 – 4,5
        return Theme.GREEN_DARK;              // 5
    }

    private static Node labeled(String label, Control field) {
        Label lbl = new Label(label);
        lbl.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 10px;");
        return new VBox(2, lbl, field);
    }

    private static Separator vSep() {
        Separator sep = new Separator(javafx.geometry.Orientation.VERTICAL);
        sep.setStyle("-fx-background-color: " + Theme.BORDER + ";");
        return sep;
    }

    private static String formatScore(double d) {
        if (d == Math.floor(d)) return String.valueOf((int) d);
        return String.format("%.1f", d).replace(",", ".");
    }
}

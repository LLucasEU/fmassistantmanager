package com.fm.assman.view;

import com.fm.assman.entities.StaffMember;
import com.fm.assman.ui.Styles;
import com.fm.assman.ui.Theme;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** Vue Recrutement : table filtrée des staffeurs (Mon Staff + DB). */
public class StaffView {

    // ─── Notes de fonction (0-20, barre style posBarCol) ─────────────────────────

    private record FuncDef(String label, Function<StaffMember, Double> getter) {}

    private static final FuncDef[] FUNCS = {
        new FuncDef("ENT",  s -> s.capManager),
        new FuncDef("ADJ",  s -> s.capAsstManager),
        new FuncDef("PRÉ",  s -> s.capCoach),
        new FuncDef("PHY",  s -> s.capFitnessCoach),
        new FuncDef("GB",   s -> s.capGKCoach),
    };

    // ─── Notes de domaines (0-5, 11 colonnes individuelles) ──────────────────────

    private record DomainDef(String label, String fullName, double width,
                             ToDoubleFunction<StaffMember> getter) {
        @Override public String toString() { return fullName; }
    }

    private static final DomainDef[] DOMAINS = {
        new DomainDef("DEF.TA", "Défense Tactique",       42, s -> val(s.defensiveTactical)),
        new DomainDef("DEF.TE", "Défense Technique",      42, s -> val(s.defensiveTechnical)),
        new DomainDef("POS.TA", "Possession Tactique",    42, s -> val(s.possessionTactical)),
        new DomainDef("POS.TE", "Possession Technique",   42, s -> val(s.possessionTechnical)),
        new DomainDef("ATT.TA", "Attaque Tactique",       42, s -> val(s.attackingTactical)),
        new DomainDef("ATT.TE", "Attaque Technique",      42, s -> val(s.attackingTechnical)),
        new DomainDef("CPA",   "CPA",                    42, s -> val(s.cpa)),
        new DomainDef("PHY.VT",   "Physique Vitesse",       42, s -> val(s.physicalFitnessQuickness)),
        new DomainDef("PHY.PS",   "Physique Puissance",     42, s -> val(s.physicalFitnessStrength)),
        new DomainDef("GB.PDB",  "GB Prise de balle",      42, s -> val(s.gkHandling)),
        new DomainDef("GB.ASL",  "GB Arrêts",              42, s -> val(s.gkShotStopping)),
    };

    // "Tous les domaines" = max score parmi tous les domaines
    private static final DomainDef TOUS_DOMAINES =
            new DomainDef("—", "Tous les domaines", 0, StaffView::maxDomainScore);

    private static double maxDomainScore(StaffMember s) {
        double max = 0;
        for (DomainDef d : DOMAINS) max = Math.max(max, d.getter().applyAsDouble(s));
        return max;
    }

    private static double val(Double d) { return d != null ? d : 0.0; }

    // ─── État (recréé à chaque build()) ──────────────────────────────────────────

    private FilteredList<StaffMember> filtered;
    private SortedList<StaffMember>   sorted;
    private TableView<StaffMember>    table;

    // Contrôles de filtres (utilisés par updatePredicate())
    private ToggleGroup   srcGroup;
    private ToggleButton  myBtn, dbBtn;
    private ComboBox<DomainDef> domainCombo;
    private Slider        valueSlider;
    private ToggleButton  interestedOnlyBtn;
    private ToggleGroup   roleGroup;
    private ToggleButton  rAllBtn;
    private Map<Toggle, ToDoubleFunction<StaffMember>> roleCapMap;

    // ─── API publique ──────────────────────────────────────────────────────────────

    public Node build(List<StaffMember> myStaff, List<StaffMember> dbStaff) {
        ObservableList<StaffMember> all = FXCollections.observableArrayList();
        all.addAll(myStaff);
        all.addAll(dbStaff);

        filtered = new FilteredList<>(all, s -> true);
        sorted   = new SortedList<>(filtered);
        table    = buildTable(sorted);
        sorted.comparatorProperty().bind(table.comparatorProperty());

        Node filterBar = buildFilterBar();

        VBox layout = new VBox(0, filterBar, table);
        VBox.setVgrow(table, Priority.ALWAYS);
        layout.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");
        return layout;
    }

    // ─── Barre de filtres (2 lignes) ──────────────────────────────────────────────

    private Node buildFilterBar() {
        // ── Ligne 1 : source + tri par rôle ──
        srcGroup        = new ToggleGroup();
        ToggleButton allBtn = filterToggle("Tous",            srcGroup, true);
        myBtn           = filterToggle("Mon Staff",       srcGroup, false);
        dbBtn           = filterToggle("Base de données", srcGroup, false);

        srcGroup.selectedToggleProperty().addListener((obs, o, n) -> {
            if (n == null) { allBtn.setSelected(true); return; }
            updatePredicate();
        });

        roleGroup = new ToggleGroup();
        rAllBtn                     = filterToggle("Tous",                    roleGroup, true);
        ToggleButton rMgrBtn        = filterToggle("Entraîneur Principal",    roleGroup, false);
        ToggleButton rAstBtn        = filterToggle("Adjoint",                 roleGroup, false);
        ToggleButton rCoaBtn        = filterToggle("Préparateur",             roleGroup, false);
        ToggleButton rFitBtn        = filterToggle("Préparateur Physique",    roleGroup, false);
        ToggleButton rGkBtn         = filterToggle("Entraîneur des Gardiens", roleGroup, false);
        ToggleButton rCpaBtn        = filterToggle("Préparateur CPA",         roleGroup, false);

        roleCapMap = new HashMap<>();
        roleCapMap.put(rMgrBtn, s -> s.capManager         != null ? s.capManager         : 0);
        roleCapMap.put(rAstBtn, s -> s.capAsstManager     != null ? s.capAsstManager     : 0);
        roleCapMap.put(rCoaBtn, s -> s.capCoach           != null ? s.capCoach           : 0);
        roleCapMap.put(rFitBtn, s -> s.capFitnessCoach    != null ? s.capFitnessCoach    : 0);
        roleCapMap.put(rGkBtn,  s -> s.capGKCoach         != null ? s.capGKCoach         : 0);
        roleCapMap.put(rCpaBtn, s -> s.capSportsScientist != null ? s.capSportsScientist : 0);

        roleGroup.selectedToggleProperty().addListener((obs, o, n) -> {
            if (n == null) { rAllBtn.setSelected(true); return; }
            sorted.comparatorProperty().unbind();
            if (n == rAllBtn) {
                sorted.setComparator(null);
                sorted.comparatorProperty().bind(table.comparatorProperty());
            } else {
                ToDoubleFunction<StaffMember> key = roleCapMap.get(n);
                if (key != null) {
                    final ToDoubleFunction<StaffMember> fk = key;
                    sorted.setComparator((a, b) -> Double.compare(fk.applyAsDouble(b), fk.applyAsDouble(a)));
                }
            }
            updatePredicate();
        });

        // Filtre Intéressés (indépendant du groupe source)
        interestedOnlyBtn = filterToggle("Intéressés", null, false);
        interestedOnlyBtn.selectedProperty().addListener((obs, o, n) -> updatePredicate());

        HBox row1 = new HBox(12,
                sectionLabel("Source :"),
                new HBox(4, allBtn, myBtn, dbBtn),
                interestedOnlyBtn,
                vSep(),
                sectionLabel("Filtre rôle (≥12) :"),
                new HBox(4, rAllBtn, rMgrBtn, rAstBtn, rCoaBtn, rFitBtn, rGkBtn, rCpaBtn));
        row1.setAlignment(Pos.CENTER_LEFT);

        // ── Ligne 2 : filtre domaine + slider valeur ──
        domainCombo = new ComboBox<>();
        domainCombo.getItems().add(TOUS_DOMAINES);
        domainCombo.getItems().addAll(Arrays.asList(DOMAINS));
        domainCombo.setValue(TOUS_DOMAINES);
        domainCombo.setPrefWidth(185);
        domainCombo.setStyle("-fx-background-color: " + Theme.BG_WINDOW +
                "; -fx-text-fill: " + Theme.TEXT_PRIMARY + ";");

        valueSlider = new Slider(0, 5, 0);
        valueSlider.setMajorTickUnit(1);
        valueSlider.setMinorTickCount(1);   // ticks à 0, 0.5, 1.0, …
        valueSlider.setSnapToTicks(true);
        valueSlider.setShowTickLabels(true);
        valueSlider.setShowTickMarks(true);
        valueSlider.setPrefWidth(200);

        Label valLbl = new Label("—");
        valLbl.setMinWidth(38);
        valLbl.setStyle("-fx-text-fill: " + Theme.ACCENT + "; -fx-font-weight: bold; -fx-font-size: 11px;");

        valueSlider.valueProperty().addListener((obs, o, n) -> {
            double v = Math.round(n.doubleValue() * 2) / 2.0;
            valLbl.setText(v <= 0 ? "—" : "≥ " + (v == Math.floor(v) ? (int) v : v));
            updatePredicate();
        });
        domainCombo.valueProperty().addListener((obs, o, n) -> updatePredicate());

        HBox row2 = new HBox(10,
                sectionLabel("Filtre domaine :"),
                domainCombo,
                valueSlider,
                valLbl);
        row2.setAlignment(Pos.CENTER_LEFT);

        // ── Assemblage ──
        VBox bar = new VBox(0, row1, row2);
        bar.setPadding(new Insets(8, 12, 8, 12));
        bar.setSpacing(8);
        bar.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + "; " +
                     "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");
        return bar;
    }

    private void updatePredicate() {
        Toggle srcN      = srcGroup.getSelectedToggle();
        DomainDef dom    = domainCombo.getValue();
        double minVal    = Math.round(valueSlider.getValue() * 2) / 2.0;
        boolean intOnly  = interestedOnlyBtn != null && interestedOnlyBtn.isSelected();
        Toggle roleN     = roleGroup != null ? roleGroup.getSelectedToggle() : null;
        ToDoubleFunction<StaffMember> roleCap =
                (roleN != null && roleCapMap != null) ? roleCapMap.get(roleN) : null;

        filtered.setPredicate(s -> {
            if (srcN == myBtn && !"MON CLUB".equals(s.source)) return false;
            if (srcN == dbBtn &&  "MON CLUB".equals(s.source)) return false;
            if (intOnly && !s.interested) return false;
            if (roleCap != null && roleCap.applyAsDouble(s) < 12) return false;
            if (minVal > 0 && dom != null && dom.getter().applyAsDouble(s) < minVal) return false;
            return true;
        });
    }

    // ─── TableView ────────────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private TableView<StaffMember> buildTable(SortedList<StaffMember> data) {
        TableView<StaffMember> tv = new TableView<>(data);
        tv.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        tv.setStyle("-fx-background-color: " + Theme.BG_WINDOW + "; -fx-border-color: transparent;");
        String headerCss =
            ".table-cell { -fx-border-color: transparent; -fx-border-width: 0; }" +
            ".table-row-cell { -fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0; }" +
            ".column-header, .column-header-background, .filler { -fx-background-color: " + Theme.BG_ELEVATED + "; -fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0; }" +
            ".column-header .label { -fx-font-weight: bold; -fx-font-size: 10px; -fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-alignment: center; }" +
            ".table-row-cell:selected { -fx-background-color: " + Theme.ACCENT + "18; }" +
            ".table-row-cell:selected .table-cell { -fx-background-color: transparent; }" +
            ".table-row-cell:hover { -fx-background-color: rgba(255,255,255,0.03); }" +
            ".scroll-bar:vertical .thumb { -fx-background-color: rgba(255,255,255,0.12); -fx-background-radius: 4; }" +
            ".scroll-bar:vertical .track { -fx-background-color: transparent; }";
        tv.getStylesheets().add("data:text/css;base64," +
            java.util.Base64.getEncoder().encodeToString(headerCss.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        tv.setPlaceholder(new Label("Aucun staffeur — importe Mon Staff et/ou une Base de données"));

        tv.getColumns().addAll(
                sourceCol(),
                nomCol(200),
                clubLogoCol(),   // logo du club (repli sur l'id)
                repCol(),
                strCol("Salaire",     90, s -> s.wages),
                contractCol(),
                funcBarCol()
        );
        for (DomainDef d : DOMAINS) tv.getColumns().add(domainCol(d));
        tv.getColumns().add(diplomaCol());

        addCopySupport(tv, s -> s.name);

        java.util.Map<String, String> domainNames = new java.util.HashMap<>();
        for (DomainDef d : DOMAINS) domainNames.put(d.label(), d.fullName());
        PlayerTableView.installHeaderTooltips(tv, domainNames);
        return tv;
    }

    // ─── Colonne barre de fonctions (0-20, style posBarCol) ───────────────────────

    private TableColumn<StaffMember, StaffMember> funcBarCol() {
        TableColumn<StaffMember, StaffMember> col = new TableColumn<>("Fonctions");
        col.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(StaffMember s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) { setGraphic(null); setPadding(Insets.EMPTY); return; }
                setGraphic(buildFuncBar(s));
                setPadding(Insets.EMPTY);
            }
        });
        col.setPrefWidth(FUNCS.length * 35 + 8);
        col.setMinWidth(220);
        col.setSortable(false);
        return col;
    }

    private static HBox buildFuncBar(StaffMember s) {
        HBox hbox = new HBox(2);
        hbox.setAlignment(Pos.CENTER_LEFT);
        hbox.setPadding(new Insets(2, 4, 2, 4));
        for (FuncDef f : FUNCS) hbox.getChildren().add(funcBox(f.label(), f.getter().apply(s)));
        return hbox;
    }

    private static VBox funcBox(String label, Double raw) {
        boolean active = raw != null && raw > 1;
        int val = active ? (int) Math.round(raw) : 0;

        Label lblTop = new Label(label);
        lblTop.setStyle("-fx-font-size: 10px; -fx-text-fill: "
                + (active ? Theme.TEXT_SECONDARY : Theme.TEXT_MUTED) + ";");
        Label lblVal = new Label(active ? String.valueOf(val) : "–");
        lblVal.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: "
                + (active ? Styles.posTextColor(val) : "#444444") + ";");

        VBox box = new VBox(0, lblTop, lblVal);
        box.setAlignment(Pos.CENTER);
        box.setPrefWidth(33);
        if (active) {
            box.setStyle("-fx-background-color: " + Styles.posBgColor(val)
                    + "; -fx-border-color: " + Styles.posBorderColor(val)
                    + "; -fx-border-width: 1; -fx-border-radius: 3; -fx-background-radius: 3;"
                    + "; -fx-padding: 1 0 1 0;");
        } else {
            box.setStyle("-fx-background-color: transparent; -fx-padding: 1 0 1 0;");
        }
        return box;
    }

    // ─── Colonnes de domaines (0-5, badges colorés style attributs joueurs) ─────────

    private TableColumn<StaffMember, Double> domainCol(DomainDef d) {
        TableColumn<StaffMember, Double> col = new TableColumn<>(d.label());
        col.setCellValueFactory(c -> new SimpleObjectProperty<>(d.getter().applyAsDouble(c.getValue())));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(null);
                if (empty || v == null || v < 0.5) { setGraphic(null); return; }
                Label badge = new Label(formatScore(v));
                badge.setMinWidth(28); badge.setAlignment(Pos.CENTER);
                badge.setStyle(
                    "-fx-background-color: " + domainBg(v)
                    + "; -fx-text-fill: "     + domainFg(v)
                    + "; -fx-border-color: "  + domainFg(v)
                    + "; -fx-border-width: 1; -fx-border-radius: 3; -fx-background-radius: 3;"
                    + "; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 1 4 1 4;");
                setGraphic(badge);
                setAlignment(Pos.CENTER);
            }
        });
        col.setPrefWidth(d.width() + 4);
        col.setSortType(TableColumn.SortType.DESCENDING);
        return col;
    }

    /** Fond badge domaine : couleur du barème, atténuée. */
    private static String domainBg(double v) {
        return domainFg(v) + "2b";
    }

    /**
     * Texte/bordure badge domaine selon le même barème que les blocs d'entraînement (0-5) :
     * &lt;1,5 rouge · &lt;2,5 orange · &lt;3,5 lime · &lt;5 vert · 5 vert foncé.
     */
    private static String domainFg(double v) {
        if (v < 1.5) return Theme.RED;
        if (v < 2.5) return Theme.ORANGE;
        if (v < 3.5) return Theme.LIME;
        if (v < 5.0) return Theme.GREEN;
        return Theme.GREEN_DARK;
    }

    // ─── Colonne Nom avec badge ★ si intéressé ────────────────────────────────────

    private TableColumn<StaffMember, StaffMember> nomCol(double w) {
        TableColumn<StaffMember, StaffMember> col = new TableColumn<>("Nom");
        col.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        col.setCellFactory(c -> new TableCell<>() {
            private final Label nameLbl  = new Label();
            private final Label starLbl  = new Label("★");
            private final HBox  box      = new HBox(5, nameLbl, starLbl);
            {
                box.setAlignment(Pos.CENTER_LEFT);
                nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
                starLbl.setStyle("-fx-text-fill: " + Theme.ACCENT + "; -fx-font-size: 10px;");
            }
            @Override protected void updateItem(StaffMember s, boolean empty) {
                super.updateItem(s, empty);
                setText(null);
                if (empty || s == null) { setGraphic(null); return; }
                String name = s.name != null ? s.name : "";
                nameLbl.setText(name);
                nameLbl.setOnMouseEntered(e ->
                        nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_WHITE + "; -fx-cursor: hand;"));
                nameLbl.setOnMouseExited(e ->
                        nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";"));
                nameLbl.setOnMouseClicked(e -> {
                    if (!name.isEmpty()) {
                        ClipboardContent cc = new ClipboardContent();
                        cc.putString(name);
                        Clipboard.getSystemClipboard().setContent(cc);
                    }
                    e.consume();
                });
                starLbl.setVisible(s.interested);
                starLbl.setManaged(s.interested);
                setGraphic(box);
            }
        });
        col.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue()));
        // Comparator sur le nom pour que le tri par en-tête de colonne fonctionne
        col.setComparator((a, b) -> {
            String na = a.name != null ? a.name : "";
            String nb = b.name != null ? b.name : "";
            return na.compareToIgnoreCase(nb);
        });
        col.setPrefWidth(w);
        return col;
    }

    // ─── Autres colonnes ──────────────────────────────────────────────────────────

    private TableColumn<StaffMember, String> sourceCol() {
        TableColumn<StaffMember, String> col = new TableColumn<>("Source");
        col.setCellValueFactory(c -> new SimpleStringProperty(
                "MON CLUB".equals(c.getValue().source) ? "MON CLUB" : "DB"));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                if (empty || item == null) { setGraphic(null); return; }
                boolean isMine = "MON CLUB".equals(item);
                Label badge = new Label(isMine ? "MON CLUB" : "DB");
                badge.setStyle("-fx-background-color: " + (isMine ? Theme.ACCENT_DARK : Theme.BG_ELEVATED) + "; " +
                        "-fx-text-fill: " + (isMine ? Theme.ACCENT : Theme.TEXT_SECONDARY) + "; " +
                        "-fx-font-size: 9px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 3; -fx-padding: 2 6 2 6;");
                setGraphic(badge);
                setAlignment(Pos.CENTER);
            }
        });
        col.setPrefWidth(85);
        col.setSortType(TableColumn.SortType.DESCENDING);
        return col;
    }

    /** Colonne Équipe : logo du club (depuis le dossier importé), repli sur l'id en texte. */
    private TableColumn<StaffMember, StaffMember> clubLogoCol() {
        TableColumn<StaffMember, StaffMember> col = new TableColumn<>("Équipe");
        col.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue()));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(StaffMember s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) { setGraphic(null); setText(null); setTooltip(null); return; }
                setText(null);
                setGraphic(com.fm.assman.services.ClubLogos.cellNode(s.clubId, s.team, 22));
                setTooltip(s.team != null && !s.team.isBlank()
                        ? new javafx.scene.control.Tooltip(s.team) : null);
                setAlignment(Pos.CENTER_LEFT);
            }
        });
        col.setPrefWidth(100);
        return col;
    }

    /** Colonne fin de contrat : mois restants, rouge gras si ≤ 6. */
    private TableColumn<StaffMember, String> contractCol() {
        TableColumn<StaffMember, String> col = new TableColumn<>("Fin ctrat");
        col.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().contractExpiry != null ? c.getValue().contractExpiry : ""));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText(null); setStyle(""); return; }
                Integer mo = PlayerTableView.contractMonths(v);
                boolean over = mo != null && mo < 0;   // contrat terminé
                boolean low  = mo != null && mo <= 6;
                setText(over ? "FIN" : (mo != null ? mo + " mois" : v));
                setStyle("-fx-text-fill:" + (low ? Theme.RED : Theme.TEXT_PRIMARY) + ";"
                        + (low ? "-fx-font-weight:bold;" : ""));
            }
        });
        col.setPrefWidth(95);
        return col;
    }

    private TableColumn<StaffMember, String> strCol(String title, double w,
                                                     Function<StaffMember, String> fn) {
        TableColumn<StaffMember, String> col = new TableColumn<>(title);
        col.setCellValueFactory(c -> new SimpleStringProperty(fn.apply(c.getValue())));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : v);
                setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
            }
        });
        col.setPrefWidth(w);
        return col;
    }

    private TableColumn<StaffMember, Integer> repCol() {
        TableColumn<StaffMember, Integer> col = new TableColumn<>("Rép.");
        col.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().reputation));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Integer v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(String.valueOf(v));
                setAlignment(Pos.CENTER);
                setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 11px;");
            }
        });
        col.setPrefWidth(65);
        col.setSortType(TableColumn.SortType.ASCENDING);
        return col;
    }

    private TableColumn<StaffMember, String> diplomaCol() {
        TableColumn<StaffMember, String> col = new TableColumn<>("Diplôme");
        col.setCellValueFactory(c -> new SimpleStringProperty(formatDiploma(c.getValue().diploma)));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                setText(null);
                if (empty || v == null || v.isBlank()) { setGraphic(null); return; }
                Label badge = new Label(v);
                badge.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; " +
                        "-fx-background-color: " + Theme.BG_ELEVATED + "; " +
                        "-fx-font-size: 9px; -fx-background-radius: 3; -fx-padding: 2 5 2 5;");
                setGraphic(badge);
                setAlignment(Pos.CENTER);
            }
        });
        col.setPrefWidth(90);
        return col;
    }

    // ─── Copier / coller ──────────────────────────────────────────────────────────

    private static <T> void addCopySupport(TableView<T> tv,
                                            java.util.function.Function<T, String> nameGetter) {
        MenuItem item = new MenuItem("Copier le nom");
        item.setOnAction(e -> copyToClipboard(tv.getSelectionModel().getSelectedItem(), nameGetter));
        tv.setContextMenu(new ContextMenu(item));

        tv.setOnKeyPressed(e -> {
            if (new KeyCodeCombination(KeyCode.C, KeyCombination.SHORTCUT_DOWN).match(e)) {
                copyToClipboard(tv.getSelectionModel().getSelectedItem(), nameGetter);
                e.consume();
            }
        });
    }

    private static <T> void copyToClipboard(T item, java.util.function.Function<T, String> getter) {
        if (item == null) return;
        String name = getter.apply(item);
        if (name != null && !name.isBlank()) {
            ClipboardContent cc = new ClipboardContent();
            cc.putString(name);
            Clipboard.getSystemClipboard().setContent(cc);
        }
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────────

    private static Separator vSep() {
        Separator sep = new Separator(javafx.geometry.Orientation.VERTICAL);
        sep.setStyle("-fx-background-color: " + Theme.BORDER + ";");
        return sep;
    }

    private static ToggleButton filterToggle(String text, ToggleGroup grp, boolean selected) {
        ToggleButton btn = new ToggleButton(text);
        if (grp != null) btn.setToggleGroup(grp);
        btn.setSelected(selected);
        String base = "-fx-cursor: hand; -fx-font-size: 11px; -fx-padding: 3 10 3 10; " +
                      "-fx-background-radius: 3; -fx-border-radius: 3; -fx-border-width: 1;";
        btn.selectedProperty().addListener((obs, o, n) -> btn.setStyle(base +
                (n ? "-fx-background-color: " + Theme.ACCENT + "; -fx-text-fill: white; -fx-font-weight: bold; -fx-border-color: " + Theme.ACCENT + ";"
                   : "-fx-background-color: transparent; -fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-border-color: " + Theme.BORDER + ";")));
        btn.setStyle(base + (selected
                ? "-fx-background-color: " + Theme.ACCENT + "; -fx-text-fill: white; -fx-font-weight: bold; -fx-border-color: " + Theme.ACCENT + ";"
                : "-fx-background-color: transparent; -fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-border-color: " + Theme.BORDER + ";"));
        return btn;
    }

    private static Label sectionLabel(String text) {
        Label lbl = new Label(text);
        lbl.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 11px;");
        return lbl;
    }

    private static String formatScore(double d) {
        if (d == Math.floor(d)) return String.valueOf((int) d);
        return String.format("%.1f", d).replace(",", ".");
    }

    private static String formatDiploma(String raw) {
        if (raw == null) return null;
        return switch (raw) {
            case "ContinentalPro"                         -> "Continental Pro";
            case "ContinentalA"                           -> "Continental A";
            case "ContinentalB"                           -> "Continental B";
            case "ContinentalC"                           -> "Continental C";
            case "ContinentalBToContinentalA"             -> "B → A";
            case "ContinentalCToContinentalB"             -> "C → B";
            case "ContinetalAToPro", "ContinentalAToPro"  -> "A → Pro";
            case "NationalA"                              -> "Nat. A";
            case "NationalB"                              -> "Nat. B";
            case "NationalC"                              -> "Nat. C";
            case "None"                                   -> null;
            default                                       -> raw;
        };
    }
}

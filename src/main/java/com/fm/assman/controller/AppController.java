package com.fm.assman.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fm.assman.entities.Player;
import com.fm.assman.entities.StaffMember;
import com.fm.assman.services.CacheService;
import com.fm.assman.services.FmrteParser;
import com.fm.assman.services.LineupService;
import com.fm.assman.services.PlayerScorer;
import com.fm.assman.services.StaffOptimizer;
import com.fm.assman.services.StaffParser;
import com.fm.assman.view.FilterBarView;
import com.fm.assman.view.NavSearchBar;
import com.fm.assman.view.OnzeView;
import com.fm.assman.view.PlayerTableView;
import com.fm.assman.view.ClubPageView;
import com.fm.assman.view.DashboardView;
import com.fm.assman.view.LeagueDashboardView;
import com.fm.assman.view.StaffView;
import com.fm.assman.view.TrainingView;
import javafx.collections.ListChangeListener;
import com.fm.assman.ui.Styles;
import com.fm.assman.ui.Theme;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.animation.ScaleTransition;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Contrôleur principal de l'application FM Scouting Tool.
 *
 * <p>Responsabilités :</p>
 * <ul>
 *   <li>Initialisation des services et des vues</li>
 *   <li>Construction de la fenêtre principale et des deux onglets</li>
 *   <li>Gestion des imports FMRTE (presse-papier)</li>
 *   <li>Orchestration du cycle profils → cache → tableau</li>
 * </ul>
 *
 * <p>{@link com.fm.assman.AssmantoolApplication} délègue entièrement à ce contrôleur
 * via {@link #start(Stage)}.</p>
 */
public class AppController {

    /** Équipes du club : {label affiché, clé de cache disque}. */
    private static final String[][] CLUB_TEAMS = {
        {"Seniors",              "club-seniors"},
        {"U21",                  "club-u21"},
        {"U19",                  "club-u19"},
        {"Centre de Formation",  "club-centre"}
    };

    // ─── Services ─────────────────────────────────────────────────────────────────

    private final FmrteParser   parser      = new FmrteParser();
    private final PlayerScorer  scorer      = new PlayerScorer();
    private final CacheService  cache       = new CacheService(new ObjectMapper());
    private final LineupService lineups     = new LineupService(scorer);
    private final StaffParser   staffParser   = new StaffParser();
    private final StaffOptimizer staffOptimizer = new StaffOptimizer();

    // ─── Vues ─────────────────────────────────────────────────────────────────────

    private final PlayerTableView tableView;
    private final FilterBarView   filterView;
    private final NavSearchBar    navSearchBar = new NavSearchBar();
    private final OnzeView        onzeView;
    private final StaffView       staffView  = new StaffView();
    private       DashboardView   dashboardView;
    private       ClubPageView    clubPageView;

    // ─── État Club ────────────────────────────────────────────────────────────────

    private TabContext clubCtx;
    private javafx.scene.layout.Region clubFilterBar;   // barre de filtre Club (masquée hors vue agrandie)
    private TabContext scoutingCtx;
    private TabContext leagueCtx;
    private TabContext leagueCtx2;   // Ligue des Champions (LDC)
    private TabContext worldCtx;     // Meilleurs clubs/sélections mondiaux (WORLD)
    private TabContext youthCtx;
    private LeagueDashboardView leagueDashboardView;
    private Runnable leagueRefresh;   // re-rendu du League Dashboard (compo, etc.)
    private StackPane  youthHoydBox;   // carte Head of Youth Development (onglet Youth Intake)

    // ─── État Staff ───────────────────────────────────────────────────────────────

    private final List<StaffMember> myStaff        = new ArrayList<>();
    private final List<StaffMember> dbStaff         = new ArrayList<>();
    private final Set<String>       interestedNames = new HashSet<>();
    private StackPane    scoutContainer;
    private Label        staffStatus;
    private TrainingView trainingView;

    // ─── Navigation ───────────────────────────────────────────────────────────────

    /** Boutons d'onglet par nom (« Club », « Scouting »…) pour la navigation programmée. */
    private final java.util.Map<String, javafx.scene.control.ToggleButton> tabButtons = new java.util.HashMap<>();

    /** Contexte du tableau de l'onglet courant (pour la gestion des colonnes dans les réglages). */
    private TabContext activeColumnCtx;

    private StackPane rootPane;
    private Stage     stage;               // fenêtre principale (pour reconstruire la scène à chaud)
    private Scene     scene;               // scène réutilisée au rebuild (préserve l'état de la fenêtre)
    private ZoomPane  zoomPane;            // conteneur de zoom courant
    private double    zoomFactor = 1.0;   // facteur de zoom global courant

    public AppController() {
        tableView  = new PlayerTableView(scorer, lineups);
        filterView = new FilterBarView(scorer);
        onzeView   = new OnzeView(scorer, lineups, this::recomputeProfilesFromSquads);
    }

    // ─── Point d'entrée ───────────────────────────────────────────────────────────

    public void start(Stage stage) {
        this.stage = stage;
        buildAndShow();
    }

    /** Construit (ou reconstruit, ex. changement d'accent) toute la scène depuis le cache. */
    private void buildAndShow() {
        boolean firstBuild = (scene == null);   // scene == null → (re)création complète de la scène
        rootPane = new StackPane();

        // Reconstruction : on repart des listes vides (les contextes sont recréés, les
        // listes staff sont des champs persistants → on les vide pour éviter les doublons).
        myStaff.clear();
        dbStaff.clear();
        interestedNames.clear();

        // Couleur du club (accent) chargée avant toute construction d'UI : les styles
        // inline capturent Theme.ACCENT à la construction.
        Theme.setAccent(cache.loadSettings("theme").get("accent"));
        com.fm.assman.services.ClubLogos.setDir(cache.logosDir());   // dossier des logos de clubs
        loadCustomFormations();   // compositions éditées

        Node jouteursContent      = buildClubJoueursContent();
        Node youthContent         = buildYouthIntakeContent();
        Node onzeContent          = buildClubOnzeContent();
        Node scoutingContent      = buildScoutingContent();
        Node staffRecruitContent  = buildStaffRecruitContent();
        Node staffTrainingContent = buildStaffTrainingContent();
        dashboardView = new DashboardView(scorer);
        dashboardView.build();   // initialise les valeurs salaires (cartes KPI réutilisées par la page Club)
        javafx.scene.layout.HBox salaryKpiCards = dashboardView.buildSalaryKpiCards();
        Node leagueContent        = buildLeagueDashboardContent();

        loadClubCache();
        loadStaffCache();
        dashboardView.refresh(new ArrayList<>(clubCtx.filtered), new ArrayList<>(myStaff));

        // Page Club : tuile basse = Entraînement (training), pas Dashboard
        clubPageView = new ClubPageView(clubCtx, scorer, lineups, rootPane);
        clubPageView.setZoomFactor(() -> zoomFactor);
        Node clubPage = clubPageView.build(jouteursContent, youthContent, staffTrainingContent,
                () -> trainingView.buildExpanded(), onzeContent, salaryKpiCards, clubFilterBar);

        // Le dashboard se connecte au filtre actif de l'écran joueurs
        clubCtx.filtered.addListener((ListChangeListener<Player>) c ->
                dashboardView.refresh(new ArrayList<>(clubCtx.filtered), new ArrayList<>(myStaff)));

        Region navbar = navSearchBar.build(
                filterView,
                () -> {
                    var all = new ArrayList<>(clubCtx.allPlayers);
                    if (scoutingCtx != null) all.addAll(scoutingCtx.allPlayers);
                    return all;
                },
                p -> {
                    if (clubCtx != null && clubCtx.allPlayers.contains(p)) return "Mon Club";
                    if (scoutingCtx != null && scoutingCtx.allPlayers.contains(p)) return "Scouting";
                    return null;
                },
                (p, origin) -> {
                    if ("Scouting".equals(origin)) {
                        selectTab("Scouting");
                    } else if ("Mon Club".equals(origin)) {
                        selectTab("Club");
                        if (clubPageView != null) clubPageView.openJoueursExpanded();
                    }
                },
                () -> { var all = new ArrayList<>(myStaff); all.addAll(dbStaff); return all; },
                () -> clubCtx,
                buildNavButtons());

        // Nom + logo de l'équipe affichés dans la navbar, détectés depuis les imports.
        navSearchBar.setTeamName(detectMyTeamName());
        navSearchBar.setClubLogoId(detectMyClubId(), detectMyTeamName());
        clubCtx.allPlayers.addListener((ListChangeListener<Player>) c -> {
            navSearchBar.setTeamName(detectMyTeamName());
            navSearchBar.setClubLogoId(detectMyClubId(), detectMyTeamName());
        });

        Node wikiContent = new com.fm.assman.view.WikiView().build();

        String[] tabNames = {
            "Club", "Scouting", "League Dashboard", "Wiki"
        };
        Node[] tabContent = {
            clubPage, scoutingContent, leagueContent, wikiContent
        };

        // ContentPane : force chaque onglet à occuper exactement la surface disponible.
        // Override de layoutChildren — la seule approche garantie sans débordement.
        StackPane contentPane = new StackPane() {
            @Override
            protected void layoutChildren() {
                double w = getWidth();
                double h = getHeight();
                for (javafx.scene.Node child : getManagedChildren()) {
                    if (child instanceof javafx.scene.layout.Region r) {
                        r.resizeRelocate(0, 0, w, h);
                    }
                }
            }
        };
        contentPane.getChildren().add(tabContent[0]);
        contentPane.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(contentPane, Priority.ALWAYS);

        HBox tabBar = new HBox(0);
        tabBar.setStyle("-fx-background-color: " + Theme.BG_ELEVATED
                + "; -fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");

        ToggleGroup tabGroup = new ToggleGroup();
        tabGroup.selectedToggleProperty().addListener((obs, o, n) -> {
            if (n == null && o != null) o.setSelected(true);
        });
        tabButtons.clear();
        for (int i = 0; i < tabNames.length; i++) {
            ToggleButton btn = new ToggleButton(tabNames[i]);
            btn.setToggleGroup(tabGroup);
            btn.setSelected(i == 0);
            final int idx = i;
            btn.setStyle(i == 0 ? tabBtnOn() : tabBtnOff());
            btn.selectedProperty().addListener((obs, o, n) -> {
                btn.setStyle(n ? tabBtnOn() : tabBtnOff());
                if (n) { contentPane.getChildren().setAll(tabContent[idx]); activeColumnCtx = columnCtxForTab(tabNames[idx]); }
            });
            tabButtons.put(tabNames[i], btn);
            tabBar.getChildren().add(btn);
        }
        activeColumnCtx = columnCtxForTab(tabNames[0]);   // onglet par défaut

        VBox mainLayout = new VBox(0, navbar, tabBar, contentPane);
        mainLayout.setMaxWidth(Double.MAX_VALUE);
        mainLayout.setMaxHeight(Double.MAX_VALUE);

        // Zoom global de l'UI : se réduit (100 % → 90 % → 80 % → 70 % → 60 %) pour que
        // tout tienne à l'écran (utile sur l'écran du Mac, sans moniteur externe).
        zoomPane = new ZoomPane(mainLayout);
        rootPane.getChildren().add(zoomPane);

        if (firstBuild) {
            scene = new Scene(rootPane, 1100, 720);
            scene.widthProperty().addListener((o, ov, nv)  -> rescale());
            scene.heightProperty().addListener((o, ov, nv) -> rescale());
            stage.setTitle("FM Scouting  ·  FMRTE Import");
            stage.setMinWidth(900);
            stage.setMinHeight(600);
            stage.setScene(scene);
            stage.setMaximized(true);
            stage.show();
        } else {
            scene.setRoot(rootPane);   // réutilise la scène → état de la fenêtre (maximisé/plein écran) préservé
        }
        applyDarkTheme(scene);   // styles de base posés sur la racine courante (sinon bordures/styles par défaut au rebuild)
        rescale();
    }

    /** Sélectionne un onglet par son nom (déclenche le basculement de contenu). */
    private void selectTab(String name) {
        javafx.scene.control.ToggleButton b = tabButtons.get(name);
        if (b != null) b.setSelected(true);
    }

    /** Recalcule le facteur de zoom global selon la taille de la scène. */
    private void rescale() {
        if (scene == null || zoomPane == null) return;
        double w = scene.getWidth(), h = scene.getHeight();
        if (w <= 0 || h <= 0) return;
        double f = Math.max(0.55, Math.min(1.0, Math.floor(Math.min(w / 1800.0, h / 950.0) / 0.05) * 0.05));
        zoomPane.setFactor(f);
        zoomFactor = f;
    }

    private static String tabBtnOn() {
        return "-fx-background-color: " + Theme.BG_WINDOW + "; -fx-text-fill: " + Theme.TEXT_PRIMARY + ";"
                + "-fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 9 18 7 18;"
                + "-fx-cursor: hand; -fx-background-radius: 0;"
                + "-fx-border-color: transparent transparent " + Theme.ACCENT + " transparent;"
                + "-fx-border-width: 0 0 2 0;";
    }

    private static String tabBtnOff() {
        return "-fx-background-color: transparent; -fx-text-fill: " + Theme.TEXT_SECONDARY + ";"
                + "-fx-font-size: 12px; -fx-padding: 9 18 7 18;"
                + "-fx-cursor: hand; -fx-background-radius: 0;"
                + "-fx-border-color: transparent; -fx-border-width: 0 0 2 0;";
    }

    // ─── Page d'accueil ───────────────────────────────────────────────────────────

    private GridPane buildHomePage(Node jouteursContent, Node onzeContent, Node scoutingContent,
                                   Node staffRecruitContent, Node staffTrainingContent, Node toolsContent) {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");

        for (int i = 0; i < 3; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / 3);
            cc.setHgrow(Priority.ALWAYS);
            cc.setFillWidth(true);
            grid.getColumnConstraints().add(cc);
        }
        for (int i = 0; i < 2; i++) {
            RowConstraints rc = new RowConstraints();
            rc.setPercentHeight(50);
            rc.setVgrow(Priority.ALWAYS);
            rc.setFillHeight(true);
            grid.getRowConstraints().add(rc);
        }

        grid.add(buildInteractiveTile("", "Joueurs",      jouteursContent),  0, 0);
        grid.add(buildInteractiveTile("", "Scouting",     scoutingContent),  1, 0);
        grid.add(buildInteractiveTile("", "Onze",         onzeContent),      2, 0);
        grid.add(buildInteractiveTile("", "Recrutement",  staffRecruitContent), 0, 1);
        grid.add(buildInteractiveTile("", "Entraînement", staffTrainingContent), 1, 1);
        grid.add(buildInteractiveTile("", "Outils",       toolsContent),     2, 1);

        return grid;
    }

    private VBox buildInteractiveTile(String icon, String title, Node content) {
        StackPane tileContent = new StackPane(content);
        VBox.setVgrow(tileContent, Priority.ALWAYS);

        Label titleLbl = new Label((icon.isBlank() ? title : icon + "  " + title));
        titleLbl.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: " + Theme.TEXT_WHITE + ";");
        HBox.setHgrow(titleLbl, Priority.ALWAYS);

        Button expandBtn = new Button("⤢");
        expandBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: " + Theme.TEXT_SECONDARY
                + "; -fx-font-size: 14px; -fx-cursor: hand; -fx-padding: 1 5 1 5;");
        expandBtn.setOnAction(e -> showOverlay(tileContent, content, title));

        HBox titleBar = new HBox(titleLbl, expandBtn);
        titleBar.setAlignment(Pos.CENTER_LEFT);
        titleBar.setPadding(new Insets(6, 10, 6, 12));
        titleBar.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + ";"
                + "-fx-border-color: " + Theme.BORDER_ACCENT + "; -fx-border-width: 0 0 1 0;");

        VBox tile = new VBox(0, titleBar, tileContent);
        tile.setMaxWidth(Double.MAX_VALUE);
        tile.setMaxHeight(Double.MAX_VALUE);
        tile.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + ";"
                + "-fx-background-radius: 10;"
                + "-fx-border-color: " + Theme.BORDER + ";"
                + "-fx-border-radius: 10;"
                + "-fx-border-width: 1;");

        // Clip pour que le contenu respecte les coins arrondis
        Rectangle clip = new Rectangle();
        clip.setArcWidth(20);
        clip.setArcHeight(20);
        clip.widthProperty().bind(tile.widthProperty());
        clip.heightProperty().bind(tile.heightProperty());
        tile.setClip(clip);

        // Mini zoom au hover
        ScaleTransition zoomIn  = new ScaleTransition(Duration.millis(120), tile);
        zoomIn.setToX(1.018); zoomIn.setToY(1.018);
        ScaleTransition zoomOut = new ScaleTransition(Duration.millis(120), tile);
        zoomOut.setToX(1.0);  zoomOut.setToY(1.0);
        tile.setOnMouseEntered(e -> { zoomOut.stop(); zoomIn.play(); });
        tile.setOnMouseExited(e  -> { zoomIn.stop();  zoomOut.play(); });

        return tile;
    }

    private void showOverlay(StackPane tileContainer, Node content, String title) {
        // Swap content out of the tile
        tileContainer.getChildren().remove(content);
        Label placeholder = new Label("⤢  Vue agrandie");
        placeholder.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 13px;");
        tileContainer.getChildren().add(placeholder);

        Label titleLbl = new Label(title);
        titleLbl.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: " + Theme.TEXT_WHITE + ";");
        HBox.setHgrow(titleLbl, Priority.ALWAYS);

        Button closeBtn = new Button("✕");
        closeBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: " + Theme.TEXT_SECONDARY
                + "; -fx-font-size: 17px; -fx-cursor: hand; -fx-padding: 0 4 0 4;");

        HBox panelHeader = new HBox(titleLbl, closeBtn);
        panelHeader.setAlignment(Pos.CENTER_LEFT);
        panelHeader.setPadding(new Insets(10, 16, 10, 16));
        panelHeader.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + ";"
                + "-fx-border-color: " + Theme.BORDER_ACCENT + "; -fx-border-width: 0 0 1 0;");

        VBox panel = new VBox(0, panelHeader, content);
        VBox.setVgrow(content, Priority.ALWAYS);
        panel.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";"
                + "-fx-background-radius: 8;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.6), 24, 0, 0, 6);");
        panel.maxWidthProperty().bind(rootPane.widthProperty().multiply(0.95));
        panel.maxHeightProperty().bind(rootPane.heightProperty().multiply(0.95));

        Region dim = new Region();
        dim.setStyle("-fx-background-color: rgba(0,0,0,0.68);");

        StackPane overlay = new StackPane(dim, panel);
        overlay.setAlignment(Pos.CENTER);

        @SuppressWarnings("unchecked")
        EventHandler<KeyEvent>[] escHandler = new EventHandler[1];
        Runnable close = () -> {
            panel.getChildren().remove(content);
            tileContainer.getChildren().setAll(content); // put content back in tile
            rootPane.getChildren().remove(overlay);
            Scene sc = rootPane.getScene();
            if (sc != null) sc.removeEventFilter(KeyEvent.KEY_PRESSED, escHandler[0]);
        };
        escHandler[0] = e -> { if (e.getCode() == KeyCode.ESCAPE) close.run(); };

        dim.setOnMouseClicked(e -> close.run());
        closeBtn.setOnAction(e  -> close.run());

        rootPane.getChildren().add(overlay);
        Scene sc = rootPane.getScene();
        if (sc != null) sc.addEventFilter(KeyEvent.KEY_PRESSED, escHandler[0]);
    }

    // ─── Construction du contenu des sections ────────────────────────────────────

    private Node buildStaffRecruitContent() {
        staffStatus = new Label("Importe Mon Staff et/ou une base de données pour comparer");
        staffStatus.setPadding(new Insets(5, 10, 5, 10));
        staffStatus.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 12px;");

        scoutContainer = new StackPane(staffView.build(myStaff, dbStaff));
        VBox content = new VBox(0, staffStatus, scoutContainer);
        VBox.setVgrow(scoutContainer, Priority.ALWAYS);
        content.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");
        return content;
    }

    private Node buildStaffTrainingContent() {
        trainingView = new TrainingView(staffOptimizer, myStaff, dbStaff, cache);
        return trainingView.buildCompact();
    }

    private void loadStaffCache() {
        String cachedMy = cache.loadExport("staff-my");
        if (cachedMy != null) {
            List<StaffMember> loaded = staffParser.parse(cachedMy);
            loaded.forEach(s -> s.source = "MON CLUB");
            myStaff.addAll(loaded);
        }
        String cachedDb = cache.loadExport("staff-db");
        if (cachedDb != null) dbStaff.addAll(staffParser.parse(cachedDb));

        String cachedInt = cache.loadExport("staff-interested");
        if (cachedInt != null) {
            staffParser.parse(cachedInt).stream()
                    .filter(s -> s.name != null)
                    .forEach(s -> interestedNames.add(s.name));
            applyInterestedFlags();
        }

        if (!myStaff.isEmpty() || !dbStaff.isEmpty()) {
            refreshStaffView();
            staffStatus.setText("Cache restauré — Mon Staff : " + myStaff.size()
                    + "  ·  DB : " + dbStaff.size());
            if (!myStaff.isEmpty()) trainingView.tryAutoCompute();
        }
    }

    private HBox buildStaffToolbar() {
        HBox bar = new HBox(8);
        bar.setPadding(new Insets(10, 12, 10, 12));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");

        Button myStaffBtn = styledButton("Mon Staff", Theme.BTN_PRIMARY);
        myStaffBtn.setOnAction(e -> importStaffFromClipboard(true));

        Button dbBtn = styledButton("Base de données", Theme.BTN_NEUTRAL);
        dbBtn.setOnAction(e -> importStaffFromClipboard(false));

        Button intBtn = styledButton("Intéressés", Theme.BTN_NEUTRAL);
        intBtn.setOnAction(e -> importInterestedFromClipboard());

        Button clearBtn = styledButton("Effacer", Theme.BTN_DANGER);
        clearBtn.setOnAction(e -> {
            myStaff.clear();
            dbStaff.clear();
            interestedNames.clear();
            refreshStaffView();
            staffStatus.setText("Données effacées");
        });

        bar.getChildren().addAll(myStaffBtn, dbBtn, intBtn, clearBtn);
        return bar;
    }

    private void importInterestedFromClipboard() {
        String raw = javafx.scene.input.Clipboard.getSystemClipboard().getString();
        if (raw == null || raw.isBlank()) {
            staffStatus.setText("Presse-papier vide — copie d'abord les staffeurs intéressés depuis FMRTE");
            return;
        }
        List<StaffMember> parsed = staffParser.parse(raw);
        if (parsed.isEmpty()) {
            staffStatus.setText("Aucun staffeur intéressé détecté — vérifie le format (38 colonnes requises)");
            return;
        }
        interestedNames.clear();
        parsed.stream().filter(s -> s.name != null).forEach(s -> interestedNames.add(s.name));
        cache.saveExport("staff-interested", raw);
        applyInterestedFlags();
        refreshStaffView();
        staffStatus.setText("" + interestedNames.size() + " staffeur(s) intéressé(s) marqués");
    }

    /** Marque/démarque le flag {@code interested} sur tous les staffeurs chargés. */
    private void applyInterestedFlags() {
        myStaff.forEach(s -> s.interested = interestedNames.contains(s.name));
        dbStaff.forEach(s -> s.interested = interestedNames.contains(s.name));
    }

    private String importStaffFromClipboard(boolean isMy) {
        String raw = javafx.scene.input.Clipboard.getSystemClipboard().getString();
        if (raw == null || raw.isBlank()) {
            String msg = "Presse-papier vide — copie d'abord les staffeurs depuis FMRTE";
            staffStatus.setText(msg);
            return msg;
        }
        // Diagnostic : compter les colonnes de la première ligne de données
        int diagCols = 0;
        for (String line : raw.split("\\r?\\n")) {
            if (line != null && !line.isBlank()) {
                diagCols = line.split("\t", -1).length;
                break;
            }
        }
        List<StaffMember> parsed = staffParser.parse(raw);
        if (parsed.isEmpty()) {
            String msg = "Aucun staffeur — " + diagCols + " colonnes détectées (37 minimum)";
            staffStatus.setText(msg);
            return msg;
        }
        if (isMy) {
            parsed.forEach(s -> s.source = "MON CLUB");
            myStaff.clear();
            myStaff.addAll(parsed);
            cache.saveExport("staff-my", raw);
        } else {
            dbStaff.clear();
            dbStaff.addAll(parsed);
            cache.saveExport("staff-db", raw);
        }
        applyInterestedFlags();
        refreshStaffView();
        String msg = (isMy ? "Mon Staff" : "Base de données") + " : "
                + parsed.size() + " staffeur(s) importé(s)"
                + (myStaff.isEmpty() || dbStaff.isEmpty() ? "" : "  —  Mon Staff : " + myStaff.size() + "  ·  DB : " + dbStaff.size());
        staffStatus.setText(msg);

        // Recalcul de l'entraînement après coup : ne doit jamais bloquer l'import
        if (isMy) {
            try { trainingView.tryAutoCompute(); }
            catch (Exception ex) { ex.printStackTrace(); }
        }
        return msg;
    }

    private void refreshStaffView() {
        scoutContainer.getChildren().setAll(staffView.build(myStaff, dbStaff));
        refreshYouthHoyd();
        navSearchBar.setTeamName(detectMyTeamName());
        navSearchBar.setClubLogoId(detectMyClubId(), detectMyTeamName());
    }

    /** Motifs d'équipes "jeunes"/réserve à exclure de la détection du nom du club. */
    private static final java.util.regex.Pattern YOUTH_TEAM = java.util.regex.Pattern.compile(
            "(?i)(\\bu[\\s-]?\\d{2}\\b|r[ée]serves?|reserves?|\\bb\\b|\\bii\\b|youth|jeunes|espoirs)");

    /**
     * Détecte le nom de l'équipe (club principal) à partir des imports : le club le
     * plus représenté parmi les joueurs de mon club, en excluant les équipes réserve /
     * U21 / U18. Repli sur l'équipe la plus représentée du staff de mon club.
     */
    private String detectMyTeamName() {
        if (clubCtx != null) {
            String fromPlayers = mostFrequent(clubCtx.allPlayers.stream()
                    .filter(p -> p.team != null && p.club != null && !p.club.isBlank())
                    .map(p -> p.club.trim())
                    .filter(c -> !YOUTH_TEAM.matcher(c).find()));
            if (fromPlayers != null) return fromPlayers;
        }
        return mostFrequent(myStaff.stream()
                .filter(s -> s.team != null && !s.team.isBlank())
                .map(s -> s.team.trim())
                .filter(t -> !YOUTH_TEAM.matcher(t).find()));
    }

    private static String mostFrequent(java.util.stream.Stream<String> values) {
        return values.collect(java.util.stream.Collectors.groupingBy(v -> v, java.util.stream.Collectors.counting()))
                .entrySet().stream()
                .max(java.util.Map.Entry.comparingByValue())
                .map(java.util.Map.Entry::getKey)
                .orElse(null);
    }

    private Node buildClubJoueursContent() {
        clubCtx = createContext("club", true);
        clubCtx.columnManager.compact();

        // Barre de filtre masquée dans la tuile compacte, réaffichée dans la vue agrandie
        // (cf. ClubPageView). Le câblage filtrage + recherche globale reste actif.
        clubFilterBar = filterView.build(clubCtx, clubCtx::refreshStatus);
        clubFilterBar.setVisible(false);
        clubFilterBar.setManaged(false);

        VBox content = new VBox(0, clubFilterBar, clubCtx.table);   // pas de pied de table
        VBox.setVgrow(clubCtx.table, Priority.ALWAYS);
        content.setMaxHeight(Double.MAX_VALUE);
        content.setStyle("-fx-background-color: transparent;");   // hérite du fond élevé de la tuile
        return content;
    }

    private Node buildClubOnzeContent() {
        clubCtx.onzeContainer = new StackPane(onzeView.build(clubCtx));
        return clubCtx.onzeContainer;
    }

    /** Onglet Youth Intake : tableau du centre de formation + carte Head of Youth Development. */
    private Node buildYouthIntakeContent() {
        youthCtx = new TabContext();
        youthCtx.cacheKey = "youth";
        youthCtx.isClub   = false;
        youthCtx.filtered = new FilteredList<>(youthCtx.allPlayers, p -> true);
        SortedList<Player> sorted = new SortedList<>(youthCtx.filtered);
        youthCtx.table = tableView.buildYouth(sorted, youthCtx);
        sorted.comparatorProperty().bind(youthCtx.table.comparatorProperty());

        // Tableau dimensionné à son contenu (≤ ~18 joueurs) pour libérer l'espace en dessous.
        youthCtx.table.setFixedCellSize(28);
        youthCtx.table.prefHeightProperty().bind(
                javafx.beans.binding.Bindings.size(youthCtx.allPlayers).multiply(28).add(34));
        youthCtx.table.setMinHeight(Region.USE_PREF_SIZE);
        youthCtx.table.setMaxHeight(Region.USE_PREF_SIZE);

        youthHoydBox = new StackPane();
        youthHoydBox.setAlignment(Pos.TOP_CENTER);   // bande pleine largeur sous la table, hauteur du contenu
        VBox.setMargin(youthHoydBox, new Insets(10, 12, 12, 12));
        refreshYouthHoyd();

        VBox content = new VBox(0, youthCtx.table, youthHoydBox);
        content.setStyle("-fx-background-color: transparent;");   // hérite du fond élevé de la tuile

        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        return scroll;
    }

    /** Le Head of Youth Development de Mon Staff (meilleur capHOYD parmi les rôles « youth »). */
    private StaffMember findHeadOfYouth() {
        return myStaff.stream()
                .filter(s -> s.role != null && s.role.toLowerCase().contains("head of youth"))
                .max(java.util.Comparator.comparingDouble(s -> s.capHOYD != null ? s.capHOYD : 0))
                .orElse(null);
    }

    /** (Re)construit la carte Head of Youth Development sous le tableau Youth Intake. */
    private void refreshYouthHoyd() {
        if (youthHoydBox == null) return;
        StaffMember h = findHeadOfYouth();

        // Bande pleine largeur (façon tuile salaires) : DRAPEAU · NOM · PROFESSIONNALISME.
        VBox band = new VBox();
        band.setPadding(new Insets(10, 18, 12, 18));
        band.setMaxWidth(Double.MAX_VALUE);
        band.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);-fx-cursor:hand;");
        band.setOnMouseClicked(e -> showHoydCandidatesPopup());

        if (h == null) {
            Label none = new Label("Aucun « Head of Youth Development » — clique pour voir les candidats scoutés");
            none.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:12px;");
            HBox box = new HBox(none); box.setAlignment(Pos.CENTER);
            band.getChildren().add(box);
        } else {
            Label nat = new Label(h.nationality != null && !h.nationality.isBlank() ? h.nationality : "—");
            nat.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE + ";-fx-font-size:14px;-fx-font-weight:bold;");
            Label name = new Label(h.name != null ? h.name : "?");
            name.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE + ";-fx-font-size:14px;-fx-font-weight:bold;");
            javafx.scene.image.ImageView pro = PlayerTableView.proBadgeView(h.professional, 24);

            HBox row = new HBox(
                    hoydCol("NATIONALITÉ",       nat, true),
                    hoydCol("NOM",              name, true),
                    hoydCol("PROFESSIONNALISME", pro != null ? pro : new Label("—"), false));
            row.setAlignment(Pos.CENTER);
            band.getChildren().add(row);
        }
        youthHoydBox.getChildren().setAll(band);
    }

    /** Colonne de la bande HOYD : contenu centré + légende, séparateur droit optionnel. */
    private VBox hoydCol(String caption, javafx.scene.Node content, boolean separator) {
        Label cap = new Label(caption);
        cap.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:9px;-fx-font-weight:bold;");
        VBox box = new VBox(5, content, cap);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(2, 16, 2, 16));
        box.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(box, Priority.ALWAYS);
        if (separator) box.setStyle("-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 1 0 0;");
        return box;
    }

    /**
     * Overlay modal centré sur l'écran au clic sur la carte HOYD : table du staff
     * <b>scouté</b> (dbStaff) ayant 20 en Head of Youth Development.
     * Colonnes : Nom · Nationalité (drapeau) · Professionnalisme (badge) · note HOYD.
     */
    @SuppressWarnings("unchecked")
    private void showHoydCandidatesPopup() {
        TableView<StaffMember> tv = new TableView<>();
        tv.setSelectionModel(null);   // pas de sélection de ligne
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tv.setFixedCellSize(32);
        tv.setPlaceholder(new Label("Aucun staff scouté correspondant"));
        tv.setStyle("-fx-background-color: " + Theme.BG_POPUP + "; -fx-border-color: transparent;");
        tv.getStylesheets().add("data:text/css;base64," + java.util.Base64.getEncoder().encodeToString((
                ".table-view{-fx-control-inner-background:" + Theme.BG_POPUP + ";-fx-control-inner-background-alt:" + Theme.BG_POPUP + ";}" +
                ".table-row-cell{-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;}" +
                ".table-cell{-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-alignment:center;}" +
                ".column-header,.column-header-background,.filler{-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;}" +
                ".column-header .label{-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;-fx-font-weight:bold;-fx-alignment:center;}" +
                ".table-row-cell:selected{-fx-background-color:" + Theme.ACCENT + "18;}"
                ).getBytes(java.nio.charset.StandardCharsets.UTF_8)));

        TableColumn<StaffMember, String> nameCol = new TableColumn<>("NOM");
        nameCol.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                c.getValue().name != null ? c.getValue().name : "?"));
        nameCol.setCellFactory(c -> new TableCell<>() {
            { setOnMouseClicked(e -> {
                String t = getText();
                if (t != null && !t.isBlank()) {
                    javafx.scene.input.ClipboardContent cc = new javafx.scene.input.ClipboardContent();
                    cc.putString(t);
                    javafx.scene.input.Clipboard.getSystemClipboard().setContent(cc);
                }
            }); }
            @Override protected void updateItem(String it, boolean empty) {
                super.updateItem(it, empty);
                setText(empty ? null : it);
                setStyle("-fx-text-fill:" + Theme.TEXT_WHITE + ";-fx-font-weight:bold;-fx-alignment:center;"
                        + (empty ? "" : "-fx-cursor:hand;"));
            }
        });

        TableColumn<StaffMember, StaffMember> natCol = new TableColumn<>("NAT");
        natCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue()));
        natCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(StaffMember s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) { setGraphic(null); return; }
                HBox flag = PlayerTableView.flagBox(s.nationality, 22, 16);
                setGraphic(flag.getChildren().isEmpty() ? null : flag);
                setAlignment(Pos.CENTER);
            }
        });

        TableColumn<StaffMember, StaffMember> diplomaCol = new TableColumn<>("DIPLÔME");
        diplomaCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue()));
        diplomaCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(StaffMember s, boolean empty) {
                super.updateItem(s, empty);
                setGraphic(empty || s == null ? null : TrainingView.diplomaBadge(s.diploma));
                setAlignment(Pos.CENTER);
            }
        });

        TableColumn<StaffMember, StaffMember> fonctionCol = new TableColumn<>("FONCTION");
        fonctionCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue()));
        fonctionCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(StaffMember s, boolean empty) {
                super.updateItem(s, empty);
                setGraphic(empty || s == null ? null : TrainingView.roleBadge(s));
                setAlignment(Pos.CENTER);
            }
        });

        TableColumn<StaffMember, StaffMember> equipeCol = new TableColumn<>("ÉQUIPE");
        equipeCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue()));
        equipeCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(StaffMember s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) { setGraphic(null); setText(null); setTooltip(null); return; }
                setText(null);
                setGraphic(com.fm.assman.services.ClubLogos.cellNode(s.clubId, s.team, 22));
                setTooltip(s.team != null && !s.team.isBlank()
                        ? new javafx.scene.control.Tooltip(s.team) : null);
                setAlignment(Pos.CENTER);
            }
        });

        TableColumn<StaffMember, String> salaireCol = new TableColumn<>("SALAIRE");
        salaireCol.setCellValueFactory(c -> {
            String w = TrainingView.wageText(c.getValue().wages);
            return new javafx.beans.property.SimpleStringProperty(w != null ? w : "—");
        });
        salaireCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String it, boolean empty) {
                super.updateItem(it, empty);
                setText(empty ? null : it);
                setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-alignment:center;");
            }
        });

        TableColumn<StaffMember, StaffMember> proCol = new TableColumn<>("PRO");
        proCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue()));
        proCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(StaffMember s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) { setGraphic(null); return; }
                setGraphic(PlayerTableView.proBadgeView(s.professional, 18));
                setAlignment(Pos.CENTER);
            }
        });

        TableColumn<StaffMember, StaffMember> hoydCol = new TableColumn<>("HOYD");
        hoydCol.setCellValueFactory(c -> new javafx.beans.property.SimpleObjectProperty<>(c.getValue()));
        hoydCol.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(StaffMember s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null || s.capHOYD == null) { setText(null); return; }
                int v = (int) Math.round(s.capHOYD);
                setText(String.valueOf(v));
                setStyle("-fx-text-fill:" + Styles.ratingTextColor(v) + ";-fx-font-weight:bold;-fx-alignment:center;");
            }
        });

        tv.getColumns().addAll(nameCol, natCol, diplomaCol, fonctionCol, equipeCol, salaireCol, proCol, hoydCol);
        com.fm.assman.view.PlayerTableView.installHeaderTooltips(tv,
                java.util.Map.of("HOYD", "Responsable du centre de formation"));

        // ── Filtres : note HOYD minimale (stepper, défaut 20) · nationalité (défaut Brésil) ──
        int[] minHoyd = {20};

        Label hoydLbl = new Label("HOYD ≥");
        hoydLbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:11px;-fx-font-weight:bold;");
        Label hoydVal = new Label("20");
        hoydVal.setMinWidth(20); hoydVal.setAlignment(Pos.CENTER);
        hoydVal.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE + ";-fx-font-size:13px;-fx-font-weight:bold;");
        String stepBtn = "-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-text-fill:" + Theme.TEXT_WHITE
                + ";-fx-font-size:13px;-fx-font-weight:bold;-fx-min-width:26;-fx-cursor:hand;-fx-background-radius:5;-fx-padding:1 8 1 8;";
        Button minus = new Button("−"); minus.setStyle(stepBtn);
        Button plus  = new Button("+"); plus.setStyle(stepBtn);
        HBox hoydGroup = new HBox(6, hoydLbl, minus, hoydVal, plus);
        hoydGroup.setAlignment(Pos.CENTER_LEFT);

        Label natLbl = new Label("Nationalité");
        natLbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:11px;-fx-font-weight:bold;");
        TextField natField = new TextField("Brésil");
        natField.setPromptText("Toutes");
        natField.setPrefWidth(150);
        natField.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-text-fill:" + Theme.TEXT_PRIMARY
                + ";-fx-prompt-text-fill:" + Theme.TEXT_MUTED + ";-fx-background-radius:6;-fx-border-radius:6;"
                + "-fx-padding:5 10 5 10;-fx-font-size:12px;");
        HBox natGroup = new HBox(6, natLbl, natField);
        natGroup.setAlignment(Pos.CENTER_LEFT);

        Region spacer = new Region(); HBox.setHgrow(spacer, Priority.ALWAYS);
        Button closeBtn = new Button("✕");
        closeBtn.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-font-size:16px;-fx-cursor:hand;");

        HBox filterBar = new HBox(18, hoydGroup, natGroup, spacer, closeBtn);
        filterBar.setAlignment(Pos.CENTER_LEFT);

        Runnable refilter = () -> {
            String nat = natField.getText() == null ? "" : natField.getText().trim().toLowerCase();
            List<StaffMember> list = dbStaff.stream()
                    .filter(s -> s.capHOYD != null && s.capHOYD >= minHoyd[0])
                    .filter(s -> nat.isEmpty()
                            || (s.nationality != null && s.nationality.toLowerCase().contains(nat)))
                    .sorted(java.util.Comparator.comparingDouble(
                            (StaffMember s) -> -(s.professional != null ? s.professional : 0)))
                    .collect(java.util.stream.Collectors.toList());
            tv.getItems().setAll(list);
        };
        minus.setOnAction(e -> { minHoyd[0] = Math.max(1, minHoyd[0] - 1);  hoydVal.setText(String.valueOf(minHoyd[0])); refilter.run(); });
        plus.setOnAction( e -> { minHoyd[0] = Math.min(20, minHoyd[0] + 1); hoydVal.setText(String.valueOf(minHoyd[0])); refilter.run(); });
        natField.textProperty().addListener((o, ov, nv) -> refilter.run());
        refilter.run();

        VBox panel = new VBox(12, filterBar, tv);
        VBox.setVgrow(tv, Priority.ALWAYS);
        panel.setPadding(new Insets(16));
        panel.setMaxWidth(920); panel.setMaxHeight(540);
        panel.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.65),24,0,0,6);");

        Region dim = new Region();
        dim.setStyle("-fx-background-color: rgba(0,0,0,0.68);");
        StackPane overlay = new StackPane(dim, panel);
        overlay.setAlignment(Pos.CENTER);

        EventHandler<KeyEvent>[] escH = new EventHandler[1];
        Runnable close = () -> {
            rootPane.getChildren().remove(overlay);
            if (rootPane.getScene() != null) rootPane.getScene().removeEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
        };
        escH[0] = ev -> { if (ev.getCode() == KeyCode.ESCAPE) close.run(); };
        dim.setOnMouseClicked(ev -> close.run());
        closeBtn.setOnAction(ev -> close.run());
        rootPane.getChildren().add(overlay);
        if (rootPane.getScene() != null) rootPane.getScene().addEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
    }

    /** Petite box d'attribut staff (libellé + note colorée), style colonne Fonctions. */

    /** Recopie les joueurs du centre de formation dans le tableau Youth Intake (tri rating décroissant). */
    private void syncYouthIntake() {
        if (youthCtx == null) return;
        youthCtx.allPlayers.setAll(clubCtx.teamPlayers.getOrDefault("Centre de Formation", List.of()));
        sortByRating(youthCtx);
    }

    private void loadClubCache() {
        for (String[] team : CLUB_TEAMS) {
            String cached = cache.loadExport(team[1]);
            if (cached != null) {
                List<Player> players = parser.parse(cached);
                players.forEach(p -> p.team = team[0]);
                clubCtx.teamPlayers.put(team[0], players);
            }
        }
        if (!clubCtx.teamPlayers.isEmpty()) {
            rebuildClubPlayers(clubCtx);
            clubCtx.status.setText(buildClubStatus(clubCtx));
            loadSquadsFromCache(clubCtx);
            recomputeProfilesFromSquads(clubCtx);
            clubCtx.onzeContainer.getChildren().setAll(onzeView.build(clubCtx));
        }
    }

    /**
     * Charge l'agencement par formation depuis le cache disque dans
     * {@code ctx.squadsByFormation}, puis remplit {@code ctx.squads} avec la
     * formation active. Migre l'ancien format mono-formation le cas échéant.
     */
    private void loadSquadsFromCache(TabContext ctx) {
        ctx.squadsByFormation.clear();
        ctx.squadsByFormation.putAll(cache.loadAllSquads(ctx.cacheKey, ctx.allPlayers));
        if (ctx.squadsByFormation.isEmpty()) {
            // Migration : ancien fichier mono-formation → attribué à la compo active.
            Map<String, Player[]> legacy = cache.loadSquads(ctx.cacheKey, ctx.allPlayers);
            if (!legacy.isEmpty())
                ctx.squadsByFormation.put(lineups.activeFormation().name, legacy);
        }
        ctx.squads.clear();
        Map<String, Player[]> active = ctx.squadsByFormation.get(lineups.activeFormation().name);
        if (active != null) ctx.squads.putAll(snapshotSquads(active));
    }

    private Node buildScoutingContent() {
        scoutingCtx = createContext("scouting", false);
        TabContext ctx = scoutingCtx;
        ctx.table.setFixedCellSize(40);   // lignes plus hautes → logos plus grands

        // Tuile (carte élevée, coins arrondis) contenant filtre + table.
        VBox tile = new VBox(0,
                filterView.build(ctx, ctx::refreshStatus),
                ctx.table);   // pas de pied de table (compteur de joueurs) dans la vue Scouting
        VBox.setVgrow(ctx.table, Priority.ALWAYS);
        tile.setMaxWidth(Double.MAX_VALUE);
        tile.setMaxHeight(Double.MAX_VALUE);
        tile.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);");
        Rectangle clip = new Rectangle();
        clip.setArcWidth(20); clip.setArcHeight(20);
        clip.widthProperty().bind(tile.widthProperty());
        clip.heightProperty().bind(tile.heightProperty());
        tile.setClip(clip);

        // Conteneur plein écran avec 8px de marge tout autour.
        StackPane wrapper = new StackPane(tile);
        wrapper.setPadding(new Insets(8));
        wrapper.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");

        String cached = cache.loadExport(ctx.cacheKey);
        if (cached != null) {
            loadPlayers(cached, ctx);
            ctx.status.setText(ctx.allPlayers.size() + " joueur(s) chargés depuis le cache");
        }

        return wrapper;
    }

    /**
     * Écran « League Dashboard » : analyse concurrentielle sous forme de tuiles
     * (mes joueurs comparés à l'ensemble de la ligue importée).
     */
    private Node buildLeagueDashboardContent() {
        // Contextes minimaux (pas de tableau) : stockage + import + cache. L1, LDC et WORLD.
        leagueCtx  = newLeagueCtx("league");
        leagueCtx2 = newLeagueCtx("ldc");
        worldCtx   = newLeagueCtx("world");

        leagueDashboardView = new LeagueDashboardView(scorer, lineups);
        StackPane container = new StackPane();
        container.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");

        Runnable refresh = () -> container.getChildren().setAll(
                leagueDashboardView.build(
                        new ArrayList<>(leagueCtx.allPlayers),
                        new ArrayList<>(leagueCtx2.allPlayers),
                        new ArrayList<>(worldCtx.allPlayers),
                        clubCtx != null ? new ArrayList<>(clubCtx.allPlayers) : List.of()));
        leagueRefresh = refresh;   // permet de rafraîchir au changement de composition

        leagueCtx.allPlayers.addListener((ListChangeListener<Player>) c -> refresh.run());
        leagueCtx2.allPlayers.addListener((ListChangeListener<Player>) c -> refresh.run());
        worldCtx.allPlayers.addListener((ListChangeListener<Player>) c -> refresh.run());
        if (clubCtx != null)
            clubCtx.allPlayers.addListener((ListChangeListener<Player>) c -> refresh.run());

        String c1 = cache.loadExport("league"); if (c1 != null) loadPlayers(c1, leagueCtx);
        String c2 = cache.loadExport("ldc");    if (c2 != null) loadPlayers(c2, leagueCtx2);
        String c3 = cache.loadExport("world");  if (c3 != null) loadPlayers(c3, worldCtx);

        refresh.run();
        return container;
    }

    private TabContext newLeagueCtx(String key) {
        TabContext ctx = new TabContext();
        ctx.cacheKey = key;
        ctx.filtered = new FilteredList<>(ctx.allPlayers, p -> true);
        ctx.status   = new Label();
        return ctx;
    }

    /**
     * Initialise un {@link TabContext} avec sa liste filtrée, son tableau et son label de statut.
     */
    private TabContext createContext(String cacheKey, boolean isClub) {
        TabContext ctx = new TabContext();
        ctx.cacheKey  = cacheKey;
        ctx.isClub    = isClub;
        ctx.filtered  = new FilteredList<>(ctx.allPlayers, p -> true);

        SortedList<Player> sorted = new SortedList<>(ctx.filtered);
        ctx.table = tableView.build(sorted, ctx);
        ctx.columnManager.bindPersistence(cache, ctx.cacheKey);
        sorted.comparatorProperty().bind(ctx.table.comparatorProperty());

        ctx.status = new Label("Aucun joueur importé  —  colle un export FMRTE pour démarrer");
        ctx.status.setPadding(new Insets(5, 10, 5, 10));
        ctx.status.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 12px;");

        return ctx;
    }

    // ─── Barre d'outils ──────────────────────────────────────────────────────────

    /**
     * Construit la barre d'outils : boutons d'import par équipe (Mon Club)
     * ou bouton unique presse-papier (Scouting).
     */
    private HBox buildToolbar(TabContext ctx) {
        HBox bar = new HBox(8);
        bar.setPadding(new Insets(10, 12, 10, 12));
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");

        if (ctx.isClub) {
            for (String[] team : CLUB_TEAMS) {
                Button btn = styledButton("" + team[0], Theme.BTN_PRIMARY);
                btn.setOnAction(e -> importTeamFromClipboard(team[0], team[1], ctx));
                bar.getChildren().add(btn);
            }
            Label sep = new Label("|");
            sep.setStyle("-fx-text-fill: " + Theme.ACCENT + "; -fx-padding: 0 4 0 4;");
            Button clearBtn = styledButton("Effacer tout", Theme.BTN_DANGER);
            clearBtn.setOnAction(e -> {
                ctx.teamPlayers.clear();
                ctx.allPlayers.clear();
                ctx.status.setText("Données effacées");
            });
            bar.getChildren().addAll(sep, clearBtn);
        } else {
            Button importBtn = styledButton("Coller depuis FMRTE", Theme.BTN_PRIMARY);
            importBtn.setOnAction(e -> importFromClipboard(ctx));
            bar.getChildren().add(importBtn);
        }
        return bar;
    }

    // ─── Import FMRTE ─────────────────────────────────────────────────────────────

    /**
     * Importe les joueurs depuis le presse-papier dans l'onglet Scouting (remplace l'existant).
     */
    private void importFromClipboard(TabContext ctx) {
        importFromClipboard(ctx, false);
    }

    /**
     * Importe les joueurs depuis le presse-papier.
     *
     * @param append {@code true} : ajoute aux joueurs déjà importés au lieu de les remplacer
     *               (utilisé pour les joueurs scoutés, importés par lots successifs)
     */
    private void importFromClipboard(TabContext ctx, boolean append) {
        String raw = javafx.scene.input.Clipboard.getSystemClipboard().getString();
        if (raw == null || raw.isBlank()) {
            ctx.status.setText("Presse-papier vide — copie d'abord les joueurs depuis FMRTE (Ctrl+C)");
            return;
        }
        loadPlayers(raw, ctx, append);
    }

    /**
     * Importe les joueurs depuis le presse-papier pour une équipe spécifique.
     * Remplace les données existantes pour cette équipe et sauvegarde le cache.
     *
     * @param teamName nom de l'équipe (ex. "Seniors")
     * @param teamKey  clé de cache (ex. "club-seniors")
     * @param ctx      contexte Mon Club
     */
    private void importTeamFromClipboard(String teamName, String teamKey, TabContext ctx) {
        String raw = javafx.scene.input.Clipboard.getSystemClipboard().getString();
        if (raw == null || raw.isBlank()) {
            ctx.status.setText("Presse-papier vide — copie d'abord les joueurs depuis FMRTE (Ctrl+C)");
            return;
        }
        try {
            List<Player> players = parser.parse(raw);
            if (players.isEmpty()) {
                ctx.status.setText("Aucun joueur détecté pour " + teamName + " — vérifie le format");
                return;
            }
            players.forEach(p -> p.team = teamName);
            ctx.teamPlayers.put(teamName, players);
            rebuildClubPlayers(ctx);
            cache.saveExport(teamKey, raw);
            ctx.status.setText(buildClubStatus(ctx));
            if (ctx.onzeContainer != null)
                ctx.onzeContainer.getChildren().setAll(onzeView.build(ctx));
        } catch (Exception ex) {
            ctx.status.setText("Erreur parsing : " + ex.getMessage());
        }
    }

    /** Reconstruit {@link TabContext#allPlayers} à partir de toutes les équipes chargées. */
    private void rebuildClubPlayers(TabContext ctx) {
        List<Player> all = new ArrayList<>();
        ctx.teamPlayers.values().forEach(all::addAll);
        ctx.allPlayers.setAll(all);
        sortByRating(ctx);
        if (ctx == clubCtx) syncYouthIntake();
    }

    /**
     * Construit le texte de statut Mon Club : nombre de joueurs par équipe + total.
     */
    private String buildClubStatus(TabContext ctx) {
        if (ctx.teamPlayers.isEmpty()) return "Aucun joueur importé";
        StringBuilder sb = new StringBuilder("");
        int total = 0;
        for (Map.Entry<String, List<Player>> e : ctx.teamPlayers.entrySet()) {
            if (total > 0) sb.append("  ·  ");
            sb.append(e.getKey()).append(" : ").append(e.getValue().size());
            total += e.getValue().size();
        }
        sb.append("  —  Total : ").append(total);
        return sb.toString();
    }

    /** Parse, trie par rating et affiche les joueurs depuis le texte brut TSV (remplace l'existant). */
    private void loadPlayers(String raw, TabContext ctx) {
        loadPlayers(raw, ctx, false);
    }

    /**
     * Parse, trie par rating et affiche les joueurs depuis le texte brut TSV.
     *
     * @param append {@code true} : ajoute les joueurs importés à ceux déjà présents (et au TSV
     *               en cache) au lieu de les remplacer.
     */
    private void loadPlayers(String raw, TabContext ctx, boolean append) {
        try {
            List<Player> players = parser.parse(raw);
            if (append && !ctx.allPlayers.isEmpty()) {
                List<Player> merged = new ArrayList<>(ctx.allPlayers);
                merged.addAll(players);
                ctx.allPlayers.setAll(merged);
                if (!players.isEmpty()) {
                    String previous = cache.loadExport(ctx.cacheKey);
                    String combined = (previous != null && !previous.isBlank()) ? previous + "\n" + raw : raw;
                    cache.saveExport(ctx.cacheKey, combined);
                }
            } else {
                ctx.allPlayers.setAll(players);
                if (!players.isEmpty()) cache.saveExport(ctx.cacheKey, raw);
            }
            sortByRating(ctx);
            ctx.refreshStatus();
            ctx.status.setText(players.isEmpty()
                    ? "Aucun joueur détecté — vérifie le format du collage"
                    : "" + players.size() + (append ? " joueurs ajoutés" : " joueurs importés") + " · classés par rating");
        } catch (Exception ex) {
            ctx.status.setText("Erreur parsing : " + ex.getMessage());
        }
    }

    /** Applique le tri par défaut : colonne rating, décroissant. */
    private void sortByRating(TabContext ctx) {
        if (ctx.ratingCol == null) return;
        ctx.table.getSortOrder().setAll(ctx.ratingCol);
        ctx.ratingCol.setSortType(TableColumn.SortType.DESCENDING);
        ctx.table.sort();
    }

    // ─── Profils ──────────────────────────────────────────────────────────────────

    /**
     * Recalcule les profils CLE/SEC/DEV/GK depuis les compositions actuelles,
     * rafraîchit le tableau et sauvegarde le cache.
     * Utilisé comme callback par {@link OnzeView}.
     *
     * @param ctx contexte Mon Club
     */
    public void recomputeProfilesFromSquads(TabContext ctx) {
        ctx.profiles = lineups.recomputeProfiles(ctx.squads);
        if (ctx.table != null) ctx.table.refresh();
        // Persiste l'agencement de la formation active dans la mémoire par formation.
        ctx.squadsByFormation.put(lineups.activeFormation().name, snapshotSquads(ctx.squads));
        cache.saveAllSquads(ctx.cacheKey, ctx.squadsByFormation);
        if (clubPageView != null) clubPageView.refresh();
    }

    // ─── Boutons navbar ───────────────────────────────────────────────────────────

    private void reloadAll() {
        clubCtx.teamPlayers.clear();
        clubCtx.allPlayers.clear();
        myStaff.clear();
        loadClubCache();
        loadStaffCache();
        dashboardView.refresh(new ArrayList<>(clubCtx.filtered), new ArrayList<>(myStaff));
        if (scoutingCtx != null) {
            scoutingCtx.allPlayers.clear();
        }
    }

    private javafx.scene.Node buildNavButtons() {
        Button importBtn = new Button("Import");
        importBtn.setStyle(
            "-fx-background-color: " + Theme.ACCENT + ";"
            + "-fx-text-fill: " + Theme.BG_WINDOW + ";"
            + "-fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 6 14 6 14;"
            + "-fx-cursor: hand; -fx-border-radius: 5; -fx-background-radius: 5;"
            + "-fx-border-color: transparent;");
        importBtn.setOnAction(e -> showImportOverlay());

        javafx.scene.layout.HBox box = new javafx.scene.layout.HBox(8, buildFormationSelector(), importBtn, buildSettingsMenu());
        box.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        return box;
    }

    /** Roue crantée : menu d'options (réadapter la fenêtre…). */
    private javafx.scene.Node buildSettingsMenu() {
        Label gear = new Label("⚙");
        gear.setStyle("-fx-text-fill:" + Theme.ACCENT + ";-fx-font-size:18px;-fx-cursor:hand;-fx-padding:0 6 0 6;");

        javafx.stage.Popup popup = new javafx.stage.Popup();
        popup.setAutoHide(true);
        VBox menu = new VBox(0);
        menu.setPadding(new Insets(4));
        menu.setMinWidth(190);
        menu.setStyle("-fx-background-color:" + Theme.BG_POPUP + ";-fx-background-radius:6;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-width:1;-fx-border-radius:6;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.6),16,0,0,5);");
        menu.getChildren().add(settingsItem("Gestion des colonnes", () -> { popup.hide(); openColumnManager(gear); }));
        menu.getChildren().add(settingsItem("Réadapter la fenêtre", () -> { popup.hide(); fitWindowToScreen(); }));
        popup.getContent().add(menu);

        gear.setOnMouseClicked(e -> {
            if (popup.isShowing()) { popup.hide(); return; }
            var b = gear.localToScreen(gear.getBoundsInLocal());
            if (b != null) popup.show(gear, b.getMinX(), b.getMaxY() + 4);
        });
        return gear;
    }

    /** Contexte porteur d'un gestionnaire de colonnes pour un onglet donné ({@code null} sinon). */
    private TabContext columnCtxForTab(String name) {
        return switch (name) {
            case "Club"     -> clubCtx;
            case "Scouting" -> scoutingCtx;
            default         -> null;
        };
    }

    /** Ouvre la gestion des colonnes avec un sélecteur Joueurs / Scouting. */
    private void openColumnManager(javafx.scene.Node anchor) {
        boolean hasClub  = clubCtx     != null && clubCtx.columnManager     != null;
        boolean hasScout = scoutingCtx != null && scoutingCtx.columnManager != null;
        if (!hasClub && !hasScout) return;

        javafx.stage.Popup pop = new javafx.stage.Popup();
        pop.setAutoHide(true);

        StackPane holder = new StackPane();
        holder.setAlignment(Pos.TOP_CENTER);

        javafx.scene.control.ToggleButton bJ = colSegBtn("Joueurs");
        javafx.scene.control.ToggleButton bS = colSegBtn("Scouting");
        javafx.scene.control.ToggleGroup tg = new javafx.scene.control.ToggleGroup();
        bJ.setToggleGroup(tg); bS.setToggleGroup(tg);
        bJ.setDisable(!hasClub); bS.setDisable(!hasScout);
        Runnable showJ = () -> { if (hasClub)  holder.getChildren().setAll(clubCtx.columnManager.buildManagerPanel()); };
        Runnable showS = () -> { if (hasScout) holder.getChildren().setAll(scoutingCtx.columnManager.buildManagerPanel()); };
        bJ.setOnAction(e -> { if (bJ.isSelected()) showJ.run(); });
        bS.setOnAction(e -> { if (bS.isSelected()) showS.run(); });

        HBox seg = new HBox(6, bJ, bS);
        seg.setAlignment(Pos.CENTER);
        seg.setPadding(new Insets(4, 0, 8, 0));

        VBox panel = new VBox(0, seg, holder);
        panel.setAlignment(Pos.TOP_CENTER);

        // Onglet par défaut = écran courant si pertinent, sinon Joueurs.
        if (activeColumnCtx == scoutingCtx && hasScout) { bS.setSelected(true); showS.run(); }
        else if (hasClub) { bJ.setSelected(true); showJ.run(); }
        else { bS.setSelected(true); showS.run(); }

        pop.getContent().setAll(panel);
        var b = anchor.localToScreen(anchor.getBoundsInLocal());
        if (b != null) pop.show(anchor, b.getMaxX() - 320, b.getMaxY() + 6);
    }

    private javafx.scene.control.ToggleButton colSegBtn(String text) {
        javafx.scene.control.ToggleButton t = new javafx.scene.control.ToggleButton(text);
        t.setFocusTraversable(false);
        Runnable r = () -> t.setStyle(t.isSelected()
                ? "-fx-background-color:" + Theme.ACCENT + ";-fx-text-fill:white;-fx-font-size:11px;-fx-font-weight:bold;-fx-padding:4 16 4 16;-fx-cursor:hand;-fx-background-radius:16;"
                : "-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:11px;-fx-padding:4 16 4 16;-fx-cursor:hand;-fx-background-radius:16;");
        t.selectedProperty().addListener((o, ov, nv) -> r.run());
        r.run();
        return t;
    }

    private Label settingsItem(String text, Runnable action) {
        Label l = new Label(text);
        l.setMaxWidth(Double.MAX_VALUE);
        String base = "-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:12px;-fx-cursor:hand;-fx-padding:7 10 7 10;-fx-background-radius:4;";
        l.setStyle(base);
        l.setOnMouseEntered(e -> l.setStyle(base + "-fx-background-color:" + Theme.BG_ELEVATED + ";"));
        l.setOnMouseExited(e  -> l.setStyle(base));
        l.setOnMouseClicked(e -> action.run());
        return l;
    }

    /** Réadapte l'app : recrée la scène (relayout complet + re-maximisation), comme un redémarrage de l'UI. */
    private void fitWindowToScreen() {
        scene = null;       // force la recréation de la scène dans buildAndShow
        buildAndShow();
    }

    // ─── Sélecteur de composition ─────────────────────────────────────────────────

    private javafx.scene.Node buildFormationSelector() {
        Button btn = new Button(lineups.activeFormation().name + "  ▾");
        btn.setStyle(
            "-fx-background-color: transparent; -fx-text-fill: " + Theme.ACCENT + ";"
            + "-fx-font-size: 12px; -fx-font-weight: 600; -fx-padding: 6 12 6 12;"
            + "-fx-cursor: hand; -fx-border-color: " + Theme.ACCENT + "; -fx-border-radius: 5; -fx-background-radius: 5;");

        javafx.stage.Popup popup = new javafx.stage.Popup();
        popup.setAutoHide(true);
        VBox menu = new VBox(0);
        menu.setPadding(new Insets(4));
        menu.setStyle("-fx-background-color: " + Theme.BG_POPUP + "; -fx-background-radius: 6;"
                + "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 1; -fx-border-radius: 6;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.6), 16, 0, 0, 5);");
        for (LineupService.Formation f : lineups.formations())
            menu.getChildren().add(buildFormationRow(f, btn, popup));

        Label create = new Label("＋  Créer une compo");
        create.setMaxWidth(Double.MAX_VALUE);
        create.setStyle("-fx-text-fill: " + Theme.ACCENT + "; -fx-font-size: 12px; -fx-font-weight: bold;"
                + "-fx-cursor: hand; -fx-padding: 7 8 5 8; -fx-border-color: " + Theme.BORDER + "; -fx-border-width: 1 0 0 0;");
        create.setOnMouseClicked(ev -> { popup.hide(); openCreateFormationDialog(); });
        menu.getChildren().add(create);

        popup.getContent().add(menu);

        btn.setOnAction(e -> {
            if (popup.isShowing()) { popup.hide(); return; }
            var b = btn.localToScreen(btn.getBoundsInLocal());
            if (b != null) popup.show(btn, b.getMinX(), b.getMaxY() + 4);
        });
        return btn;
    }

    private javafx.scene.layout.HBox buildFormationRow(LineupService.Formation f,
                                                       Button selectorBtn, javafx.stage.Popup parent) {
        Label nameLbl = new Label(f.name);
        nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + "; -fx-font-size: 12px;");
        nameLbl.setMaxWidth(Double.MAX_VALUE);
        javafx.scene.layout.HBox.setHgrow(nameLbl, Priority.ALWAYS);

        Label info = new Label("ⓘ");
        info.setStyle("-fx-text-fill: " + Theme.ACCENT + "; -fx-font-size: 11px; -fx-cursor: hand;");
        javafx.stage.Popup tip = new javafx.stage.Popup();
        tip.setAutoHide(true);
        info.setOnMouseEntered(ev -> {
            tip.getContent().setAll(buildFormationTooltip(f));
            var b = info.localToScreen(info.getBoundsInLocal());
            if (b != null) tip.show(info, b.getMaxX() + 6, b.getMinY());
        });
        info.setOnMouseExited(ev -> tip.hide());

        Label edit = new Label("✎");
        edit.setStyle("-fx-text-fill: " + Theme.ACCENT + "; -fx-font-size: 12px; -fx-cursor: hand;");
        edit.setOnMouseClicked(ev -> { parent.hide(); openFormationEditor(f); ev.consume(); });

        Label del = new Label("✕");
        del.setStyle("-fx-text-fill: " + Theme.RED + "; -fx-font-size: 12px; -fx-font-weight: bold; -fx-cursor: hand;");
        del.setOnMouseClicked(ev -> { parent.hide(); deleteFormation(f.name); ev.consume(); });

        javafx.scene.layout.HBox row = new javafx.scene.layout.HBox(8, nameLbl, edit, del, info);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(5, 8, 5, 8));
        String base = "-fx-cursor: hand; -fx-background-radius: 4;";
        row.setStyle(base);
        row.setOnMouseEntered(ev -> row.setStyle(base + "-fx-background-color: " + Theme.BG_ELEVATED + ";"));
        row.setOnMouseExited(ev  -> row.setStyle(base));
        nameLbl.setOnMouseClicked(ev -> { applyFormation(f); selectorBtn.setText(f.name + "  ▾"); parent.hide(); });
        return row;
    }

    /**
     * Applique une composition : sauvegarde l'agencement de la formation courante,
     * restaure celui de la nouvelle (ou repart à vide), puis reconstruit les vues.
     */
    private void applyFormation(LineupService.Formation f) {
        String current = lineups.activeFormation().name;
        if (current.equals(f.name)) return;

        if (clubCtx != null) {
            // Mémorise le placement de la formation quittée (copie des tableaux).
            clubCtx.squadsByFormation.put(current, snapshotSquads(clubCtx.squads));

            // Charge le placement mémorisé de la formation choisie, sinon terrain vide.
            clubCtx.squads.clear();
            Map<String, Player[]> saved = clubCtx.squadsByFormation.get(f.name);
            if (saved != null) clubCtx.squads.putAll(snapshotSquads(saved));

            lineups.setActiveFormation(f);
            clubCtx.profiles = lineups.recomputeProfiles(clubCtx.squads);
            cache.saveAllSquads(clubCtx.cacheKey, clubCtx.squadsByFormation);
        } else {
            lineups.setActiveFormation(f);
        }

        if (clubCtx != null && clubCtx.onzeContainer != null)
            clubCtx.onzeContainer.getChildren().setAll(onzeView.build(clubCtx));
        if (clubPageView != null) clubPageView.refresh();
        if (clubCtx != null && clubCtx.table != null) clubCtx.table.refresh();
        if (scoutingCtx != null && scoutingCtx.table != null) scoutingCtx.table.refresh();
        if (leagueRefresh != null) leagueRefresh.run();   // met à jour le terrain du League Dashboard
    }

    /** Copie profonde d'une map match → 11 joueurs (tableaux clonés). */
    private static Map<String, Player[]> snapshotSquads(Map<String, Player[]> src) {
        Map<String, Player[]> out = new LinkedHashMap<>();
        for (var e : src.entrySet())
            out.put(e.getKey(), e.getValue() != null ? e.getValue().clone() : null);
        return out;
    }

    /** Mini-terrain montrant le placement des 11 postes d'une composition. */
    private javafx.scene.Node buildFormationTooltip(LineupService.Formation f) {
        final double W = 128, H = 182;
        javafx.scene.canvas.Canvas canvas = com.fm.assman.view.OnzeView.drawPitchCanvas(W, H);
        javafx.scene.layout.Pane overlay = new javafx.scene.layout.Pane();
        overlay.setPrefSize(W, H);
        overlay.setMouseTransparent(true);
        for (LineupService.Slot s : f.slots) {
            Label dot = new Label(s.posType());
            dot.setMinWidth(20); dot.setAlignment(Pos.CENTER);
            dot.setStyle("-fx-background-color: " + com.fm.assman.ui.Styles.posColor(s.posType())
                    + "; -fx-text-fill: white; -fx-font-size: 7px; -fx-font-weight: bold;"
                    + "-fx-background-radius: 3; -fx-padding: 1 2 1 2;");
            dot.setLayoutX(s.x() * W - 10);
            dot.setLayoutY(s.y() * H - 6);
            overlay.getChildren().add(dot);
        }
        StackPane pitch = new StackPane(canvas, overlay);
        pitch.setAlignment(Pos.TOP_LEFT);
        pitch.setMinSize(W, H); pitch.setMaxSize(W, H);

        Label title = new Label(f.name);
        title.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + "; -fx-font-size: 11px; -fx-font-weight: bold;");
        VBox box = new VBox(4, title, pitch);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(8));
        box.setStyle("-fx-background-color: " + Theme.BG_POPUP + "; -fx-background-radius: 8;"
                + "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 1; -fx-border-radius: 8;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.6), 16, 0, 0, 5);");
        return box;
    }

    // ─── Overlay import centralisé ────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private void showImportOverlay() {
        // ── En-tête ──
        Label title = new Label("Import FMRTE");
        title.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:14px;-fx-font-weight:bold;");
        HBox.setHgrow(title, Priority.ALWAYS);
        Button helpBtn = buildColumnsHelpButton();
        Button closeBtn = new Button("✕");
        closeBtn.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-font-size:16px;-fx-cursor:hand;-fx-padding:0 4;");
        HBox header = new HBox(10, title, helpBtn, closeBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(14, 16, 12, 18));
        header.setStyle("-fx-background-color:" + Theme.BG_POPUP
                + ";-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");

        // ── Table des imports (rebâtie après chaque action) ──
        VBox tableBox = new VBox();
        tableBox.setPadding(new Insets(8, 12, 12, 12));
        Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> tableBox.getChildren().setAll(buildImportGrid(refresh[0]));
        refresh[0].run();

        VBox panel = new VBox(0, header, tableBox);
        panel.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:8;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.7),24,0,0,8);");
        panel.setMaxWidth(820); panel.setPrefWidth(820);
        panel.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);   // centré H + V

        Region dim = new Region();
        dim.setStyle("-fx-background-color:rgba(0,0,0,0.6);");
        StackPane overlay = new StackPane(dim, panel);
        overlay.setAlignment(Pos.CENTER);

        EventHandler<KeyEvent>[] escH = new EventHandler[1];
        Runnable close = () -> {
            rootPane.getChildren().remove(overlay);
            Scene sc = rootPane.getScene();
            if (sc != null) sc.removeEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
        };
        escH[0] = ev -> { if (ev.getCode() == KeyCode.ESCAPE) close.run(); };
        dim.setOnMouseClicked(ev -> close.run());
        closeBtn.setOnAction(ev -> close.run());

        rootPane.getChildren().add(overlay);
        Scene sc = rootPane.getScene();
        if (sc != null) sc.addEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
    }

    // ─── Aide « Colonnes FMRTE » (icône ? → téléchargement PNG) ────────────────────

    /**
     * Ordre exact des colonnes joueurs attendues par {@link com.fm.assman.services.FmrteParser}.
     * Libellés tels qu'affichés dans FMRTE (catégorie « Players ») : la majorité vient de
     * « Search result », tandis que « Name » et « Unique Id » du club proviennent de « Club/Nation ».
     */
    private static final String[] PLAYER_COLUMNS = {
        "Inf", "Name", "Age", "Nationalities",
        "Name (Club/Nation)", "Unique Id (Club/Nation)",
        "Height", "Agreed Playing Time", "Wages", "Asking Price", "Is Injured", "Regen",
        "Professional", "Pressure", "Ambition", "Consistency", "Injury Proneness",
        "Important Matches", "Adaptability", "Dirtiness", "Aggression", "Versatility",
        "Months left (Contract)",
        "GoalKeeper", "Defender Left", "Wingback Left", "Defender Center", "Defender Right",
        "Wingback Right", "Defensive Midfielder", "Midfielder Left", "Midfielder Center",
        "Midfielder Right", "Attacking Mid. Left", "Attacking Mid. Center", "Attacking Mid. Right",
        "Striker",
        "Pace", "Acceleration", "Stamina", "Jumping", "Balance", "Strength", "Agility",
        "Natural Fitness", "Anticipation", "Workrate", "Concentration", "Determination",
        "Decisions", "Composure", "Dribbling", "Finishing", "Long Shots", "Heading", "Crossing",
        "First Touch", "Passing", "Technique", "Tackling", "Corners", "Freekicks",
        "Reflexes", "One On Ones", "Aerial Ability", "Command Of Area", "Communication",
        "Handling", "Marking", "Born", "CA", "PA", "Actual Rating",
        "Number", "Left Foot", "Right Foot"
    };

    /**
     * Ordre exact des colonnes staff attendues par {@link com.fm.assman.services.StaffParser}.
     * Libellés FMRTE (catégorie « Staff ») : « Club » et « Unique Id » proviennent de « Club/Nation ».
     */
    private static final String[] STAFF_COLUMNS = {
        "Name", "Nation Name", "License", "Job",
        "Club (Club/Nation)", "Unique Id (Club/Nation)",
        "Wages", "Months left (Contract)",
        "Working With Youngsters", "Judging CA", "Judging PA", "Physiotherapy", "Sports science",
        "Attacking - Tactical", "Attacking - Technical", "Possession - Tactical",
        "Possession - Technical", "Defending - Tactical", "Defending - Technical",
        "Quickness", "Strength", "GK - Handling & Distribution", "GK - Shot Stopping",
        "Set Pieces - Overall",
        "Chairperson", "Assistant Manager", "Coach", "Data Analyst", "Director Of Football",
        "Goalkeeping Coach", "Fitness Coach", "Loan Manager", "Head Of Youth Development",
        "Manager", "Physio", "Scout", "Set Piece Coach", "Sports Scientist",
        "Technical Director", "Professional"
    };

    /** Bouton « ? » de l'en-tête import : déplie au survol un menu de téléchargement des colonnes. */
    private Button buildColumnsHelpButton() {
        Button btn = new Button("?");
        btn.setStyle(helpBtnStyle(false));
        javafx.stage.Popup popup = new javafx.stage.Popup();
        popup.setAutoHide(true);
        Runnable show = () -> {
            if (popup.isShowing()) return;
            popup.getContent().setAll(buildColumnsHelpPanel(popup));
            var b = btn.localToScreen(btn.getBoundsInLocal());
            popup.show(btn, b.getMaxX() - 260, b.getMaxY() + 6);
        };
        btn.setOnMouseEntered(e -> { btn.setStyle(helpBtnStyle(true)); show.run(); });
        btn.setOnMouseExited(e -> btn.setStyle(helpBtnStyle(false)));
        btn.setOnAction(e -> show.run());
        return btn;
    }

    private static String helpBtnStyle(boolean hover) {
        return "-fx-background-color:" + (hover ? Theme.ACCENT : Theme.ACCENT + "30") + ";"
                + "-fx-text-fill:" + (hover ? "white" : Theme.ACCENT) + ";"
                + "-fx-font-size:12px;-fx-font-weight:bold;-fx-cursor:hand;"
                + "-fx-min-width:20;-fx-min-height:20;-fx-background-radius:100;-fx-padding:0 6;";
    }

    private Node buildColumnsHelpPanel(javafx.stage.Popup popup) {
        Label title = new Label("Colonnes");
        title.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:12px;-fx-font-weight:bold;");
        Label hint = new Label("Liste des colonnes à configurer dans FMRTE (PNG).");
        hint.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;");

        VBox panel = new VBox(8, title, hint,
                colsHelpRow("JOUEURS", () -> {
                    popup.hide();
                    downloadColumnsPng("Colonnes FMRTE — Joueurs",
                            "Catégorie « Players » : à configurer dans « Search result » + « Club/Nation » "
                          + "(« Name » et « Unique Id » du club). Ordre exact, séparateur tabulation.",
                            "FMRTE_colonnes_joueurs", PLAYER_COLUMNS);
                }),
                colsHelpRow("STAFF", () -> {
                    popup.hide();
                    downloadColumnsPng("Colonnes FMRTE — Staff",
                            "Catégorie « Staff » : à configurer dans « Search result » + « Club/Nation » "
                          + "(« Club » et « Unique Id »). Ordre exact, séparateur tabulation.",
                            "FMRTE_colonnes_staff", STAFF_COLUMNS);
                }),
                colsHelpRow("POIDS SCORING", () -> {
                    popup.hide();
                    saveAsPng(weightsImageNode(), "FM26_poids_scoring");
                }));
        panel.setPadding(new Insets(12, 14, 12, 14));
        panel.setMinWidth(260);
        panel.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:8;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:8;-fx-border-width:1;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.6),18,0,0,6);");
        return panel;
    }

    private HBox colsHelpRow(String label, Runnable onDownload) {
        Label l = new Label(label);
        l.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;-fx-font-weight:bold;");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button dl = new Button("⤓ PNG");
        dl.setStyle("-fx-background-color:" + Theme.ACCENT + "30;-fx-text-fill:" + Theme.ACCENT + ";"
                + "-fx-font-size:11px;-fx-font-weight:600;-fx-padding:4 12 4 12;-fx-cursor:hand;-fx-background-radius:20;");
        dl.setOnAction(e -> onDownload.run());
        HBox row = new HBox(10, l, sp, dl);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** Rend la liste des colonnes en image et propose de l'enregistrer en PNG. */
    private void downloadColumnsPng(String heading, String note, String fileBase, String[] cols) {
        saveAsPng(columnsImageNode(heading, note, cols), fileBase);
    }

    /** Capture un nœud en image et propose de l'enregistrer en PNG. */
    private void saveAsPng(Region node, String fileBase) {
        new javafx.scene.Scene(new javafx.scene.Group(node));   // contexte CSS/layout hors-scène
        node.applyCss();
        node.autosize();
        node.layout();

        javafx.scene.SnapshotParameters sp = new javafx.scene.SnapshotParameters();
        sp.setFill(javafx.scene.paint.Color.web(Theme.BG_ELEVATED));
        javafx.scene.image.WritableImage img = node.snapshot(sp, null);

        javafx.stage.FileChooser fc = new javafx.stage.FileChooser();
        fc.setInitialFileName(fileBase + ".png");
        fc.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Image PNG", "*.png"));
        java.io.File file = fc.showSaveDialog(stage);
        if (file == null) return;
        if (!file.getName().toLowerCase().endsWith(".png"))
            file = new java.io.File(file.getParentFile(), file.getName() + ".png");
        try {
            writePng(img, file);
        } catch (java.io.IOException ignored) { /* enregistrement annulé/échoué */ }
    }

    /** Construit le visuel (titre + colonnes numérotées en 3 colonnes) à capturer. */
    private Region columnsImageNode(String heading, String note, String[] cols) {
        Label h = new Label(heading);
        h.setStyle("-fx-text-fill:#ffffff;-fx-font-size:18px;-fx-font-weight:bold;");
        Label sub = new Label(note);
        sub.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:11px;");

        int perCol = (int) Math.ceil(cols.length / 3.0);
        HBox columns = new HBox(30);
        for (int start = 0; start < cols.length; start += perCol) {
            VBox colBox = new VBox(4);
            for (int k = start; k < Math.min(start + perCol, cols.length); k++) {
                Label idx = new Label(String.format("%2d", k + 1));
                idx.setMinWidth(22);
                idx.setStyle("-fx-text-fill:" + Theme.ACCENT + ";-fx-font-size:12px;-fx-font-weight:bold;");
                Label name = new Label(cols[k]);
                name.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:12px;");
                HBox line = new HBox(6, idx, name);
                line.setAlignment(Pos.CENTER_LEFT);
                colBox.getChildren().add(line);
            }
            columns.getChildren().add(colBox);
        }
        VBox content = new VBox(16, h, sub, columns);
        content.setPadding(new Insets(24));
        content.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";");
        return content;
    }

    private static void writePng(javafx.scene.image.WritableImage img, java.io.File file) throws java.io.IOException {
        System.setProperty("java.awt.headless", "true");   // écriture d'image sans contexte AWT visible
        int w = (int) img.getWidth(), h = (int) img.getHeight();
        java.awt.image.BufferedImage bimg =
                new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        javafx.scene.image.PixelReader pr = img.getPixelReader();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                bimg.setRGB(x, y, pr.getArgb(x, y));
        javax.imageio.ImageIO.write(bimg, "png", file);
    }

    // ─── Poids FM26 Scoring System (image de référence, format éditeur FMRTE) ───────

    /** Poids d'un attribut par profil (0 = non pondéré). */
    private record WAttr(String name, int gk, int dcbu, int oth) {}
    private record WSection(String title, java.util.List<WAttr> attrs) {}

    private static final java.util.List<WSection> WEIGHTS = java.util.List.of(
        new WSection("Goal Keeper", java.util.List.of(
            new WAttr("Aerial Ability", 56, 0, 0), new WAttr("Command of Area", 48, 0, 0),
            new WAttr("Communication", 0, 0, 0),  new WAttr("Eccentricity", 0, 0, 0),
            new WAttr("Handling", 0, 0, 0),        new WAttr("Kicking", 0, 0, 0),
            new WAttr("One on Ones", 0, 0, 0),     new WAttr("Reflexes", 44, 0, 0),
            new WAttr("Rushing Out", 0, 0, 0),     new WAttr("Tendency to Punch", 0, 0, 0),
            new WAttr("Throwing", 0, 0, 0))),
        new WSection("Technical", java.util.List.of(
            new WAttr("Corners", 0, 0, 0),    new WAttr("Crossing", 0, 0, 0),
            new WAttr("Dribbling", 0, 52, 52), new WAttr("Finishing", 0, 0, 0),
            new WAttr("First Touch", 52, 0, 0), new WAttr("Freekicks", 0, 0, 0),
            new WAttr("Heading", 0, 0, 0),    new WAttr("Long Shots", 0, 0, 0),
            new WAttr("Longthrows", 0, 0, 0), new WAttr("Marking", 0, 0, 0),
            new WAttr("Passing", 0, 0, 0),    new WAttr("Penalty Taking", 0, 0, 0),
            new WAttr("Tackling", 0, 0, 0),   new WAttr("Technique", 52, 0, 0))),
        new WSection("Mental", java.util.List.of(
            new WAttr("Aggression", 0, 44, 44),  new WAttr("Anticipation", 0, 52, 52),
            new WAttr("Bravery", 0, 0, 0),       new WAttr("Composure", 0, 44, 44),
            new WAttr("Concentration", 52, 52, 52), new WAttr("Decisions", 0, 0, 0),
            new WAttr("Determination", 52, 56, 56), new WAttr("Flair", 0, 0, 0),
            new WAttr("Leadership", 0, 0, 0),    new WAttr("Off The Ball", 0, 0, 0),
            new WAttr("Positioning", 0, 0, 0),   new WAttr("Teamwork", 0, 0, 0),
            new WAttr("Vision", 0, 0, 0),        new WAttr("Workrate", 0, 44, 44))),
        new WSection("Physical", java.util.List.of(
            new WAttr("Acceleration", 52, 60, 60), new WAttr("Agility", 56, 40, 40),
            new WAttr("Balance", 0, 48, 48),       new WAttr("Jumping", 56, 68, 52),
            new WAttr("Natural Fitness", 48, 48, 48), new WAttr("Pace", 52, 60, 60),
            new WAttr("Stamina", 0, 52, 52),       new WAttr("Strength", 0, 0, 0),
            new WAttr("Left Foot", 0, 0, 0),       new WAttr("Right Foot", 0, 0, 0))),
        new WSection("Personality", java.util.List.of(
            new WAttr("Adaptability", 0, 0, 0), new WAttr("Ambition", 0, 0, 0),
            new WAttr("Controversy", 0, 0, 0),  new WAttr("Loyalty", 0, 0, 0),
            new WAttr("Pressure", 52, 52, 52),  new WAttr("Professional", 52, 52, 52),
            new WAttr("Sportsmanship", 0, 0, 0), new WAttr("Temperament", 0, 0, 0))),
        new WSection("Hidden", java.util.List.of(
            new WAttr("Consistency", 52, 52, 52), new WAttr("Dirtiness", 0, 0, 0),
            new WAttr("Important Matches", 52, 52, 52), new WAttr("Injury Proneness", 0, 0, 0),
            new WAttr("Versatility", 0, 0, 0)))
    );

    private WSection wsection(String title) {
        return WEIGHTS.stream().filter(s -> s.title().equals(title)).findFirst().orElseThrow();
    }

    /** Image des poids FM26 (format éditeur FMRTE), 3 colonnes : GK · DC/BU · OTHERS. */
    private Region weightsImageNode() {
        Label h = new Label("Poids FM26 Scoring System — par profil");
        h.setStyle("-fx-text-fill:#ffffff;-fx-font-size:18px;-fx-font-weight:bold;");
        Label sub = new Label("Colonnes : GK · DC/BU (Target Man = BU) · OTHERS.  Vide = poids 0.");
        sub.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:11px;");

        HBox cols = new HBox(20,
                new VBox(14, weightSection(wsection("Goal Keeper")), weightSection(wsection("Personality"))),
                new VBox(14, weightSection(wsection("Technical"))),
                new VBox(14, weightSection(wsection("Mental"))),
                new VBox(14, weightSection(wsection("Physical")), weightSection(wsection("Hidden"))));
        cols.setAlignment(Pos.TOP_LEFT);

        VBox content = new VBox(16, h, sub, cols);
        content.setPadding(new Insets(24));
        content.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";");
        return content;
    }

    private VBox weightSection(WSection s) {
        Label title = new Label(s.title());
        title.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(title, Priority.ALWAYS);
        title.setStyle("-fx-text-fill:#ffffff;-fx-font-size:12px;-fx-font-weight:bold;");
        HBox header = new HBox(6, title, colHead("GK"), colHead("DC/BU"), colHead("OTH"));
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(0, 0, 5, 0));
        header.setStyle("-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");

        VBox panel = new VBox(2, header);
        for (WAttr a : s.attrs()) panel.getChildren().add(weightRow(a));
        panel.setPadding(new Insets(8, 10, 8, 12));
        panel.setMinWidth(310);
        panel.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";-fx-background-radius:8;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:8;-fx-border-width:1;");
        return panel;
    }

    private HBox weightRow(WAttr a) {
        Label name = new Label(a.name());
        name.setMaxWidth(Double.MAX_VALUE); HBox.setHgrow(name, Priority.ALWAYS);
        name.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;");
        HBox row = new HBox(6, name, weightCell(a.gk()), weightCell(a.dcbu()), weightCell(a.oth()));
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(1, 0, 1, 0));
        return row;
    }

    private static Label colHead(String text) {
        Label l = new Label(text);
        l.setMinWidth(42); l.setAlignment(Pos.CENTER);
        l.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:9px;-fx-font-weight:bold;");
        return l;
    }

    private static Label weightCell(int v) {
        Label l = new Label(v > 0 ? String.valueOf(v) : "·");
        l.setMinWidth(42); l.setAlignment(Pos.CENTER);
        l.setStyle("-fx-font-size:11px;-fx-font-weight:bold;-fx-text-fill:"
                + (v > 0 ? Theme.ACCENT : Theme.TEXT_MUTED) + ";");
        return l;
    }

    /** Un import affiché dans la table : type, source, contenu, comptage, actions. */
    /**
     * Importe la couleur du club (accent) depuis le presse-papier. Accepte le HEX avec
     * ou sans « # », en RGB (6 chiffres) ou ARGB (8 chiffres, ex. {@code FF4730B8} où
     * {@code FF} est l'alpha) — l'alpha de tête est retiré car JavaFX attend du RGB.
     */
    private void importClubColorFromClipboard() {
        var cb = javafx.scene.input.Clipboard.getSystemClipboard();
        String raw = cb.hasString() ? cb.getString() : null;
        if (raw == null) return;
        String hex = raw.trim().toUpperCase();
        if (hex.startsWith("#")) hex = hex.substring(1);
        if (!hex.matches("[0-9A-F]{6}|[0-9A-F]{8}")) return;   // format invalide → ignoré
        if (hex.length() == 8) hex = hex.substring(2);          // ARGB → on retire l'alpha
        String accent = "#" + hex;
        var settings = new java.util.HashMap<>(cache.loadSettings("theme"));
        settings.put("accent", accent);
        cache.saveSettings("theme", settings);
        Theme.setAccent(accent);
        buildAndShow();   // reconstruit la scène → accent appliqué partout immédiatement
    }

    /** Réinitialise la couleur du club (accent par défaut), appliqué immédiatement. */
    private void deleteClubColor() {
        var settings = new java.util.HashMap<>(cache.loadSettings("theme"));
        settings.remove("accent");
        cache.saveSettings("theme", settings);
        Theme.setAccent(null);
        buildAndShow();
    }

    /** Importe (référence) le dossier des logos de clubs via un sélecteur de dossier. */
    private void importLogosFolder() {
        javafx.stage.DirectoryChooser dc = new javafx.stage.DirectoryChooser();
        dc.setTitle("Choisir le dossier des logos de clubs (fichiers <id>.png)");
        javafx.stage.Window owner = rootPane.getScene() != null ? rootPane.getScene().getWindow() : null;
        java.io.File dir = dc.showDialog(owner);
        if (dir != null && dir.isDirectory()) {
            var settings = new java.util.HashMap<>(cache.loadSettings("logos"));
            settings.put("dir", dir.getAbsolutePath());   // chemin référencé, pas de copie
            cache.saveSettings("logos", settings);
            com.fm.assman.services.ClubLogos.setDir(cache.logosDir());
            refreshAfterLogosChange();
        }
    }

    /** Oublie le dossier des logos. */
    private void deleteLogosFolder() {
        var settings = new java.util.HashMap<>(cache.loadSettings("logos"));
        settings.remove("dir");
        cache.saveSettings("logos", settings);
        com.fm.assman.services.ClubLogos.setDir(null);
        refreshAfterLogosChange();
    }

    /** Rafraîchit les vues qui affichent des logos après (dé)configuration du dossier. */
    private void refreshAfterLogosChange() {
        if (clubCtx     != null) clubCtx.table.refresh();
        if (scoutingCtx != null) scoutingCtx.table.refresh();
        if (leagueRefresh != null) leagueRefresh.run();
        navSearchBar.setClubLogoId(detectMyClubId(), detectMyTeamName());
    }

    /** Id de mon club (celui du nom d'équipe détecté). */
    /** Id de mon club = id le plus présent dans l'import des joueurs du club. */
    private String detectMyClubId() {
        if (clubCtx == null) return null;
        return mostFrequent(clubCtx.allPlayers.stream()
                .filter(p -> p.clubId != null && !p.clubId.isBlank())
                .map(p -> p.clubId));
    }

    /** Nombre de fichiers .png dans le dossier de logos configuré (0 si absent). */
    private int logosFolderCount() {
        String dir = cache.logosDir();
        if (dir == null) return 0;
        String[] names = new java.io.File(dir).list((d, n) -> n.toLowerCase().endsWith(".png"));
        return names != null ? names.length : 0;
    }

    private record ImportRow(String type, String source, String content, String cacheKey,
                             java.util.function.IntSupplier count, Runnable doImport, Runnable doDelete) {}

    /** Construit la table des imports. {@code refresh} est rappelé après import/suppression. */
    private Node buildImportGrid(Runnable refresh) {
        // ── Joueurs ──
        List<ImportRow> joueurs = new ArrayList<>();
        for (String[] team : CLUB_TEAMS) {
            String name = team[0], key = team[1];
            joueurs.add(new ImportRow("Joueurs", "Mon Club", teamContentLabel(name), key,
                    () -> clubCtx.teamPlayers.getOrDefault(name, List.of()).size(),
                    () -> importTeamFromClipboard(name, key, clubCtx),
                    () -> deleteClubTeam(name, key)));
        }
        joueurs.add(new ImportRow("Joueurs", "Base de donnée", "Scout", "scouting",
                () -> scoutingCtx != null ? scoutingCtx.allPlayers.size() : 0,
                () -> { if (scoutingCtx != null) importFromClipboard(scoutingCtx, true); },
                this::deleteScouting));

        // ── Joueurs - Ligue (analyse concurrentielle) ──
        List<ImportRow> joueursLigue = new ArrayList<>();
        joueursLigue.add(new ImportRow("Joueurs - Ligue", "Base de donnée", "Ligue", "league",
                () -> leagueCtx != null ? leagueCtx.allPlayers.size() : 0,
                () -> { if (leagueCtx != null) importFromClipboard(leagueCtx); },
                this::deleteLeague));
        joueursLigue.add(new ImportRow("Joueurs - Ligue", "Base de donnée", "Ligue des Champions", "ldc",
                () -> leagueCtx2 != null ? leagueCtx2.allPlayers.size() : 0,
                () -> { if (leagueCtx2 != null) importFromClipboard(leagueCtx2); },
                this::deleteLdc));
        joueursLigue.add(new ImportRow("Joueurs - Ligue", "Base de donnée", "World", "world",
                () -> worldCtx != null ? worldCtx.allPlayers.size() : 0,
                () -> { if (worldCtx != null) importFromClipboard(worldCtx); },
                this::deleteWorld));

        // ── Staff ──
        List<ImportRow> staff = new ArrayList<>();
        staff.add(new ImportRow("Staff", "Mon Club", "Tous", "staff-my",
                () -> myStaff.size(), () -> importStaffFromClipboard(true), () -> deleteStaff(true)));
        staff.add(new ImportRow("Staff", "Base de donnée", "Scout", "staff-db",
                () -> dbStaff.size(), () -> importStaffFromClipboard(false), () -> deleteStaff(false)));

        // ── Club : couleur (accent) + logo ──
        List<ImportRow> club = new ArrayList<>();
        club.add(new ImportRow("Club", "Mon Club", "Couleur", "theme",
                () -> cache.loadSettings("theme").get("accent") != null ? 1 : 0,
                this::importClubColorFromClipboard, this::deleteClubColor));
        club.add(new ImportRow("Club", "Base de donnée", "Logos Path", "logos-dir",
                this::logosFolderCount,
                this::importLogosFolder, this::deleteLogosFolder));

        VBox sections = new VBox(16,
                buildImportSection("Joueurs",        joueurs,      refresh),
                buildImportSection("Joueurs - Ligue & World", joueursLigue, refresh),
                buildImportSection("Staff",          staff,        refresh),
                buildImportSection("Club",           club,         refresh));
        sections.setMaxWidth(Double.MAX_VALUE);
        return sections;
    }

    /** Une section de la fenêtre d'import (un type) : titre + table (sans colonne Type). */
    private VBox buildImportSection(String type, List<ImportRow> rows, Runnable refresh) {
        Label title = new Label(type.toUpperCase());
        title.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:11px;-fx-font-weight:bold;-fx-padding:0 0 2 2;");

        javafx.scene.layout.GridPane g = new javafx.scene.layout.GridPane();
        g.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";-fx-background-radius:6;");
        g.setMaxWidth(Double.MAX_VALUE);
        double[] pct = {20, 26, 18, 22, 14};   // Source · Contenu · Nombre d'entrées · Dernier import · Actions
        for (double p : pct) {
            javafx.scene.layout.ColumnConstraints cc = new javafx.scene.layout.ColumnConstraints();
            cc.setPercentWidth(p); cc.setHgrow(Priority.ALWAYS); cc.setFillWidth(true);
            g.getColumnConstraints().add(cc);
        }
        String[] heads = {"Source", "Contenu", "Nombre d'entrées", "Dernier import", ""};
        for (int c = 0; c < heads.length; c++) g.add(impHead(heads[c]), c, 0);

        int r = 1;
        for (ImportRow row : rows) {
            int n = row.count().getAsInt();
            String date = switch (row.cacheKey()) {
                case "theme"     -> cache.fileDate("theme-settings.json");
                case "logos-dir" -> cache.fileDate("logos-settings.json");
                default          -> cache.exportDate(row.cacheKey());
            };
            boolean logosRow = "logos-dir".equals(row.cacheKey());

            HBox  sourceC  = badgeCell(row.source(), sourceColor(row.source()));
            Label contentC = impCell(row.content().toUpperCase(), Pos.CENTER, Theme.TEXT_PRIMARY);
            if (logosRow) contentC.setStyle(contentC.getStyle() + "-fx-font-weight:bold;");
            Label nbC   = impCell(n > 0 ? String.valueOf(n) : "—", Pos.CENTER, n > 0 ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);
            Label dateC = impCell(date != null ? date : "—", Pos.CENTER, Theme.TEXT_MUTED);
            HBox  actC  = impActions(row.doImport(), row.doDelete(), n > 0, refresh);

            g.add(sourceC, 0, r);
            g.add(contentC, 1, r);
            g.add(nbC, 2, r);
            g.add(dateC, 3, r);
            g.add(actC, 4, r);
            r++;
        }
        return new VBox(6, title, g);
    }

    private static String sourceColor(String source) {
        return "Mon Club".equals(source) ? Theme.GREEN : Theme.ORANGE;
    }

    /** Cellule badge (chip coloré centré). */
    private static HBox badgeCell(String text, String color) {
        Label chip = new Label(text.toUpperCase());
        chip.setStyle("-fx-font-size:11px;-fx-font-weight:bold;-fx-text-fill:" + color + ";"
                + "-fx-background-color:" + color + "22;-fx-border-color:" + color + "77;"
                + "-fx-border-width:1;-fx-border-radius:4;-fx-background-radius:4;-fx-padding:1 9 1 9;");
        HBox box = new HBox(chip);
        box.setMaxWidth(Double.MAX_VALUE); box.setMaxHeight(Double.MAX_VALUE);
        box.setAlignment(Pos.CENTER);
        box.setStyle("-fx-padding:6 8 6 8;-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");
        return box;
    }

    private static String teamContentLabel(String teamName) {
        return switch (teamName) {
            case "Seniors"             -> "Senior";
            case "U21"                 -> "Réserve/U21";
            case "Centre de Formation" -> "Youth Intake";
            default                    -> teamName;   // U19…
        };
    }

    private static Label impHead(String text) {
        Label l = new Label(text);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(Pos.CENTER);
        l.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;-fx-font-weight:bold;"
                + "-fx-padding:6 8 6 8;-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");
        return l;
    }

    private static Label impCell(String text, Pos align, String color) {
        Label l = new Label(text);
        l.setMaxWidth(Double.MAX_VALUE); l.setMaxHeight(Double.MAX_VALUE);
        l.setAlignment(align);
        l.setStyle("-fx-text-fill:" + color + ";-fx-font-size:12px;-fx-padding:8 8 8 8;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");
        return l;
    }

    private HBox impActions(Runnable doImport, Runnable doDelete, boolean hasData, Runnable refresh) {
        Button imp = new Button("↓");
        imp.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";-fx-text-fill:" + Theme.ACCENT + ";-fx-font-size:14px;"
                + "-fx-font-weight:bold;-fx-cursor:hand;-fx-background-radius:4;-fx-padding:1 11 1 11;"
                + "-fx-border-color:" + Theme.ACCENT + ";-fx-border-width:1;-fx-border-radius:4;");
        imp.setTooltip(new javafx.scene.control.Tooltip("Importer depuis le presse-papier"));
        imp.setOnAction(e -> { doImport.run(); refresh.run(); });

        HBox box = new HBox(6, imp);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Double.MAX_VALUE); box.setMaxHeight(Double.MAX_VALUE);
        box.setStyle("-fx-padding:5 8 5 8;-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");

        if (hasData) {
            Button clear = new Button("✕");
            clear.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.RED
                    + ";-fx-font-size:13px;-fx-font-weight:bold;-fx-cursor:hand;-fx-background-radius:4;"
                    + "-fx-border-color:" + Theme.RED + "66;-fx-border-radius:4;-fx-padding:1 9 1 9;");
            clear.setTooltip(new javafx.scene.control.Tooltip("Effacer cet import"));
            clear.setOnAction(e -> { doDelete.run(); refresh.run(); });
            box.getChildren().add(clear);
        }
        return box;
    }

    private void deleteClubTeam(String teamName, String teamKey) {
        clubCtx.teamPlayers.remove(teamName);
        rebuildClubPlayers(clubCtx);
        cache.deleteExport(teamKey);
        if (clubCtx.onzeContainer != null)
            clubCtx.onzeContainer.getChildren().setAll(onzeView.build(clubCtx));
        syncYouthIntake();
        dashboardView.refresh(new ArrayList<>(clubCtx.filtered), new ArrayList<>(myStaff));
        clubCtx.status.setText(buildClubStatus(clubCtx));
    }

    private void deleteScouting() {
        if (scoutingCtx == null) return;
        scoutingCtx.allPlayers.clear();
        cache.deleteExport("scouting");
        scoutingCtx.status.setText("Aucun joueur importé");
    }

    private void deleteLeague() {
        if (leagueCtx == null) return;
        leagueCtx.allPlayers.clear();
        cache.deleteExport("league");
    }

    private void deleteLdc() {
        if (leagueCtx2 == null) return;
        leagueCtx2.allPlayers.clear();
        cache.deleteExport("ldc");
    }

    private void deleteWorld() {
        if (worldCtx == null) return;
        worldCtx.allPlayers.clear();
        cache.deleteExport("world");
    }

    private void deleteStaff(boolean isMy) {
        if (isMy) { myStaff.clear(); cache.deleteExport("staff-my"); }
        else      { dbStaff.clear(); cache.deleteExport("staff-db"); }
        applyInterestedFlags();
        refreshStaffView();
    }

    private String buildStaffStatus() {
        if (myStaff.isEmpty() && dbStaff.isEmpty()) return "Aucun staffeur importé";
        StringBuilder sb = new StringBuilder();
        if (!myStaff.isEmpty())        sb.append("Mon Staff : ").append(myStaff.size());
        if (!dbStaff.isEmpty())        { if (sb.length() > 0) sb.append("  ·  "); sb.append("DB : ").append(dbStaff.size()); }
        if (!interestedNames.isEmpty()) sb.append("  ·  ").append(interestedNames.size());
        return "" + sb;
    }

    // ─── Utilitaires ─────────────────────────────────────────────────────────────

    private static Button styledButton(String text, String color) {
        Button btn = new Button(text);
        btn.setStyle("-fx-background-color: " + color + "; "
                + "-fx-text-fill: white; -fx-font-weight: bold; "
                + "-fx-padding: 6 14 6 14; -fx-cursor: hand;");
        return btn;
    }

    private static void applyDarkTheme(Scene scene) {
        scene.getRoot().setStyle(
                "-fx-base: "                       + Theme.BG_WINDOW    + "; "
                + "-fx-control-inner-background: " + Theme.BG_PRIMARY   + "; "
                + "-fx-control-inner-background-alt: " + Theme.BG_SECONDARY + "; "
                + "-fx-text-fill: "                + Theme.TEXT_PRIMARY + "; "
                + "-fx-accent: "                   + Theme.ACCENT       + ";");
    }

    // ─── Éditeur de composition ──────────────────────────────────────────────────

    private static final double EDIT_SLOT_W = 42, EDIT_SLOT_H = 26;

    /** Charge les compositions personnalisées depuis le cache, applique et masque les supprimées. */
    private void loadCustomFormations() {
        for (var e : cache.loadSettings("formations").entrySet()) {
            List<LineupService.Slot> slots = decodeSlots(e.getValue());
            if (slots.size() == 11)
                lineups.replaceFormation(LineupService.Formation.of(e.getKey(), slots));
        }
        for (String name : cache.loadSettings("formations-hidden").keySet())
            lineups.removeFormation(name);
    }

    private static List<LineupService.Slot> decodeSlots(String enc) {
        List<LineupService.Slot> out = new ArrayList<>();
        if (enc == null) return out;
        for (String part : enc.split(";")) {
            String[] t = part.split(",");
            if (t.length == 3) {
                try { out.add(new LineupService.Slot(t[0], Double.parseDouble(t[1]), Double.parseDouble(t[2]))); }
                catch (NumberFormatException ignored) {}
            }
        }
        return out;
    }

    private static String encodeSlots(List<LineupService.Slot> slots) {
        StringBuilder sb = new StringBuilder();
        for (LineupService.Slot s : slots) {
            if (sb.length() > 0) sb.append(';');
            sb.append(s.posType()).append(',')
              .append(String.format(java.util.Locale.US, "%.3f", s.x())).append(',')
              .append(String.format(java.util.Locale.US, "%.3f", s.y()));
        }
        return sb.toString();
    }

    private void saveCustomFormation(String name, List<LineupService.Slot> slots) {
        var saved = new java.util.HashMap<>(cache.loadSettings("formations"));
        saved.put(name, encodeSlots(slots));
        cache.saveSettings("formations", saved);
        // si la compo avait été masquée (supprimée), on la ré-affiche
        var hidden = new java.util.HashMap<>(cache.loadSettings("formations-hidden"));
        if (hidden.remove(name) != null) cache.saveSettings("formations-hidden", hidden);
        lineups.replaceFormation(LineupService.Formation.of(name, slots));
        buildAndShow();   // applique la nouvelle compo partout
    }

    /** Supprime une composition (compo créée ou défaut) ; persiste la suppression. */
    private void deleteFormation(String name) {
        if (lineups.formations().size() <= 1) return;   // toujours garder au moins une compo
        var saved = new java.util.HashMap<>(cache.loadSettings("formations"));
        saved.remove(name);
        cache.saveSettings("formations", saved);
        var hidden = new java.util.HashMap<>(cache.loadSettings("formations-hidden"));
        hidden.put(name, "1");   // masquée (persiste, même pour un défaut)
        cache.saveSettings("formations-hidden", hidden);
        lineups.removeFormation(name);
        buildAndShow();
    }

    /** Retire l'entrée d'une compo en cache (renommage) sans la masquer. */
    private void removeFormationEntry(String name) {
        var saved = new java.util.HashMap<>(cache.loadSettings("formations"));
        saved.remove(name);
        cache.saveSettings("formations", saved);
        LineupService.Formation def = null;
        for (LineupService.Formation d : LineupService.FORMATIONS) if (d.name.equals(name)) { def = d; break; }
        if (def != null) lineups.replaceFormation(def);   // compo par défaut → réinitialisée
        else lineups.removeFormation(name);               // compo créée → retirée
    }

    /** Dialogue de création d'une composition (saisie du nom), puis ouverture de l'éditeur. */
    private void openCreateFormationDialog() {
        Label title = new Label("Nouvelle composition");
        title.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:" + Theme.TEXT_WHITE + ";");
        TextField nameField = new TextField();
        nameField.setPromptText("Nom (ex. 4-3-3 DM)");
        nameField.setPrefWidth(240);
        nameField.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-text-fill:" + Theme.TEXT_PRIMARY
                + ";-fx-prompt-text-fill:" + Theme.TEXT_MUTED + ";-fx-background-radius:6;-fx-padding:6 10 6 10;");
        Button ok = new Button("Créer");
        ok.setStyle("-fx-background-color:" + Theme.ACCENT + ";-fx-text-fill:" + Theme.BG_WINDOW
                + ";-fx-font-weight:bold;-fx-padding:6 16 6 16;-fx-cursor:hand;-fx-background-radius:5;");
        Button cancel = new Button("Annuler");
        cancel.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-padding:6 16 6 16;-fx-cursor:hand;-fx-background-radius:5;");
        HBox btns = new HBox(8, cancel, ok); btns.setAlignment(Pos.CENTER_RIGHT);

        VBox panel = new VBox(12, title, nameField, btns);
        panel.setPadding(new Insets(18));
        panel.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        panel.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.65),24,0,0,6);");
        Region dim = new Region(); dim.setStyle("-fx-background-color:rgba(0,0,0,0.68);");
        StackPane overlay = new StackPane(dim, panel); overlay.setAlignment(Pos.CENTER);
        Runnable close = () -> rootPane.getChildren().remove(overlay);
        dim.setOnMouseClicked(e -> close.run());
        cancel.setOnAction(e -> close.run());
        Runnable create = () -> {
            String name = nameField.getText() == null ? "" : nameField.getText().trim();
            if (name.isEmpty()) return;
            close.run();
            openFormationEditor(LineupService.Formation.of(name,
                    new ArrayList<>(LineupService.FORMATIONS.get(0).slots)));
        };
        ok.setOnAction(e -> create.run());
        nameField.setOnAction(e -> create.run());
        rootPane.getChildren().add(overlay);
        nameField.requestFocus();
    }

    /** Fenêtre modale d'édition d'une composition : glisser pour déplacer, cliquer pour changer le poste. */
    private record Anchor(double x, double y, String pos) {}

    /** Emplacements d'ancrage du terrain : un poste glissé s'y aimante (poste auto-attribué). */
    private static final java.util.List<Anchor> ANCHORS = java.util.List.of(
        new Anchor(0.50, 0.90, "GB"),
        new Anchor(0.10, 0.70, "DG"), new Anchor(0.30, 0.71, "DC"), new Anchor(0.50, 0.72, "DC"),
        new Anchor(0.70, 0.71, "DC"), new Anchor(0.90, 0.70, "DD"),
        new Anchor(0.07, 0.58, "DLG"), new Anchor(0.93, 0.58, "DLD"),
        new Anchor(0.35, 0.55, "MDC"), new Anchor(0.50, 0.56, "MDC"), new Anchor(0.65, 0.55, "MDC"),
        new Anchor(0.12, 0.44, "MG"), new Anchor(0.32, 0.45, "MC"), new Anchor(0.50, 0.46, "MC"),
        new Anchor(0.68, 0.45, "MC"), new Anchor(0.88, 0.44, "MD"),
        new Anchor(0.15, 0.31, "AG"), new Anchor(0.50, 0.32, "MOC"), new Anchor(0.85, 0.31, "AD"),
        new Anchor(0.35, 0.13, "BU"), new Anchor(0.50, 0.13, "BU"), new Anchor(0.65, 0.13, "BU")
    );

    private static String markerStyle(boolean hot) {
        return "-fx-background-radius:100;-fx-border-radius:100;-fx-border-width:2;"
            + (hot ? "-fx-background-color:" + Theme.ACCENT + "55;-fx-border-color:" + Theme.ACCENT + ";"
                   : "-fx-background-color:rgba(255,255,255,0.05);-fx-border-color:rgba(255,255,255,0.30);");
    }

    /** Fenêtre modale d'édition : glisse un emplacement, il s'aimante à l'ancrage le plus proche. */
    @SuppressWarnings("unchecked")
    private void openFormationEditor(LineupService.Formation f) {
        final double W = 460, H = 660;
        var canvas = OnzeView.drawPitchCanvas(W, H);
        Pane layer = new Pane();
        layer.setPrefSize(W, H);

        // Marqueurs d'ancrage : cachés, révélés/surlignés pendant le glisser.
        double mz = 26;
        List<Region> markers = new ArrayList<>();
        for (Anchor a : ANCHORS) {
            Region m = new Region();
            m.setMinSize(mz, mz); m.setPrefSize(mz, mz); m.setMaxSize(mz, mz);
            m.setLayoutX(a.x() * W - mz / 2);
            m.setLayoutY(a.y() * H - mz / 2);
            m.setStyle(markerStyle(false));
            m.setVisible(false);
            m.setMouseTransparent(true);
            markers.add(m);
            layer.getChildren().add(m);
        }

        List<SlotEditor> editors = new ArrayList<>();
        for (LineupService.Slot s : f.slots) {
            SlotEditor se = new SlotEditor(s, ANCHORS, markers, W, H);
            layer.getChildren().add(se.node);
            editors.add(se);
        }
        StackPane pitch = new StackPane(canvas, layer);
        pitch.setMinSize(W, H); pitch.setPrefSize(W, H); pitch.setMaxSize(W, H);

        Label editIcon = new Label("✎");
        editIcon.setStyle("-fx-text-fill:" + Theme.ACCENT + ";-fx-font-size:14px;");
        TextField nameField = new TextField(f.name);
        nameField.setPromptText("Nom de la composition");
        nameField.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-text-fill:" + Theme.TEXT_WHITE
                + ";-fx-font-size:14px;-fx-font-weight:bold;-fx-background-radius:6;-fx-padding:5 10 5 10;");
        HBox.setHgrow(nameField, Priority.ALWAYS);
        Button closeBtn = new Button("✕");
        closeBtn.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:16px;-fx-cursor:hand;");
        HBox hdr = new HBox(8, editIcon, nameField, closeBtn);
        hdr.setAlignment(Pos.CENTER_LEFT);

        Label hint = new Label("Glisse un emplacement : il s'aimante à l'ancrage le plus proche (poste attribué automatiquement)");
        hint.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:11px;");

        Button save = new Button("Enregistrer");
        save.setStyle("-fx-background-color:" + Theme.ACCENT + ";-fx-text-fill:" + Theme.BG_WINDOW
                + ";-fx-font-weight:bold;-fx-padding:6 16 6 16;-fx-cursor:hand;-fx-background-radius:5;");
        Button cancel = new Button("Annuler");
        cancel.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-padding:6 16 6 16;-fx-cursor:hand;-fx-background-radius:5;");
        HBox actions = new HBox(8, cancel, save);
        actions.setAlignment(Pos.CENTER_RIGHT);

        VBox panel = new VBox(12, hdr, hint, pitch, actions);
        panel.setAlignment(Pos.CENTER);
        panel.setPadding(new Insets(16));
        panel.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        panel.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.65),24,0,0,6);");

        Region dim = new Region();
        dim.setStyle("-fx-background-color:rgba(0,0,0,0.68);");
        StackPane overlay = new StackPane(dim, panel);
        overlay.setAlignment(Pos.CENTER);

        EventHandler<KeyEvent>[] escH = new EventHandler[1];
        Runnable close = () -> {
            rootPane.getChildren().remove(overlay);
            if (rootPane.getScene() != null) rootPane.getScene().removeEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
        };
        escH[0] = ev -> { if (ev.getCode() == KeyCode.ESCAPE) close.run(); };
        dim.setOnMouseClicked(ev -> close.run());
        closeBtn.setOnAction(ev -> close.run());
        cancel.setOnAction(ev -> close.run());
        save.setOnAction(ev -> {
            String newName = nameField.getText() == null ? "" : nameField.getText().trim();
            if (newName.isEmpty()) newName = f.name;
            List<LineupService.Slot> newSlots = new ArrayList<>();
            for (SlotEditor se : editors) newSlots.add(se.toSlot());
            close.run();
            if (!newName.equals(f.name)) removeFormationEntry(f.name);   // renommage : retire l'ancienne
            saveCustomFormation(newName, newSlots);
        });

        rootPane.getChildren().add(overlay);
        if (rootPane.getScene() != null) rootPane.getScene().addEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
    }

    /** Emplacement éditable : se déplace puis s'aimante à l'ancrage le plus proche (poste auto). */
    private static final class SlotEditor {
        final Label node = new Label();
        String posType;
        private final double W, H;
        private final java.util.List<Anchor> anchors;
        private final java.util.List<Region> markers;
        private boolean dragged;
        private double offX, offY;

        SlotEditor(LineupService.Slot s, java.util.List<Anchor> anchors,
                   java.util.List<Region> markers, double W, double H) {
            this.W = W; this.H = H; this.anchors = anchors; this.markers = markers;
            this.posType = s.posType();
            node.setMinSize(EDIT_SLOT_W, EDIT_SLOT_H);
            node.setPrefSize(EDIT_SLOT_W, EDIT_SLOT_H);
            node.setAlignment(Pos.CENTER);
            restyle();
            node.setLayoutX(s.x() * W - EDIT_SLOT_W / 2);
            node.setLayoutY(s.y() * H - EDIT_SLOT_H / 2);

            node.setOnMousePressed(e -> {
                dragged = false; offX = e.getX(); offY = e.getY();
                node.toFront(); showMarkers(true); highlightNearest();
                e.consume();
            });
            node.setOnMouseDragged(e -> {
                dragged = true;
                double nx = Math.max(0, Math.min(W - EDIT_SLOT_W, node.getLayoutX() + e.getX() - offX));
                double ny = Math.max(0, Math.min(H - EDIT_SLOT_H, node.getLayoutY() + e.getY() - offY));
                node.setLayoutX(nx); node.setLayoutY(ny);
                highlightNearest();
                e.consume();
            });
            node.setOnMouseReleased(e -> { snapToNearest(); showMarkers(false); e.consume(); });
        }

        private double cx() { return node.getLayoutX() + EDIT_SLOT_W / 2; }
        private double cy() { return node.getLayoutY() + EDIT_SLOT_H / 2; }

        private int nearest() {
            int best = -1; double bd = Double.MAX_VALUE;
            for (int i = 0; i < anchors.size(); i++) {
                Anchor a = anchors.get(i);
                double dx = a.x() * W - cx(), dy = a.y() * H - cy(), d = dx * dx + dy * dy;
                if (d < bd) { bd = d; best = i; }
            }
            return best;
        }

        private void snapToNearest() {
            int idx = nearest();
            if (idx < 0) return;
            Anchor a = anchors.get(idx);
            node.setLayoutX(a.x() * W - EDIT_SLOT_W / 2);
            node.setLayoutY(a.y() * H - EDIT_SLOT_H / 2);
            posType = a.pos();
            restyle();
        }

        private void highlightNearest() {
            int idx = nearest();
            for (int i = 0; i < markers.size(); i++) markers.get(i).setStyle(markerStyle(i == idx));
        }

        private void showMarkers(boolean v) {
            for (Region m : markers) { m.setVisible(v); m.setStyle(markerStyle(false)); }
        }

        private void restyle() {
            String c = Styles.posColor(posType);
            node.setText(posType);
            node.setStyle("-fx-background-color:" + c + ";-fx-text-fill:" + Theme.TEXT_WHITE
                    + ";-fx-font-size:10px;-fx-font-weight:bold;-fx-background-radius:5;-fx-cursor:hand;"
                    + "-fx-border-color:rgba(0,0,0,0.35);-fx-border-radius:5;-fx-border-width:1;");
        }

        LineupService.Slot toSlot() {
            return new LineupService.Slot(posType, cx() / W, cy() / H);
        }
    }

    /**
     * Conteneur de zoom : dimensionne son unique enfant à (taille / facteur) puis lui
     * applique une mise à l'échelle {@code facteur}, de sorte que l'enfant remplisse
     * exactement le conteneur, ancré en haut-gauche. Permet de réduire l'UI (90 %,
     * 80 %…) pour qu'elle tienne sur un petit écran.
     */
    private static final class ZoomPane extends Region {
        private final Region content;
        private double factor = 1.0;
        private final javafx.scene.transform.Scale scale = new javafx.scene.transform.Scale(1, 1, 0, 0);

        ZoomPane(Region content) {
            this.content = content;
            content.getTransforms().add(scale);
            getChildren().add(content);
        }

        void setFactor(double f) {
            if (f == factor) return;
            factor = f;
            scale.setX(f); scale.setY(f);
            requestLayout();
        }

        @Override protected void layoutChildren() {
            content.resizeRelocate(0, 0, getWidth() / factor, getHeight() / factor);
        }
    }
}

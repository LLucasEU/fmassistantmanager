package com.fm.assman.view;

import com.fm.assman.controller.TabContext;
import com.fm.assman.entities.Player;
import com.fm.assman.services.LineupService;
import com.fm.assman.services.PlayerScorer;
import com.fm.assman.ui.Styles;
import com.fm.assman.ui.Theme;
import javafx.animation.PauseTransition;
import javafx.collections.ListChangeListener;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.stage.Popup;
import javafx.util.Duration;

import java.util.*;
import java.util.stream.Collectors;

public class ClubPageView {

    private final TabContext    ctx;
    private final PlayerScorer  scorer;
    private final LineupService lineups;
    private final StackPane     rootPane;
    /** Facteur de zoom global, pour mettre la vue agrandie à la même échelle que le reste. */
    private java.util.function.DoubleSupplier zoomFactor = () -> 1.0;

    // KPIs
    private VBox  tdjGridBox;
    private VBox  posInventoryBox;

    private record PosDef(String label, java.util.function.Function<Player, Integer> getter) {}

    private static final PosDef[] POSITIONS = {
        new PosDef("GB",  p -> p.goalKeeper),
        new PosDef("DG",  p -> p.defenderLeft),
        new PosDef("DC",  p -> p.defenderCenter),
        new PosDef("DD",  p -> p.defenderRight),
        new PosDef("MDC", p -> p.defensiveMidfielder),
        new PosDef("AG",  p -> p.attackingMidLeft),
        new PosDef("AD",  p -> p.attackingMidRight),
        new PosDef("BU",  p -> p.striker),
    };

    // Mini Onze
    private StackPane miniOnzePane;

    // Sélecteur Joueurs/Youth Intake : masqué dans la tuile compacte, visible une fois agrandie.
    private Region   joueursSelector;
    private Runnable showJoueursDefault;
    private Runnable joueursExpand;   // ouvre la vue agrandie de la tuile Joueurs (recherche globale)

    public ClubPageView(TabContext ctx, PlayerScorer scorer, LineupService lineups, StackPane rootPane) {
        this.ctx      = ctx;
        this.scorer   = scorer;
        this.lineups  = lineups;
        this.rootPane = rootPane;
    }

    /** Fournit le facteur de zoom global (vue agrandie mise à la même échelle que le reste de l'UI). */
    public void setZoomFactor(java.util.function.DoubleSupplier zoomFactor) {
        if (zoomFactor != null) this.zoomFactor = zoomFactor;
    }

    // ─── Construction ──────────────────────────────────────────────────────────────

    public Node build(Node jouteursContent, Node youthContent, Node dashContent,
                      java.util.function.Supplier<Node> trainingExpand,
                      Node onzeContent, HBox salaryKpiCards, Region clubFilterBar) {
        // ── En-tête compact ───────────────────────────────────────────────────────

        // Carte inventaire postes
        posInventoryBox = new VBox(3);
        Label posTitle = new Label("POSTES  ●18+   ○15-17");
        posTitle.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;-fx-font-weight:bold;");
        VBox posCard = new VBox(4, posTitle, posInventoryBox);
        posCard.setPadding(new Insets(8, 12, 8, 12));
        posCard.setStyle(kpiCardStyle());
        HBox.setHgrow(posCard, Priority.ALWAYS);

        // Carte TDJ : grille compteurs
        tdjGridBox = new VBox(3);
        Label tdjTitle = new Label("JOUEURS PAR TDJ");
        tdjTitle.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;-fx-font-weight:bold;");
        VBox tdjCard = new VBox(4, tdjTitle, tdjGridBox);
        tdjCard.setPadding(new Insets(8, 12, 8, 12));
        tdjCard.setStyle(kpiCardStyle());
        HBox.setHgrow(tdjCard, Priority.ALWAYS);

        // salaryKpiCards : les 3 cartes joueurs/an, staff/an, total masse
        HBox.setHgrow(salaryKpiCards, Priority.ALWAYS);

        HBox kpiRow = new HBox(8, posCard, tdjCard, salaryKpiCards);
        kpiRow.setPadding(new Insets(8, 14, 6, 14));

        // ── Tuile Joueurs (col 0, haut) : onglets Joueurs / Youth Intake ──────────
        VBox joueursTile = buildTile("", "Joueurs", buildJoueursSwitcher(jouteursContent, youthContent), 320,
                () -> { setShown(clubFilterBar, true);  setShown(joueursSelector, true);  ctx.columnManager.restore();
                        ctx.compactNames = true; ctx.table.refresh(); },   // vue agrandie : noms « P. Nom »
                () -> { setShown(clubFilterBar, false); setShown(joueursSelector, false);
                        if (showJoueursDefault != null) showJoueursDefault.run();   // retour à Joueurs en vue compacte
                        ctx.columnManager.compact();
                        ctx.compactNames = false; ctx.table.refresh(); });
        joueursTile.setMaxWidth(Double.MAX_VALUE);
        joueursTile.setMaxHeight(Double.MAX_VALUE);
        joueursTile.setMinWidth(0);   // ne jamais imposer de largeur min (évite le débordement de la colonne)

        // ── Tuile Onze (col 1, haut) ──────────────────────────────────────────────
        miniOnzePane = new StackPane();
        miniOnzePane.setMaxWidth(Double.MAX_VALUE);
        miniOnzePane.setMinWidth(0);
        VBox.setVgrow(miniOnzePane, Priority.ALWAYS);
        miniOnzePane.getChildren().add(buildMiniOnzeContent());

        VBox onzeTile = buildTileWithPreview("", "Effectif", miniOnzePane, onzeContent, 320);
        onzeTile.setMaxWidth(Double.MAX_VALUE);
        onzeTile.setMaxHeight(Double.MAX_VALUE);
        onzeTile.setMinWidth(0);

        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(50); c1.setHgrow(Priority.ALWAYS); c1.setFillWidth(true);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(50); c2.setHgrow(Priority.ALWAYS); c2.setFillWidth(true);
        RowConstraints row0 = new RowConstraints();
        row0.setVgrow(Priority.ALWAYS); row0.setFillHeight(true);

        GridPane tilesGrid = new GridPane();
        tilesGrid.setHgap(8);
        tilesGrid.setMinWidth(0);                         // peut toujours rétrécir à la largeur fenêtre
        tilesGrid.setMaxWidth(Double.MAX_VALUE);
        tilesGrid.getColumnConstraints().addAll(c1, c2);
        tilesGrid.getRowConstraints().add(row0);
        tilesGrid.add(joueursTile, 0, 0);
        tilesGrid.add(onzeTile,    1, 0);
        tilesGrid.setPadding(new Insets(8, 14, 8, 14));   // mini marge haute sous la navbar
        GridPane.setHgrow(joueursTile, Priority.ALWAYS);
        GridPane.setHgrow(onzeTile,    Priority.ALWAYS);
        GridPane.setVgrow(joueursTile, Priority.ALWAYS);
        GridPane.setVgrow(onzeTile,    Priority.ALWAYS);

        // ── Tuile Entraînement (bas, pleine largeur) ──────────────────────────────
        VBox dashboardTile = trainingExpand != null
                ? buildTileWithLazyExpand("", "Entraînement", dashContent, trainingExpand, 220)
                : buildTile("", "Entraînement", dashContent, 220);
        dashboardTile.setMaxWidth(Double.MAX_VALUE);
        // La tuile se cale sur la hauteur de ses blocs (pas de hauteur forcée) → l'espace
        // libre va aux tuiles Joueurs/Effectif, quelle que soit la taille de la fenêtre.
        dashboardTile.setPrefHeight(javafx.scene.layout.Region.USE_COMPUTED_SIZE);
        dashboardTile.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        dashboardTile.setMinWidth(0);
        StackPane dashWrapper = new StackPane(dashboardTile);
        dashWrapper.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");
        dashWrapper.setMinWidth(0);
        dashWrapper.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        StackPane.setMargin(dashboardTile, new Insets(0, 14, 12, 14));

        StackPane topWrapper = new StackPane(tilesGrid);
        topWrapper.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");
        topWrapper.setMinWidth(0);

        // Empilement vertical : les tuiles du haut (topWrapper) absorbent tout l'espace
        // libre ; la tuile Entraînement (dashWrapper) ne prend que la hauteur de ses blocs.
        VBox.setVgrow(topWrapper, Priority.ALWAYS);

        VBox page = new VBox(0, topWrapper, dashWrapper);
        page.setMaxHeight(Double.MAX_VALUE);
        page.setMaxWidth(Double.MAX_VALUE);
        page.setMinWidth(0);
        page.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");

        ctx.allPlayers.addListener((ListChangeListener<Player>) c -> refresh());
        ctx.filtered.addListener((ListChangeListener<Player>) c -> refreshKpis());
        refresh();

        return page;
    }

    /** Affiche/masque un nœud (barre de filtre, sélecteur…) : visible seulement dans la vue agrandie. */
    private static void setShown(Region node, boolean show) {
        if (node == null) return;
        node.setVisible(show);
        node.setManaged(show);
    }

    // ─── Rafraîchissement ──────────────────────────────────────────────────────────

    public void refresh() {
        refreshKpis();
        refreshMiniOnze();
    }

    private void refreshKpis() {
        List<Player> players = ctx.allPlayers;
        if (players.isEmpty()) {
            tdjGridBox.getChildren().clear();
            posInventoryBox.getChildren().clear();
            return;
        }

        // TDJ en grille 2 colonnes
        tdjGridBox.getChildren().clear();
        Map<String, Long> tdjMap = players.stream()
                .filter(p -> p.agreedPlayingTime != null && !p.agreedPlayingTime.isBlank())
                .collect(Collectors.groupingBy(p -> p.agreedPlayingTime, Collectors.counting()));
        String[] mainKeys = {"Vedette", "Important", "Régulier", "Rotation"};
        long autres = tdjMap.entrySet().stream()
                .filter(e -> !Set.of(mainKeys).contains(e.getKey()))
                .mapToLong(Map.Entry::getValue).sum();
        List<HBox> items = new ArrayList<>();
        for (String key : mainKeys) {
            long count = tdjMap.getOrDefault(key, 0L);
            if (count > 0) items.add(tdjItem(count, key));
        }
        if (autres > 0) items.add(tdjItem(autres, "Autres"));
        for (int i = 0; i < items.size(); i += 2) {
            HBox row = new HBox(8, items.get(i));
            if (i + 1 < items.size()) row.getChildren().add(items.get(i + 1));
            tdjGridBox.getChildren().add(row);
        }

        // Inventaire postes
        posInventoryBox.getChildren().clear();
        List<HBox> posItems = new ArrayList<>();
        for (PosDef pd : POSITIONS) {
            long naturel = players.stream().filter(p -> { Integer v = pd.getter().apply(p); return v != null && v >= 18; }).count();
            long capable = players.stream().filter(p -> { Integer v = pd.getter().apply(p); return v != null && v >= 15 && v < 18; }).count();
            posItems.add(posItem(pd.label(), naturel, capable));
        }
        for (int i = 0; i < posItems.size(); i += 2) {
            HBox row = new HBox(10, posItems.get(i));
            if (i + 1 < posItems.size()) row.getChildren().add(posItems.get(i + 1));
            posInventoryBox.getChildren().add(row);
        }
    }

    private void refreshMiniOnze() {
        if (miniOnzePane != null)
            miniOnzePane.getChildren().setAll(buildMiniOnzeContent());
    }

    // ─── Mini Onze : gauche synthèse | centre maillots | droite pool ─────────────

    private Node buildMiniOnzeContent() {
        HBox synth = buildSynthesisRow();
        StackPane synthWrapper = new StackPane(synth);  // centre les compteurs (H + V)
        synthWrapper.setAlignment(Pos.CENTER);
        VBox.setVgrow(synthWrapper, Priority.ALWAYS);    // occupe l'espace libre sous les terrains

        VBox content = new VBox(6, buildResponsivePitches(), synthWrapper);
        content.setPadding(new Insets(8, 10, 8, 10));
        content.setStyle("-fx-background-color:transparent;");   // laisse transparaître le fond élevé de la carte (façon Dashboard)
        content.setMaxWidth(Double.MAX_VALUE);
        content.setMaxHeight(Double.MAX_VALUE);
        return content;
    }

    /** Compteurs de rôles côte à côte : Clés · Secondaires · Développement · Gardiens. */
    private HBox buildSynthesisRow() {
        Map<String, Long> counts = ctx.profiles.values().stream()
                .collect(Collectors.groupingBy(v -> v, Collectors.counting()));
        HBox row = new HBox(22);
        row.setAlignment(Pos.CENTER);
        row.getChildren().addAll(
                roleCounter("Clés",          "CLE", counts.getOrDefault("CLE", 0L), Theme.PROFILE_CLE_TEXT, Theme.PROFILE_CLE_BG),
                roleCounter("Secondaires",   "SEC", counts.getOrDefault("SEC", 0L), Theme.PROFILE_SEC_TEXT, Theme.PROFILE_SEC_BG),
                roleCounter("Développement", "DEV", counts.getOrDefault("DEV", 0L), Theme.PROFILE_DEV_TEXT, Theme.PROFILE_DEV_BG));
        long gk = counts.getOrDefault("GK", 0L);
        if (gk > 0)
            row.getChildren().add(roleCounter("Gardiens", "GK", gk, Theme.PROFILE_GK_TEXT, Theme.PROFILE_GK_BG));
        row.getChildren().add(cupCounter());
        row.getChildren().add(nonSelectedCounter());
        return row;
    }

    /** Compteur gris des joueurs alignés sur le terrain Coupe (hors rotation). */
    private HBox cupCounter() {
        HBox r = profileRow("Coupe", cupPlayers().size(), Theme.CUP, Theme.CUP_BG);
        attachListPopup((Region) r.getChildren().get(0), "Coupe", Theme.CUP, this::cupPlayers);
        return r;
    }

    /** Joueurs présents sur le terrain Coupe, triés par rating décroissant. */
    private List<Player> cupPlayers() {
        Player[] cup = ctx.squads.get(LineupService.CUP_KEY);
        if (cup == null) return List.of();
        return Arrays.stream(cup).filter(Objects::nonNull).distinct()
                .sorted(Comparator.comparingDouble((Player p) -> -ratingValue(p)))
                .collect(Collectors.toList());
    }

    /** Compteur rouge des joueurs non placés (tri popup : rating décroissant puis équipe). */
    private HBox nonSelectedCounter() {
        long count = ctx.allPlayers.stream().filter(p -> !ctx.profiles.containsKey(p)).count();
        HBox r = profileRow("Non sélectionnés", count, Theme.RED, Theme.RED_BG);
        attachListPopup((Region) r.getChildren().get(0), "Non sélectionnés", Theme.RED, () ->
                ctx.allPlayers.stream()
                        .filter(p -> !ctx.profiles.containsKey(p))
                        .sorted(Comparator.comparingDouble((Player p) -> -ratingValue(p))
                                .thenComparingInt(p -> teamOrder(p.team)))
                        .collect(Collectors.toList()));
        return r;
    }

    /** Ordre d'équipe pour le tri : Seniors → U21 → U19 → Centre. */
    private static int teamOrder(String team) {
        if (team == null) return 99;
        return switch (team) {
            case "Seniors"             -> 0;
            case "U21"                 -> 1;
            case "U19"                 -> 2;
            case "Centre de Formation" -> 3;
            default                    -> 4;
        };
    }

    private static String teamAbbr(String team) {
        if (team == null) return "—";
        return switch (team) {
            case "Seniors"             -> "SEN";
            case "U21"                 -> "U21";
            case "U19"                 -> "U19";
            case "Centre de Formation" -> "CDF";
            default                    -> team.length() > 4 ? team.substring(0, 3) : team;
        };
    }

    /** Popup au survol de la box {@code anchor}, listant des joueurs ; se ferme dès la sortie. */
    private void attachListPopup(Region anchor, String label, String color,
                                 java.util.function.Supplier<List<Player>> supplier) {
        Popup popup = new Popup();
        popup.setAutoHide(true);
        anchor.setOnMouseEntered(e -> {
            List<Player> players = supplier.get();
            if (players.isEmpty()) return;
            popup.getContent().setAll(buildRolePopupPanel(label, color, players));
            Bounds b = anchor.localToScreen(anchor.getBoundsInLocal());
            if (b != null) popup.show(anchor, b.getMinX(), b.getMaxY() + 4);
        });
        anchor.setOnMouseExited(e -> popup.hide());
    }

    /** Compteur de rôle cliquable : popup au survol (sur la box du chiffre) listant les joueurs. */
    private HBox roleCounter(String label, String roleKey, long count, String fg, String bg) {
        HBox r = profileRow(label, count, fg, bg);
        attachRolePopup((Region) r.getChildren().get(0), roleKey, label, fg);
        return r;
    }

    /** Popup au survol de la box du chiffre, listant les joueurs d'un rôle. Se ferme à la sortie. */
    private void attachRolePopup(Region anchor, String roleKey, String roleLabel, String roleColor) {
        attachListPopup(anchor, roleLabel, roleColor, () ->
                ctx.profiles.entrySet().stream()
                        .filter(en -> roleKey.equals(en.getValue()))
                        .map(Map.Entry::getKey)
                        .sorted(Comparator.comparingDouble((Player p) -> -ratingValue(p)))
                        .collect(Collectors.toList()));
    }

    private VBox buildRolePopupPanel(String roleLabel, String roleColor, List<Player> players) {
        Label header = new Label(roleLabel.toUpperCase() + "   ·   " + players.size());
        header.setStyle("-fx-text-fill:" + roleColor + ";-fx-font-size:11px;-fx-font-weight:bold;");

        VBox list = new VBox(3);
        for (Player p : players) list.getChildren().add(buildRolePopupRow(p));

        VBox panel = new VBox(7, header, list);
        panel.setPadding(new Insets(10, 12, 10, 12));
        panel.setStyle("-fx-background-color:" + Theme.BG_POPUP + ";-fx-background-radius:8;"
                + "-fx-border-color:" + roleColor + "55;-fx-border-width:1;-fx-border-radius:8;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.6),18,0,0,6);");
        return panel;
    }

    private HBox buildRolePopupRow(Player p) {
        Label name = new Label(p.name != null ? p.displayName() : "?");
        name.setMinWidth(130);
        name.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE + ";-fx-font-size:11px;-fx-font-weight:bold;");

        Label age = new Label(p.age != null ? p.age + " ans" : "—");
        age.setMinWidth(48);
        age.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;");

        String abbr = bestPosAbbr(p);
        Label pos = new Label(abbr);
        pos.setMinWidth(36);
        pos.setStyle("-fx-text-fill:" + posAbbrColor(abbr) + ";-fx-font-size:10px;-fx-font-weight:bold;");

        Label team = new Label(teamAbbr(p.team));
        team.setMinWidth(40); team.setAlignment(Pos.CENTER);
        team.setStyle(p.team != null
                ? Styles.teamBadgeStyle(p.team) + "-fx-font-size:8px;-fx-padding:1 5 1 5;"
                : "-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:10px;");

        Label tdj = new Label(p.agreedPlayingTime != null ? p.agreedPlayingTime : "—");
        tdj.setStyle(p.agreedPlayingTime != null
                ? Styles.playingTimeBadgeStyle(p.agreedPlayingTime) + "-fx-font-size:9px;-fx-padding:1 6 1 6;"
                : "-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:10px;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label rating = new Label(p.rating != null && !p.rating.isBlank() ? p.rating : "—");
        rating.setMinWidth(42);
        rating.setAlignment(Pos.CENTER_RIGHT);
        rating.setStyle("-fx-text-fill:" + OnzeView.ratingColor(p.rating) + ";-fx-font-size:11px;-fx-font-weight:bold;");

        HBox row = new HBox(8, name, age, pos, team, tdj, spacer, rating);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static double ratingValue(Player p) {
        if (p.rating == null || p.rating.isBlank()) return -1;
        try { return Double.parseDouble(p.rating.trim().replace(',', '.')); }
        catch (NumberFormatException e) { return -1; }
    }

    /** Abréviation du meilleur poste du joueur (note max parmi les 14 postes). */
    private String bestPosAbbr(Player p) {
        String[] abbr = {"GB", "DG", "DC", "DD", "MDC", "AG", "AD", "BU",
                         "DLG", "DLD", "MG", "MC", "MD", "MOC"};
        Integer[] vals = {
            p.goalKeeper, p.defenderLeft, p.defenderCenter, p.defenderRight,
            p.defensiveMidfielder, p.attackingMidLeft, p.attackingMidRight, p.striker,
            p.wingbackLeft, p.wingbackRight, p.midfielderLeft, p.midfielderCenter,
            p.midfielderRight, p.attackingMidCenter
        };
        int best = -1, bi = -1;
        for (int i = 0; i < vals.length; i++) {
            int v = vals[i] == null ? 0 : vals[i];
            boolean better = v > best
                    || (v == best && bi >= 0 && lineups.isMainPos(abbr[i]) && !lineups.isMainPos(abbr[bi]));
            if (better) { best = v; bi = i; }
        }
        return bi >= 0 ? abbr[bi] : "?";
    }

    private String posAbbrColor(String abbr) {
        return lineups.isMainPos(abbr) ? Styles.posColor(abbr) : Theme.ORANGE;
    }

    /** 4 mini terrains responsives (couleur des points = rôle) qui remplissent la tuile. */
    private HBox buildResponsivePitches() {
        final double GAP = 8, ASPECT = 0.64; // largeur / hauteur du terrain
        final int n = LineupService.LINEUPS.length;
        final List<LineupService.Slot> formSlots = lineups.activeFormation().slots;

        HBox row = new HBox(GAP);
        row.setAlignment(Pos.CENTER);
        row.setMaxWidth(Double.MAX_VALUE);

        List<Canvas>      canvases = new ArrayList<>();
        List<Pane>        overlays = new ArrayList<>();
        List<List<VBox>>  slots    = new ArrayList<>();
        List<StackPane>   pitches  = new ArrayList<>();

        for (String[] ln : LineupService.LINEUPS) {
            Player[] squad = ctx.squads.getOrDefault(ln[0], new Player[11]);
            Canvas canvas = new Canvas(10, 10);
            Pane overlay = new Pane();
            overlay.setMouseTransparent(true);

            List<VBox> miniSlots = new ArrayList<>();
            for (int i = 0; i < formSlots.size(); i++) {
                Player p = (i < squad.length) ? squad[i] : null;
                VBox slot = buildMiniSlot(p, formSlots.get(i).posType());
                overlay.getChildren().add(slot);
                miniSlots.add(slot);
            }

            StackPane pitch = new StackPane(canvas, overlay);
            pitch.setAlignment(Pos.TOP_LEFT);
            Rectangle clip = new Rectangle();
            clip.widthProperty().bind(pitch.widthProperty());
            clip.heightProperty().bind(pitch.heightProperty());
            pitch.setClip(clip);

            Label nameLbl = new Label(ln[0]);
            nameLbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:11px;-fx-font-weight:bold;");
            HBox titleRow = new HBox(5, nameLbl);
            titleRow.setAlignment(Pos.CENTER);
            HBox ratingBadge = OnzeView.squadRatingBadge(squad, formSlots, 11, 8);
            if (!ratingBadge.getChildren().isEmpty()) titleRow.getChildren().add(ratingBadge);
            VBox card = new VBox(2, titleRow, pitch);
            card.setAlignment(Pos.TOP_CENTER);
            row.getChildren().add(card);

            canvases.add(canvas); overlays.add(overlay); slots.add(miniSlots); pitches.add(pitch);
        }

        double[] last = {-1, -1};
        Runnable relayout = () -> {
            double availW = row.getWidth();
            if (availW <= 1) return;
            double perW = (availW - GAP * (n - 1)) / n;
            double w = perW;          // terrains contraints par la largeur (4 côte à côte)
            double h = w / ASPECT;
            // Borne par la hauteur dispo en laissant ~64 px pour les compteurs en dessous
            if (row.getParent() instanceof Region pr && pr.getHeight() > 90) {
                double maxH = pr.getHeight() - 64;
                if (h + 18 > maxH) { h = Math.max(40, maxH - 18); w = h * ASPECT; }
            }
            if (w <= 1 || h <= 1) return;
            if (Math.abs(w - last[0]) < 0.5 && Math.abs(h - last[1]) < 0.5) return;
            last[0] = w; last[1] = h;
            row.setMinHeight(h + 18); row.setPrefHeight(h + 18); row.setMaxHeight(h + 18);
            for (int k = 0; k < n; k++) {
                Canvas canvas = canvases.get(k);
                canvas.setWidth(w); canvas.setHeight(h);
                OnzeView.drawPitch(canvas.getGraphicsContext2D(), w, h);

                Pane overlay = overlays.get(k);
                overlay.setMinSize(w, h); overlay.setPrefSize(w, h); overlay.setMaxSize(w, h);
                List<VBox> miniSlots = slots.get(k);
                for (int i = 0; i < miniSlots.size(); i++) {
                    VBox slot = miniSlots.get(i);
                    LineupService.Slot fs = formSlots.get(i);
                    slot.setLayoutX(fs.x() * w - MINI_SLOT_W / 2);
                    slot.setLayoutY(fs.y() * h - MINI_SLOT_H / 2);
                }
                StackPane pitch = pitches.get(k);
                pitch.setMinSize(w, h); pitch.setPrefSize(w, h); pitch.setMaxSize(w, h);
            }
        };
        row.layoutBoundsProperty().addListener((o, ov, nv) -> relayout.run());
        return row;
    }

    private static final double MINI_SLOT_W = 44, MINI_SLOT_H = 38;

    /** Mini carte FM (maillot + barre poste colorée + rating) pour la vue dashboard, sans nom. */
    private VBox buildMiniSlot(Player p, String posType) {
        boolean has = p != null && p.name != null && !p.name.isBlank();

        Region jersey = OnzeView.jerseyNode(17, 14, has ? "#9aa0b2" : "#3a3d4a");

        Label bar = new Label(posType);
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setAlignment(Pos.CENTER);
        bar.setStyle("-fx-background-color:" + Styles.posColor(posType) + ";-fx-text-fill:" + Theme.TEXT_WHITE + ";"
                + "-fx-font-size:7px;-fx-font-weight:bold;-fx-padding:1 2;-fx-background-radius:3 3 0 0;");

        VBox box = new VBox(bar);
        box.setFillWidth(true);
        box.setStyle("-fx-background-color:#0c0d12;-fx-background-radius:3;");
        if (has) {
            String display = p.name;
            int sp = display.lastIndexOf(' ');
            if (sp > 0) display = display.substring(sp + 1);
            if (display.length() > 7) display = display.substring(0, 7) + "…";
            Label nameLbl = new Label(display);
            nameLbl.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE
                    + ";-fx-font-size:6px;-fx-font-weight:bold;");

            // Marqueur d'adéquation au poste : vert (20), orange (18-19), rouge (< 18)
            int posFit = lineups.rawPosValue(p, posType);
            String dotColor = posFit == 20 ? Theme.GREEN : posFit >= 18 ? Theme.ORANGE : Theme.RED;
            Region dot = new Region();
            dot.setMinSize(6, 6); dot.setPrefSize(6, 6); dot.setMaxSize(6, 6);
            dot.setStyle("-fx-background-color:" + dotColor + ";-fx-background-radius:100;"
                    + "-fx-border-color:rgba(0,0,0,0.35);-fx-border-radius:100;-fx-border-width:1;");

            HBox nameRow = new HBox(2, nameLbl, dot);
            nameRow.setAlignment(Pos.CENTER);
            nameRow.setPadding(new Insets(0, 1, 1, 1));
            box.getChildren().add(nameRow);
        }

        VBox slot = new VBox(-1, jersey, box);
        slot.setAlignment(Pos.CENTER);
        slot.setMinWidth(MINI_SLOT_W); slot.setPrefWidth(MINI_SLOT_W); slot.setMaxWidth(MINI_SLOT_W);
        return slot;
    }

    /** Panneau droit : pool (joueurs non placés dans aucune compo). */
    private VBox buildPool() {
        Set<Player> placed = new HashSet<>();
        ctx.squads.forEach((key, sq) -> {
            if (LineupService.CUP_KEY.equals(key) || sq == null) return; // le Coupe ne « place » pas
            for (Player p : sq) if (p != null) placed.add(p);
        });

        List<Player> pool = ctx.allPlayers.stream()
                .filter(p -> !placed.contains(p) && !scorer.isGoalkeeper(p))
                .sorted(Comparator.comparingDouble(p -> -scorer.score(p)))
                .limit(14)
                .collect(Collectors.toList());

        VBox panel = new VBox(3);
        panel.setPrefWidth(120);
        panel.setPadding(new Insets(4, 0, 4, 8));

        panel.getChildren().add(sectionLbl("Pool (" + pool.size() + ")"));

        for (Player p : pool) {
            double sc = scorer.score(p);
            String name = p.name != null ? p.name : "?";
            if (name.length() > 14) name = name.substring(0, 13) + "…";
            HBox rowBox = new HBox(6);
            Label scoreLbl = new Label(String.format("%.0f", sc));
            scoreLbl.setMinWidth(32);
            scoreLbl.setStyle("-fx-text-fill:" + Styles.scoreColor(sc) + ";-fx-font-size:10px;-fx-font-weight:bold;");
            Label nameLbl = new Label(name);
            nameLbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;");
            rowBox.getChildren().addAll(scoreLbl, nameLbl);
            panel.getChildren().add(rowBox);
        }
        return panel;
    }

    // ─── Tuile standard ───────────────────────────────────────────────────────────

    // ─── Onglets de la tuile Joueurs ──────────────────────────────────────────────

    /**
     * Tuile Joueurs : sélecteur segmenté (même composant que le League Dashboard) qui
     * commute entre la table effectif et la table Youth Intake. Les deux nœuds sont
     * conservés (état préservé) et basculés en visibilité plutôt que recréés.
     */
    private VBox buildJoueursSwitcher(Node joueursContent, Node youthContent) {
        Node youth = youthContent != null ? youthContent : youthIntakePlaceholder();

        StackPane area = new StackPane(joueursContent, youth);
        area.setMaxWidth(Double.MAX_VALUE);
        area.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(area, Priority.ALWAYS);

        Button bJoueurs = new Button("Joueurs");
        Button bYouth   = new Button("Youth Intake");
        Runnable showJoueurs = () -> {
            joueursContent.setVisible(true);  joueursContent.setManaged(true);
            youth.setVisible(false);          youth.setManaged(false);
            bJoueurs.setStyle(segOn()); bYouth.setStyle(segOff());
        };
        bJoueurs.setOnAction(e -> showJoueurs.run());
        bYouth.setOnAction(e -> {
            joueursContent.setVisible(false); joueursContent.setManaged(false);
            youth.setVisible(true);           youth.setManaged(true);
            bJoueurs.setStyle(segOff()); bYouth.setStyle(segOn());
        });
        showJoueurs.run();                 // défaut : Joueurs
        this.showJoueursDefault = showJoueurs;

        HBox pill = new HBox(4, bJoueurs, bYouth);
        pill.setAlignment(Pos.CENTER);
        pill.setPadding(new Insets(4));
        pill.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";-fx-background-radius:22;");

        HBox selRow = new HBox(pill);
        selRow.setAlignment(Pos.CENTER);
        selRow.setPadding(new Insets(2, 0, 8, 0));
        setShown(selRow, false);           // masqué dans la tuile compacte ; révélé une fois agrandie
        this.joueursSelector = selRow;

        VBox box = new VBox(0, selRow, area);
        box.setMaxWidth(Double.MAX_VALUE);
        box.setMaxHeight(Double.MAX_VALUE);
        box.setStyle("-fx-background-color:transparent;");
        return box;
    }

    // ─── Sélecteur segmenté (style identique au League Dashboard) ──────────────────

    private static String segOn() {
        return "-fx-background-color:" + Theme.ACCENT + ";-fx-text-fill:white;"
                + "-fx-font-size:11px;-fx-font-weight:bold;-fx-padding:5 18 5 18;-fx-cursor:hand;-fx-background-radius:18;";
    }

    private static String segOff() {
        return "-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY + ";"
                + "-fx-font-size:11px;-fx-font-weight:600;-fx-padding:5 18 5 18;-fx-cursor:hand;-fx-background-radius:18;";
    }

    /** Contenu provisoire de l'onglet Youth Intake. */
    private Node youthIntakePlaceholder() {
        Label lbl = new Label("Youth Intake — à venir");
        lbl.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:13px;");
        StackPane p = new StackPane(lbl);
        p.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");
        return p;
    }

    private VBox buildTile(String icon, String title, Node content, double prefH) {
        return buildTile(icon, title, content, prefH, null, null);
    }

    private VBox buildTile(String icon, String title, Node content, double prefH,
                            Runnable onExpand, Runnable onClose) {
        StackPane tileContent = new StackPane(content);
        tileContent.setMaxWidth(Double.MAX_VALUE);
        tileContent.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(tileContent, Priority.ALWAYS);

        Button expandBtn = expandBtn();
        Runnable expand = () -> expandOverlay(tileContent, content, (icon.isBlank() ? title : icon + "  " + title), onExpand, onClose);
        expandBtn.setOnAction(e -> expand.run());
        if ("Joueurs".equals(title)) joueursExpand = expand;   // exposé pour la navigation depuis la recherche

        VBox tile = new VBox(0, tileHeader((icon.isBlank() ? title : icon + "  " + title), expandBtn), tileContent);
        tile.setPrefHeight(prefH);
        tile.setMaxHeight(Double.MAX_VALUE);
        tile.setOnMouseClicked(e -> { if (e.getClickCount() == 2) expand.run(); });
        styleTile(tile);
        return tile;
    }

    /** Ouvre la vue agrandie de la tuile Joueurs (utilisé par la recherche globale). */
    public void openJoueursExpanded() {
        if (joueursExpand != null) joueursExpand.run();
    }

    // ─── Tuile avec prévisualisation séparée du contenu expandé ──────────────────

    @SuppressWarnings("unchecked")
    private VBox buildTileWithPreview(String icon, String title,
                                       Node previewContent, Node expandContent,
                                       double prefH) {
        StackPane tileContent = new StackPane(previewContent);
        tileContent.setMaxWidth(Double.MAX_VALUE);
        VBox.setVgrow(tileContent, Priority.ALWAYS);

        Button expandBtn = expandBtn();
        Runnable expand = () -> {
            Label titleLbl = new Label((icon.isBlank() ? title : icon + "  " + title));
            titleLbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + Theme.TEXT_WHITE + ";");
            HBox.setHgrow(titleLbl, Priority.ALWAYS);
            Button closeBtn = new Button("✕");
            closeBtn.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY
                    + ";-fx-font-size:17px;-fx-cursor:hand;-fx-padding:0 4;");
            HBox hdr = new HBox(titleLbl, closeBtn);
            hdr.setAlignment(Pos.CENTER_LEFT);
            hdr.setPadding(new Insets(10, 16, 10, 16));
            hdr.setStyle("-fx-background-color:" + Theme.BG_ELEVATED
                    + ";-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");
            VBox panel = new VBox(0, hdr, expandContent);
            VBox.setVgrow(expandContent, Priority.ALWAYS);
            panel.setStyle("-fx-background-color:" + Theme.BG_WINDOW
                    + ";-fx-background-radius:8;"
                    + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.65),24,0,0,6);");
            panel.maxWidthProperty().bind(rootPane.widthProperty().multiply(0.96));
            panel.maxHeightProperty().bind(rootPane.heightProperty().multiply(0.96));
            Region dim = new Region();
            dim.setStyle("-fx-background-color:rgba(0,0,0,0.68);");
            StackPane overlay = new StackPane(dim, panel);
            overlay.setAlignment(Pos.CENTER);
            EventHandler<KeyEvent>[] escH = new EventHandler[1];
            Runnable close = () -> {
                panel.getChildren().remove(expandContent);
                rootPane.getChildren().remove(overlay);
                if (rootPane.getScene() != null)
                    rootPane.getScene().removeEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
            };
            escH[0] = ev -> { if (ev.getCode() == KeyCode.ESCAPE) close.run(); };
            dim.setOnMouseClicked(ev -> close.run());
            closeBtn.setOnAction(ev -> close.run());
            rootPane.getChildren().add(overlay);
            if (rootPane.getScene() != null)
                rootPane.getScene().addEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
        };
        expandBtn.setOnAction(e -> expand.run());

        VBox tile = new VBox(0, tileHeader((icon.isBlank() ? title : icon + "  " + title), expandBtn), tileContent);
        tile.setPrefHeight(prefH);
        tile.setMaxHeight(Double.MAX_VALUE);
        tile.setOnMouseClicked(e -> { if (e.getClickCount() == 2) expand.run(); });
        styleTile(tile);
        return tile;
    }

    // ─── Tuile avec contenu agrandi construit à la demande ───────────────────────

    /**
     * Comme {@link #buildTileWithPreview} mais le contenu agrandi est (re)construit
     * à chaque ouverture via {@code expandSupplier} — utile quand l'overlay doit
     * refléter l'état courant (ex. tableau du staff) sans vivre en permanence.
     */
    @SuppressWarnings("unchecked")
    private VBox buildTileWithLazyExpand(String icon, String title,
                                          Node previewContent,
                                          java.util.function.Supplier<Node> expandSupplier,
                                          double prefH) {
        StackPane tileContent = new StackPane(previewContent);
        tileContent.setMaxWidth(Double.MAX_VALUE);
        VBox.setVgrow(tileContent, Priority.ALWAYS);

        Button expandBtn = expandBtn();
        Runnable expand = () -> {
            Node expandContent = expandSupplier.get();
            Label titleLbl = new Label((icon.isBlank() ? title : icon + "  " + title));
            titleLbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + Theme.TEXT_WHITE + ";");
            HBox.setHgrow(titleLbl, Priority.ALWAYS);
            Button closeBtn = new Button("✕");
            closeBtn.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY
                    + ";-fx-font-size:17px;-fx-cursor:hand;-fx-padding:0 4;");
            HBox hdr = new HBox(titleLbl, closeBtn);
            hdr.setAlignment(Pos.CENTER_LEFT);
            hdr.setPadding(new Insets(10, 16, 10, 16));
            hdr.setStyle("-fx-background-color:" + Theme.BG_ELEVATED
                    + ";-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");
            VBox panel = new VBox(0, hdr, expandContent);
            VBox.setVgrow(expandContent, Priority.ALWAYS);
            panel.setStyle("-fx-background-color:" + Theme.BG_WINDOW
                    + ";-fx-background-radius:8;"
                    + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.65),24,0,0,6);");
            panel.maxWidthProperty().bind(rootPane.widthProperty().multiply(0.96));
            panel.maxHeightProperty().bind(rootPane.heightProperty().multiply(0.96));
            Region dim = new Region();
            dim.setStyle("-fx-background-color:rgba(0,0,0,0.68);");
            StackPane overlay = new StackPane(dim, panel);
            overlay.setAlignment(Pos.CENTER);
            EventHandler<KeyEvent>[] escH = new EventHandler[1];
            Runnable close = () -> {
                rootPane.getChildren().remove(overlay);
                if (rootPane.getScene() != null)
                    rootPane.getScene().removeEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
            };
            escH[0] = ev -> { if (ev.getCode() == KeyCode.ESCAPE) close.run(); };
            dim.setOnMouseClicked(ev -> close.run());
            closeBtn.setOnAction(ev -> close.run());
            rootPane.getChildren().add(overlay);
            if (rootPane.getScene() != null)
                rootPane.getScene().addEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
        };
        expandBtn.setOnAction(e -> expand.run());

        VBox tile = new VBox(0, tileHeader((icon.isBlank() ? title : icon + "  " + title), expandBtn), tileContent);
        tile.setPrefHeight(prefH);
        tile.setMaxHeight(Double.MAX_VALUE);
        tile.setOnMouseClicked(e -> { if (e.getClickCount() == 2) expand.run(); });
        styleTile(tile);
        return tile;
    }

    // ─── Expand overlay ───────────────────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private void expandOverlay(StackPane tileContent, Node content, String title,
                                Runnable onExpand, Runnable onClose) {
        if (onExpand != null) onExpand.run();
        tileContent.getChildren().remove(content);
        Label placeholder = new Label("⤢  Vue agrandie");
        placeholder.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:13px;");
        tileContent.getChildren().add(placeholder);

        Label titleLbl = new Label(title);
        titleLbl.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:" + Theme.TEXT_WHITE + ";");
        HBox.setHgrow(titleLbl, Priority.ALWAYS);
        Button closeBtn = new Button("✕");
        closeBtn.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-font-size:17px;-fx-cursor:hand;-fx-padding:0 4;");
        HBox hdr = new HBox(titleLbl, closeBtn);
        hdr.setAlignment(Pos.CENTER_LEFT);
        hdr.setPadding(new Insets(10, 16, 10, 16));
        hdr.setStyle("-fx-background-color:" + Theme.BG_ELEVATED
                + ";-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");
        VBox panel = new VBox(0, hdr, content);
        VBox.setVgrow(content, Priority.ALWAYS);
        panel.setStyle("-fx-background-color:" + Theme.BG_WINDOW
                + ";-fx-background-radius:8;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.65),24,0,0,6);");
        // Panneau quasi plein écran (10 px de marge de chaque côté) ET à la même échelle que
        // le zoom global (police identique au reste de l'UI). Taille en espace design =
        // (fenêtre - 20) / f ; un Group héberge le panneau pour qu'il puisse dépasser la
        // taille de la fenêtre avant d'être ramené par le Scale(f) (un StackPane le briderait).
        double f = zoomFactor.getAsDouble();
        var wBind = rootPane.widthProperty().subtract(20).divide(f);
        var hBind = rootPane.heightProperty().subtract(20).divide(f);
        panel.minWidthProperty().bind(wBind);  panel.prefWidthProperty().bind(wBind);  panel.maxWidthProperty().bind(wBind);
        panel.minHeightProperty().bind(hBind); panel.prefHeightProperty().bind(hBind); panel.maxHeightProperty().bind(hBind);
        javafx.scene.Node panelHost = panel;
        if (f != 1.0) {
            panel.getTransforms().add(new javafx.scene.transform.Scale(f, f));   // pivot (0,0)
            panelHost = new javafx.scene.Group(panel);
        }
        Region dim = new Region();
        dim.setStyle("-fx-background-color:rgba(0,0,0,0.68);");
        StackPane overlay = new StackPane(dim, panelHost);
        overlay.setAlignment(Pos.CENTER);
        EventHandler<KeyEvent>[] escH = new EventHandler[1];
        Runnable close = () -> {
            if (onClose != null) onClose.run();
            panel.getChildren().remove(content);
            tileContent.getChildren().setAll(content);
            rootPane.getChildren().remove(overlay);
            if (rootPane.getScene() != null)
                rootPane.getScene().removeEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
        };
        escH[0] = ev -> { if (ev.getCode() == KeyCode.ESCAPE) close.run(); };
        dim.setOnMouseClicked(ev -> close.run());
        closeBtn.setOnAction(ev -> close.run());
        rootPane.getChildren().add(overlay);
        if (rootPane.getScene() != null)
            rootPane.getScene().addEventFilter(KeyEvent.KEY_PRESSED, escH[0]);
    }

    // ─── Helpers visuels ─────────────────────────────────────────────────────────

    private static HBox tileHeader(String title, Button expandBtn) {
        // Supprimer l'emoji en tête pour garder seulement le libellé
        String label = title.replaceAll("^[^\\p{L}\\d]+\\s*", "");
        Label lbl = new Label(label.toUpperCase());
        lbl.setStyle("-fx-font-size:10px;-fx-font-weight:bold;-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-letter-spacing:1;");
        HBox.setHgrow(lbl, Priority.ALWAYS);
        HBox hdr = new HBox(lbl, expandBtn);
        hdr.setAlignment(Pos.CENTER_LEFT);
        hdr.setPadding(new Insets(12, 12, 8, 16));
        // Titre intégré sur le fond de la carte (façon League Dashboard) : pas de
        // bandeau toolbar ni de séparateur — le fond élevé de la tuile transparaît.
        hdr.setStyle("-fx-background-color:transparent;");
        return hdr;
    }

    private static Button expandBtn() {
        Button b = new Button("⤢");
        b.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_MUTED
                + ";-fx-font-size:11px;-fx-cursor:hand;-fx-padding:1 4;"
                + "-fx-border-color:transparent;");
        b.setOnMouseEntered(e -> b.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-font-size:11px;-fx-cursor:hand;-fx-padding:1 4;-fx-border-color:transparent;"));
        b.setOnMouseExited( e -> b.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_MUTED
                + ";-fx-font-size:11px;-fx-cursor:hand;-fx-padding:1 4;-fx-border-color:transparent;"));
        return b;
    }

    private static void styleTile(VBox tile) {
        tile.setStyle("-fx-background-color:" + Theme.BG_ELEVATED
                + ";-fx-background-radius:10;"
                + "-fx-border-color:transparent;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);");   // même ombre que les cartes du League Dashboard
        Rectangle clip = new Rectangle();
        clip.setArcWidth(20); clip.setArcHeight(20);
        clip.widthProperty().bind(tile.widthProperty());
        clip.heightProperty().bind(tile.heightProperty());
        tile.setClip(clip);
    }

    private static Label kpiVal(String color) {
        Label l = new Label("—");
        l.setStyle("-fx-text-fill:" + color + ";-fx-font-size:26px;-fx-font-weight:bold;");
        return l;
    }

    private static Label labelSub(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;-fx-font-weight:bold;");
        return l;
    }

    private static String kpiCardStyle() {
        return "-fx-background-color:" + Theme.BG_ELEVATED
                + ";-fx-border-color:transparent"
                + ";-fx-border-radius:8;-fx-background-radius:8;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);";
    }

    private static VBox kpiCard(Label valueLabel, String subtitle) {
        VBox card = new VBox(2, valueLabel, labelSub(subtitle));
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(8, 12, 8, 12));
        card.setStyle(kpiCardStyle());
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private static HBox posItem(String posName, long naturel, long capable) {
        Label posLbl = new Label(posName);
        posLbl.setMinWidth(30);
        posLbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;-fx-font-weight:bold;");
        Label natLbl = new Label(String.valueOf(naturel));
        natLbl.setMinWidth(16);
        natLbl.setStyle("-fx-text-fill:" + (naturel > 0 ? Theme.RATING_EXCELLENT_BORDER : Theme.TEXT_MUTED)
                + ";-fx-font-size:10px;-fx-font-weight:bold;");
        Label capLbl = new Label(String.valueOf(capable));
        capLbl.setMinWidth(16);
        capLbl.setStyle("-fx-text-fill:" + (capable > 0 ? Theme.RATING_BON_BORDER : Theme.TEXT_MUTED)
                + ";-fx-font-size:10px;");
        HBox item = new HBox(2, posLbl, natLbl, capLbl);
        item.setAlignment(Pos.CENTER_LEFT);
        item.setMinWidth(72);
        return item;
    }

    private static HBox tdjItem(long count, String label) {
        Label countLbl = new Label(String.valueOf(count));
        countLbl.setMinWidth(16);
        countLbl.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:10px;-fx-font-weight:bold;");
        Label nameLbl = new Label(label);
        nameLbl.setMinWidth(68);
        nameLbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;");
        HBox item = new HBox(4, countLbl, nameLbl);
        item.setAlignment(Pos.CENTER_LEFT);
        return item;
    }

    private static Label sectionLbl(String text) {
        Label l = new Label(text.toUpperCase());
        l.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-font-size:10px;-fx-font-weight:bold;-fx-padding:0 0 6 0;");
        return l;
    }

    private static HBox profileRow(String label, long count, String fg, String bg) {
        Label badge = new Label(String.valueOf(count));
        badge.setMinWidth(40); badge.setAlignment(Pos.CENTER);
        badge.setStyle("-fx-background-color:" + bg + ";-fx-text-fill:" + fg
                + ";-fx-font-size:22px;-fx-font-weight:bold;-fx-cursor:hand;"
                + "-fx-background-radius:5;-fx-padding:4 12 4 12;");
        Label lbl = new Label(label);
        lbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:17px;");
        HBox row = new HBox(8, badge, lbl);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static String profileColor(String profile) {
        return switch (profile) {
            case "CLE" -> Theme.PROFILE_CLE_TEXT;
            case "SEC" -> Theme.PROFILE_SEC_TEXT;
            case "DEV" -> Theme.PROFILE_DEV_TEXT;
            case "GK"  -> Theme.PROFILE_GK_TEXT;
            default    -> Theme.TEXT_MUTED;
        };
    }

}

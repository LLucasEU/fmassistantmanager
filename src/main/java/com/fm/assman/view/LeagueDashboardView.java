package com.fm.assman.view;

import com.fm.assman.entities.Player;
import com.fm.assman.services.ClubLogos;
import com.fm.assman.services.LineupService;
import com.fm.assman.services.PlayerScorer;
import com.fm.assman.ui.Styles;
import com.fm.assman.ui.Theme;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.chart.*;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;

/**
 * Écran « League Dashboard » : analyse concurrentielle de la ligue importée.
 * L'objectif est de comparer les équipes entre elles ; le graphique par équipe
 * se base uniquement sur l'import « ligue ».
 */
public class LeagueDashboardView {

    /** Filtre de poste appliqué à toute la page. */
    private enum PosFilter { TOUS, CHAMP, GARDIENS }

    /** Attribut comparable dans la tuile « attributs » (libellé + accès à la note). */
    private record AttrChoice(String label, Function<Player, Integer> getter) {}

    /** Attributs comparés pour les joueurs de champ. */
    private static final AttrChoice[] OUTFIELD_STATS = {
        new AttrChoice("VITESSE",      p -> p.pace),
        new AttrChoice("ACCÉLÉRATION", p -> p.acceleration),
        new AttrChoice("DÉTENTE",      p -> p.jumping),
        new AttrChoice("TAILLE",       p -> p.heightCm()),
    };

    /** Attributs comparés pour les gardiens. */
    private static final AttrChoice[] GK_STATS = {
        new AttrChoice("AGILITÉ",  p -> p.agility),
        new AttrChoice("RÉFLEXES", p -> p.reflexes),
        new AttrChoice("AÉRIEN",   p -> p.aerialAbility),
    };

    /** Mode du TOP 5 de la tuile « attributs ». */
    private enum TopMode { EQUIPE, JOUEUR }

    private final PlayerScorer  scorer;
    private final LineupService lineups;
    private PosFilter filter   = PosFilter.TOUS;  // état persistant entre reconstructions
    private int       statIdx  = 0;               // attribut sélectionné dans le jeu actif
    private TopMode   topMode  = TopMode.JOUEUR;  // mode du TOP 5 attributs (Joueur par défaut)
    private int       xiAgeIdx = 0;               // filtre d'âge du terrain : 0 TOUS · 1 U21 · 2 U18
    private int       leagueIdx = 0;              // ligue affichée : 0 = L1 · 1 = LDC
    private Map<String, String> clubIds = new HashMap<>();   // nom de club → id (pour les logos)
    private List<Player> l1Players = List.of(), ldcPlayers = List.of(), mineRef = List.of();

    public LeagueDashboardView(PlayerScorer scorer, LineupService lineups) {
        this.scorer  = scorer;
        this.lineups = lineups;
    }

    /**
     * @param league tous les joueurs de la ligue importée
     * @param mine   mes joueurs (import club) — pour la note moyenne de mon équipe
     */
    public Node build(List<Player> l1, List<Player> ldc, List<Player> mine) {
        this.l1Players  = l1  != null ? l1  : List.of();
        this.ldcPlayers = ldc != null ? ldc : List.of();
        this.mineRef    = mine != null ? mine : List.of();

        VBox content = new VBox(12);
        content.setPadding(new Insets(0, 14, 14, 14));

        Runnable render = () -> {
            List<Player> league = leagueIdx == 1 ? ldcPlayers : l1Players;
            if (league.isEmpty()) { content.getChildren().setAll(emptyState()); return; }
            // Exclut les joueurs prêtés hors-ligue (affichés sous leur club de prêt).
            List<Player> leagueClubs = retainLeagueClubs(league);
            clubIds = leagueClubs.stream()
                    .filter(p -> p.club != null && p.clubId != null && !p.clubId.isBlank())
                    .collect(Collectors.toMap(p -> p.club, p -> p.clubId, (a, b) -> a));
            String myClub = clubName(mineRef);
            List<Player> l = applyFilter(leagueClubs);
            Node main = mainLayout(l, leagueClubs, myClub);
            VBox.setVgrow(main, Priority.ALWAYS);   // la grille absorbe l'espace, la bande salaires se cale en bas
            content.getChildren().setAll(
                    summaryCard(l, myClub),
                    main,
                    salaryTile(leagueClubs, myClub));
        };
        render.run();

        // Sélecteur de ligue (gauche) + sélecteur de poste (centré), épinglés en haut.
        HBox leagueSel = segmentSelector(new String[]{"L1", "LDC"}, leagueIdx, Theme.BG_ELEVATED,
                idx -> { leagueIdx = idx; render.run(); });
        // Sélecteur de poste centré sur TOUTE la largeur : un espace fantôme à droite, de
        // même largeur que le sélecteur de ligue à gauche, équilibre les deux côtés.
        HBox posSel = posSelector(render);
        Region sL = new Region(); HBox.setHgrow(sL, Priority.ALWAYS);
        Region sR = new Region(); HBox.setHgrow(sR, Priority.ALWAYS);
        Region rightBalance = new Region();
        rightBalance.minWidthProperty().bind(leagueSel.widthProperty());
        rightBalance.prefWidthProperty().bind(leagueSel.widthProperty());
        rightBalance.maxWidthProperty().bind(leagueSel.widthProperty());
        HBox selectorRow = new HBox(leagueSel, sL, posSel, sR, rightBalance);
        selectorRow.setAlignment(Pos.CENTER_LEFT);
        selectorRow.setPadding(new Insets(14, 14, 12, 14));
        selectorRow.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");

        ScrollPane scroll = wrapScroll(content);
        VBox root = new VBox(selectorRow, scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        root.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");
        return root;
    }

    private static ScrollPane wrapScroll(Node content) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);   // étire le contenu court à la hauteur du viewport (plein écran)
        scroll.setStyle("-fx-background:" + Theme.BG_WINDOW + ";-fx-background-color:" + Theme.BG_WINDOW + ";");
        return scroll;
    }

    /** Sélecteur segmenté centré : TOUS · CHAMP · GARDIENS. */
    private HBox posSelector(Runnable onChange) {
        return segmentSelector(new String[]{"TOUS", "CHAMP", "GARDIENS"},
                filter.ordinal(), Theme.BG_ELEVATED,
                idx -> { filter = PosFilter.values()[idx]; onChange.run(); });
    }

    /** Pastille segmentée générique : un bouton par label, segment {@code selected} en actif. */
    private static HBox segmentSelector(String[] labels, int selected, String pillBg, IntConsumer onSelect) {
        List<Button> btns = new ArrayList<>();
        HBox pill = new HBox(4);
        pill.setAlignment(Pos.CENTER);
        pill.setPadding(new Insets(4));
        pill.setStyle("-fx-background-color:" + pillBg + ";-fx-background-radius:22;");
        for (int i = 0; i < labels.length; i++) {
            int idx = i;
            Button b = new Button(labels[i]);
            b.setStyle(i == selected ? segOn() : segOff());
            btns.add(b);
            b.setOnAction(e -> {
                for (int j = 0; j < btns.size(); j++) btns.get(j).setStyle(j == idx ? segOn() : segOff());
                onSelect.accept(idx);
            });
            pill.getChildren().add(b);
        }
        return pill;
    }

    private static String segOn() {
        return "-fx-background-color:" + Theme.ACCENT + ";-fx-text-fill:white;"
                + "-fx-font-size:11px;-fx-font-weight:bold;-fx-padding:5 18 5 18;-fx-cursor:hand;-fx-background-radius:18;";
    }

    private static String segOff() {
        return "-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY + ";"
                + "-fx-font-size:11px;-fx-font-weight:600;-fx-padding:5 18 5 18;-fx-cursor:hand;-fx-background-radius:18;";
    }

    /** GARDIENS = note 20 au poste GB ; CHAMP = tous les autres. */
    private static boolean isGoalkeeper(Player p) {
        return p.goalKeeper != null && p.goalKeeper == 20;
    }

    private List<Player> applyFilter(List<Player> players) {
        return switch (filter) {
            case TOUS     -> players;
            case CHAMP    -> players.stream().filter(p -> !isGoalkeeper(p)).toList();
            case GARDIENS -> players.stream().filter(LeagueDashboardView::isGoalkeeper).toList();
        };
    }

    // ─── Tuiles ──────────────────────────────────────────────────────────────────

    private Node emptyState() {
        Label l = new Label("Aucun joueur de ligue importé.\n"
                + "Importe les joueurs de ta ligue depuis FMRTE via l'écran d'import.");
        l.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:13px;-fx-text-alignment:center;");
        l.setWrapText(true);
        VBox box = new VBox(16, l);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(60));
        box.setStyle(cardStyle());
        return box;
    }

    /** Carte 2 colonnes (50/50) : note moyenne de la ligue · note moyenne de mon équipe. */
    private Node summaryCard(List<Player> league, String myClub) {
        double leagueAvg = avgRating(league);
        double mineAvg   = avgRating(teamPlayers(league, myClub));

        VBox col1 = summaryColumn("NOTE MOYENNE DE LA LIGUE", leagueAvg, null);
        VBox col2 = summaryColumn("NOTE MOYENNE DE " + teamLabel(myClub), mineAvg, leagueAvg);
        col1.setMaxHeight(Double.MAX_VALUE);
        col2.setMaxHeight(Double.MAX_VALUE);
        // Séparateur central = bordure droite de la colonne gauche → pile au milieu (50/50).
        col1.setStyle("-fx-border-color:" + Theme.BORDER + "; -fx-border-width: 0 1 0 0;");

        GridPane card = new GridPane();
        ColumnConstraints c1 = new ColumnConstraints(); c1.setPercentWidth(50); c1.setFillWidth(true);
        ColumnConstraints c2 = new ColumnConstraints(); c2.setPercentWidth(50); c2.setFillWidth(true);
        card.getColumnConstraints().addAll(c1, c2);
        GridPane.setFillWidth(col1, true);  GridPane.setFillWidth(col2, true);
        GridPane.setFillHeight(col1, true); GridPane.setFillHeight(col2, true);
        card.add(col1, 0, 0);
        card.add(col2, 1, 0);
        card.setPadding(new Insets(18));
        card.setStyle(cardStyle());
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    /** Colonne de la carte résumé ; {@code leagueRef} non nul ajoute une flèche de tendance. */
    private VBox summaryColumn(String label, double avg, Double leagueRef) {
        Label value = new Label(avg > 0 ? String.valueOf((int) Math.ceil(avg)) : "—");
        value.setStyle("-fx-font-size:30px;-fx-font-weight:bold;-fx-text-fill:"
                + (avg > 0 ? Styles.ratingScoreColor(avg) : Theme.TEXT_MUTED) + ";");

        Node valueNode = value;
        if (leagueRef != null && avg > 0) {
            HBox h = new HBox(6, value, trendArrow(Math.ceil(avg), Math.ceil(leagueRef), 18));
            h.setAlignment(Pos.CENTER);
            valueNode = h;
        }

        Label lbl = new Label(label);
        lbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;-fx-font-weight:bold;");
        VBox col = new VBox(4, valueNode, lbl);
        col.setAlignment(Pos.CENTER);
        col.setPadding(new Insets(4, 24, 4, 24));
        HBox.setHgrow(col, Priority.ALWAYS);
        col.setMaxWidth(Double.MAX_VALUE);
        return col;
    }

    /** Flèche de tendance : ▲ vert (au-dessus), ▼ rouge (en-dessous), = gris (égal). */
    private static Label trendArrow(double mineVal, double leagueVal, int fontSize) {
        String glyph, color;
        if (mineVal > leagueVal)      { glyph = "▲"; color = Theme.GREEN; }
        else if (mineVal < leagueVal) { glyph = "▼"; color = Theme.RED; }
        else                          { glyph = "="; color = Theme.TEXT_MUTED; }
        Label l = new Label(glyph);
        l.setStyle("-fx-text-fill:" + color + ";-fx-font-size:" + fontSize + "px;-fx-font-weight:bold;");
        return l;
    }

    /**
     * Liste de barres horizontales (custom) : rating moyen de chaque club, la plus haute en
     * haut. Affiche le <b>logo</b> du club (repli id) ; mon club surligné en accent.
     */
    private Node teamRatingChart(List<Player> league, String myClub) {
        List<Map.Entry<String, Double>> ranked = league.stream()
                .filter(p -> p.club != null && !p.club.isBlank())
                .collect(Collectors.groupingBy(p -> p.club))
                .entrySet().stream()
                .map(e -> Map.entry(e.getKey(), avgRating(e.getValue())))
                .filter(e -> e.getValue() > 0)
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .toList();

        VBox rowsBox = new VBox(3);
        rowsBox.setMaxWidth(Double.MAX_VALUE);
        rowsBox.setMaxHeight(Double.MAX_VALUE);

        if (!ranked.isEmpty()) {
            double hi = Math.ceil(ranked.get(0).getValue()) + 1;
            double lo = Math.max(0, Math.floor(ranked.get(ranked.size() - 1).getValue()) - 2);
            double span = Math.max(1, hi - lo);
            int rank = 1;
            for (Map.Entry<String, Double> e : ranked) {
                String name = e.getKey();
                double v   = e.getValue();
                int    rnd = (int) Math.round(v);
                boolean mine = myClub != null && myClub.equals(name);
                double frac = Math.max(0.04, Math.min(1.0, (v - lo) / span));
                String color = Styles.ratingScoreColor(rnd);

                Label rk = new Label(rank++ + ".");
                rk.setMinWidth(24); rk.setAlignment(Pos.CENTER_RIGHT);
                rk.setStyle("-fx-text-fill:" + (mine ? Theme.ACCENT : Theme.TEXT_MUTED) + ";-fx-font-size:11px;"
                        + (mine ? "-fx-font-weight:bold;" : ""));

                HBox logoBox = new HBox(ClubLogos.cellNode(clubIds.get(name), name, 20));
                logoBox.setMinWidth(30); logoBox.setPrefWidth(30); logoBox.setAlignment(Pos.CENTER);

                HBox track = new HBox();
                HBox.setHgrow(track, Priority.ALWAYS);
                track.setMinWidth(30);
                Region fill = new Region();
                fill.setMinHeight(16); fill.setPrefHeight(16);
                fill.setStyle("-fx-background-color:" + color + ";-fx-background-radius:3;");
                fill.prefWidthProperty().bind(track.widthProperty().multiply(frac));
                fill.maxWidthProperty().bind(track.widthProperty().multiply(frac));
                track.getChildren().add(fill);

                Label valLbl = new Label(String.format(java.util.Locale.FRANCE, "%.1f", v));
                valLbl.setMinWidth(34); valLbl.setAlignment(Pos.CENTER_RIGHT);
                valLbl.setStyle("-fx-text-fill:" + color + ";-fx-font-size:13px;-fx-font-weight:bold;");

                HBox row = new HBox(8, rk, logoBox, track, valLbl);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setMinHeight(26);
                row.setPadding(new Insets(1, 4, 1, 4));
                if (mine) row.setStyle("-fx-background-color:" + Theme.ACCENT + "20;-fx-background-radius:5;");
                rowsBox.getChildren().add(row);
            }
        }

        ScrollPane scroll = new ScrollPane(rowsBox);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background:transparent;-fx-background-color:transparent;");
        // Masque la barre de défilement tout en gardant le scroll (molette/trackpad).
        scroll.getStylesheets().add("data:text/css;base64," + java.util.Base64.getEncoder().encodeToString(
                (".scroll-bar:vertical{-fx-pref-width:0;-fx-max-width:0;-fx-opacity:0;}"
               + ".scroll-bar:horizontal{-fx-pref-height:0;-fx-max-height:0;-fx-opacity:0;}")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)));

        VBox card = new VBox(scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        card.setStyle(cardStyle());
        card.setPadding(new Insets(14, 18, 16, 18));
        card.setMaxWidth(Double.MAX_VALUE);
        card.setMaxHeight(Double.MAX_VALUE);
        return card;
    }

    /** Logo du club + nom de l'équipe à côté (repli id si pas de logo). */
    private Node clubWithName(String clubId, String clubName, double logoSize) {
        Label nameLbl = new Label(clubName != null && !clubName.isBlank() ? clubName : "");
        nameLbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:11px;");
        HBox box = new HBox(6, ClubLogos.cellNode(clubId, clubName, logoSize), nameLbl);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    /** Colonnes du tableau TOP 15 : libellé, largeur %, alignement. */
    private static final String[] T15_HEADS = {"NOM", "ÉQUIPE", "ÂGE", "POSTE", "RATING", "SALAIRE", "PRIX"};
    private static final double[] T15_PCT   = {21, 28, 7, 10, 10, 12, 12};
    private static final HPos[]   T15_ALIGN = {
        HPos.LEFT, HPos.LEFT, HPos.CENTER, HPos.CENTER, HPos.CENTER, HPos.RIGHT, HPos.RIGHT};

    private VBox topRatingTile(List<Player> league, String myClub) {
        VBox tile = tile("TOP 15 LIGUE — RATING");
        List<Player> top = league.stream()
                .filter(p -> ratingValue(p) >= 0)
                .sorted(Comparator.comparingDouble((Player p) -> -ratingValue(p)))
                .limit(15).toList();
        if (top.isEmpty()) { tile.getChildren().add(muted("—")); return tile; }

        GridPane g = new GridPane();
        g.setHgap(6); g.setVgap(3);
        g.setMaxWidth(Double.MAX_VALUE);
        for (int c = 0; c < T15_PCT.length; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(T15_PCT[c]); cc.setHgrow(Priority.ALWAYS); cc.setHalignment(T15_ALIGN[c]);
            g.getColumnConstraints().add(cc);
        }
        for (int c = 0; c < T15_HEADS.length; c++) g.add(t15Head(T15_HEADS[c], T15_ALIGN[c]), c, 0);

        int r = 1;
        for (Player p : top) {
            boolean mine = isMine(p.club, myClub);
            double rv = ratingValue(p);
            Label nameCell = t15Cell(p.name, HPos.LEFT, mine ? Theme.ACCENT : Theme.TEXT_PRIMARY, mine);
            installCopy(nameCell, p.name);
            g.add(nameCell, 0, r);
            Node clubCell = clubWithName(p.clubId, p.club, 18);   // logo + nom de l'équipe
            GridPane.setHalignment(clubCell, HPos.LEFT);
            g.add(clubCell, 1, r);
            g.add(t15Cell(p.age != null ? String.valueOf(p.age) : "—", HPos.CENTER, Theme.TEXT_SECONDARY, false), 2, r);
            g.add(t15Pos(bestPosAbbr(p)), 3, r);
            g.add(t15Cell(rv >= 0 ? String.valueOf((int) Math.ceil(rv)) : "—",
                    HPos.CENTER, OnzeView.ratingColor(p.rating), true), 4, r);
            g.add(t15Cell(wageStr(p),  HPos.RIGHT, Theme.TEXT_SECONDARY, false), 5, r);
            g.add(t15Cell(priceStr(p), HPos.RIGHT, Theme.TEXT_SECONDARY, false), 6, r);
            r++;
        }

        // Lignes réparties pour remplir la hauteur de la tuile (s'adapte à la taille d'écran) :
        // en-tête à hauteur naturelle, puis chaque ligne de données grandit à parts égales.
        RowConstraints headRc = new RowConstraints();
        headRc.setValignment(javafx.geometry.VPos.CENTER);
        g.getRowConstraints().add(headRc);
        for (int k = 0; k < top.size(); k++) {
            RowConstraints rc = new RowConstraints();
            rc.setVgrow(Priority.ALWAYS);
            rc.setValignment(javafx.geometry.VPos.CENTER);
            g.getRowConstraints().add(rc);
        }
        g.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(g, Priority.ALWAYS);

        tile.getChildren().add(g);
        return tile;
    }

    /**
     * Tuile horizontale « SALAIRES » (bas du dashboard) : masse salariale de mon club,
     * masse moyenne par club de la ligue, rang de mon club et salaire moyen par joueur.
     * Basée sur l'effectif complet (indépendante du filtre TOUS/CHAMP/GARDIENS).
     */
    private VBox salaryTile(List<Player> league, String myClub) {
        VBox tile = tile("SALAIRES");

        Map<String, Long> totals = league.stream()
                .filter(p -> p.club != null && !p.club.isBlank() && p.wages != null && p.wages > 0)
                .collect(Collectors.groupingBy(p -> p.club, Collectors.summingLong(p -> p.wages)));
        if (totals.isEmpty()) { tile.getChildren().add(muted("—")); return tile; }

        long   mineTotal = myClub != null ? totals.getOrDefault(myClub, 0L) : 0L;
        double avgClub   = totals.values().stream().mapToLong(Long::longValue).average().orElse(0);
        long   rank      = totals.values().stream().filter(v -> v > mineTotal).count() + 1;

        double leagueAvgPlayer = league.stream().filter(p -> p.wages != null && p.wages > 0)
                .mapToInt(p -> p.wages).average().orElse(0);
        double mineAvgPlayer = teamPlayers(league, myClub).stream().filter(p -> p.wages != null && p.wages > 0)
                .mapToInt(p -> p.wages).average().orElse(0);

        boolean hasMine = myClub != null && mineTotal > 0;

        HBox row = new HBox(
                moneyCol("MASSE SALARIALE — " + teamLabel(myClub),
                        hasMine ? money(mineTotal) : "—", hasMine ? Theme.ACCENT : Theme.TEXT_MUTED, true),
                moneyCol("MASSE MOYENNE / CLUB", money((long) avgClub), Theme.TEXT_PRIMARY, true),
                moneyCol("RANG MASSE SALARIALE",
                        hasMine ? rank + "ᵉ / " + totals.size() : "—",
                        hasMine ? Theme.ACCENT : Theme.TEXT_MUTED, true),
                moneyCol("SALAIRE MOYEN / JOUEUR",
                        hasMine ? money((long) mineAvgPlayer) : money((long) leagueAvgPlayer),
                        hasMine ? Theme.ACCENT : Theme.TEXT_PRIMARY, false));
        row.setAlignment(Pos.CENTER);
        tile.getChildren().add(row);
        return tile;
    }

    /** Colonne de la tuile salaires : grande valeur + libellé, séparateur droit optionnel. */
    private VBox moneyCol(String label, String value, String valueColor, boolean separator) {
        Label v = new Label(value);
        v.setStyle("-fx-font-size:20px;-fx-font-weight:bold;-fx-text-fill:" + valueColor + ";");
        Label l = new Label(label);
        l.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:9px;-fx-font-weight:bold;");
        VBox box = new VBox(3, v, l);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(2, 16, 2, 16));
        box.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(box, Priority.ALWAYS);
        if (separator) box.setStyle("-fx-border-color:" + Theme.BORDER + "; -fx-border-width:0 1 0 0;");
        return box;
    }

    /** Formate un montant annuel en euros : « 12,3 M€ » (« 45 M€ » au-delà de 10 M). */
    private static String money(long euros) {
        double m = euros / 1_000_000.0;
        return String.format(java.util.Locale.FRANCE, m >= 10 ? "%.0f M€" : "%.1f M€", m);
    }

    private Label t15Head(String text, HPos align) {
        Label l = new Label(text);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(hposToPos(align));
        l.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:8px;-fx-font-weight:bold;");
        return l;
    }

    /** Rend un libellé de nom cliquable : clic = copie du nom dans le presse-papier. */
    private static void installCopy(Label lbl, String name) {
        if (name == null || name.isBlank()) return;
        lbl.setStyle(lbl.getStyle() + "-fx-cursor:hand;");
        lbl.setOnMouseClicked(e -> {
            javafx.scene.input.ClipboardContent cc = new javafx.scene.input.ClipboardContent();
            cc.putString(name);
            javafx.scene.input.Clipboard.getSystemClipboard().setContent(cc);
            e.consume();
        });
    }

    private Label t15Cell(String text, HPos align, String color, boolean bold) {
        Label l = new Label(text != null && !text.isBlank() ? text : "—");
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(hposToPos(align));
        l.setStyle("-fx-text-fill:" + color + ";-fx-font-size:10px;" + (bold ? "-fx-font-weight:bold;" : ""));
        return l;
    }

    private Label t15Pos(String abbr) {
        Label l = new Label(abbr);
        l.setStyle(Styles.posBadgeStyle(abbr));   // même badge que les tableaux Club / Scouting
        GridPane.setHalignment(l, HPos.CENTER);
        return l;
    }

    private static Pos hposToPos(HPos h) {
        return switch (h) { case LEFT -> Pos.CENTER_LEFT; case RIGHT -> Pos.CENTER_RIGHT; default -> Pos.CENTER; };
    }

    /** Abréviation du meilleur poste naturel du joueur (priorité aux postes de la compo). */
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

    private static String wageStr(Player p) {
        return (p.wages == null || p.wages == 0) ? "—" : PlayerTableView.wageMillions(p.wages);
    }

    private static String priceStr(Player p) {
        return (p.askingPrice == null || p.askingPrice == 0) ? "—"
                : String.format(java.util.Locale.FRANCE, "%.1f", p.askingPrice / 1_000_000.0) + "M€";
    }

    /**
     * Tuile « attributs » : sélecteur VITESSE/ACCÉLÉRATION/DÉTENTE, comparaison de la
     * moyenne ligue vs mon équipe, puis TOP 5 (équipes ou joueurs) sur l'attribut choisi.
     */
    private VBox statCompareTile(List<Player> league, String myClub) {
        VBox tile = tile("ATTRIBUTS — LIGUE vs " + teamLabel(myClub));

        // Jeu d'attributs selon le filtre : gardiens → agilité/réflexes/aérien, sinon champ.
        AttrChoice[] set = filter == PosFilter.GARDIENS ? GK_STATS : OUTFIELD_STATS;
        if (statIdx >= set.length) statIdx = 0;

        // Mon équipe = sous-ensemble de la ligue (même source que le TOP 5 → moyennes cohérentes).
        List<Player> myTeam = teamPlayers(league, myClub);

        VBox  compareBox = new VBox(2);
        compareBox.setPadding(new Insets(0, 40, 0, 40));   // colonnes LIGUE/MON ÉQUIPE rapprochées du centre
        Label topTitle   = sectionLabel("");
        VBox  top5Box    = new VBox(2);
        top5Box.setPadding(new Insets(0, 28, 0, 28));       // lignes TOP 5 moins proches des bords

        Runnable render = () -> {
            Function<Player, Integer> g = set[statIdx].getter();
            compareBox.getChildren().setAll(attrCompareRow(avgAttr(league, g), avgAttr(myTeam, g), myClub));
            topTitle.setText(topMode == TopMode.EQUIPE ? "TOP 5 ÉQUIPES" : "TOP 5 JOUEURS");
            top5Box.getChildren().setAll(buildTop5(league, g, myClub));
        };

        HBox attrRow = new HBox(segmentSelector(
                new String[]{set[0].label(), set[1].label(), set[2].label()},
                statIdx, Theme.BG_WINDOW,
                idx -> { statIdx = idx; render.run(); }));
        attrRow.setAlignment(Pos.CENTER);
        attrRow.setPadding(new Insets(2, 0, 6, 0));

        HBox modeRow = new HBox(segmentSelector(
                new String[]{"ÉQUIPE", "JOUEUR"},
                topMode.ordinal(), Theme.BG_WINDOW,
                idx -> { topMode = TopMode.values()[idx]; render.run(); }));
        modeRow.setAlignment(Pos.CENTER);
        modeRow.setPadding(new Insets(8, 0, 4, 0));

        tile.getChildren().addAll(attrRow, compareBox, modeRow, topTitle, top5Box);
        render.run();
        return tile;
    }

    /** Comparaison côte à côte : moyenne de l'attribut pour la ligue et pour mon équipe. */
    private HBox attrCompareRow(double leagueAvg, double mineAvg, String myClub) {
        HBox row = new HBox(miniStat("LIGUE", leagueAvg, null),
                            miniStat(teamLabel(myClub), mineAvg, leagueAvg));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    /** Mini-stat ; {@code leagueRef} non nul ajoute une flèche de tendance (sur la valeur arrondie). */
    private VBox miniStat(String label, double avg, Double leagueRef) {
        int rounded = (int) Math.ceil(avg);
        Label v = new Label(avg > 0 ? String.valueOf(rounded) : "—");
        v.setStyle("-fx-font-size:22px;-fx-font-weight:bold;-fx-text-fill:"
                + (avg > 0 ? Styles.ratingTextColor(rounded) : Theme.TEXT_MUTED) + ";");

        Node valueNode = v;
        if (leagueRef != null && avg > 0) {
            HBox h = new HBox(5, v, trendArrow(rounded, Math.ceil(leagueRef), 13));
            h.setAlignment(Pos.CENTER);
            valueNode = h;
        }

        Label l = new Label(label);
        l.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:9px;-fx-font-weight:bold;");
        VBox box = new VBox(2, valueNode, l);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    /** TOP 5 sur l'attribut {@code g} : par équipe (moyenne) ou par joueur (valeur brute). */
    private List<HBox> buildTop5(List<Player> league, Function<Player, Integer> g, String myClub) {
        List<HBox> rows = new ArrayList<>();
        if (topMode == TopMode.EQUIPE) {
            List<Map.Entry<String, Double>> top = league.stream()
                    .filter(p -> p.club != null && !p.club.isBlank())
                    .collect(Collectors.groupingBy(p -> p.club))
                    .entrySet().stream()
                    .map(e -> Map.entry(e.getKey(), avgAttr(e.getValue(), g)))
                    .filter(e -> e.getValue() > 0)
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                    .limit(5).toList();
            int i = 1;
            for (Map.Entry<String, Double> e : top) {
                String nm = e.getKey();
                rows.add(statRowNode(i++, clubWithName(clubIds.get(nm), nm, 18), e.getValue(), isMine(nm, myClub)));
            }
        } else {
            List<Player> top = league.stream()
                    .filter(p -> { Integer v = g.apply(p); return v != null && v > 0; })
                    .sorted(Comparator.comparingInt((Player p) -> g.apply(p)).reversed())
                    .limit(5).toList();
            int i = 1;
            for (Player p : top) {
                Label nameLbl = new Label(p.name != null ? p.name : "?");
                nameLbl.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;");
                installCopy(nameLbl, p.name);
                HBox primary = new HBox(8, nameLbl, clubWithName(p.clubId, p.club, 16));
                primary.setAlignment(Pos.CENTER_LEFT);
                rows.add(statRowNode(i++, primary, g.apply(p), isMine(p.club, myClub)));
            }
        }
        if (rows.isEmpty()) rows.add(new HBox(muted("—")));
        return rows;
    }

    /** Ligne de classement : rang · contenu (logo / nom+logo) · valeur colorée 1-20. */
    private HBox statRowNode(int rank, Node primary, double value, boolean mine) {
        Label rk = new Label(String.format("%2d.", rank));
        rk.setMinWidth(22);
        rk.setStyle("-fx-text-fill:" + (mine ? Theme.ACCENT : Theme.TEXT_MUTED) + ";-fx-font-size:10px;"
                + (mine ? "-fx-font-weight:bold;" : ""));

        HBox left = new HBox(8, rk, primary);
        left.setAlignment(Pos.CENTER_LEFT);
        left.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(left, Priority.ALWAYS);

        int rounded = (int) Math.ceil(value);
        Label val = new Label(String.valueOf(rounded));
        val.setMinWidth(40); val.setAlignment(Pos.CENTER_RIGHT);
        val.setStyle("-fx-text-fill:" + Styles.ratingTextColor(rounded)
                + ";-fx-font-size:11px;-fx-font-weight:bold;");

        HBox row = new HBox(8, left, val);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(2, 4, 2, 4));
        if (mine) row.setStyle("-fx-background-color:" + Theme.ACCENT + "20;-fx-background-radius:5;");
        return row;
    }

    private static double avgAttr(List<Player> players, Function<Player, Integer> g) {
        return players.stream().map(g).filter(v -> v != null && v > 0).mapToInt(Integer::intValue).average().orElse(0);
    }

    private static final double PITCH_BADGE_W = 96, PITCH_BADGE_H = 82;

    /**
     * Tuile « meilleur XI » : terrain de la <b>composition active</b> (pilotée par le
     * sélecteur de compo près du bouton import) avec, à chaque poste, le meilleur joueur
     * de la ligue naturel (note 20) à ce poste. Les postes répétés reçoivent des joueurs distincts.
     */
    private VBox bestXiTile(List<Player> league, String myClub) {
        LineupService.Formation f = lineups.activeFormation();
        VBox tile = tile("MEILLEUR XI — " + f.name);
        tile.setMaxHeight(Double.MAX_VALUE);

        VBox body = new VBox();
        body.setAlignment(Pos.CENTER);
        body.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(body, Priority.ALWAYS);

        Runnable render = () -> body.getChildren().setAll(buildPitch(xiAgeFilter(league), f, myClub));

        HBox selRow = new HBox(segmentSelector(new String[]{"TOUS", "U21", "U18"}, xiAgeIdx,
                Theme.BG_WINDOW, idx -> { xiAgeIdx = idx; render.run(); }));
        selRow.setAlignment(Pos.CENTER);
        selRow.setMaxWidth(Double.MAX_VALUE);
        selRow.setPadding(new Insets(2, 0, 10, 0));

        tile.getChildren().addAll(selRow, body);
        render.run();
        return tile;
    }

    /** Filtre d'âge du terrain : TOUS · U21 (≤ 21 ans) · U18 (≤ 18 ans). */
    private List<Player> xiAgeFilter(List<Player> league) {
        int maxAge = switch (xiAgeIdx) { case 1 -> 21; case 2 -> 18; default -> Integer.MAX_VALUE; };
        if (maxAge == Integer.MAX_VALUE) return league;
        return league.stream().filter(p -> p.age != null && p.age <= maxAge).toList();
    }

    /** Terrain centré de la composition {@code f}, un badge (meilleur joueur 20) par poste. */
    private StackPane buildPitch(List<Player> league, LineupService.Formation f, String myClub) {
        final double W = 400, H = 540;
        Canvas canvas = OnzeView.drawPitchCanvas(W, H);
        Pane layer = new Pane();
        layer.setPrefSize(W, H);
        layer.setPickOnBounds(false);

        Map<String, List<Player>> byPos = new HashMap<>();
        Map<String, Integer> used = new HashMap<>();
        for (LineupService.Slot slot : f.slots) {
            String pt = slot.posType();
            List<Player> pool = byPos.computeIfAbsent(pt, k -> league.stream()
                    .filter(p -> lineups.rawPosValue(p, k) == 20)
                    .sorted(Comparator.comparingDouble(LeagueDashboardView::ratingValue).reversed())
                    .toList());
            int i = used.merge(pt, 1, Integer::sum) - 1;
            Player best = i < pool.size() ? pool.get(i) : null;

            Node badge = pitchBadge(pt, best, myClub);
            badge.setLayoutX(slot.x() * W - PITCH_BADGE_W / 2);
            badge.setLayoutY(slot.y() * H - PITCH_BADGE_H / 2);
            layer.getChildren().add(badge);
        }

        StackPane pitch = new StackPane(canvas, layer);
        pitch.setMinSize(W, H); pitch.setPrefSize(W, H); pitch.setMaxSize(W, H);
        return pitch;
    }

    /** Emplacement terrain (même rendu que l'effectif) : maillot + barre de poste + nom + rating. */
    private Node pitchBadge(String posType, Player p, String myClub) {
        boolean has = p != null && p.name != null && !p.name.isBlank();
        boolean mine = has && isMine(p.club, myClub);

        Region jersey = OnzeView.jerseyNode(30, 24, has ? "#9aa0b2" : "#3a3d4a");

        Label posBar = new Label(posType);
        posBar.setMaxWidth(Double.MAX_VALUE);
        posBar.setAlignment(Pos.CENTER);
        posBar.setStyle("-fx-background-color: " + Styles.posColor(posType) + "; -fx-text-fill: " + Theme.TEXT_WHITE + ";"
                + "-fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 4 2 4; -fx-background-radius: 5 5 0 0;");

        VBox box = new VBox(posBar);
        box.setFillWidth(true);
        // Mes joueurs : seulement la bordure en accent (fond inchangé).
        box.setStyle("-fx-background-color: #0c0d12; -fx-background-radius: 6;"
                + "-fx-border-color: " + (mine ? Theme.ACCENT : Theme.BORDER) + "; -fx-border-width: 1.5; -fx-border-radius: 6;");

        if (has) {
            String display = p.name;
            int sp = display.lastIndexOf(' ');
            if (sp > 0) display = display.substring(sp + 1);
            if (display.length() > 13) display = display.substring(0, 13) + "…";
            Label nameLbl = new Label(display);
            nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_WHITE + "; -fx-font-size: 10px; -fx-font-weight: bold;");
            installCopy(nameLbl, p.name);   // clic = copie du nom complet
            HBox nameRow = new HBox(nameLbl);
            nameRow.setAlignment(Pos.CENTER);
            nameRow.setPadding(new Insets(2, 3, 1, 3));

            double rv = ratingValue(p);
            Label ratingLbl = new Label(rv >= 0 ? String.valueOf((int) Math.ceil(rv)) : "—");
            ratingLbl.setStyle("-fx-text-fill: " + OnzeView.ratingColor(p.rating)
                    + "; -fx-font-size: 9px; -fx-font-weight: bold;");
            Label ageLbl = new Label(p.age != null ? p.age + " ans" : "—");
            ageLbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 9px;");
            HBox statRow = new HBox(5, ratingLbl, ageLbl);
            statRow.setAlignment(Pos.CENTER);
            statRow.setPadding(new Insets(0, 3, 1, 3));

            javafx.scene.image.ImageView logoIv = ClubLogos.view(p.clubId, 16);   // logo du club
            Node teamNode;
            if (logoIv != null) {
                ClubLogos.installTooltip(logoIv, p.club);
                teamNode = logoIv;
            } else {
                Label teamLbl = new Label(p.clubId != null ? p.clubId : "");   // repli sur l'id
                teamLbl.setMaxWidth(PITCH_BADGE_W - 8);
                teamLbl.setStyle("-fx-text-fill: " + (mine ? Theme.ACCENT : Theme.TEXT_MUTED) + "; -fx-font-size: 8px;"
                        + (mine ? " -fx-font-weight: bold;" : ""));
                teamNode = teamLbl;
            }
            HBox teamRow = new HBox(teamNode);
            teamRow.setAlignment(Pos.CENTER);
            teamRow.setPadding(new Insets(0, 3, 2, 3));

            box.getChildren().addAll(nameRow, statRow, teamRow);
        } else {
            Label none = new Label("None");
            none.setMaxWidth(Double.MAX_VALUE);
            none.setAlignment(Pos.CENTER);
            none.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 10px; -fx-padding: 3 4 4 4;");
            box.getChildren().add(none);
        }

        VBox slot = new VBox(-3, jersey, box);
        slot.setAlignment(Pos.CENTER);
        slot.setPrefWidth(PITCH_BADGE_W);
        return slot;
    }

    /** Joueurs de la ligue appartenant à mon club (même source que le TOP 5 et le graphique). */
    private static List<Player> teamPlayers(List<Player> league, String myClub) {
        if (myClub == null) return List.of();
        return league.stream().filter(p -> myClub.equals(p.club)).toList();
    }

    /** Nom de mon club = club le plus représenté parmi mes joueurs, ou {@code null}. */
    private static String clubName(List<Player> players) {
        return players.stream()
                .map(p -> p.club)
                .filter(c -> c != null && !c.isBlank())
                .collect(Collectors.groupingBy(c -> c, Collectors.counting()))
                .entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    /** Libellé d'équipe = nom du club (en majuscules), ou « MON ÉQUIPE » si inconnu. */
    private String teamLabel(String myClub) {
        return myClub != null ? myClub.toUpperCase(java.util.Locale.FRANCE) : "MON ÉQUIPE";
    }

    private Label sectionLabel(String s) {
        Label l = new Label(s);
        l.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;-fx-font-weight:bold;-fx-padding:0 0 4 0;");
        return l;
    }

    // ─── Helpers UI ──────────────────────────────────────────────────────────────

    private static String cardStyle() {
        return "-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);";
    }

    private VBox tile(String title) {
        // Titre de tuile retiré (vue épurée) ; le paramètre reste pour documenter la tuile.
        VBox box = new VBox(3);
        box.setPadding(new Insets(14, 18, 16, 18));
        box.setStyle(cardStyle());
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    /** {@code true} si {@code club} est mon club (insensible à la casse). */
    private static boolean isMine(String club, String myClub) {
        return myClub != null && club != null && myClub.equalsIgnoreCase(club);
    }

    private Label muted(String s) {
        Label l = new Label(s);
        l.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:11px;");
        return l;
    }

    // ─── Charts ──────────────────────────────────────────────────────────────────

    /** BarChart horizontal : valeurs sur l'axe X, catégories (équipes) sur l'axe Y. */
    private static BarChart<Number, String> makeBarChart(int count) {
        NumberAxis   xAxis = new NumberAxis();
        CategoryAxis yAxis = new CategoryAxis();
        xAxis.setMinorTickVisible(false);
        BarChart<Number, String> chart = new BarChart<>(xAxis, yAxis);
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setBarGap(2);
        chart.setCategoryGap(6);
        chart.setPrefHeight(Math.max(300, count * 26 + 40));   // hauteur selon le nombre d'équipes
        chart.setMaxWidth(Double.MAX_VALUE);
        chart.setMaxHeight(Double.MAX_VALUE);                   // peut remplir la hauteur de sa colonne
        chart.getStylesheets().add(chartCss());
        chart.setStyle("-fx-background-color:transparent;");
        return chart;
    }

    private static VBox chartCard(String title, BarChart<Number, String> chart) {
        // Titre de tuile retiré (vue épurée) ; le paramètre reste pour documenter la tuile.
        VBox card = new VBox(3, chart);
        VBox.setVgrow(chart, Priority.ALWAYS);
        card.setStyle(cardStyle());
        card.setPadding(new Insets(14, 18, 16, 18));
        card.setMaxWidth(Double.MAX_VALUE);
        card.setMaxHeight(Double.MAX_VALUE);
        return card;
    }

    /**
     * Disposition principale en 3 tiers de largeur :
     * <ul>
     *   <li>colonne 1 : graphique rating (pleine hauteur) ;</li>
     *   <li>colonne 2 : attributs (haut) puis TOP 15 (bas) ;</li>
     *   <li>colonne 3 : salaires (haut) puis meilleur XI (bas).</li>
     * </ul>
     */
    private Node mainLayout(List<Player> l, List<Player> fullLeague, String myClub) {
        Node chart = teamRatingChart(l, myClub);

        // Tuile du bas (TOP 15) étirée pour combler la hauteur de la colonne → bord bas
        // aligné avec le graphique (col 1) et le terrain (col 3), pas d'espace vide.
        VBox topTile = topRatingTile(l, myClub);
        topTile.setMaxHeight(Double.MAX_VALUE);
        VBox col2 = new VBox(12, statCompareTile(l, myClub), topTile);
        VBox.setVgrow(topTile, Priority.ALWAYS);
        VBox col3 = bestXiTile(fullLeague, myClub);   // terrain indépendant du filtre TOUS/CHAMP/GARDIENS
        col2.setMaxWidth(Double.MAX_VALUE);
        col3.setMaxWidth(Double.MAX_VALUE);
        col3.setMaxHeight(Double.MAX_VALUE);   // s'étire pour centrer le terrain verticalement

        GridPane g = new GridPane();
        g.setHgap(12);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(100.0 / 3); c.setHgrow(Priority.ALWAYS); c.setFillWidth(true);
            g.getColumnConstraints().add(c);
        }
        for (Node n : new Node[]{chart, col2, col3}) {
            GridPane.setFillWidth(n, true);
            GridPane.setFillHeight(n, true);
            GridPane.setVgrow(n, Priority.ALWAYS);   // les colonnes absorbent la hauteur dispo
        }
        g.add(chart, 0, 0);
        g.add(col2,  1, 0);
        g.add(col3,  2, 0);
        return g;
    }

    /** Affiche la valeur d'une barre horizontale, juste à droite (couleur = couleur de la barre). */
    private static void addBarValueLabel(XYChart.Data<Number, String> data, String color) {
        Node bar = data.getNode();
        if (bar == null) return;
        javafx.scene.text.Text label = new javafx.scene.text.Text(
                String.valueOf((int) Math.ceil(data.getXValue().doubleValue())));
        label.setStyle("-fx-fill:" + color + ";-fx-font-size:14px;-fx-font-weight:bold;");
        label.setTextOrigin(javafx.geometry.VPos.CENTER);
        label.setManaged(false);

        // La barre a souvent déjà son parent (le plot) au moment de l'appel : on attache
        // tout de suite, et on réessaie si le parent change.
        Runnable attach = () -> {
            if (bar.getParent() instanceof Group g && !g.getChildren().contains(label)) g.getChildren().add(label);
        };
        attach.run();
        bar.parentProperty().addListener((o, ov, parent) -> attach.run());

        Runnable place = () -> {
            javafx.geometry.Bounds b = bar.getBoundsInParent();
            label.setLayoutX(Math.round(b.getMaxX() + 6));               // juste à droite de la barre
            label.setLayoutY(Math.round(b.getMinY() + b.getHeight() / 2)); // centré verticalement
        };
        place.run();
        bar.boundsInParentProperty().addListener((o, ov, b) -> place.run());
    }

    private static String chartCss() {
        String css =
            ".chart-plot-background{-fx-background-color:transparent;}" +
            ".chart{-fx-background-color:transparent;}" +
            ".chart-title{-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;-fx-font-weight:bold;}" +
            ".axis{-fx-tick-label-fill:" + Theme.TEXT_SECONDARY + ";}" +
            ".axis>.axis-label{-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;}" +
            ".chart-vertical-grid-lines{-fx-stroke:" + Theme.BORDER + ";-fx-opacity:0.25;}" +
            ".chart-horizontal-grid-lines{-fx-stroke:" + Theme.BORDER + ";-fx-opacity:0.25;}" +
            ".chart-alternative-row-fill{-fx-fill:transparent;-fx-stroke:transparent;}" +
            ".chart-alternative-column-fill{-fx-fill:transparent;-fx-stroke:transparent;}" +
            ".chart-vertical-zero-line{-fx-stroke:" + Theme.BORDER + ";}" +
            ".chart-horizontal-zero-line{-fx-stroke:" + Theme.BORDER + ";}" +
            ".default-color0.chart-bar{-fx-bar-fill:" + Theme.ACCENT + ";}";
        return "data:text/css;base64," +
            Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
    }

    // ─── Calculs ─────────────────────────────────────────────────────────────────

    private static double ratingValue(Player p) {
        if (p.rating == null || p.rating.isBlank()) return -1;
        try { return Double.parseDouble(p.rating.trim().replace(',', '.')); }
        catch (NumberFormatException e) { return -1; }
    }

    private static double avgRating(List<Player> players) {
        return players.stream().mapToDouble(LeagueDashboardView::ratingValue).filter(v -> v >= 0).average().orElse(0);
    }

    /** Effectif minimal pour qu'un club soit considéré comme un vrai club de la ligue. */
    private static final int MIN_LEAGUE_SQUAD = 11;

    /**
     * Ne conserve que les joueurs des vrais clubs de la ligue, écartant les prêts hors-ligue.
     * <p>L'import « ligue » récupère l'effectif complet de chaque club de la ligue ; un joueur
     * prêté apparaît sous son club de prêt, lequel — s'il est hors-ligue — ne récolte qu'1 à 3
     * joueurs. On ne garde donc que les clubs comptant au moins {@link #MIN_LEAGUE_SQUAD}
     * joueurs, ce qui retire de fait ces clubs de prêt et les joueurs prêtés hors-ligue.
     */
    private static List<Player> retainLeagueClubs(List<Player> league) {
        Map<String, Long> counts = league.stream()
                .filter(p -> p.club != null && !p.club.isBlank())
                .collect(Collectors.groupingBy(p -> p.club, Collectors.counting()));
        Set<String> leagueClubs = counts.entrySet().stream()
                .filter(e -> e.getValue() >= MIN_LEAGUE_SQUAD)
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
        return league.stream()
                .filter(p -> p.club != null && leagueClubs.contains(p.club))
                .toList();
    }
}

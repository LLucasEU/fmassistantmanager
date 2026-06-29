package com.fm.assman.view;

import com.fm.assman.controller.TabContext;
import com.fm.assman.entities.Player;
import com.fm.assman.services.LineupService;
import com.fm.assman.services.PlayerScorer;
import com.fm.assman.ui.Styles;
import com.fm.assman.ui.Theme;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.transform.Scale;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;
import javafx.stage.Popup;

import java.util.*;
import java.util.function.Consumer;

/**
 * Construit la vue des 4 compositions (Onze) pour l'onglet Mon Club.
 *
 * <h3>Contenu</h3>
 * <ul>
 *   <li>4 cartes de terrain côte à côte (H1 / H2 / E1 / E2)</li>
 *   <li>Panneau de répartition des profils (Clés / Secondaires / Développement / Pool)</li>
 * </ul>
 *
 * <h3>Interactions</h3>
 * <ul>
 *   <li>Clic sur un emplacement → sélecteur de joueur (picker)</li>
 *   <li>Glisser-déposer entre emplacements du même terrain ou de terrains différents</li>
 *   <li>Surlignage des emplacements d'un joueur au survol dans le panneau de répartition</li>
 * </ul>
 *
 * <p>Après chaque modification des compositions, {@code onSquadsChanged} est invoqué
 * pour recalculer les profils, rafraîchir le tableau et sauvegarder le cache.</p>
 */
public class OnzeView {

    private final PlayerScorer          scorer;
    private final LineupService         lineups;
    private final Consumer<TabContext>  onSquadsChanged;

    /** Référence d'un emplacement pour la surbrillance croisée joueurs ↔ postes. */
    private record SlotRef(VBox slot, VBox box, Region jersey, String posType, String normalBorder) {}

    // Réinitialisés à chaque build() : emplacements, lignes et labels nom de chaque joueur.
    private List<SlotRef>      slotRefs     = new ArrayList<>();
    private Map<Player, HBox>  rowByPlayer  = new HashMap<>();
    private Map<Player, Label> nameByPlayer = new HashMap<>();

    private static final String ROW_STYLE = "-fx-cursor: hand; -fx-padding: 1 0;";

    /** Couleur distinctive du terrain/badge « Coupe » (gris, pour ne pas confondre avec « Clés »). */
    private static final String CUP_COLOR = Theme.CUP;

    /** Vrai quand le terrain Coupe remplace les 4 terrains de championnat. */
    private boolean cupActive = false;

    /**
     * @param onSquadsChanged callback appelé après toute modification des compositions
     *                        (typiquement {@code AppController::recomputeProfilesFromSquads})
     */
    public OnzeView(PlayerScorer scorer, LineupService lineups,
                    Consumer<TabContext> onSquadsChanged) {
        this.scorer          = scorer;
        this.lineups         = lineups;
        this.onSquadsChanged = onSquadsChanged;
    }

    // ─── API publique ──────────────────────────────────────────────────────────────

    /**
     * Construit la vue complète des 4 compositions et le panneau de répartition.
     *
     * @param ctx contexte Mon Club
     * @return ScrollPane contenant tout le contenu de l'onglet Onze
     */
    public ScrollPane build(TabContext ctx) {
        slotRefs     = new ArrayList<>();
        rowByPlayer  = new HashMap<>();
        nameByPlayer = new HashMap<>();

        // Bouton « Effacer » au format ✕ rouge (même mise en forme que dans l'import), à droite.
        Button clearBtn = new Button("✕");
        clearBtn.setStyle("-fx-background-color: transparent; -fx-text-fill: " + Theme.RED + ";"
                + "-fx-font-size: 13px; -fx-font-weight: bold; -fx-cursor: hand; -fx-background-radius: 4;"
                + "-fx-border-color: " + Theme.RED + "66; -fx-border-radius: 4; -fx-padding: 1 9 1 9;");
        clearBtn.setTooltip(new Tooltip("Vider tous les terrains"));
        clearBtn.setOnAction(e -> {
            ctx.squads.values().forEach(sq -> Arrays.fill(sq, null));
            onSquadsChanged.accept(ctx);
            ctx.onzeContainer.getChildren().setAll(this.build(ctx));
        });

        // Sigle ⚠ : alerte s'il y a des joueurs non-seniors alignés (à gauche, à la place d'Effacer).
        Node warnSign = buildNonSeniorWarning(ctx);
        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        HBox header = new HBox(8, warnSign, headerSpacer, clearBtn);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setMaxWidth(Double.MAX_VALUE);
        header.setPadding(new Insets(14, 28, 0, 28));
        header.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");

        GridPane grid = new GridPane();
        grid.setHgap(22); grid.setVgap(22);
        grid.setPadding(new Insets(14, 24, 20, 28));
        grid.setAlignment(Pos.TOP_CENTER);          // 4 terrains centrés dans la tuile
        grid.setMaxWidth(Double.MAX_VALUE);
        grid.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");

        Runnable refresh = () -> {
            ctx.onzeContainer.getChildren().setAll(this.build(ctx));
            if (ctx.table != null) ctx.table.refresh();
        };
        Map<Player, List<VBox>> slotsByPlayer = new HashMap<>();
        List<VBox> allSlots = new ArrayList<>();

        // Apparitions globales (4 compos, hors Coupe) → profils CLE/SEC/DEV par joueur.
        Map<Player, Integer> appearances = new HashMap<>();
        for (String[] ln : LineupService.LINEUPS) {
            Player[] sq = ctx.squads.get(ln[0]);
            if (sq != null) for (Player p : sq) if (p != null) appearances.merge(p, 1, Integer::sum);
        }

        if (cupActive) {
            grid.setAlignment(Pos.TOP_CENTER);
            grid.add(buildPitchCard(LineupService.CUP_KEY, "Coupe — hors rotation",
                    ctx, refresh, slotsByPlayer, allSlots, appearances), 0, 0);
        } else {
            for (int i = 0; i < LineupService.LINEUPS.length; i++) {
                grid.add(buildPitchCard(
                        LineupService.LINEUPS[i][0], LineupService.LINEUPS[i][1],
                        ctx, refresh, slotsByPlayer, allSlots, appearances), i, 0);
            }
        }

        // ── Chip « Cup » centré au-dessus des terrains ──
        HBox chipBar = new HBox(buildCupChip(refresh));
        chipBar.setAlignment(Pos.CENTER);
        chipBar.setPadding(new Insets(10, 28, 0, 28));
        chipBar.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");

        // ── Répartition par profil ──
        List<Player> cleList = new ArrayList<>(), secList = new ArrayList<>(),
                     devList = new ArrayList<>(), poolList = new ArrayList<>();
        for (Player p : ctx.allPlayers) {
            int cnt = appearances.getOrDefault(p, 0);
            if (cnt == 0) {
                poolList.add(p);                         // pool : tous les non-placés (gardiens inclus)
            } else if (!scorer.isGoalkeeper(p)) {        // profils : joueurs de champ uniquement
                if      (cnt == 3) cleList.add(p);
                else if (cnt == 2) secList.add(p);
                else if (cnt == 1) devList.add(p);
            }
        }
        Comparator<Player> byScore = Comparator.comparingDouble(p -> -scorer.score(p));
        cleList.sort(byScore); secList.sort(byScore); devList.sort(byScore);
        poolList.sort(Comparator.comparingDouble((Player p) -> -ratingValue(p)));

        HBox sectionsRow = new HBox(10,
                buildSection("Clés",          Theme.PROFILE_CLE_TEXT, cleList, false, appearances, slotsByPlayer, allSlots, ctx),
                buildSection("Secondaires",   Theme.PROFILE_SEC_TEXT, secList, false, appearances, slotsByPlayer, allSlots, ctx),
                buildSection("Développement", Theme.PROFILE_DEV_TEXT, devList, false, appearances, slotsByPlayer, allSlots, ctx));
        sectionsRow.setStyle("-fx-background-color: transparent;");

        // Fonds rendus transparents : ce sont les tuiles qui fournissent le fond élevé.
        header.setStyle("-fx-background-color: transparent;");
        header.setPadding(new Insets(0, 4, 8, 4));
        chipBar.setStyle("-fx-background-color: transparent;");
        chipBar.setPadding(new Insets(2, 0, 8, 0));
        grid.setStyle("-fx-background-color: transparent;");
        grid.setPadding(new Insets(4, 4, 4, 4));

        // ── 3 tuiles : Terrains · Effectifs · Pool ──
        VBox pitchesTile   = onzeTile(header, chipBar, grid);
        VBox effectifsTile = onzeTile(sectionsRow);
        pitchesTile.setMaxWidth(Double.MAX_VALUE);
        effectifsTile.setMaxWidth(Double.MAX_VALUE);

        VBox rightCol = new VBox(14, pitchesTile, effectifsTile);
        rightCol.setStyle("-fx-background-color: transparent;");
        HBox.setHgrow(rightCol, Priority.ALWAYS);

        VBox poolCol = buildSection("Pool", Theme.TEXT_SECONDARY, poolList, true, appearances, slotsByPlayer, allSlots, ctx);
        // Largeur calée sur la somme des colonnes (+ colonne Nat) pour que « Statut » ne déborde pas.
        poolCol.setMinWidth(420); poolCol.setPrefWidth(420);
        poolCol.setStyle("-fx-background-color: transparent;");
        VBox poolTile = onzeTile(poolCol);

        HBox main = new HBox(14, poolTile, rightCol);
        main.setPadding(new Insets(14));
        main.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");

        // Le contenu (~1650 px) est large : on le met à l'échelle pour qu'il tienne
        // horizontalement, sans scroll latéral (scroll vertical conservé).
        Scale fit = new Scale(1, 1, 0, 0);
        main.getTransforms().add(fit);
        Group scaled = new Group(main);

        ScrollPane scroll = new ScrollPane(scaled);
        scroll.setFitToWidth(false); scroll.setFitToHeight(false);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background: " + Theme.BG_WINDOW + "; -fx-background-color: " + Theme.BG_WINDOW + ";");
        // Échelle « fit width » pilotée par la LARGEUR du ScrollPane (et non le viewport) :
        // évite la boucle d'oscillation quand la barre verticale apparaît/disparaît.
        // Une marge fixe réserve la barre verticale et un seuil ignore les micro-variations.
        Runnable rescale = () -> {
            double w  = scroll.getWidth();
            double cw = main.prefWidth(-1);
            if (cw > 0 && w > 0) {
                double f = Math.min(1.0, (w - 18) / cw);
                if (Math.abs(f - fit.getX()) > 0.003) { fit.setX(f); fit.setY(f); }
            }
        };
        scroll.widthProperty().addListener((o, ov, nv) -> rescale.run());
        return scroll;
    }

    // ─── Alerte joueurs non-seniors alignés ────────────────────────────────────────

    /** Joueurs (distincts) placés sur H1/H2/E1/E2/Coupe dont l'équipe n'est pas « Seniors ». */
    private List<Player> nonSeniorPlaced(TabContext ctx) {
        java.util.LinkedHashSet<Player> set = new java.util.LinkedHashSet<>();
        List<String> keys = new ArrayList<>();
        for (String[] ln : LineupService.LINEUPS) keys.add(ln[0]);
        keys.add(LineupService.CUP_KEY);
        for (String k : keys) {
            Player[] sq = ctx.squads.get(k);
            if (sq == null) continue;
            for (Player p : sq)
                if (p != null && p.team != null && !"Seniors".equals(p.team)) set.add(p);
        }
        return new ArrayList<>(set);
    }

    /** Joueurs « Seniors » non placés sur un terrain (disponibles mais non alignés), triés par rating. */
    private List<Player> seniorNotPlaced(TabContext ctx) {
        java.util.Set<Player> placed = new java.util.HashSet<>();
        List<String> keys = new ArrayList<>();
        for (String[] ln : LineupService.LINEUPS) keys.add(ln[0]);
        keys.add(LineupService.CUP_KEY);
        for (String k : keys) {
            Player[] sq = ctx.squads.get(k);
            if (sq != null) for (Player p : sq) if (p != null) placed.add(p);
        }
        return ctx.allPlayers.stream()
                .filter(p -> "Seniors".equals(p.team) && !placed.contains(p))
                .sorted(Comparator.comparingDouble((Player p) -> -ratingValue(p)))
                .toList();
    }

    /**
     * Sigle ⚠ : rouge si des non-seniors sont alignés, gris sinon — mais toujours survolable
     * pour lister les non-seniors alignés ET les seniors disponibles non alignés.
     */
    private Node buildNonSeniorWarning(TabContext ctx) {
        List<Player> nonSenior   = nonSeniorPlaced(ctx);
        List<Player> freeSeniors = seniorNotPlaced(ctx);
        boolean alert = !nonSenior.isEmpty();
        Label warn = new Label("⚠");
        warn.setStyle("-fx-font-size: 16px; -fx-text-fill: " + (alert ? Theme.RED : Theme.TEXT_MUTED) + "; -fx-cursor: hand;");
        if (nonSenior.isEmpty() && freeSeniors.isEmpty()) return warn;

        Popup popup = new Popup();
        popup.setAutoHide(true);
        warn.setOnMouseEntered(e -> {
            popup.getContent().setAll(buildWarnPanel(nonSenior, freeSeniors));
            Bounds b = warn.localToScreen(warn.getBoundsInLocal());
            if (b != null) popup.show(warn, b.getMinX(), b.getMaxY() + 4);
        });
        warn.setOnMouseExited(e -> popup.hide());
        return warn;
    }

    private Node buildWarnPanel(List<Player> nonSenior, List<Player> freeSeniors) {
        VBox panel = new VBox(10);
        if (!nonSenior.isEmpty())
            panel.getChildren().add(warnSection(nonSenior.size() + " non-senior alignés", Theme.RED, nonSenior, true));
        if (!freeSeniors.isEmpty())
            panel.getChildren().add(warnSection(freeSeniors.size() + " senior(s) non alignés", Theme.TEXT_SECONDARY, freeSeniors, false));
        panel.setPadding(new Insets(10, 12, 10, 12));
        panel.setStyle("-fx-background-color: " + Theme.BG_POPUP + "; -fx-background-radius: 8;"
                + "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 1; -fx-border-radius: 8;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.6), 18, 0, 0, 6);");
        return panel;
    }

    /** Une section du popup ⚠ : titre coloré + lignes (nom + équipe ou rating). */
    private Node warnSection(String title, String color, List<Player> players, boolean showTeam) {
        Label hdr = new Label(title);
        hdr.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 11px; -fx-font-weight: bold;");
        VBox list = new VBox(3);
        for (Player p : players) {
            Label name = new Label(p.name != null ? p.displayName() : "?");
            name.setMinWidth(140);
            name.setStyle("-fx-text-fill: " + Theme.TEXT_WHITE + "; -fx-font-size: 11px; -fx-font-weight: bold;");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Node right;
            if (showTeam) {
                Label team = new Label(p.team);
                team.setStyle(Styles.teamBadgeStyle(p.team) + "-fx-font-size: 9px; -fx-padding: 1 7 1 7;");
                right = team;
            } else {
                Label rat = new Label(p.rating != null && !p.rating.isBlank() ? p.rating : "—");
                rat.setStyle("-fx-text-fill: " + ratingColor(p.rating) + "; -fx-font-size: 11px; -fx-font-weight: bold;");
                right = rat;
            }
            HBox row = new HBox(10, name, sp, right);
            row.setAlignment(Pos.CENTER_LEFT);
            list.getChildren().add(row);
        }
        return new VBox(5, hdr, list);
    }

    /** Carte élevée (même style que les tuiles de l'app) enveloppant un groupe de contenu. */
    private static VBox onzeTile(Node... children) {
        VBox t = new VBox(0, children);
        t.setPadding(new Insets(12, 14, 14, 14));
        t.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + "; -fx-background-radius: 10;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.30), 10, 0, 0, 2);");
        return t;
    }

    // ─── Sections de l'effectif sélectionné (tableau) ────────────────────────────

    // Largeurs de colonnes (alignées entre l'en-tête et les lignes)
    private static final double W_SQUARES = 92, W_NOM = 116, W_AGE = 24, W_TAILLE = 46,
            W_NAT = 34, W_TJC = 42, W_RATING = 38, W_DET = 22, W_POS = 38, W_OBS = 96, W_STATUS = 42;

    /** Une section de profil (Clés / Secondaires / Développement / Pool) sous forme de tableau. */
    private VBox buildSection(String label, String color, List<Player> players, boolean isPool,
                              Map<Player, Integer> appearances, Map<Player, List<VBox>> slotsByPlayer,
                              List<VBox> allSlots, TabContext ctx) {
        VBox box = new VBox(2);
        box.setPadding(new Insets(6, 14, 8, isPool ? 14 : 14));

        Label hdr = new Label(label + "  (" + players.size() + ")");
        hdr.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 8 0 4 0;");
        box.getChildren().addAll(hdr, effectifHeaderRow(isPool));

        if (players.isEmpty()) {
            Label empty = new Label("—");
            empty.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 11px;");
            box.getChildren().add(empty);
        } else {
            for (Player p : players)
                box.getChildren().add(buildEffectifRow(p, appearances, isPool, slotsByPlayer, allSlots, ctx));
        }
        return box;
    }

    private HBox effectifHeaderRow(boolean isPool) {
        HBox row = new HBox(4);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(0, 0, 2, 0));
        row.setStyle("-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");
        if (!isPool) row.getChildren().add(headerCell("Compo", W_SQUARES));
        row.getChildren().addAll(headerCell("Joueur", W_NOM), headerCell("Âge", W_AGE),
                headerCell("Nat", W_NAT),
                headerCell("TJC", W_TJC), headerCell("Rating", W_RATING), headerCell("DV", W_DET),
                headerCell("Pos", W_POS), headerCell("Statut", W_STATUS));
        return row;
    }

    private static Label headerCell(String text, double w) {
        Label l = new Label(text);
        l.setMinWidth(w); l.setPrefWidth(w); l.setMaxWidth(w);
        l.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 8px; -fx-font-weight: bold;");
        return l;
    }

    private static Label dataCell(String text, double w, String color, boolean bold) {
        Label l = new Label(text);
        l.setMinWidth(w); l.setPrefWidth(w); l.setMaxWidth(w);
        l.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 9px;" + (bold ? "-fx-font-weight: bold;" : ""));
        return l;
    }

    /** Cellule badge de temps de jeu (3 premières lettres, colorées). */
    private static Label tjcBadgeCell(Player p) {
        String tdj = p.agreedPlayingTime;
        Label l = new Label(tdj != null && !tdj.isBlank() ? tdj.substring(0, Math.min(3, tdj.length())) : "—");
        l.setMinWidth(W_TJC); l.setPrefWidth(W_TJC); l.setMaxWidth(W_TJC);
        l.setAlignment(Pos.CENTER);
        l.setStyle(tdj != null && !tdj.isBlank()
                ? Styles.playingTimeBadgeStyle(tdj) + "-fx-font-size: 7px; -fx-padding: 1 3 1 3;"
                : "-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 9px;");
        return l;
    }

    /** Badges des 4 compos (H1/H2/E1/E2) où le joueur est aligné. */
    private HBox matchBadges(Player p, TabContext ctx) {
        HBox squares = new HBox(2);
        squares.setAlignment(Pos.CENTER_LEFT);
        squares.setMinWidth(W_SQUARES); squares.setPrefWidth(W_SQUARES); squares.setMaxWidth(W_SQUARES);
        for (String[] ln : LineupService.LINEUPS) {
            Player[] sq = ctx.squads.get(ln[0]);
            boolean present = sq != null && Arrays.asList(sq).contains(p);
            Label badge = new Label(present ? ln[0] : "");
            badge.setMinSize(16, 11); badge.setMaxSize(16, 11);
            badge.setAlignment(Pos.CENTER);
            badge.setStyle("-fx-background-color: " + (present ? Theme.ACCENT : Theme.BG_ELEVATED) + ";"
                    + "-fx-background-radius: 3; -fx-text-fill: " + Theme.TEXT_WHITE + "; -fx-font-size: 6px; -fx-font-weight: bold;");
            squares.getChildren().add(badge);
        }
        // 5e box « C » : présence sur le terrain Coupe (couleur distincte, hors rotation).
        Player[] cup = ctx.squads.get(LineupService.CUP_KEY);
        boolean inCup = cup != null && Arrays.asList(cup).contains(p);
        Label cupBadge = new Label(inCup ? "C" : "");
        cupBadge.setMinSize(16, 11); cupBadge.setMaxSize(16, 11);
        cupBadge.setAlignment(Pos.CENTER);
        cupBadge.setStyle("-fx-background-color: " + (inCup ? CUP_COLOR : Theme.BG_ELEVATED) + ";"
                + "-fx-background-radius: 3; -fx-text-fill: " + (inCup ? "#1a1a1a" : Theme.TEXT_WHITE) + ";"
                + "-fx-font-size: 6px; -fx-font-weight: bold;");
        squares.getChildren().add(cupBadge);
        return squares;
    }

    /** Ligne d'un joueur de l'effectif : colonnes alignées (style picker) + Taille + Obs. */
    private HBox buildEffectifRow(Player p, Map<Player, Integer> appearances, boolean isPool,
                                  Map<Player, List<VBox>> slotsByPlayer, List<VBox> allSlots, TabContext ctx) {
        int count = appearances.getOrDefault(p, 0);
        boolean overplaced = count >= 4;

        HBox row = new HBox(4);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle(ROW_STYLE);
        rowByPlayer.put(p, row);

        if (!isPool) row.getChildren().add(matchBadges(p, ctx));

        // Nom
        String nameStyle = "-fx-text-fill: " + (overplaced ? Theme.RED : Theme.TEXT_PRIMARY) + "; -fx-font-size: 10px;";
        Label nameLbl = new Label(p.name != null ? p.displayName() : "?");
        nameLbl.setStyle(nameStyle);
        nameLbl.setUserData(nameStyle);          // style d'origine (pour restauration après hover slot)
        nameByPlayer.put(p, nameLbl);
        HBox nameCell = new HBox(4, nameLbl);
        nameCell.setAlignment(Pos.CENTER_LEFT);
        nameCell.setMinWidth(W_NOM); nameCell.setPrefWidth(W_NOM); nameCell.setMaxWidth(W_NOM);
        // Dans le pool (sans colonne Compo), un badge « C » signale une présence en Coupe.
        if (isPool) {
            Player[] cup = ctx.squads.get(LineupService.CUP_KEY);
            if (cup != null && Arrays.asList(cup).contains(p)) {
                Label cupBadge = new Label("C");
                cupBadge.setMinSize(13, 11); cupBadge.setMaxSize(13, 11);
                cupBadge.setAlignment(Pos.CENTER);
                cupBadge.setStyle("-fx-background-color: " + CUP_COLOR + "; -fx-background-radius: 3;"
                        + "-fx-text-fill: #1a1a1a; -fx-font-size: 6px; -fx-font-weight: bold;");
                nameCell.getChildren().add(cupBadge);
            }
        }

        Label ageLbl = dataCell(p.age != null ? String.valueOf(p.age) : "—", W_AGE, Theme.TEXT_SECONDARY, false);

        HBox flagCell = new HBox(PlayerTableView.flagBox(p.nationalities, 15, 10));
        flagCell.setAlignment(Pos.CENTER_LEFT);
        flagCell.setMinWidth(W_NAT); flagCell.setPrefWidth(W_NAT); flagCell.setMaxWidth(W_NAT);
        // Dans le pool, le rating est arrondi au dixième supérieur (1 décimale) ; sinon valeur brute
        String ratingText;
        if (p.rating == null || p.rating.isBlank()) {
            ratingText = "—";
        } else if (isPool) {
            double rv = ratingValue(p);
            ratingText = rv >= 0
                    ? String.format(java.util.Locale.US, "%.1f", Math.ceil(rv * 10) / 10).replace('.', ',')
                    : p.rating;
        } else {
            ratingText = p.rating;
        }
        Label ratingLbl = dataCell(ratingText, W_RATING, ratingColor(p.rating), true);

        Label detLbl = dataCell(p.jumping != null ? String.valueOf(p.jumping) : "—",
                W_DET, Styles.ratingTextColor(p.jumping), true);
        detLbl.setAlignment(Pos.CENTER);

        String abbr = bestPosAbbr(p);
        Label posBadge = new Label(abbr);
        posBadge.setStyle(Styles.posBadgeStyleColor(posAbbrColor(abbr)));
        PosTooltip.attach(posBadge, p, lineups);
        HBox posCell = new HBox(posBadge);
        posCell.setAlignment(Pos.CENTER);
        posCell.setMinWidth(W_POS); posCell.setPrefWidth(W_POS); posCell.setMaxWidth(W_POS);

        // Statut temps de jeu (apparitions / cible)
        int playerTarget = switch (p.agreedPlayingTime != null ? p.agreedPlayingTime : "") {
            case "Vedette", "Important" -> 3;
            case "Régulier", "Rotation" -> 2;
            default -> 1;
        };
        String statusText, statusColor;
        if (count == playerTarget)     { statusText = count + "/" + playerTarget + " ✓"; statusColor = Theme.STATUS_OK_COLOR; }
        else if (count > playerTarget) { statusText = count + "/" + playerTarget + " ↑"; statusColor = Theme.STATUS_OVER_COLOR; }
        else                           { statusText = count + "/" + playerTarget + " ↓"; statusColor = Theme.STATUS_UNDER_COLOR; }
        // Dans le pool, le statut dépend de la cible : 0/1 grisé · 0/2 orange · 0/3 rouge
        if (isPool) statusColor = switch (playerTarget) {
            case 1  -> Theme.TEXT_MUTED;
            case 2  -> Theme.ORANGE;
            default -> Theme.RED;
        };
        Label statusLbl = dataCell(statusText, W_STATUS, statusColor, true);

        row.getChildren().addAll(nameCell, ageLbl, flagCell, tjcBadgeCell(p), ratingLbl, detLbl, posCell, statusLbl);

        // Surbrillance au survol du nom (uniquement)
        if (isPool) {
            // Pool : pas sur un terrain → tous les slots grisés, seule la bordure des
            // postes jouables reste vive (contenu grisé, bordure colorée).
            nameLbl.setOnMouseEntered(e -> {
                for (SlotRef sr : slotRefs) {
                    String c = fitColor(lineups.rawPosValue(p, sr.posType()));
                    if (c != null) {
                        sr.jersey().setOpacity(0.25);
                        sr.box().getChildrenUnmodifiable().forEach(n -> n.setOpacity(0.25));
                        sr.box().setStyle(slotBoxStyle(c, 2.5));
                    } else {
                        sr.slot().setOpacity(0.20);
                    }
                }
            });
            nameLbl.setOnMouseExited(e -> {
                for (SlotRef sr : slotRefs) {
                    sr.slot().setOpacity(1.0);
                    sr.jersey().setOpacity(1.0);
                    sr.box().getChildrenUnmodifiable().forEach(n -> n.setOpacity(1.0));
                    sr.box().setStyle(slotBoxStyle(sr.normalBorder(), 1.5));
                }
            });
        } else {
            // Placé : on surligne ses emplacements occupés (opacité)
            List<VBox> highlighted = slotsByPlayer.getOrDefault(p, List.of());
            nameLbl.setOnMouseEntered(e -> {
                allSlots.forEach(s -> s.setOpacity(0.18));
                highlighted.forEach(s -> s.setOpacity(1.0));
            });
            nameLbl.setOnMouseExited(e -> allSlots.forEach(s -> s.setOpacity(1.0)));
        }

        // Glisser un joueur du panneau vers un emplacement du terrain
        row.setOnDragDetected(e -> {
            Dragboard db = row.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent cc = new ClipboardContent();
            cc.putString("PLAYER:" + ctx.allPlayers.indexOf(p));
            db.setContent(cc);
            Image jersey = dragJerseyImage();
            db.setDragView(jersey, jersey.getWidth() / 2, jersey.getHeight() / 2);
            row.setOpacity(0.4);
            e.consume();
        });
        row.setOnDragDone(e -> { row.setOpacity(1.0); allSlots.forEach(s -> s.setOpacity(1.0)); e.consume(); });
        return row;
    }

    // ─── Carte de terrain ─────────────────────────────────────────────────────────

    /**
     * Construit la carte d'un match : titre, sous-titre, terrain avec 11 emplacements.
     *
     * @param name      identifiant du match (ex. "H1")
     * @param subtitle  description affichée sous le titre
     * @param slotsByPlayer map partagée pour le surlignage au survol
     * @param allSlots  liste partagée de tous les emplacements
     */
    private VBox buildPitchCard(String name, String subtitle, TabContext ctx, Runnable onRefresh,
                                 Map<Player, List<VBox>> slotsByPlayer, List<VBox> allSlots,
                                 Map<Player, Integer> appearances) {
        Label subLbl = new Label(subtitle);
        subLbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 12px;");
        subLbl.setMaxWidth(Double.MAX_VALUE);
        subLbl.setAlignment(Pos.CENTER);

        final double W = 320, H = 474;
        Canvas canvas = drawPitchCanvas(W, H);

        Pane posLayer = new Pane();
        posLayer.setPrefSize(W, H);
        posLayer.setPickOnBounds(false);

        Player[] squad = ctx.squads.computeIfAbsent(name, k -> new Player[11]);
        java.util.List<LineupService.Slot> slots = lineups.activeFormation().slots;
        for (int i = 0; i < slots.size(); i++) {
            LineupService.Slot pos = slots.get(i);
            String posType = pos.posType();
            double x       = pos.x() * W;
            double y       = pos.y() * H;
            Player p       = squad[i];
            VBox   slot    = buildPositionSlot(posType, posType, p, squad, i, name, ctx, onRefresh);
            slot.setLayoutX(x - 33);
            slot.setLayoutY(y - 34);
            posLayer.getChildren().add(slot);
            allSlots.add(slot);
            if (p != null) slotsByPlayer.computeIfAbsent(p, k -> new ArrayList<>()).add(slot);
        }

        StackPane pitch = new StackPane(canvas, posLayer);
        pitch.setPrefSize(W, H); pitch.setMaxSize(W, H);

        VBox card = new VBox(6, buildTitleRow(name, squad, slots), subLbl, pitch);
        card.setAlignment(Pos.TOP_CENTER);
        card.setPadding(new Insets(14));
        card.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + "; -fx-background-radius: 8;");
        // Compteur de profils du terrain (Clés · Secondaires · Développement), sous le terrain.
        if (!LineupService.CUP_KEY.equals(name))
            card.getChildren().add(pitchRoleCounter(squad, appearances));
        return card;
    }

    /**
     * Compteur de profils des joueurs alignés sur le terrain : nombre de Clés · Secondaires ·
     * Développement (gardiens exclus), façon « 5 - 3 - 2 » aux couleurs des profils.
     */
    private HBox pitchRoleCounter(Player[] squad, Map<Player, Integer> appearances) {
        int cle = 0, sec = 0, dev = 0;
        for (Player p : squad) {
            if (p == null || scorer.isGoalkeeper(p)) continue;
            int c = appearances.getOrDefault(p, 0);
            if      (c >= 3) cle++;
            else if (c == 2) sec++;
            else if (c == 1) dev++;
        }
        HBox box = new HBox(7,
                roleCountLabel(cle, Theme.PROFILE_CLE_TEXT), roleDash(),
                roleCountLabel(sec, Theme.PROFILE_SEC_TEXT), roleDash(),
                roleCountLabel(dev, Theme.PROFILE_DEV_TEXT));
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(4, 0, 1, 0));
        Tooltip.install(box, new Tooltip("Clés · Secondaires · Développement alignés"));
        return box;
    }

    private static Label roleCountLabel(int n, String color) {
        Label l = new Label(String.valueOf(n));
        l.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 16px; -fx-font-weight: bold;");
        return l;
    }

    private static Label roleDash() {
        Label l = new Label("-");
        l.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 14px;");
        return l;
    }

    // ─── Moyenne de rating par compo (titre + détail au survol) ───────────────────

    /**
     * Construit la ligne de titre d'une compo : nom (H1/H2/…/CUP), moyenne de rating
     * des joueurs sélectionnés (même mise en forme colorée que la colonne Rating) et
     * un (?) dont le survol affiche le détail des moyennes par catégorie de poste.
     */
    private HBox buildTitleRow(String name, Player[] squad, java.util.List<LineupService.Slot> slots) {
        Label titleLbl = new Label(name);
        titleLbl.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + "; -fx-font-size: 20px; -fx-font-weight: bold;");

        HBox row = new HBox(8, titleLbl);
        row.setAlignment(Pos.CENTER);          // titre + note moyenne centrés sur le terrain
        row.setMaxWidth(Double.MAX_VALUE);

        HBox badge = squadRatingBadge(squad, slots, 16, 11);
        if (!badge.getChildren().isEmpty()) row.getChildren().add(badge);
        return row;
    }

    /**
     * Construit la moyenne de rating d'une compo (même mise en forme colorée que la
     * colonne Rating) suivie d'un (?) dont le survol affiche le détail des moyennes
     * par catégorie de poste. Retourne une HBox vide si aucune note n'est disponible.
     *
     * @param avgSize  taille de police de la moyenne (px)
     * @param helpSize taille de police du (?) (px)
     */
    static HBox squadRatingBadge(Player[] squad, java.util.List<LineupService.Slot> slots,
                                 double avgSize, double helpSize) {
        HBox box = new HBox(6);
        box.setAlignment(Pos.CENTER_LEFT);

        double avg = squadAverageRating(squad);
        if (avg < 0) return box;   // aucune note disponible

        Label avgLbl = new Label(formatRating(avg));
        avgLbl.setStyle("-fx-font-size: " + avgSize + "px; -fx-font-weight: bold; -fx-text-fill: " + ratingColorVal(avg) + ";");

        Label help = new Label("(?)");
        help.setStyle("-fx-font-size: " + helpSize + "px; -fx-font-weight: bold; -fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-cursor: hand;");

        Map<String, double[]> acc = computeCatAverages(squad, slots);

        Popup pop = new Popup();
        pop.setAutoHide(false);
        help.setOnMouseEntered(e -> {
            pop.getContent().setAll(buildAvgBreakdown(acc));
            Bounds b = help.localToScreen(help.getBoundsInLocal());
            if (b == null) return;
            pop.show(help, b.getMinX(), b.getMaxY() + 4);
        });
        help.setOnMouseExited(e -> pop.hide());

        box.getChildren().addAll(avgLbl, help);
        return box;
    }

    /** Cumul {somme, effectif} des ratings par catégorie de poste pour une compo. */
    private static Map<String, double[]> computeCatAverages(Player[] squad,
                                                            java.util.List<LineupService.Slot> slots) {
        Map<String, double[]> acc = new HashMap<>();
        for (String c : CAT_ORDER) acc.put(c, new double[2]);
        if (squad != null) for (int i = 0; i < slots.size() && i < squad.length; i++) {
            Player p = squad[i];
            if (p == null) continue;
            double rv = ratingValue(p);
            if (rv < 0) continue;
            double[] a = acc.get(posCategory(slots.get(i).posType()));
            a[0] += rv; a[1]++;
        }
        return acc;
    }

    /** Ordre d'affichage des catégories de poste dans le détail. */
    private static final String[] CAT_ORDER  = {"BU", "Ailiers", "Milieu", "DC", "Latéraux", "GB"};
    private static final String[] CAT_LABELS = {"Moyenne des BU", "Moyenne des Ailiers", "Moyenne du Milieu",
                                                "Moyenne des DC", "Moyenne des Latéraux", "Moyenne du GB"};

    /** Info-bulle listant la moyenne de rating par catégorie de poste. */
    private static VBox buildAvgBreakdown(Map<String, double[]> acc) {
        VBox box = new VBox(2);
        box.setPadding(new Insets(6, 8, 6, 8));
        box.setStyle("-fx-background-color: " + Theme.BG_POPUP + "; -fx-background-radius: 5;"
                + "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 1; -fx-border-radius: 5;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.5), 10, 0, 0, 3);");
        for (int i = 0; i < CAT_ORDER.length; i++) {
            double[] a   = acc.get(CAT_ORDER[i]);
            double   avg = a[1] > 0 ? a[0] / a[1] : -1;
            Label lbl = new Label(CAT_LABELS[i] + " : ");
            lbl.setStyle("-fx-font-size: 11px; -fx-text-fill: " + Theme.TEXT_SECONDARY + ";");
            Label val = new Label(avg < 0 ? "—" : formatRating(avg));
            val.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + ratingColorVal(avg) + ";");
            HBox line = new HBox(0, lbl, val);
            line.setAlignment(Pos.CENTER_LEFT);
            box.getChildren().add(line);
        }
        return box;
    }

    /** Moyenne des ratings des joueurs présents dans une compo, -1 si aucune note valide. */
    private static double squadAverageRating(Player[] squad) {
        double sum = 0; int n = 0;
        if (squad != null) for (Player p : squad) {
            if (p == null) continue;
            double rv = ratingValue(p);
            if (rv >= 0) { sum += rv; n++; }
        }
        return n == 0 ? -1 : sum / n;
    }

    /** Catégorie de poste regroupant les types pour le détail des moyennes. */
    private static String posCategory(String posType) {
        return switch (posType) {
            case "GB"                     -> "GB";
            case "DC"                     -> "DC";
            case "DG", "DD", "DLG", "DLD" -> "Latéraux";
            case "AG", "AD"               -> "Ailiers";
            case "BU"                     -> "BU";
            default                       -> "Milieu";   // MDC, MC, MG, MD, MOC
        };
    }

    /** Formate une moyenne de rating (1 décimale, virgule décimale). */
    private static String formatRating(double v) {
        return String.format(java.util.Locale.US, "%.1f", v).replace('.', ',');
    }

    /** Couleur de rating (palette score) à partir d'une valeur numérique. */
    private static String ratingColorVal(double v) {
        return v < 0 ? Theme.TEXT_SECONDARY : Styles.ratingScoreColor(v);
    }

    /** Dessine le fond du terrain vertical (4-2-2-2, portrait). */
    public static Canvas drawPitchCanvas(double w, double h) {
        Canvas c = new Canvas(w, h);
        drawPitch(c.getGraphicsContext2D(), w, h);
        return c;
    }

    /** (Re)dessine le fond du terrain dans un contexte graphique aux dimensions données. */
    static void drawPitch(GraphicsContext g, double w, double h) {
        g.clearRect(0, 0, w, h);
        double mx = 8, my = 8, fw = w - 2*mx, fh = h - 2*my;
        g.setFill(Color.web(Theme.PITCH_OUTSIDE)); g.fillRect(0, 0, w, h);
        g.setFill(Color.web(Theme.PITCH_INSIDE));  g.fillRect(mx, my, fw, fh);

        g.setStroke(Color.web(Theme.PITCH_LINE)); g.setLineWidth(1.2);
        g.strokeRect(mx, my, fw, fh);
        g.strokeLine(mx, my + fh/2, mx + fw, my + fh/2);
        double cr = fh * 0.085;
        g.strokeOval(mx + fw/2 - cr, my + fh/2 - cr, 2*cr, 2*cr);
        g.setFill(Color.web(Theme.PITCH_LINE)); g.fillOval(mx + fw/2 - 2, my + fh/2 - 2, 4, 4);
        double paW = fw * 0.56, paH = fh * 0.16, pax = mx + (fw - paW)/2;
        g.strokeRect(pax, my, paW, paH);
        g.strokeRect(pax, my + fh - paH, paW, paH);
        double gaW = fw * 0.28, gaH = fh * 0.05, gax = mx + (fw - gaW)/2;
        g.strokeRect(gax, my, gaW, gaH);
        g.strokeRect(gax, my + fh - gaH, gaW, gaH);
    }

    // ─── Emplacement de poste ─────────────────────────────────────────────────────

    /**
     * Construit un emplacement interactif sur le terrain (clic + drag-drop).
     * La couleur de bordure reflète le nombre d'apparitions du joueur dans les 4 matchs.
     */
    private VBox buildPositionSlot(String posType, String posLabel, Player player,
                                    Player[] squad, int slotIdx, String gameKey,
                                    TabContext ctx, Runnable onRefresh) {
        boolean hasPlayer = player != null && player.name != null && !player.name.isBlank();
        // Sur le terrain Coupe, pas de bordure de rôle : neutre (le Coupe ne compte pas).
        String borderColor = LineupService.CUP_KEY.equals(gameKey)
                ? Theme.BORDER : borderColor(player, squad, ctx);
        String boxStyle = slotBoxStyle(borderColor, 1.5);
        String dropStyle = "-fx-background-color: " + Theme.SLOT_DROP_BG + "; -fx-background-radius: 6;"
                + "-fx-border-color: " + Theme.ACCENT + "; -fx-border-width: 2; -fx-border-radius: 6; -fx-cursor: hand;";

        // ── Maillot ──
        Region jersey = jerseyNode(30, 24, hasPlayer ? "#9aa0b2" : "#3a3d4a");

        // ── Barre de poste (couleur pleine du poste) ──
        Label posBar = new Label(posLabel);
        posBar.setMaxWidth(Double.MAX_VALUE);
        posBar.setAlignment(Pos.CENTER);
        posBar.setStyle("-fx-background-color: " + Styles.posColor(posType) + "; -fx-text-fill: " + Theme.TEXT_WHITE + ";"
                + "-fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 4 2 4; -fx-background-radius: 5 5 0 0;");

        VBox box = new VBox(posBar);
        box.setFillWidth(true);
        box.setStyle(boxStyle);

        if (hasPlayer) {
            String display = player.name;
            int sp = display.lastIndexOf(' ');
            if (sp > 0) display = display.substring(sp + 1);
            if (display.length() > 12) display = display.substring(0, 12) + "…";

            // Ligne nom : seulement le nom (plus de place, la pastille de poste passe en bas).
            Label nameLbl = new Label(display);
            nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_WHITE + "; -fx-font-size: 10px; -fx-font-weight: bold;");
            HBox nameRow = new HBox(nameLbl);
            nameRow.setAlignment(Pos.CENTER);
            nameRow.setPadding(new Insets(2, 3, 1, 3));

            // Indicateur d'aisance au poste : vert (20), orange (18-19), rouge (< 18).
            int posFit = lineups.rawPosValue(player, posType);
            String dotColor = posFit == 20 ? Theme.GREEN : posFit >= 18 ? Theme.ORANGE : Theme.RED;
            Region posDot = new Region();
            posDot.setMinSize(9, 9); posDot.setPrefSize(9, 9); posDot.setMaxSize(9, 9);
            posDot.setStyle("-fx-background-color: " + dotColor + "; -fx-background-radius: 100;"
                    + "-fx-border-color: rgba(0,0,0,0.35); -fx-border-radius: 100; -fx-border-width: 1; -fx-cursor: hand;");
            PosTooltip.attach(posDot, player, lineups);   // survol = mini-terrain des postes du joueur

            // Ligne stats : rating + pastille de poste (à la place de l'ancien temps de jeu).
            Label ratingLbl = new Label(player.rating != null && !player.rating.isBlank() ? player.rating : "—");
            ratingLbl.setStyle("-fx-text-fill: " + ratingColor(player.rating)
                    + "; -fx-font-size: 9px; -fx-font-weight: bold;");
            HBox statRow = new HBox(6, ratingLbl, posDot);
            statRow.setAlignment(Pos.CENTER);
            statRow.setPadding(new Insets(0, 3, 2, 3));

            // Ligne nationalité (drapeau) + note de détente (jumping).
            HBox natRow = new HBox(5, PlayerTableView.flagBox(player.nationalities, 15, 10));
            natRow.setAlignment(Pos.CENTER);
            natRow.setPadding(new Insets(0, 3, 1, 3));
            if (player.jumping != null) {
                Label dv = new Label(String.valueOf(player.jumping));
                dv.setStyle("-fx-text-fill: " + Styles.ratingTextColor(player.jumping)
                        + "; -fx-font-size: 9px; -fx-font-weight: bold;");
                natRow.getChildren().add(dv);
            }

            box.getChildren().addAll(nameRow, natRow, statRow);
        } else {
            Label none = new Label("None");
            none.setMaxWidth(Double.MAX_VALUE);
            none.setAlignment(Pos.CENTER);
            none.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED + "; -fx-font-size: 10px; -fx-padding: 3 4 4 4;");
            box.getChildren().add(none);
        }

        VBox slot = new VBox(-3, jersey, box);
        slot.setAlignment(Pos.CENTER);
        slot.setPrefWidth(66);

        // Enregistre l'emplacement (slot + box + maillot + poste) pour la surbrillance croisée
        slotRefs.add(new SlotRef(slot, box, jersey, posType, borderColor));

        // Hover du slot → colore le nom des joueurs jouables, grise les autres lignes
        slot.setOnMouseEntered(e -> {
            for (Map.Entry<Player, HBox> en : rowByPlayer.entrySet()) {
                String c = fitColor(lineups.rawPosValue(en.getKey(), posType));
                if (c != null) {
                    en.getValue().setOpacity(1.0);
                    nameByPlayer.get(en.getKey()).setStyle(
                            "-fx-text-fill: " + c + "; -fx-font-size: 10px; -fx-font-weight: bold;");
                } else {
                    en.getValue().setOpacity(0.22);
                }
            }
        });
        slot.setOnMouseExited(e -> {
            rowByPlayer.values().forEach(r -> r.setOpacity(1.0));
            nameByPlayer.forEach((pl, lbl) -> lbl.setStyle((String) lbl.getUserData()));
        });

        slot.setOnMouseClicked(e -> {
            if (!e.isConsumed()) showPickerPopup(slot, posType, squad, slotIdx, ctx, onRefresh);
        });
        slot.setOnDragDetected(e -> {
            if (!hasPlayer) return; // rien à glisser depuis un emplacement vide
            Dragboard db = slot.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent cc = new ClipboardContent();
            // ⌘ (ou Ctrl) maintenu → copie : le joueur reste sur son poste d'origine
            cc.putString((e.isShortcutDown() ? "SLOTCOPY:" : "SLOT:") + gameKey + ":" + slotIdx);
            db.setContent(cc);
            Image dragImg = dragJerseyImage();
            db.setDragView(dragImg, dragImg.getWidth() / 2, dragImg.getHeight() / 2);
            slot.setOpacity(0.4);
            e.consume();
        });
        slot.setOnDragDone(e -> {
            slot.setOpacity(1.0);
            String s = e.getDragboard().getString();
            boolean isCopy = s != null && s.startsWith("SLOTCOPY");
            // Drop hors d'un emplacement (aucune cible n'a accepté) → déselectionne, sauf en mode copie
            if (!isCopy && e.getTransferMode() == null && hasPlayer) {
                squad[slotIdx] = null;
                onSquadsChanged.accept(ctx);
                onRefresh.run();
            }
            e.consume();
        });
        slot.setOnDragOver(e -> {
            if (e.getDragboard().hasString()) e.acceptTransferModes(TransferMode.MOVE);
            e.consume();
        });
        slot.setOnDragEntered(e -> { if (e.getDragboard().hasString()) box.setStyle(dropStyle); e.consume(); });
        slot.setOnDragExited(e -> { box.setStyle(boxStyle); e.consume(); });
        slot.setOnDragDropped(e -> {
            String src = e.getDragboard().getString();
            if (src != null && src.startsWith("PLAYER:")) {
                // Joueur glissé depuis le panneau "Effectif sélectionné"
                int idx = parseIntSafe(src.substring("PLAYER:".length()));
                if (idx >= 0 && idx < ctx.allPlayers.size()) {
                    squad[slotIdx] = ctx.allPlayers.get(idx);
                    onSquadsChanged.accept(ctx);
                    e.setDropCompleted(true);
                    onRefresh.run();
                } else {
                    e.setDropCompleted(false);
                }
                e.consume();
                return;
            }
            boolean isCopy = src != null && src.startsWith("SLOTCOPY:");
            String[] parts = src != null ? src.split(":") : new String[0];
            Player[] srcSquad = parts.length >= 3 ? ctx.squads.get(parts[1]) : null;
            if (srcSquad != null) {
                int srcIdx = Integer.parseInt(parts[2]);
                if (isCopy) {
                    squad[slotIdx] = srcSquad[srcIdx]; // copie : la source n'est pas modifiée
                } else {
                    Player tmp = squad[slotIdx];
                    squad[slotIdx] = srcSquad[srcIdx];
                    srcSquad[srcIdx] = tmp;             // échange (déplacement)
                }
                onSquadsChanged.accept(ctx);
                e.setDropCompleted(true);
                onRefresh.run();
            } else {
                e.setDropCompleted(false);
            }
            e.consume();
        });

        return slot;
    }

    private static String slotBoxStyle(String borderColor, double width) {
        return "-fx-background-color: #0c0d12; -fx-background-radius: 6;"
                + "-fx-border-color: " + borderColor + "; -fx-border-width: " + width
                + "; -fx-border-radius: 6; -fx-cursor: hand;";
    }

    private static double ratingValue(Player p) {
        if (p.rating == null || p.rating.isBlank()) return -1;
        try { return Double.parseDouble(p.rating.trim().replace(',', '.')); }
        catch (NumberFormatException e) { return -1; }
    }

    /** Couleur d'adéquation à un poste : vert (20), orange (18-19), rouge (16-17), {@code null} si &lt; 16. */
    private static String fitColor(int posVal) {
        if (posVal == 20) return Theme.GREEN;
        if (posVal >= 18) return Theme.ORANGE;
        if (posVal >= 16) return Theme.RED;
        return null;
    }

    private String borderColor(Player player, Player[] squad, TabContext ctx) {
        if (player == null) return Theme.SLOT_EMPTY_BORDER;
        if (scorer.isGoalkeeper(player)) return Theme.SLOT_GK_BORDER;
        int dupeCount = 0;
        for (Player sp : squad) if (sp == player) dupeCount++;
        if (dupeCount > 1) return Theme.SLOT_OVER_BORDER;
        int selCount = 0;
        for (Map.Entry<String, Player[]> e : ctx.squads.entrySet()) {
            if (LineupService.CUP_KEY.equals(e.getKey())) continue;   // le terrain Coupe ne compte pas
            Player[] sq = e.getValue();
            if (sq != null) for (Player sp : sq) if (sp == player) selCount++;
        }
        return selCount >= 4 ? Theme.SLOT_OVER_BORDER
             : selCount == 3 ? Theme.SLOT_CLE_BORDER
             : selCount == 2 ? Theme.SLOT_SEC_BORDER
             : selCount == 1 ? Theme.SLOT_DEV_BORDER
             :                 Theme.SLOT_EMPTY_BORDER;
    }

    /** Maillot stylisé (forme SVG t-shirt mise à l'échelle de la région). */
    static Region jerseyNode(double w, double h, String fill) {
        SVGPath path = new SVGPath();
        path.setContent("M7,2 L2,5 L4,9.5 L6,8.5 L6,20 L18,20 L18,8.5 L20,9.5 L22,5 L17,2 L15,2 "
                + "C15,3.7 13.7,5 12,5 C10.3,5 9,3.7 9,2 Z");
        Region r = new Region();
        r.setShape(path);
        r.setScaleShape(true);
        r.setMinSize(w, h); r.setPrefSize(w, h); r.setMaxSize(w, h);
        r.setStyle("-fx-background-color: " + fill + ";");
        return r;
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.trim()); }
        catch (NumberFormatException e) { return -1; }
    }

    /** Image de glisser-déposer : un maillot dessiné sur un canvas (fond transparent). */
    private static Image dragJerseyImage() {
        if (DRAG_JERSEY != null) return DRAG_JERSEY;
        double s = 40, f = s / 24.0;
        Canvas c = new Canvas(s, s);
        GraphicsContext g = c.getGraphicsContext2D();
        g.scale(f, f);
        g.beginPath();
        g.moveTo(7, 2);  g.lineTo(2, 5);  g.lineTo(4, 9.5); g.lineTo(6, 8.5);
        g.lineTo(6, 20); g.lineTo(18, 20); g.lineTo(18, 8.5); g.lineTo(20, 9.5);
        g.lineTo(22, 5); g.lineTo(17, 2);  g.lineTo(15, 2);
        g.bezierCurveTo(15, 3.7, 13.7, 5, 12, 5);
        g.bezierCurveTo(10.3, 5, 9, 3.7, 9, 2);
        g.closePath();
        g.setFill(Color.web("#9aa0b2"));   g.fill();
        g.setStroke(Color.web("#2a2d3a")); g.setLineWidth(1.0 / f); g.stroke();
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.TRANSPARENT);
        DRAG_JERSEY = c.snapshot(sp, null);
        return DRAG_JERSEY;
    }

    private static Image DRAG_JERSEY;

    /**
     * Abréviation du poste à afficher : note max parmi les 14 postes, en
     * privilégiant à note égale un poste « utile » de la composition active
     * (ex. DD=DLD=20 → DD en 4-3-3, DLD en 4-5-1).
     */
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

    /** Couleur du poste : couleur pleine si « utile » dans la compo active, sinon orange. */
    private String posAbbrColor(String abbr) {
        return lineups.isMainPos(abbr) ? Styles.posColor(abbr) : Theme.ORANGE;
    }

    /** Couleur d'un rating (1-100, format "73,45") selon la palette score. */
    static String ratingColor(String rating) {
        if (rating == null || rating.isBlank()) return Theme.TEXT_SECONDARY;
        try { return Styles.ratingScoreColor(Double.parseDouble(rating.trim().replace(',', '.'))); }
        catch (NumberFormatException e) { return Theme.TEXT_SECONDARY; }
    }

    // ─── Sélecteur de joueur ──────────────────────────────────────────────────────

    /**
     * Affiche un popup de sélection de joueur pour l'emplacement donné.
     * Les joueurs sont triés par note de poste (desc), puis par score global (desc).
     */
    private void showPickerPopup(VBox anchor, String posType, Player[] squad, int slotIdx,
                                  TabContext ctx, Runnable onRefresh) {
        Set<Player> usedInSquad = new HashSet<>();
        for (int i = 0; i < squad.length; i++) {
            if (i != slotIdx && squad[i] != null) usedInSquad.add(squad[i]);
        }

        Popup picker = new Popup();
        picker.setAutoHide(true);

        HBox headerRow = new HBox(4);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        headerRow.setPadding(new Insets(4, 6, 3, 6));
        headerRow.setStyle("-fx-background-color: " + Theme.BG_POPUP + "; -fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");
        headerRow.getChildren().addAll(
                headerCell("Joueur", W_NOM), headerCell("Âge", W_AGE), headerCell("Taille", W_TAILLE),
                headerCell("TJC", W_TJC), headerCell("Rating", W_RATING),
                headerCell("Det", W_DET), headerCell(posType, W_POS), headerCell("Obs", W_OBS));

        HBox videRow = buildPickerTableRow(null, squad[slotIdx], false, posType);
        videRow.setOnMouseClicked(e -> {
            squad[slotIdx] = null;
            onSquadsChanged.accept(ctx);
            picker.hide();
            onRefresh.run();
        });

        VBox tableBody = new VBox(0);
        tableBody.getChildren().add(videRow);
        ctx.allPlayers.stream()
                .sorted(Comparator.comparingInt((Player p) -> -lineups.rawPosValue(p, posType))
                        .thenComparingDouble(p -> -scorer.score(p)))
                .forEach(p -> {
                    HBox row = buildPickerTableRow(p, squad[slotIdx], usedInSquad.contains(p), posType);
                    row.setOnMouseClicked(e -> {
                        squad[slotIdx] = p;
                        onSquadsChanged.accept(ctx);
                        picker.hide();
                        onRefresh.run();
                    });
                    tableBody.getChildren().add(row);
                });

        ScrollPane scroll = new ScrollPane(tableBody);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setPrefHeight(Math.min(360, 26 * (ctx.allPlayers.size() + 2)));
        scroll.setStyle("-fx-background: " + Theme.BG_POPUP + "; -fx-background-color: " + Theme.BG_POPUP + ";");
        scroll.setFitToWidth(true);
        // Même barre de scroll que la vue joueurs (thumb translucide, track transparent).
        String sbCss =
            ".scroll-bar:vertical { -fx-background-color: transparent; }" +
            ".scroll-bar:vertical .track { -fx-background-color: transparent; }" +
            ".scroll-bar:vertical .thumb { -fx-background-color: rgba(255,255,255,0.12); -fx-background-radius: 4; }";
        scroll.getStylesheets().add("data:text/css;base64," +
            java.util.Base64.getEncoder().encodeToString(sbCss.getBytes(java.nio.charset.StandardCharsets.UTF_8)));

        VBox popup = new VBox(0, headerRow, scroll);
        popup.setStyle("-fx-background-color: " + Theme.BG_POPUP + "; -fx-border-color: " + Theme.ACCENT + "; -fx-border-width: 1;");
        picker.getContent().add(popup);

        Bounds b = anchor.localToScreen(anchor.getBoundsInLocal());
        if (b != null) picker.show(anchor, b.getMinX(), b.getMaxY() + 2);
    }

    /**
     * Construit une ligne du picker, au même format que les sections d'effectif
     * (colonnes alignées + badges) avec en plus Taille et Obs.
     *
     * @param p            joueur ({@code null} pour la ligne "Vide")
     * @param selected     joueur actuellement en poste
     * @param usedElsewhere {@code true} si déjà dans un autre poste du terrain
     * @param posType      poste de référence pour afficher la note
     */
    private HBox buildPickerTableRow(Player p, Player selected, boolean usedElsewhere, String posType) {
        boolean isVide    = (p == null);
        boolean isCurrent = !isVide && p.equals(selected);
        int     posVal    = isVide ? 0 : lineups.rawPosValue(p, posType);
        boolean eligible  = posVal >= 12;

        String bg   = isCurrent ? Theme.PICKER_CURRENT_BG : Theme.BG_POPUP;
        String base = "-fx-background-color: " + bg + "; -fx-padding: 3 6; -fx-cursor: hand;";
        String hov  = "-fx-background-color: " + Theme.PICKER_HOVER_BG + "; -fx-padding: 3 6; -fx-cursor: hand;";

        HBox row = new HBox(4);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle(base);
        row.setOnMouseEntered(e -> row.setStyle(hov));
        row.setOnMouseExited(e  -> row.setStyle(base));

        if (isVide) {
            Label vide = new Label("— Vide —");
            vide.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 11px; -fx-padding: 1 0;");
            row.getChildren().add(vide);
            return row;
        }

        Label nameLbl = new Label(p.displayName() + (usedElsewhere ? "  ✓" : ""));
        nameLbl.setMinWidth(W_NOM); nameLbl.setPrefWidth(W_NOM); nameLbl.setMaxWidth(W_NOM);
        nameLbl.setStyle("-fx-text-fill: " + (isCurrent ? Theme.ACCENT : Theme.TEXT_PRIMARY) + "; -fx-font-size: 10px;");

        Label ageLbl    = dataCell(p.age != null ? String.valueOf(p.age) : "—", W_AGE, Theme.TEXT_SECONDARY, false);
        Integer cm      = p.heightCm();
        Label tailleLbl = dataCell(cm != null ? cm + " cm" : "—", W_TAILLE, Theme.TEXT_SECONDARY, false);
        Label tjcLbl    = tjcBadgeCell(p);
        Label ratingLbl = dataCell(p.rating != null && !p.rating.isBlank() ? p.rating : "—",
                W_RATING, ratingColor(p.rating), true);
        Label detLbl    = dataCell(p.determination != null ? String.valueOf(p.determination) : "—",
                W_DET, Styles.ratingTextColor(p.determination), true);
        detLbl.setAlignment(Pos.CENTER);
        Label posLbl    = dataCell(posVal > 0 ? String.valueOf(posVal) : "—",
                W_POS, Styles.ratingTextColor(posVal), true);
        posLbl.setAlignment(Pos.CENTER);

        HBox obs = com.fm.assman.view.PlayerTableView.obsBadges(p);
        obs.setMinWidth(W_OBS); obs.setPrefWidth(W_OBS); obs.setMaxWidth(W_OBS);
        obs.setAlignment(Pos.CENTER_LEFT);

        row.getChildren().addAll(nameLbl, ageLbl, tailleLbl, tjcLbl, ratingLbl, detLbl, posLbl, obs);
        if (!eligible) row.setOpacity(0.5);
        return row;
    }

    // ─── Utilitaires privés ───────────────────────────────────────────────────────

    private static Button styledButton(String text, String color) {
        Button btn = new Button(text);
        btn.setStyle("-fx-background-color: " + color + "; "
                + "-fx-text-fill: white; -fx-font-weight: bold; "
                + "-fx-padding: 6 14 6 14; -fx-cursor: hand;");
        return btn;
    }

    /** Chip type checkbox : bascule entre les 4 terrains de championnat et le terrain Coupe. */
    private Button buildCupChip(Runnable refresh) {
        Button chip = new Button((cupActive ? "●  " : "○  ") + "Cup");
        String base = "-fx-font-size: 12px; -fx-font-weight: bold; -fx-padding: 5 18 5 18;"
                + "-fx-cursor: hand; -fx-background-radius: 14; -fx-border-radius: 14;";
        if (cupActive)
            chip.setStyle(base + "-fx-background-color: " + CUP_COLOR + "; -fx-text-fill: #1a1a1a;"
                    + "-fx-border-color: transparent;");
        else
            chip.setStyle(base + "-fx-background-color: transparent; -fx-text-fill: " + CUP_COLOR + ";"
                    + "-fx-border-color: " + CUP_COLOR + "; -fx-border-width: 1.5;");
        chip.setOnAction(e -> { cupActive = !cupActive; refresh.run(); });
        return chip;
    }
}

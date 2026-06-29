package com.fm.assman.view;

import com.fm.assman.controller.TabContext;
import com.fm.assman.entities.Player;
import com.fm.assman.services.ClubLogos;
import com.fm.assman.services.CountryFlags;
import com.fm.assman.services.LineupService;
import com.fm.assman.ui.Theme;
import com.fm.assman.services.PlayerScorer;
import com.fm.assman.ui.Styles;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.ContentDisplay;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Construit le {@link TableView} principal avec toutes ses colonnes.
 *
 * <h3>Colonnes communes</h3>
 * Nom · Temps de jeu · Score · Âge · Club · Nationalité · Postes · Salaire · Prix · Contrat
 *
 * <h3>Colonnes Mon Club uniquement</h3>
 * Équipe (badge coloré) · Rôle (profil CLE/SEC/DEV/GK)
 *
 * <p>La colonne Nom dispose d'un clic pour copier dans le presse-papier et d'une
 * icône ⓘ qui ouvre la fiche joueur au survol.</p>
 */
public class PlayerTableView {

    private final PlayerScorer  scorer;
    private final LineupService lineups;

    private static final java.util.concurrent.ConcurrentHashMap<String, javafx.scene.image.Image> FLAG_CACHE
            = new java.util.concurrent.ConcurrentHashMap<>();

    private static final java.util.concurrent.ConcurrentHashMap<String, javafx.scene.image.Image> BADGE_CACHE
            = new java.util.concurrent.ConcurrentHashMap<>();

    // ─── Colonnes d'attributs : flags outfield / gk selon le calcul de note ──────

    private record AttrDef(String label, Function<Player, Integer> getter,
                           boolean outfield, boolean gk) {}

    private static final AttrDef[] ALL_ATTRS = {
        // Physique — champ seulement
        new AttrDef("VIT", p -> p.pace,           true,  false),
        new AttrDef("ACC", p -> p.acceleration,   true,  true),   // partagé
        new AttrDef("END", p -> p.stamina,        true,  false),
        new AttrDef("JUM", p -> p.jumping,        true,  false),
        new AttrDef("EQU", p -> p.balance,        true,  false),
        new AttrDef("FOR", p -> p.strength,       true,  false),
        new AttrDef("AGI", p -> p.agility,        true,  true),   // partagé
        new AttrDef("QPN", p -> p.naturalFitness, true,  false),
        // Gardien seulement
        new AttrDef("REF", p -> p.reflexes,       false, true),
        new AttrDef("1c1", p -> p.oneOnOnes,      false, true),
        new AttrDef("AER", p -> p.aerialAbility,  false, true),
        new AttrDef("SUR", p -> p.commandOfArea,  false, true),
        new AttrDef("COM", p -> p.communication,  false, true),
        new AttrDef("PDB", p -> p.handling,       false, true),
        // Mental — partagé (ANT/CON) ou champ seulement
        new AttrDef("ANT", p -> p.anticipation,   true,  true),   // partagé
        new AttrDef("VOL", p -> p.workrate,       true,  false),
        new AttrDef("CON", p -> p.concentration,  true,  true),   // partagé
        new AttrDef("DET", p -> p.determination,  true,  false),
        new AttrDef("DEC", p -> p.decisions,      true,  false),
        new AttrDef("SFR", p -> p.composure,      true,  false),
        // Technique — champ seulement
        new AttrDef("DRI", p -> p.dribbling,      true,  false),
        new AttrDef("FIN", p -> p.finishing,      true,  false),
        new AttrDef("TIR", p -> p.longshots,      true,  false),
        new AttrDef("TET", p -> p.heading,        true,  false),
        new AttrDef("CEN", p -> p.crossing,       true,  false),
        new AttrDef("CTR", p -> p.firstTouch,     true,  false),
        new AttrDef("PAS", p -> p.passing,        true,  false),
        new AttrDef("TEC", p -> p.technique,      true,  false),
        new AttrDef("TAC", p -> p.tackling,       true,  false),
        new AttrDef("COR", p -> p.corners,        true,  false),
        new AttrDef("CF",  p -> p.freekicks,      true,  false),
        // Attribut caché — partagé
        new AttrDef("REG", p -> p.consistency,    true,  true),
    };

    public PlayerTableView(PlayerScorer scorer, LineupService lineups) {
        this.scorer   = scorer;
        this.lineups  = lineups;
    }

    // ─── API publique ──────────────────────────────────────────────────────────────

    /**
     * Construit le tableau et remplit {@link TabContext#scoreCol}.
     *
     * @param data données triables liées au comparateur du tableau
     * @param ctx  contexte de l'onglet
     * @return tableau configuré et prêt à l'emploi
     */
    /** Applique le style commun (fond, en-têtes, scrollbar, placeholder) à un tableau joueurs. */
    private static void applyTableChrome(TableView<Player> tv, String placeholder) {
        tv.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        tv.setFixedCellSize(30);   // perf : évite la mesure de hauteur par ligne au scroll
        tv.setStyle("-fx-background-color: " + Theme.BG_ELEVATED
                + "; -fx-control-inner-background: " + Theme.BG_ELEVATED
                + "; -fx-control-inner-background-alt: " + Theme.BG_ELEVATED   // pas d'alternance de couleurs
                + "; -fx-border-color: transparent;");
        String headerCss =
            ".table-cell { -fx-border-color: transparent; -fx-border-width: 0; -fx-alignment: center; -fx-text-fill: " + Theme.TEXT_PRIMARY + "; }" +
            ".table-row-cell { -fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0; }" +
            ".column-header, .column-header-background, .filler { -fx-background-color: " + Theme.BG_ELEVATED + "; -fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0; }" +
            ".column-header .label { -fx-font-weight: bold; -fx-font-size: 10px; -fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-alignment: center; }" +
            ".table-row-cell:selected { -fx-background-color: " + Theme.ACCENT + "18; }" +
            ".table-row-cell:selected .table-cell { -fx-background-color: transparent; -fx-text-fill: " + Theme.TEXT_PRIMARY + "; }" +
            ".table-row-cell:hover { -fx-background-color: rgba(255,255,255,0.03); }" +
            ".scroll-bar:vertical { -fx-background-color: transparent; }" +
            ".scroll-bar:vertical .track { -fx-background-color: transparent; }" +
            ".scroll-bar:vertical .thumb { -fx-background-color: rgba(255,255,255,0.12); -fx-background-radius: 4; }";
        tv.getStylesheets().add("data:text/css;base64," +
            java.util.Base64.getEncoder().encodeToString(headerCss.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        tv.setPlaceholder(new Label(placeholder));
    }

    /**
     * Tableau « Youth Intake » : sous-ensemble de colonnes (rating, nom, taille, âge,
     * nat, postes, salaire, prix, contrat, obs) avec la même mise en forme que l'onglet
     * Joueurs. Données = joueurs du centre de formation.
     */
    @SuppressWarnings("unchecked")
    public TableView<Player> buildYouth(SortedList<Player> data, TabContext ctx) {
        TableView<Player> tv = new TableView<>(data);
        applyTableChrome(tv, "Aucun joueur du centre de formation");
        // Colonnes étirées pour remplir toute la largeur (responsive au redimensionnement).
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        ctx.ratingCol = ratingCol();
        TableColumn<Player, Player> postesCol = posBarCol();
        tv.getColumns().addAll(
                ctx.ratingCol,
                nameCol(150, ctx),
                strCol("TAILLE", 60, p -> { Integer cm = p.heightCm(); return cm != null ? cm + " cm" : null; }),
                intCol("ÂGE", 40, p -> p.age),
                flagsCol(54, p -> p.nationalities),
                postesCol,
                // Joueurs de champ
                attrCol("VIT", p -> p.pace),
                attrCol("ACC", p -> p.acceleration),
                attrCol("DRI", p -> p.dribbling),
                attrCol("ANT", p -> p.anticipation),
                attrCol("CON", p -> p.concentration),
                // Gardiens
                attrCol("AGI", p -> p.agility),
                attrCol("AER", p -> p.aerialAbility),
                attrCol("REF", p -> p.reflexes),
                obsCol());

        addCopySupport(tv, p -> p.name);

        Runnable sizePostes = () -> postesCol.setPrefWidth(postesBarWidth(ctx.allPlayers));
        ctx.allPlayers.addListener((javafx.collections.ListChangeListener<Player>) c -> sizePostes.run());
        sizePostes.run();

        ctx.ratingCol.setSortType(TableColumn.SortType.DESCENDING);
        tv.getSortOrder().add(ctx.ratingCol);
        installHeaderTooltips(tv);
        return tv;
    }

    @SuppressWarnings("unchecked")
    public TableView<Player> build(SortedList<Player> data, TabContext ctx) {
        TableView<Player> tv = new TableView<>(data);
        applyTableChrome(tv, "Aucun joueur");
        // Colonnes étirées pour remplir toute la largeur (responsive) → pas de scroll horizontal.
        tv.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        ctx.scoreCol = new TableColumn<>("SCORE");
        ctx.scoreCol.setCellValueFactory(cell ->
                new SimpleDoubleProperty(scorer.score(cell.getValue())).asObject());
        ctx.scoreCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(String.format("%.0f", item));
                setAlignment(Pos.CENTER);
                setStyle("-fx-font-weight: bold; -fx-text-fill: " + Styles.scoreColor(item) + ";");
            }
        });
        ctx.scoreCol.setPrefWidth(68);
        ctx.scoreCol.setSortType(TableColumn.SortType.DESCENDING);

        // Ordre de base : Score(0) Nom(1) Age(2) Nat(3) Inf(4) Obs(5) Club(6) TDJ(7) Postes(8) …
        TableColumn<Player, Player> postesCol = posBarCol();
        tv.getColumns().addAll(
                ctx.scoreCol,
                nameCol(150, ctx),
                intCol("ÂGE",           40, p -> p.age),
                flagsCol(54, p -> p.nationalities),
                infCol(),
                obsCol(),
                clubLogoCol(),   // logo du club (repli sur l'id si absent)
                playingTimeCol(115),
                postesCol,
                strCol("SALAIRE /AN",  110, p -> (p.wages == null || p.wages == 0) ? null
                        : wageMillions(p.wages)),
                strCol("PRIX", 110, p -> (p.askingPrice == null || p.askingPrice == 0) ? null
                        : String.format(java.util.Locale.FRANCE, "%.1f M€", p.askingPrice / 1_000_000.0)),
                contractCol()
        );

        if (ctx.isClub) {
            // Le rôle n'a plus de colonne : il colore le nom du joueur (cf. nameCol).
            TableColumn<Player, String> teamCol = new TableColumn<>("ÉQUIPE");
            teamCol.setCellValueFactory(cell -> new SimpleStringProperty(
                    cell.getValue().team != null ? cell.getValue().team : ""));
            teamCol.setCellFactory(c -> new TableCell<>() {
                private final Label badge = new Label();
                { badge.setAlignment(Pos.CENTER); badge.setMinWidth(90); }
                @Override protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(null);
                    if (empty || item == null || item.isBlank()) { setGraphic(null); return; }
                    badge.setText(item);
                    badge.setStyle(Styles.teamBadgeStyle(item));
                    setGraphic(badge);
                    setAlignment(Pos.CENTER);
                }
            });
            teamCol.setPrefWidth(130); teamCol.setMinWidth(60);
            // Ordre club : Score Nom Age Nat Inf Obs → Equipe(6) TDJ(7) → Postes…
            tv.getColumns().removeIf(c -> "CLUB".equals(c.getText()));
            tv.getColumns().add(6, teamCol);
        }

        addCopySupport(tv, p -> p.name);

        // Identité complémentaire : Taille · Date de naissance · CA · PA · marge PA-CA
        TableColumn<Player, Integer> diffCol = attrColCustom("DIFF",
                PlayerTableView::paCaDiff, p -> Styles.growthTier(paCaDiff(p)));
        diffCol.setPrefWidth(48); diffCol.setMinWidth(36);
        tv.getColumns().addAll(
                footCol(),
                strCol("TAILLE", 64, p -> { Integer cm = p.heightCm(); return cm != null ? cm + " cm" : null; }),
                strCol("NÉ",     80, p -> p.born),
                intCol("CA",     50, p -> p.ca),
                intCol("PA",     50, p -> p.pa));
        tv.getColumns().add(diffCol);
        ctx.ratingCol = ratingCol();
        tv.getColumns().add(ctx.ratingCol);

        // Colonnes de stats (attributs visibles selon le filtre type via le ColumnManager)
        for (AttrDef attr : ALL_ATTRS) {
            tv.getColumns().add(attrCol(attr.label(), attr.getter()));
        }

        // Tempérament : Agressivité (colorée selon la méchanceté) · Méchanceté (danger inversé)
        tv.getColumns().add(attrColCustom("AGR", p -> p.aggression,
                p -> Styles.aggressionSafetyTier(p.aggression, p.dirtiness)));
        tv.getColumns().add(attrColCustom("VIO", p -> p.dirtiness,
                p -> Styles.dangerTier(p.dirtiness)));

        // Attributs cachés (groupe piloté par le sélecteur 1-0)
        tv.getColumns().addAll(
                attrCol("PRO", p -> p.professionalism),
                attrCol("PRE", p -> p.pressure),
                attrCol("AMB", p -> p.ambition));

        // Largeur de la colonne Postes ajustée au nombre max de postes naturels chargés
        Runnable sizePostes = () -> postesCol.setPrefWidth(postesBarWidth(ctx.allPlayers));
        ctx.allPlayers.addListener((javafx.collections.ListChangeListener<Player>) c -> sizePostes.run());
        sizePostes.run();

        // Registre des colonnes pour le ColumnManager
        ctx.columnManager = new ColumnManager(tv, buildColumnEntries(tv), ctx.typeFilter, DEFAULT_ORDER);

        installHeaderTooltips(tv);
        return tv;
    }

    /** Ordre d'affichage par défaut des colonnes (les non listées sont ajoutées à la suite). */
    private static final List<String> DEFAULT_ORDER = List.of(
        "RATING", "CA", "PA", "DIFF", "NOM", "ÉQUIPE", "PIEDS", "ÂGE", "TAILLE", "NAT",
        "INFOS", "POSTES", "OBS", "AGR", "CLUB", "TEMPS DE JEU", "SALAIRE /AN", "PRIX",
        "CONTRAT", "VIT", "ACC", "JUM", "DRI", "PRE", "PRO", "REG", "DET", "ANT", "CON",
        "SFR", "END", "QPN", "VOL", "EQU", "AGI", "FOR", "DEC");

    /**
     * Colonnes visibles par défaut. Les attributs gardien (REF/1c1/AER/SUR/COM/MAN) y sont
     * inclus : invisibles en mode champ (filtrés par le type), ils réapparaissent en mode GB.
     */
    private static final java.util.Set<String> DEFAULT_VISIBLE = java.util.Set.of(
        "RATING", "CA", "PA", "DIFF", "NOM", "ÉQUIPE", "PIEDS", "ÂGE", "TAILLE", "NAT",
        "INFOS", "POSTES", "OBS", "AGR", "CLUB", "TEMPS DE JEU", "SALAIRE /AN", "PRIX DEMANDÉ",
        "CONTRAT", "VIT", "ACC", "JUM", "DRI", "PRE", "PRO", "REG", "DET", "ANT", "CON",
        "SFR", "END", "QPN", "VOL", "EQU", "AGI", "FOR", "DEC",
        "REF", "1c1", "AER", "SUR", "COM", "PDB");

    private static final double POS_BOX_W = 32, POS_BOX_GAP = 3, POS_BAR_PAD = 6;

    /** Largeur idéale de la colonne Postes = nb max de postes naturels (note 20) × largeur badge. */
    /**
     * Formate un salaire annuel (entier, en €) en millions à la française :
     * 1 décimale au-delà de 1 M (ex. 3&nbsp;456&nbsp;789 → « 3,5M€ »), 2 décimales
     * en deçà (ex. 650&nbsp;000 → « 0,65M€ »).
     */
    /** Salaire annuel en millions, toujours arrondi à 1 décimale (ex. « 0,7M€ »). */
    static String wageMillions(int annual) {
        return String.format(java.util.Locale.FRANCE, "%.1f", annual / 1_000_000.0) + "M€";
    }

    private double postesBarWidth(java.util.List<Player> players) {
        String[] abbr = {"GB", "DG", "DC", "DD", "MDC", "AG", "AD", "BU",
                         "DLG", "DLD", "MG", "MC", "MD", "MOC"};
        int max = 0;
        for (Player p : players) {
            Integer[] vals = {
                p.goalKeeper, p.defenderLeft, p.defenderCenter, p.defenderRight,
                p.defensiveMidfielder, p.attackingMidLeft, p.attackingMidRight, p.striker,
                p.wingbackLeft, p.wingbackRight, p.midfielderLeft, p.midfielderCenter,
                p.midfielderRight, p.attackingMidCenter
            };
            int mainN = 0, secN = 0;
            for (int i = 0; i < abbr.length; i++) {
                if (vals[i] == null || vals[i] != 20) continue;
                if (lineups.isMainPos(abbr[i])) mainN++; else secN++;
            }
            int shown = mainN > 0 ? mainN : secN; // mêmes priorités que l'affichage
            if (shown > max) max = shown;
        }
        if (max < 1) max = 1;
        double w = max * POS_BOX_W + (max - 1) * POS_BOX_GAP + POS_BAR_PAD;
        return Math.max(w, 48); // plancher pour la lisibilité de l'en-tête "POSTES"
    }

    /** Différence Potentiel − Actuel (marge de progression), ou {@code null} si indisponible. */
    private static Integer paCaDiff(Player p) {
        return (p.pa != null && p.ca != null) ? p.pa - p.ca : null;
    }

    /** Colonne Rating (1-100, format "73,45") : valeur colorée selon la palette score. */
    private TableColumn<Player, String> ratingCol() {
        TableColumn<Player, String> col = new TableColumn<>("RATING");
        col.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().rating != null ? cell.getValue().rating : ""));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.isBlank()) { setText(null); setStyle(""); return; }
                Double v = parseRating(item);
                setText(v != null ? String.format(java.util.Locale.FRANCE, "%.1f", v) : item);
                setAlignment(Pos.CENTER);
                setStyle("-fx-font-weight: bold; -fx-text-fill: "
                        + (v != null ? Styles.ratingScoreColor(v) : Theme.TEXT_PRIMARY) + ";");
            }
        });
        col.setComparator(NUMERIC_TEXT);
        col.setPrefWidth(64); col.setMinWidth(40);
        return col;
    }

    /** Parse un rating "73,45" / "73.45" en double, ou {@code null} si invalide. */
    private static Double parseRating(String s) {
        try { return Double.parseDouble(s.trim().replace(',', '.')); }
        catch (NumberFormatException e) { return null; }
    }

    /** Comparateur de chaînes interprétées comme nombres (entiers ou décimaux) ; vides en dernier. */
    private static final java.util.Comparator<String> NUMERIC_TEXT = (a, b) -> {
        boolean ea = a == null || a.isBlank();
        boolean eb = b == null || b.isBlank();
        if (ea && eb) return 0;
        if (ea) return -1;
        if (eb) return 1;
        try {
            return Double.compare(
                    Double.parseDouble(a.trim().replace(',', '.')),
                    Double.parseDouble(b.trim().replace(',', '.')));
        } catch (NumberFormatException e) {
            return a.compareTo(b);
        }
    };

    /** Noms complets des colonnes, affichés dans l'écran de gestion des colonnes. */
    private static final java.util.Map<String, String> FULL_NAMES = java.util.Map.ofEntries(
        java.util.Map.entry("SCORE", "Score"),
        java.util.Map.entry("NOM", "Nom"),
        java.util.Map.entry("ÂGE", "Âge"),
        java.util.Map.entry("NAT", "Nationalité"),
        java.util.Map.entry("INFO", "Infos (blessé / regen)"),
        java.util.Map.entry("OBS", "Observations"),
        java.util.Map.entry("CLUB", "Club"),
        java.util.Map.entry("ÉQUIPE", "Équipe"),
        java.util.Map.entry("TEMPS DE JEU", "Temps de jeu"),
        java.util.Map.entry("POSTES", "Postes"),
        java.util.Map.entry("SALAIRE /AN", "Salaire / an"),
        java.util.Map.entry("PRIX", "Prix demandé"),
        java.util.Map.entry("CONTRAT", "Fin de contrat"),
        java.util.Map.entry("TAILLE", "Taille"),
        java.util.Map.entry("PIEDS", "Pieds (gauche / droit)"),
        java.util.Map.entry("NÉ", "Date de naissance"),
        java.util.Map.entry("CA", "Niveau actuel (CA)"),
        java.util.Map.entry("PA", "Potentiel (PA)"),
        java.util.Map.entry("DIFF", "Marge de progression (PA − CA)"),
        java.util.Map.entry("RATING", "Rating"),
        java.util.Map.entry("VIT", "Vitesse"),
        java.util.Map.entry("ACC", "Accélération"),
        java.util.Map.entry("END", "Endurance"),
        java.util.Map.entry("JUM", "Détente verticale"),
        java.util.Map.entry("EQU", "Équilibre"),
        java.util.Map.entry("FOR", "Force"),
        java.util.Map.entry("AGI", "Agilité"),
        java.util.Map.entry("QPN", "Qualité physique naturelle"),
        java.util.Map.entry("REF", "Réflexes"),
        java.util.Map.entry("1c1", "Face-à-face"),
        java.util.Map.entry("AER", "Jeu aérien"),
        java.util.Map.entry("SUR", "Sorties aériennes"),
        java.util.Map.entry("COM", "Communication"),
        java.util.Map.entry("PDB", "Prise de balle"),
        java.util.Map.entry("ANT", "Anticipation"),
        java.util.Map.entry("VOL", "Volume de jeu"),
        java.util.Map.entry("CON", "Concentration"),
        java.util.Map.entry("DET", "Détermination"),
        java.util.Map.entry("DEC", "Décisions"),
        java.util.Map.entry("SFR", "Sang-froid"),
        java.util.Map.entry("DRI", "Dribble"),
        java.util.Map.entry("FIN", "Finition"),
        java.util.Map.entry("TIR", "Tirs de loin"),
        java.util.Map.entry("TET", "Jeu de tête"),
        java.util.Map.entry("CEN", "Centres"),
        java.util.Map.entry("CTR", "Contrôle de balle"),
        java.util.Map.entry("PAS", "Passes"),
        java.util.Map.entry("TEC", "Technique"),
        java.util.Map.entry("TAC", "Tacle"),
        java.util.Map.entry("COR", "Corners"),
        java.util.Map.entry("CF", "Coups francs"),
        java.util.Map.entry("REG", "Régularité"),
        java.util.Map.entry("AGR", "Agressivité"),
        java.util.Map.entry("VIO", "Violence"),
        java.util.Map.entry("PRO", "Professionnalisme"),
        java.util.Map.entry("PRE", "Pression"),
        java.util.Map.entry("AMB", "Ambition")
    );

    /**
     * Installe sur l'en-tête de chaque colonne un tooltip affichant le nom complet
     * de la colonne (ou son libellé tel quel si absent de {@link #FULL_NAMES}).
     * Le libellé est déplacé dans un {@code Label} graphique pour pouvoir y attacher
     * le tooltip ; il conserve le style d'en-tête via la classe CSS « label ».
     * Utilisable par tous les tableaux de l'application (joueurs, staff, etc.).
     */
    public static void installHeaderTooltips(TableView<?> tv) {
        installHeaderTooltips(tv, java.util.Map.of());
    }

    /** Variante avec un dictionnaire de noms complets supplémentaire (ex. domaines du staff). */
    public static void installHeaderTooltips(TableView<?> tv, java.util.Map<String, String> extra) {
        for (TableColumn<?, ?> col : tv.getColumns()) installHeaderTooltip(col, extra);
    }

    private static void installHeaderTooltip(TableColumn<?, ?> col, java.util.Map<String, String> extra) {
        for (TableColumn<?, ?> sub : col.getColumns()) installHeaderTooltip(sub, extra);   // colonnes imbriquées
        String text = col.getText();
        if (text == null || text.isEmpty() || col.getGraphic() != null) return;
        Label lbl = new Label(text);
        lbl.setMaxWidth(Double.MAX_VALUE);
        lbl.setAlignment(Pos.CENTER);
        String full = extra.getOrDefault(text, FULL_NAMES.getOrDefault(text, text));
        Tooltip tt = new Tooltip(full);
        tt.setShowDelay(Duration.millis(300));
        lbl.setTooltip(tt);
        col.setGraphic(lbl);
        col.setText("");                  // libellé déplacé dans le graphique
    }

    /** Construit les métadonnées de chaque colonne pour le {@link ColumnManager}. */
    private static List<ColumnManager.ColEntry> buildColumnEntries(TableView<Player> tv) {
        java.util.Map<String, AttrDef> attrByLabel = new java.util.HashMap<>();
        for (AttrDef a : ALL_ATTRS) attrByLabel.put(a.label(), a);

        List<ColumnManager.ColEntry> entries = new ArrayList<>();
        for (TableColumn<Player, ?> col : tv.getColumns()) {
            String key = col.getText();
            String label = FULL_NAMES.getOrDefault(key, key);
            ColumnManager.Group group;
            boolean outfield = true, gk = true;
            AttrDef def = attrByLabel.get(key);
            if (def != null) {
                group = ColumnManager.Group.ATTR;
                outfield = def.outfield();
                gk = def.gk();
            } else if ("AGR".equals(key) || "VIO".equals(key)) {
                group = ColumnManager.Group.ATTR; // tempérament : pertinent champ + gardien
            } else if ("PRO".equals(key) || "PRE".equals(key) || "AMB".equals(key)) {
                group = ColumnManager.Group.HIDDEN;
            } else {
                group = ColumnManager.Group.STANDARD;
            }
            entries.add(new ColumnManager.ColEntry(
                    key, label, col, group, outfield, gk, DEFAULT_VISIBLE.contains(key)));
        }
        return entries;
    }

    /** Colonne d'attribut standard : le badge est coloré selon sa propre valeur. */
    private static TableColumn<Player, Integer> attrCol(String label,
                                                          Function<Player, Integer> getter) {
        return attrColCustom(label, getter, p -> getter.apply(p));
    }

    /**
     * Colonne d'attribut sous forme de badge coloré.
     *
     * @param getter  valeur affichée (1-20)
     * @param tierFn  niveau (1-20) servant à choisir la couleur — permet de découpler
     *                la valeur affichée de sa coloration (ex. agressivité colorée selon
     *                la méchanceté)
     */
    /** Palier de couleur d'un badge d'attribut (mêmes seuils que {@link Styles#ratingBgColor}). */
    private static int ratingBucket(int v) {
        if (v >= 16) return 3;
        if (v >= 11) return 2;
        if (v >= 6)  return 1;
        return 0;
    }

    /** Style CSS complet d'un badge pour une note représentative du palier. */
    private static String badgeStyle(int tier) {
        return "-fx-background-color: " + Styles.ratingBgColor(tier)
            + "; -fx-text-fill: "     + Styles.ratingTextColor(tier)
            + "; -fx-border-color: "  + Styles.ratingBorderColor(tier)
            + "; -fx-border-width: 1; -fx-border-radius: 3; -fx-background-radius: 3;"
            + "; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 1 3 1 3;";
    }

    /** Styles des 4 paliers, pré-calculés une fois (indexés par {@link #ratingBucket}). */
    private static final String[] BADGE_STYLE =
        { badgeStyle(3), badgeStyle(8), badgeStyle(13), badgeStyle(18) };

    private static TableColumn<Player, Integer> attrColCustom(String label,
                                                              Function<Player, Integer> getter,
                                                              Function<Player, Integer> tierFn) {
        TableColumn<Player, Integer> col = new TableColumn<>(label);
        col.setCellValueFactory(cell -> new SimpleObjectProperty<>(getter.apply(cell.getValue())));
        // Perf scroll : un seul Label réutilisé par cellule, et le style (parsé par
        // JavaFX) n'est ré-appliqué que lorsque le palier de couleur change — au lieu
        // d'allouer un Label + reparser une longue chaîne CSS à chaque updateItem.
        col.setCellFactory(c -> new TableCell<>() {
            private final Label badge = new Label();
            private int lastBucket = -1;
            { badge.setMinWidth(22); badge.setAlignment(Pos.CENTER); setAlignment(Pos.CENTER); }
            @Override protected void updateItem(Integer val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null || val <= 0) { setGraphic(null); return; }
                Player p = getTableRow() != null ? (Player) getTableRow().getItem() : null;
                Integer tier = p != null ? tierFn.apply(p) : val;
                if (tier == null) tier = val;
                badge.setText(String.valueOf(val));
                int bucket = ratingBucket(tier);
                if (bucket != lastBucket) { badge.setStyle(BADGE_STYLE[bucket]); lastBucket = bucket; }
                setGraphic(badge);
            }
        });
        col.setPrefWidth(34); col.setMinWidth(24);   // min réduit → toutes les colonnes tiennent et remplissent la largeur
        col.setComparator((a, b) -> {
            if (a == null && b == null) return 0;
            if (a == null) return -1;
            if (b == null) return 1;
            return Integer.compare(a, b);
        });
        return col;
    }

    /** Colonne « Pieds » : badges pied gauche (G) + pied droit (D) selon la note 1-20. */
    private TableColumn<Player, Player> footCol() {
        TableColumn<Player, Player> col = new TableColumn<>("PIEDS");
        col.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue()));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Player p, boolean empty) {
                super.updateItem(p, empty);
                if (empty || p == null) { setGraphic(null); setTooltip(null); return; }
                HBox box = new HBox(2);
                box.setAlignment(Pos.CENTER);
                addFootBadge(box, "G", p.leftFoot);
                addFootBadge(box, "D", p.rightFoot);
                setGraphic(box.getChildren().isEmpty() ? null : box);
                // Les deux pieds = un seul groupe, tooltip combiné sur toute la cellule.
                String tip = footTooltipText(p);
                setTooltip(tip != null ? new javafx.scene.control.Tooltip(tip) : null);
                setAlignment(Pos.CENTER);
            }
        });
        col.setPrefWidth(48); col.setMinWidth(40);
        col.setSortable(false);
        return col;
    }

    private static void addFootBadge(HBox box, String prefix, Integer val) {
        if (val == null || val <= 0) return;
        String file = prefix + "-" + footTier(val) + ".png";
        Image img = BADGE_CACHE.computeIfAbsent(file, f -> {
            var is = PlayerTableView.class.getResourceAsStream("/img/badges/" + f);
            if (is == null) return null;
            try (is) { return new Image(is); } catch (Exception e) { return null; }
        });
        if (img == null) return;
        ImageView iv = new ImageView(img);
        iv.setFitWidth(17); iv.setFitHeight(17);
        iv.setPreserveRatio(true); iv.setSmooth(true);
        box.getChildren().add(iv);
    }

    /** Tooltip combiné des pieds : « &lt;gauche&gt; Gauche  -  Droit &lt;droit&gt; ». */
    private static String footTooltipText(Player p) {
        boolean l = p.leftFoot  != null && p.leftFoot  > 0;
        boolean r = p.rightFoot != null && p.rightFoot > 0;
        if (l && r) return p.leftFoot + " Gauche   -   Droit " + p.rightFoot;
        if (l)      return p.leftFoot + " Gauche";
        if (r)      return "Droit " + p.rightFoot;
        return null;
    }

    /** Palier de note de pied (1-20) → suffixe de fichier badge. */
    private static String footTier(int v) {
        if (v < 5)  return "TresFaible";
        if (v < 10) return "Faible";
        if (v < 14) return "Acceptable";
        if (v < 18) return "AssezFort";
        return "TresFort";
    }

    /** Fichier badge professionnalisme : rouge ≤7 · orange 8-12 · lime 13-14 · vert ≥15. */
    private static String proBadgeFile(int v) {
        if (v < 8)  return "professionel07.png";
        if (v < 13) return "professionnel8-13.png";
        if (v < 15) return "professionnel13-15.png";
        return "professionnel1620.png";
    }

    private static Image proBadge(int v) {
        return BADGE_CACHE.computeIfAbsent(proBadgeFile(v), f -> {
            var is = PlayerTableView.class.getResourceAsStream("/img/badges/" + f);
            if (is == null) return null;
            try (is) { return new Image(is); } catch (Exception e) { return null; }
        });
    }

    /** Drapeau(x) d'une chaîne de nationalité(s) (« France, Maroc ») ; HBox vide si rien. */
    public static HBox flagBox(String nationalities, double w, double h) {
        HBox box = new HBox(3);
        box.setAlignment(Pos.CENTER_LEFT);
        if (nationalities == null || nationalities.isBlank()) return box;
        for (String path : CountryFlags.toImagePaths(nationalities)) {
            Image img = FLAG_CACHE.computeIfAbsent(path, p -> {
                var is = PlayerTableView.class.getResourceAsStream("/img/nations/" + p);
                if (is == null) return null;
                try (is) { return new Image(is); } catch (Exception e) { return null; }
            });
            if (img == null) continue;
            ImageView iv = new ImageView(img);
            iv.setFitWidth(w); iv.setFitHeight(h);
            iv.setPreserveRatio(true); iv.setSmooth(true);
            iv.setPickOnBounds(true);
            box.getChildren().add(iv);
        }
        ClubLogos.installTooltip(box, nationalities);   // tooltip = nationalité(s)
        return box;
    }

    /** Badge professionnalisme (0-20) ; {@code null} si valeur absente ou image manquante. */
    public static ImageView proBadgeView(Double professional, double size) {
        if (professional == null) return null;
        Image img = proBadge((int) Math.round(professional));
        if (img == null) return null;
        ImageView iv = new ImageView(img);
        iv.setFitWidth(size); iv.setFitHeight(size);
        iv.setPreserveRatio(true); iv.setSmooth(true);
        return iv;
    }

    // ─── Fabriques de colonnes ────────────────────────────────────────────────────

    /** Colonne Inf : tags card "Ble" (blessé) et "NxG" (regen). */
    private TableColumn<Player, Player> infCol() {
        TableColumn<Player, Player> col = new TableColumn<>("INF");
        col.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue()));
        col.setCellFactory(c -> new TableCell<>() {
            private final Label bleLbl = new Label("Ble");
            private final Label nxgLbl = new Label("NxG");
            private final HBox  box    = new HBox(2, bleLbl, nxgLbl);
            {
                String compact = "-fx-font-size: 9px; -fx-padding: 1 3 1 3;";
                bleLbl.setStyle(Styles.infTagBleStyle() + compact);
                nxgLbl.setStyle(Styles.infTagNxgStyle() + compact);
                box.setAlignment(Pos.CENTER);
            }
            @Override protected void updateItem(Player p, boolean empty) {
                super.updateItem(p, empty);
                if (empty || p == null) { setGraphic(null); return; }
                boolean inj = Boolean.TRUE.equals(p.injured);
                boolean reg = Boolean.TRUE.equals(p.regen);
                if (!inj && !reg) { setGraphic(null); return; }
                bleLbl.setVisible(inj); bleLbl.setManaged(inj);
                nxgLbl.setVisible(reg); nxgLbl.setManaged(reg);
                setGraphic(box);
                setAlignment(Pos.CENTER);
            }
        });
        col.setPrefWidth(58); col.setMinWidth(44); col.setSortable(false);
        return col;
    }

    /** Colonne Club : logo (depuis le dossier importé), repli sur l'id en texte. */
    private TableColumn<Player, Player> clubLogoCol() {
        TableColumn<Player, Player> col = new TableColumn<>("CLUB");
        col.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue()));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Player p, boolean empty) {
                super.updateItem(p, empty);
                if (empty || p == null) { setGraphic(null); setText(null); setTooltip(null); return; }
                setText(null);
                setGraphic(ClubLogos.cellNode(p.clubId, p.club, 32));
                // Tooltip sur toute la cellule (survol fiable, pas seulement sur l'image).
                setTooltip(p.club != null && !p.club.isBlank()
                        ? new javafx.scene.control.Tooltip(p.club) : null);
                setAlignment(Pos.CENTER);
            }
        });
        col.setPrefWidth(60); col.setMinWidth(44);
        return col;
    }

    /** Colonne Nom : clic copie dans le presse-papier. */
    private TableColumn<Player, String> nameCol(int width, TabContext ctx) {
        TableColumn<Player, String> col = new TableColumn<>("NOM");
        col.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().name != null ? cell.getValue().name : ""));
        col.setCellFactory(c -> new TableCell<>() {
            private final Label nameLbl = new Label();
            private String restStyle = "-fx-text-fill: " + Theme.TEXT_PRIMARY + "; -fx-cursor: hand;"; // style au repos (selon le rôle)
            {
                setAlignment(Pos.CENTER_LEFT);
                setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                setStyle("-fx-cursor: hand;");
                nameLbl.setStyle(restStyle);
                // Survol/clic sur TOUTE la cellule (pas seulement le texte) : sur les lignes
                // hautes (Scouting, fixedCellSize 40) le label ne couvre qu'une fine bande, donc
                // le clic doit être porté par la cellule entière pour copier le nom de façon fiable.
                setOnMouseEntered(e -> nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_WHITE + "; -fx-font-weight: bold; -fx-cursor: hand;"));
                setOnMouseExited(e  -> nameLbl.setStyle(restStyle));
                setOnMouseClicked(e -> {
                    String raw = getItem();
                    if (raw != null && !raw.isEmpty()) {
                        ClipboardContent cc = new ClipboardContent();
                        cc.putString(raw);
                        Clipboard.getSystemClipboard().setContent(cc);
                    }
                });
            }
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                if (empty || item == null) { setGraphic(null); setStyle(""); return; }
                int idx = getIndex();
                Player p = (idx >= 0 && getTableView() != null && idx < getTableView().getItems().size())
                        ? getTableView().getItems().get(idx) : null;
                String role  = p != null ? ctx.profiles.get(p) : null;
                String rcol  = role != null ? Styles.roleColor(role) : null;
                restStyle    = rcol != null
                        ? "-fx-text-fill: " + rcol + "; -fx-font-weight: bold; -fx-cursor: hand;"
                        : "-fx-text-fill: " + Theme.TEXT_PRIMARY + "; -fx-cursor: hand;";
                nameLbl.setText(p != null ? (ctx.compactNames ? p.compactName() : p.displayName()) : item);
                nameLbl.setStyle(restStyle);
                setGraphic(nameLbl);
            }
        });
        col.setPrefWidth(width); col.setMinWidth(60);
        return col;
    }

    /** Mois restants au contrat (premier entier de la chaîne), ou {@code null} si illisible. */
    public static Integer contractMonths(String raw) {
        if (raw == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("-?\\d+").matcher(raw);
        return m.find() ? Integer.valueOf(m.group()) : null;
    }

    /** Colonne Contrat : mois restants, en rouge gras si ≤ 6. */
    private TableColumn<Player, String> contractCol() {
        TableColumn<Player, String> col = new TableColumn<>("CONTRAT");
        col.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().expireDate != null ? cell.getValue().expireDate : ""));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.isBlank()) { setText(null); setStyle(""); return; }
                Integer mo = contractMonths(item);
                boolean over = mo != null && mo < 0;   // contrat terminé
                boolean low  = mo != null && mo <= 6;
                setText(over ? "FIN" : (mo != null ? mo + " mois" : item));
                setStyle("-fx-alignment:center;-fx-text-fill:" + (low ? Theme.RED : Theme.TEXT_PRIMARY) + ";"
                        + (low ? "-fx-font-weight:bold;" : ""));
            }
        });
        col.setPrefWidth(80); col.setMinWidth(60);
        return col;
    }

    private TableColumn<Player, String> strCol(String header, int width, Function<Player, Object> getter) {
        TableColumn<Player, String> col = new TableColumn<>(header);
        col.setCellValueFactory(cell -> {
            Object val = getter.apply(cell.getValue());
            return new SimpleStringProperty(val != null ? val.toString() : "");
        });
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); return; }
                setText(item); setAlignment(Pos.CENTER);
            }
        });
        col.setPrefWidth(width); col.setMinWidth(40);
        return col;
    }

    /** Colonne Temps de jeu avec badge coloré selon la valeur traduite. */
    private static TableColumn<Player, String> playingTimeCol(int width) {
        TableColumn<Player, String> col = new TableColumn<>("TEMPS DE JEU");
        col.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().agreedPlayingTime != null ? cell.getValue().agreedPlayingTime : ""));
        col.setCellFactory(c -> new TableCell<>() {
            private final Label badge = new Label();
            { badge.setAlignment(Pos.CENTER); badge.setMinWidth(90); }
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                if (empty || item == null || item.isBlank()) { setGraphic(null); return; }
                badge.setText(item);
                badge.setStyle(Styles.playingTimeBadgeStyle(item));
                setGraphic(badge);
                setAlignment(Pos.CENTER);
            }
        });
        col.setPrefWidth(width); col.setMinWidth(58);
        return col;
    }

    /** Colonne entière avec tri numérique. Affiche "–" si null. */
    private TableColumn<Player, String> intCol(String header, int width, Function<Player, Integer> getter) {
        TableColumn<Player, String> col = new TableColumn<>(header);
        col.setCellValueFactory(cell -> {
            Integer v = getter.apply(cell.getValue());
            return new SimpleStringProperty(v != null ? String.valueOf(v) : "-");
        });
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); return; }
                setText(item); setAlignment(Pos.CENTER);
            }
        });
        col.setComparator((a, b) -> {
            if ("-".equals(a) && "-".equals(b)) return 0;
            if ("-".equals(a)) return -1;
            if ("-".equals(b)) return  1;
            try { return Integer.compare(Integer.parseInt(a), Integer.parseInt(b)); }
            catch (NumberFormatException e) { return a.compareTo(b); }
        });
        col.setPrefWidth(width); col.setMinWidth(40);
        return col;
    }

    /** Colonne nationalité : drapeaux PNG depuis les ressources locales, fallback texte. */
    private static TableColumn<Player, String> flagsCol(int width, Function<Player, Object> getter) {
        TableColumn<Player, String> col = new TableColumn<>("NAT");
        col.setCellValueFactory(cell -> {
            Object val = getter.apply(cell.getValue());
            return new SimpleStringProperty(val != null ? val.toString() : "");
        });
        col.setCellFactory(c -> new TableCell<>() {
            private final HBox box = new HBox(3);
            { box.setAlignment(Pos.CENTER); }
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(null);
                if (empty || item == null || item.isBlank()) { setGraphic(null); return; }
                box.getChildren().clear();
                var paths = CountryFlags.toImagePaths(item);
                if (paths.isEmpty()) { setText(item); setGraphic(null); return; }
                for (String path : paths) {
                    Image img = FLAG_CACHE.computeIfAbsent(path, p -> {
                        var is = PlayerTableView.class.getResourceAsStream("/img/nations/" + p);
                        if (is == null) return null;
                        try (is) { return new Image(is); } catch (Exception e) { return null; }
                    });
                    if (img == null) continue;
                    ImageView iv = new ImageView(img);
                    iv.setFitWidth(18); iv.setFitHeight(14);
                    iv.setPreserveRatio(true); iv.setSmooth(true);
                    iv.setPickOnBounds(true);
                    box.getChildren().add(iv);
                }
                if (box.getChildren().isEmpty()) { setGraphic(null); return; }
                ClubLogos.installTooltip(box, item);   // tooltip = nationalité(s)
                setGraphic(box);
            }
        });
        col.setPrefWidth(width); col.setMinWidth(40);
        return col;
    }

    /** Colonne Obs : badges régularité, gros matchs, adaptabilité, blessures, méchanceté. */
    private TableColumn<Player, Player> obsCol() {
        TableColumn<Player, Player> col = new TableColumn<>("OBS");
        col.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue()));
        col.setCellFactory(c -> new TableCell<>() {
            private final HBox box = new HBox(2);
            { box.setAlignment(Pos.CENTER); }
            @Override protected void updateItem(Player p, boolean empty) {
                super.updateItem(p, empty);
                setText(null);
                box.getChildren().clear();
                if (empty || p == null) { setGraphic(null); return; }
                HBox badges = obsBadges(p);
                setGraphic(badges.getChildren().isEmpty() ? null : badges);
                setAlignment(Pos.CENTER);
            }
        });
        col.setPrefWidth(150); col.setMinWidth(96); col.setSortable(false);
        return col;
    }

    /** Taille (px) des badges Obs (professionnalisme, régularité, gros matchs, blessures, violence). */
    private static final double OBS_BADGE = 22;

    /** Construit la rangée de badges Obs (professionnalisme, régularité, gros matchs, blessures, méchanceté). */
    public static HBox obsBadges(Player p) {
        HBox box = new HBox(3);
        box.setAlignment(Pos.CENTER);
        if (p == null) return box;
        if (p.professionalism != null && p.professionalism > 0) {
            Image img = proBadge(p.professionalism);
            if (img != null) {
                ImageView iv = new ImageView(img);
                iv.setFitWidth(OBS_BADGE); iv.setFitHeight(OBS_BADGE);
                iv.setPreserveRatio(true); iv.setSmooth(true);
                installRangeTooltip(iv, "Professionnalisme", proRange(p.professionalism), proColor(p.professionalism));
                box.getChildren().add(iv);
            }
        }
        addBadge(box, "regu",      "Régularité",  p.consistency,      false);
        addBadge(box, "Grosmatch", "Matchs importants", p.importantMatches, false);
        addBadge(box, "bless",     "Blessures",   p.injuryProneness,  true);
        addBadge(box, "violence",  "Violence",  p.dirtiness,        true,
                p.aggression != null ? "Agressivité : " + p.aggression : null);
        return box;
    }

    /** Plage de note d'un palier de badge (1/4/7/12/15/18). */
    private static String tierRange(int tier) {
        return switch (tier) {
            case 1  -> "1-3";   case 4  -> "4-6";   case 7  -> "7-11";
            case 12 -> "12-14"; case 15 -> "15-17"; case 18 -> "18-20";
            default -> String.valueOf(tier);
        };
    }

    private static String proRange(int v) {
        if (v < 8)  return "0-7";
        if (v < 13) return "8-12";
        if (v < 15) return "13-14";
        return "15-20";
    }

    private static String proColor(int v) {
        if (v < 8)  return Theme.RATING_MAUVAIS_BORDER;
        if (v < 13) return Theme.RATING_PASSABLE_BORDER;
        if (v < 15) return Theme.RATING_BON_BORDER;
        return Theme.RATING_EXCELLENT_BORDER;
    }

    // Une seule info-bulle réutilisée pour tous les badges : évite le coût de
    // Tooltip.install (enregistrement global) à chaque rafraîchissement de cellule,
    // qui rendait le scroll très lent en plein écran.
    private static final Tooltip SHARED_BADGE_TT = new Tooltip();
    static { SHARED_BADGE_TT.setStyle("-fx-background-color: " + Theme.BG_POPUP + ";"); }

    private static void installRangeTooltip(ImageView iv, String name, String range, String color) {
        installRangeTooltip(iv, name, range, color, null);
    }

    /**
     * Mini info-bulle au survol d'un badge : nom + plage de note, colorée (légère).
     * {@code extra} : ligne d'information supplémentaire (ex. agressivité du badge violence).
     */
    private static void installRangeTooltip(ImageView iv, String name, String range, String color, String extra) {
        iv.setOnMouseEntered(e -> {
            Label nameLbl = new Label(name);
            nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 10px;");
            Label rangeLbl = new Label(range);
            rangeLbl.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 10px; -fx-font-weight: bold;");
            HBox top = new HBox(4, nameLbl, rangeLbl);
            top.setAlignment(Pos.CENTER_LEFT);
            if (extra != null) {
                Label extraLbl = new Label(extra);
                extraLbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 10px;");
                SHARED_BADGE_TT.setGraphic(new javafx.scene.layout.VBox(2, top, extraLbl));
            } else {
                SHARED_BADGE_TT.setGraphic(top);
            }
            javafx.geometry.Bounds b = iv.localToScreen(iv.getBoundsInLocal());
            if (b != null) SHARED_BADGE_TT.show(iv, b.getMinX(), b.getMaxY() + 2);
        });
        iv.setOnMouseExited(e -> SHARED_BADGE_TT.hide());
    }

    /**
     * Charge et ajoute un badge PNG dans la HBox.
     * @param invertedThreshold si true (bless), n'affiche qu'à partir de 12
     */
    private static void addBadge(HBox box, String prefix, String name, Integer val, boolean invertedThreshold) {
        addBadge(box, prefix, name, val, invertedThreshold, null);
    }

    private static void addBadge(HBox box, String prefix, String name, Integer val,
                                 boolean invertedThreshold, String extra) {
        if (val == null) return;
        int tier;
        if (invertedThreshold) {
            if (val < 12) return;
            tier = val >= 18 ? 18 : val >= 15 ? 15 : 12;
        } else {
            tier = val >= 18 ? 18 : val >= 15 ? 15 : val >= 12 ? 12 : val >= 7 ? 7 : val >= 4 ? 4 : 1;
        }
        Image img = BADGE_CACHE.computeIfAbsent(prefix + tier + ".png", f -> {
            var is = PlayerTableView.class.getResourceAsStream("/img/badges/" + f);
            if (is == null) return null;
            try (is) { return new Image(is); } catch (Exception e) { return null; }
        });
        if (img == null) return;
        ImageView iv = new ImageView(img);
        iv.setFitWidth(OBS_BADGE); iv.setFitHeight(OBS_BADGE);
        iv.setPreserveRatio(true); iv.setSmooth(true);
        installRangeTooltip(iv, name, tierRange(tier),
                Styles.ratingBorderColor(invertedThreshold ? 21 - tier : tier), extra);
        box.getChildren().add(iv);
    }

    /** Colonne Postes : cases des postes naturels (note = 20) uniquement. */
    private TableColumn<Player, Player> posBarCol() {
        TableColumn<Player, Player> col = new TableColumn<>("POSTES");
        col.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue()));
        col.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(Player p, boolean empty) {
                super.updateItem(p, empty);
                if (empty || p == null) { setGraphic(null); setPadding(Insets.EMPTY); return; }
                setGraphic(buildPosBar(p));
                setPadding(Insets.EMPTY);
                setAlignment(Pos.CENTER);
            }
        });
        col.setMinWidth(40);
        col.setSortable(false);
        return col;
    }

    private HBox buildPosBar(Player p) {
        // Les postes « utiles » de la composition active sont prioritaires et colorés ;
        // les postes marginaux ne s'affichent (en orange) que faute de poste utile à 20.
        String[]  abbr = {"GB", "DG", "DC", "DD", "MDC", "AG", "AD", "BU",
                          "DLG", "DLD", "MG", "MC", "MD", "MOC"};
        Integer[] vals = {
            p.goalKeeper, p.defenderLeft, p.defenderCenter, p.defenderRight,
            p.defensiveMidfielder, p.attackingMidLeft, p.attackingMidRight, p.striker,
            p.wingbackLeft, p.wingbackRight, p.midfielderLeft, p.midfielderCenter,
            p.midfielderRight, p.attackingMidCenter
        };
        HBox hbox = new HBox(3);
        hbox.setAlignment(Pos.CENTER);
        hbox.setPadding(new Insets(2, 3, 2, 3));

        boolean anyMain20 = false;
        for (int i = 0; i < abbr.length; i++) {
            if (vals[i] != null && vals[i] == 20 && lineups.isMainPos(abbr[i])) {
                anyMain20 = true;
                Label badge = new Label(abbr[i]);
                badge.setStyle(Styles.posBadgeStyle(abbr[i]));
                PosTooltip.attach(badge, p, lineups);
                hbox.getChildren().add(badge);
            }
        }
        if (!anyMain20) {
            for (int i = 0; i < abbr.length; i++) {
                if (vals[i] != null && vals[i] == 20 && !lineups.isMainPos(abbr[i])) {
                    Label badge = new Label(abbr[i]);
                    badge.setStyle(Styles.posBadgeStyleColor(Theme.ORANGE));
                    PosTooltip.attach(badge, p, lineups);
                    hbox.getChildren().add(badge);
                }
            }
        }
        return hbox;
    }

    /** Ajoute clic-droit "Copier le nom" + Ctrl+C sur la ligne sélectionnée. */
    private static <T> void addCopySupport(TableView<T> tv,
                                           java.util.function.Function<T, String> nameGetter) {
        MenuItem copyItem = new MenuItem("Copier le nom");
        copyItem.setOnAction(e -> copyName(tv.getSelectionModel().getSelectedItem(), nameGetter));
        ContextMenu cm = new ContextMenu(copyItem);
        tv.setContextMenu(cm);

        tv.setOnKeyPressed(e -> {
            if (new KeyCodeCombination(KeyCode.C, KeyCombination.SHORTCUT_DOWN).match(e)) {
                copyName(tv.getSelectionModel().getSelectedItem(), nameGetter);
                e.consume();
            }
        });
    }

    private static <T> void copyName(T item, java.util.function.Function<T, String> nameGetter) {
        if (item == null) return;
        String name = nameGetter.apply(item);
        if (name != null && !name.isBlank()) {
            ClipboardContent cc = new ClipboardContent();
            cc.putString(name);
            Clipboard.getSystemClipboard().setContent(cc);
        }
    }

}

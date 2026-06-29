package com.fm.assman.view;

import com.fm.assman.entities.Player;
import com.fm.assman.services.CacheService;
import com.fm.assman.ui.Theme;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.ListChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Gère les colonnes d'un {@link TableView} de joueurs : visibilité, ordre et
 * persistance des préférences dans le cache disque.
 *
 * <h3>Groupes de colonnes</h3>
 * <ul>
 *   <li>{@link Group#STANDARD} — toujours affichables (nom, âge, score…)</li>
 *   <li>{@link Group#ATTR} — attributs, visibilité conditionnée par le filtre type
 *       (champ / gardien)</li>
 *   <li>{@link Group#HIDDEN} — attributs cachés (Professionnalisme, Pression, Ambition),
 *       pilotés en groupe par le sélecteur 1-0</li>
 * </ul>
 *
 * <p>La visibilité effective d'une colonne = préférence utilisateur ET pertinence
 * vis-à-vis du filtre type (pour le groupe {@link Group#ATTR}). En mode compact
 * (tuile Dashboard repliée), seul un sous-ensemble fixe est affiché.</p>
 */
public final class ColumnManager {

    public enum Group { STANDARD, ATTR, HIDDEN }

    /** Métadonnées d'une colonne gérée. */
    public record ColEntry(String key, String label, TableColumn<Player, ?> col,
                           Group group, boolean outfield, boolean gk, boolean defaultVisible) {}

    /** Clés du sous-ensemble compact (tuile Joueurs repliée du dashboard club). */
    private static final Set<String> COMPACT_KEYS = Set.of(
            "RATING", "NOM", "TAILLE", "ÂGE", "NAT", "INF",
            "POSTES", "TEMPS DE JEU", "SALAIRE /AN", "PRIX DEMANDÉ", "CONTRAT");

    /** Clés du groupe caché piloté par le sélecteur 1-0. */
    private static final List<String> HIDDEN_KEYS = List.of("PRO", "PRE", "AMB");

    private final TableView<Player>          tv;
    private final List<ColEntry>             entries;
    private final Map<String, ColEntry>      byKey      = new LinkedHashMap<>();
    private final Map<TableColumn<?, ?>, String> keyByCol = new java.util.IdentityHashMap<>();
    private final Map<String, Boolean>       enabled    = new LinkedHashMap<>();
    private final SimpleStringProperty       typeFilter;

    private final List<String> defaultOrder;

    private boolean compact = false;
    private boolean loading = false;   // supprime la sauvegarde pendant un réordonnancement programmé
    private boolean syncing = false;   // évite les boucles de listeners (switch maître)

    private CacheService cache;
    private String       settingsKey;

    private VBox rowsBox; // conteneur des lignes du panneau (re-peuplé au réordonnancement)

    public ColumnManager(TableView<Player> tv, List<ColEntry> entries,
                         SimpleStringProperty typeFilter, List<String> defaultOrder) {
        this.tv           = tv;
        this.entries      = entries;
        this.typeFilter   = typeFilter;
        this.defaultOrder = defaultOrder;
        for (ColEntry e : entries) {
            byKey.put(e.key(), e);
            keyByCol.put(e.col(), e.key());
            enabled.put(e.key(), e.defaultVisible()); // visibilité par défaut par colonne
        }
        typeFilter.addListener((o, ov, nv) -> { if (!compact) applyVisibility(); });
        applyOrder(defaultOrder);
        applyVisibility();
    }

    // ─── Visibilité ────────────────────────────────────────────────────────────────

    private boolean relevant(ColEntry e) {
        if (e.group() != Group.ATTR) return true;
        return "GB".equals(typeFilter.get()) ? e.gk() : e.outfield();
    }

    private boolean effectiveVisible(ColEntry e) {
        return Boolean.TRUE.equals(enabled.get(e.key())) && relevant(e);
    }

    private void applyVisibility() {
        for (ColEntry e : entries) {
            boolean vis = compact ? COMPACT_KEYS.contains(e.key()) : effectiveVisible(e);
            e.col().setVisible(vis);
        }
    }

    /** Affiche uniquement le sous-ensemble compact (tuile Joueurs repliée). */
    public void compact() { compact = true;  applyVisibility(); }

    /** Restaure la visibilité selon les préférences utilisateur + filtre type. */
    public void restore() { compact = false; applyVisibility(); }

    // ─── Préférences ───────────────────────────────────────────────────────────────

    private void setEnabled(String key, boolean on) {
        enabled.put(key, on);
        applyVisibility();
        save();
    }

    private void setHiddenGroup(boolean on) {
        for (String k : HIDDEN_KEYS) if (byKey.containsKey(k)) enabled.put(k, on);
        applyVisibility();
        save();
    }

    private boolean hiddenGroupAllOn() {
        return HIDDEN_KEYS.stream().filter(byKey::containsKey)
                .allMatch(k -> Boolean.TRUE.equals(enabled.get(k)));
    }

    // ─── Réordonnancement ──────────────────────────────────────────────────────────

    private void move(TableColumn<Player, ?> col, int dir) {
        List<TableColumn<Player, ?>> cols = tv.getColumns();
        int i = cols.indexOf(col);
        int j = i + dir;
        if (i < 0 || j < 0 || j >= cols.size()) return;
        cols.remove(i);
        cols.add(j, col);          // déclenche le listener de permutation → save()
        if (rowsBox != null) populateRows();
    }

    // ─── Persistance ───────────────────────────────────────────────────────────────

    /**
     * Charge les préférences depuis le cache et installe la sauvegarde automatique.
     *
     * @param cache    service de cache
     * @param cacheKey clé de l'onglet (ex. {@code "club"}, {@code "scouting"})
     */
    public void bindPersistence(CacheService cache, String cacheKey) {
        this.cache       = cache;
        this.settingsKey = cacheKey + "-columns";

        Map<String, String> s = cache.loadSettings(settingsKey);
        String visible = s.get("visible");
        // Préférences présentes (nouveau format) : on les applique ; sinon on garde
        // l'ordre + la visibilité par défaut déjà posés au constructeur.
        if (visible != null && !visible.isBlank()) {
            Set<String> vis = new java.util.HashSet<>(Arrays.asList(visible.split(",")));
            String order = s.get("order");
            // « Univers connu » à la sauvegarde = colonnes listées dans l'ordre (toutes les
            // colonnes existantes y figurent). Les colonnes absentes sont NOUVELLES (ajoutées
            // depuis) → on conserve leur visibilité par défaut au lieu de les masquer.
            Set<String> known = (order != null && !order.isBlank())
                    ? new java.util.HashSet<>(Arrays.asList(order.split(",")))
                    : vis;
            for (ColEntry e : entries)
                if (known.contains(e.key())) enabled.put(e.key(), vis.contains(e.key()));
            if (order != null && !order.isBlank())
                applyOrder(Arrays.asList(order.split(",")));
            applyVisibility();
        }

        tv.getColumns().addListener((ListChangeListener<TableColumn<Player, ?>>) c -> {
            if (!loading) save();
        });
    }

    private void applyOrder(List<String> order) {
        loading = true;
        javafx.collections.ObservableList<TableColumn<Player, ?>> cols = tv.getColumns();
        List<TableColumn<Player, ?>> desired = new ArrayList<>();
        for (String k : order) {
            ColEntry e = byKey.get(k);
            if (e != null && cols.contains(e.col())) desired.add(e.col());
        }
        for (TableColumn<Player, ?> c : cols)
            if (!desired.contains(c)) desired.add(c);
        cols.setAll(desired);
        loading = false;
    }

    private void save() {
        if (cache == null || settingsKey == null) return;
        String visible = enabled.entrySet().stream()
                .filter(e -> Boolean.TRUE.equals(e.getValue()))
                .map(Map.Entry::getKey)
                .collect(Collectors.joining(","));
        String order = tv.getColumns().stream()
                .map(keyByCol::get)
                .filter(Objects::nonNull)
                .collect(Collectors.joining(","));
        Map<String, String> m = new LinkedHashMap<>();
        m.put("visible", visible);
        m.put("order", order);
        cache.saveSettings(settingsKey, m);
    }

    // ─── Panneau de gestion ─────────────────────────────────────────────────────────

    /** Construit le panneau (mini-écran) de gestion des colonnes. */
    public Node buildManagerPanel() {
        Label title = new Label("Colonnes");
        title.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:13px;-fx-font-weight:bold;");
        Label hint = new Label("Cocher pour afficher · ▲▼ pour réordonner");
        hint.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;");
        VBox header = new VBox(2, title, hint);
        header.setPadding(new Insets(12, 14, 10, 14));

        // ── Sélecteur 1-0 : groupe attributs cachés ──
        Label hidLbl = new Label("Attributs cachés (PRO · PRE · AMB)");
        hidLbl.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;");
        HBox.setHgrow(hidLbl, Priority.ALWAYS);
        hidLbl.setMaxWidth(Double.MAX_VALUE);

        ToggleButton hidSwitch = new ToggleButton();
        hidSwitch.setSelected(hiddenGroupAllOn());
        styleSwitch(hidSwitch);
        hidSwitch.selectedProperty().addListener((o, ov, nv) -> {
            styleSwitch(hidSwitch);
            if (syncing) return;
            setHiddenGroup(nv);
            populateRows();
        });

        HBox hidRow = new HBox(8, hidLbl, hidSwitch);
        hidRow.setAlignment(Pos.CENTER_LEFT);
        hidRow.setPadding(new Insets(8, 14, 8, 14));
        hidRow.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-width:1 0 1 0;");

        // ── Liste des colonnes ──
        rowsBox = new VBox(0);
        populateRows();
        ScrollPane scroll = new ScrollPane(rowsBox);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(320);
        scroll.setStyle("-fx-background:" + Theme.BG_ELEVATED + ";-fx-background-color:" + Theme.BG_ELEVATED + ";");

        VBox panel = new VBox(0, header, hidRow, scroll);
        panel.setPrefWidth(310);
        panel.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";"
                + "-fx-background-radius:8;-fx-border-color:" + Theme.BORDER + ";"
                + "-fx-border-radius:8;-fx-border-width:1;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.6),18,0,0,6);");

        // garde la référence du switch pour le resynchroniser
        this.hiddenSwitch = hidSwitch;
        return panel;
    }

    private ToggleButton hiddenSwitch;

    private void populateRows() {
        if (rowsBox == null) return;
        rowsBox.getChildren().clear();
        List<TableColumn<Player, ?>> cols = tv.getColumns();
        for (int i = 0; i < cols.size(); i++) {
            TableColumn<Player, ?> col = cols.get(i);
            String key = keyByCol.get(col);
            if (key == null) continue;
            ColEntry e = byKey.get(key);

            CheckBox cb = new CheckBox(e.label());
            cb.setSelected(Boolean.TRUE.equals(enabled.get(key)));
            cb.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;");
            cb.selectedProperty().addListener((o, ov, nv) -> {
                setEnabled(key, nv);
                refreshHiddenSwitch();
            });

            Button up   = miniBtn("▲");
            Button down = miniBtn("▼");
            up.setDisable(i == 0);
            down.setDisable(i == cols.size() - 1);
            up.setOnAction(a   -> move(col, -1));
            down.setOnAction(a -> move(col, +1));

            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            HBox row = new HBox(4, cb, sp, up, down);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(3, 12, 3, 14));
            if (i % 2 == 1) row.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");
            rowsBox.getChildren().add(row);
        }
    }

    private void refreshHiddenSwitch() {
        if (hiddenSwitch == null) return;
        syncing = true;
        hiddenSwitch.setSelected(hiddenGroupAllOn());
        styleSwitch(hiddenSwitch);
        syncing = false;
    }

    private static void styleSwitch(ToggleButton t) {
        boolean on = t.isSelected();
        t.setText(on ? "1" : "0");
        t.setStyle("-fx-background-color:" + (on ? Theme.ACCENT : Theme.BG_WINDOW) + ";"
                + "-fx-text-fill:" + (on ? "white" : Theme.TEXT_SECONDARY) + ";"
                + "-fx-font-weight:bold;-fx-font-size:11px;-fx-min-width:34;"
                + "-fx-padding:2 10 2 10;-fx-cursor:hand;-fx-background-radius:20;"
                + "-fx-border-color:transparent;");
    }

    private static Button miniBtn(String txt) {
        Button b = new Button(txt);
        b.setStyle("-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY + ";"
                + "-fx-font-size:9px;-fx-padding:0 5 0 5;-fx-cursor:hand;-fx-background-radius:3;");
        b.setMinWidth(20);
        return b;
    }
}

package com.fm.assman.view;

import com.fm.assman.controller.TabContext;
import com.fm.assman.entities.Player;
import com.fm.assman.services.PlayerScorer;
import com.fm.assman.ui.Theme;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableSet;
import javafx.collections.SetChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.stage.Popup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Barre de filtres en deux niveaux.
 *
 * <p><b>Niveau principal</b> (toujours visible) — badges/pilules cliquables :
 * Type de joueur · Poste · Équipe (club) · Âge (scouting)</p>
 *
 * <p><b>Niveau avancé</b> (toggle) — Nationalité · Attributs (steppers ≥ seuil) ·
 * Temps de jeu (club) · Score / Salaire / Prix / Taille (scouting) · pilules d'état</p>
 */
public class FilterBarView {

    private final PlayerScorer scorer;
    private final SimpleStringProperty searchText = new SimpleStringProperty("");

    public FilterBarView(PlayerScorer scorer) {
        this.scorer = scorer;
    }

    /** Propriété texte de recherche, liée au champ de la {@link NavSearchBar}. */
    public SimpleStringProperty searchTextProperty() {
        return searchText;
    }

    // ─── Définition des attributs filtrables ───────────────────────────────────────

    private record AttrDef(String label, String name, Function<Player, Integer> getter) {}
    private record AttrGroup(String title, List<AttrDef> attrs) {}

    private static List<AttrGroup> attributeGroups() {
        return List.of(
            new AttrGroup("Physique", List.of(
                new AttrDef("VIT", "Vitesse",        p -> p.pace),
                new AttrDef("ACC", "Accélération",   p -> p.acceleration),
                new AttrDef("END", "Endurance",      p -> p.stamina),
                new AttrDef("SAU", "Détente",        p -> p.jumping),
                new AttrDef("EQU", "Équilibre",      p -> p.balance),
                new AttrDef("FOR", "Force",          p -> p.strength),
                new AttrDef("AGI", "Agilité",        p -> p.agility),
                new AttrDef("CDT", "Condition phys.", p -> p.naturalFitness))),
            new AttrGroup("Mental", List.of(
                new AttrDef("ANT", "Anticipation",   p -> p.anticipation),
                new AttrDef("ACT", "Activité",       p -> p.workrate),
                new AttrDef("CON", "Concentration",  p -> p.concentration),
                new AttrDef("DET", "Détermination",  p -> p.determination),
                new AttrDef("DEC", "Décisions",      p -> p.decisions),
                new AttrDef("SFR", "Sang-froid",     p -> p.composure),
                new AttrDef("REG", "Régularité",     p -> p.consistency))),
            new AttrGroup("Technique", List.of(
                new AttrDef("DRI", "Dribble",        p -> p.dribbling),
                new AttrDef("FIN", "Finition",       p -> p.finishing),
                new AttrDef("TIR", "Tirs lointains", p -> p.longshots),
                new AttrDef("TET", "Jeu de tête",    p -> p.heading),
                new AttrDef("CEN", "Centres",        p -> p.crossing),
                new AttrDef("CTR", "Contrôle",       p -> p.firstTouch),
                new AttrDef("PAS", "Passes",         p -> p.passing),
                new AttrDef("TEC", "Technique",      p -> p.technique),
                new AttrDef("TAC", "Tacles",         p -> p.tackling),
                new AttrDef("COR", "Corners",        p -> p.corners),
                new AttrDef("CF",  "Coups francs",   p -> p.freekicks))),
            new AttrGroup("Gardien", List.of(
                new AttrDef("REF", "Réflexes",       p -> p.reflexes),
                new AttrDef("1c1", "Un-contre-un",   p -> p.oneOnOnes),
                new AttrDef("AER", "Jeu aérien",     p -> p.aerialAbility),
                new AttrDef("SUR", "Sortie surface", p -> p.commandOfArea),
                new AttrDef("COM", "Communication",  p -> p.communication),
                new AttrDef("MAN", "Maniement",      p -> p.handling)))
        );
    }

    // ─── Filtre « Badges » (traits Obs, choix visuel · est / n'est pas) ────────────

    private enum BadgeState { OFF, IS, NOT }

    /** Un « cran » d'un badge : seuil minimal + icône correspondante. */
    private record BadgeStep(int threshold, String iconFile) {}
    private record BadgeDef(String key, String label, Function<Player, Integer> getter, List<BadgeStep> steps) {}

    private static List<BadgeDef> badgeDefs() {
        return List.of(
            new BadgeDef("PRO", "Professionnalisme", p -> p.professionalism, List.of(
                new BadgeStep(8,  "professionnel8-13.png"),
                new BadgeStep(13, "professionnel13-15.png"),
                new BadgeStep(16, "professionnel1620.png"))),
            new BadgeDef("REG", "Régularité", p -> p.consistency, List.of(
                new BadgeStep(7,  "regu7.png"),  new BadgeStep(12, "regu12.png"),
                new BadgeStep(15, "regu15.png"), new BadgeStep(18, "regu18.png"))),
            new BadgeDef("MATCH", "Gros matchs", p -> p.importantMatches, List.of(
                new BadgeStep(7,  "Grosmatch7.png"),  new BadgeStep(12, "Grosmatch12.png"),
                new BadgeStep(15, "Grosmatch15.png"), new BadgeStep(18, "Grosmatch18.png"))),
            new BadgeDef("ADAPT", "Adaptation", p -> p.adaptability, List.of(
                new BadgeStep(7,  "adapt7.png"),  new BadgeStep(12, "adapt12.png"),
                new BadgeStep(15, "adapt15.png"), new BadgeStep(18, "adapt18.png"))),
            new BadgeDef("BLESS", "Sujet aux blessures", p -> p.injuryProneness, List.of(
                new BadgeStep(12, "bless12.png"), new BadgeStep(15, "bless15.png"), new BadgeStep(18, "bless18.png"))),
            new BadgeDef("VIO", "Violence", p -> p.dirtiness, List.of(
                new BadgeStep(12, "violence12.png"), new BadgeStep(15, "violence15.png"), new BadgeStep(18, "violence18.png")))
        );
    }

    private static final Map<String, Image> BADGE_ICON_CACHE = new java.util.HashMap<>();

    private static ImageView badgeIcon(String file, double size) {
        Image img = BADGE_ICON_CACHE.computeIfAbsent(file, f -> {
            var is = FilterBarView.class.getResourceAsStream("/img/badges/" + f);
            if (is == null) return null;
            try (is) { return new Image(is); } catch (Exception e) { return null; }
        });
        ImageView iv = new ImageView(img);
        iv.setFitWidth(size); iv.setFitHeight(size);
        iv.setPreserveRatio(true); iv.setSmooth(true);
        return iv;
    }

    public VBox build(TabContext ctx, Runnable refreshStatus) {

        // ── Valeurs de sélection ──────────────────────────────────────────────────
        SimpleStringProperty teamProp = new SimpleStringProperty("Toutes les équipes");
        SimpleStringProperty ptProp   = new SimpleStringProperty("Tous TJC");
        ObservableSet<String> selectedPos = FXCollections.observableSet(new java.util.LinkedHashSet<>());

        // ── Filtres principaux — badges ───────────────────────────────────────────
        HBox typeBadges = badgeGroup(
                new String[]{"Tous", "Champ", "GB"},
                new String[]{"Tous", "Champ", "GB"},
                0, ctx.typeFilter);

        HBox teamBadges = teamBadgeGroup(
                new String[]{"Toutes", "Seniors", "U21", "U19", "Centre"},
                new String[]{"Toutes les équipes", "Seniors", "U21", "U19", "Centre de Formation"},
                0, teamProp);
        teamBadges.setVisible(ctx.isClub);
        teamBadges.setManaged(ctx.isClub);

        IntegerProperty ageMinP = new SimpleIntegerProperty(14);
        IntegerProperty ageMaxP = new SimpleIntegerProperty(42);
        HBox ageGroup = labeledRange("Âge",
                stepper(ageMinP, 14, 45, null), "–", stepper(ageMaxP, 14, 45, null));
        ageGroup.setVisible(!ctx.isClub);
        ageGroup.setManaged(!ctx.isClub);

        // Filtre de poste — terrain cliquable, multi-sélection
        Button posFilterBtn = buildPositionFilter(selectedPos);
        ctx.typeFilter.addListener((o, ov, nv) -> {
            boolean isGB = "GB".equals(nv);
            posFilterBtn.setDisable(isGB);
            if (isGB) selectedPos.clear();
        });

        // ── Filtres avancés ───────────────────────────────────────────────────────
        TextField natField = styledField("Pays…", 100);

        // Attributs — steppers ≥ seuil
        List<AttrGroup> attrGroups = attributeGroups();
        Map<String, IntegerProperty>          attrValues  = new LinkedHashMap<>();
        Map<String, Function<Player, Integer>> attrGetters = new LinkedHashMap<>();
        for (AttrGroup g : attrGroups)
            for (AttrDef a : g.attrs()) {
                attrValues.put(a.label(), new SimpleIntegerProperty(0));
                attrGetters.put(a.label(), a.getter());
            }

        // Temps de jeu — menu déroulant (remplace l'ancienne rangée de 15 badges)
        String[] ptValues = {"Tous TJC", "Vedette", "Important", "Régulier", "Rotation",
                "Supersub", "Espoir", "Prometteur", "Jeune",
                "Goal Titu", "Goal Coupe", "Remplaçant", "Secondaire", "Pas utile", "Crise"};
        Button ptBtn = buildPlayingTimeFilter(ptProp, ptValues);

        // Pilule « Sélectionnés » (club) — placée à côté du Temps de jeu
        ToggleButton showOnlySelected = togglePill("Sélectionnés", false);
        showOnlySelected.setVisible(ctx.isClub);
        showOnlySelected.setManaged(ctx.isClub);

        // Groupe « Équipe » (club) : badges d'équipe + menu Temps de jeu + Sélectionnés
        HBox equipeGroup = new HBox(8, sectionTag("Équipe"), teamBadges,
                sep(), sectionTag("Temps de jeu"), ptBtn,
                sep(), showOnlySelected);
        equipeGroup.setAlignment(Pos.CENTER_LEFT);
        equipeGroup.setVisible(ctx.isClub);
        equipeGroup.setManaged(ctx.isClub);

        // ── Champs numériques (range, scouting) ───────────────────────────────────
        TextField salMin   = rangeField("min");
        TextField salMax   = rangeField("max");
        TextField priceMin = rangeField("min");
        TextField priceMax = rangeField("max");

        // ── Salaire / Prix : un seul menu déroulant regroupant les deux (scouting) ─
        Button financeBtn = buildFinanceFilter(salMin, salMax, priceMin, priceMax);
        HBox financeGroup = new HBox(8, sep(), sectionTag("Salaire / Prix"), financeBtn);
        financeGroup.setAlignment(Pos.CENTER_LEFT);
        financeGroup.setVisible(!ctx.isClub);
        financeGroup.setManaged(!ctx.isClub);

        // Contrat — TOUS / FIN / ≤ 6 mois
        SimpleStringProperty contractProp = new SimpleStringProperty("TOUS");
        HBox contractBadges = badgeGroup(
                new String[]{"Tous", "Fin", "≤ 6 mois"},
                new String[]{"TOUS", "FIN", "6M"},
                0, contractProp);

        // Attributs (popup steppers) + Badges (cran choisi · est / n'est pas)
        Button attrBtn = buildAttributeFilter(attrValues, attrGroups);
        List<BadgeDef> badges = badgeDefs();
        Map<String, IntegerProperty>            badgeStep   = new LinkedHashMap<>();
        Map<String, ObjectProperty<BadgeState>> badgeStates = new LinkedHashMap<>();
        for (BadgeDef d : badges) {
            badgeStep.put(d.key(), new SimpleIntegerProperty(d.steps().size() - 1));   // cran le plus haut par défaut
            badgeStates.put(d.key(), new SimpleObjectProperty<>(BadgeState.OFF));
        }
        HBox badgeGroupNode = buildBadgeFilter(badgeStep, badgeStates, badges);

        // ── Effacer + indicateur d'état (restyle Finances + Effacer) ──────────────
        Button clearBtn = new Button("Effacer");
        Runnable updateIndicator = () -> {
            boolean salPrice = !salMin.getText().isEmpty() || !salMax.getText().isEmpty()
                    || !priceMin.getText().isEmpty() || !priceMax.getText().isEmpty();
            financeBtn.setStyle(posFilterBtnStyle(salPrice));
            boolean active = !natField.getText().isEmpty()
                    || !selectedPos.isEmpty()
                    || !"Tous TJC".equals(ptProp.get())
                    || salPrice
                    || !"TOUS".equals(contractProp.get())
                    || showOnlySelected.isSelected()
                    || badgeStates.values().stream().anyMatch(s -> s.get() != BadgeState.OFF)
                    || attrValues.values().stream().anyMatch(v -> v.get() > 0);
            clearBtn.setStyle(active ? clearActiveStyle() : ghostBtnStyle());
        };

        clearBtn.setOnAction(e -> {
            searchText.set("");
            natField.clear();
            ctx.typeFilter.set("Tous");
            teamProp.set("Toutes les équipes");
            selectedPos.clear();
            ptProp.set("Tous TJC");
            ageMinP.set(14);
            ageMaxP.set(42);
            salMin.clear();   salMax.clear();
            priceMin.clear(); priceMax.clear();
            contractProp.set("TOUS");
            showOnlySelected.setSelected(false);
            badgeStates.values().forEach(s -> s.set(BadgeState.OFF));
            attrValues.values().forEach(v -> v.set(0));
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        // Tout sur la ligne principale : type · poste · équipe/âge · nationalité ·
        // attributs · badges · contrat · salaire/prix (dropdown) · effacer.
        HBox primaryRow = new HBox(10,
                typeBadges,
                sep(), sectionTag("Poste"), posFilterBtn,
                sep(), equipeGroup, ageGroup,
                sep(), sectionTag("Nat."), natField,
                sep(), sectionTag("Attributs"), attrBtn,
                sep(), sectionTag("Badges"), badgeGroupNode,
                sep(), sectionTag("Contrat"), contractBadges,
                financeGroup,
                spacer, sep(), clearBtn);
        primaryRow.setAlignment(Pos.CENTER_LEFT);
        primaryRow.setPadding(new Insets(8, 12, 8, 14));

        // ── Prédicat ──────────────────────────────────────────────────────────────
        Runnable refresh = () -> {
            String  search  = searchText.get() == null ? "" : searchText.get().toLowerCase().trim();
            String  nat     = natField.getText().toLowerCase().trim();
            String  type    = ctx.typeFilter.get();
            int     aMin    = ageMinP.get();
            int     aMax    = ageMaxP.get();
            double  wMin    = parseDouble(salMin,    -Double.MAX_VALUE);
            double  wMax    = parseDouble(salMax,     Double.MAX_VALUE);
            double  pMin    = parseDouble(priceMin,  -Double.MAX_VALUE);
            double  pMax    = parseDouble(priceMax,   Double.MAX_VALUE);
            boolean onlySelected = showOnlySelected.isSelected();
            String  teamFilter   = teamProp.get();
            String  ptFilter     = ptProp.get();
            String  contractF    = contractProp.get();

            // Snapshot des seuils d'attribut actifs (évite de relire les propriétés par joueur)
            final List<Function<Player, Integer>> attrFns = new ArrayList<>();
            final List<Integer> attrThr = new ArrayList<>();
            for (var en : attrValues.entrySet()) {
                int thr = en.getValue().get();
                if (thr > 0) { attrFns.add(attrGetters.get(en.getKey())); attrThr.add(thr); }
            }

            // Snapshot des prédicats de badge actifs (selon le cran choisi : « est » ≥ seuil ; « n'est pas » < seuil)
            final List<Predicate<Player>> badgeTests = new ArrayList<>();
            for (BadgeDef d : badges) {
                BadgeState st = badgeStates.get(d.key()).get();
                if (st == BadgeState.OFF) continue;
                int idx = Math.max(0, Math.min(badgeStep.get(d.key()).get(), d.steps().size() - 1));
                int thr = d.steps().get(idx).threshold();
                Function<Player, Integer> g = d.getter();
                if (st == BadgeState.IS) badgeTests.add(p -> { Integer v = g.apply(p); return v != null && v >= thr; });
                else                     badgeTests.add(p -> { Integer v = g.apply(p); return v == null || v < thr; });
            }

            ctx.filtered.setPredicate(p -> {
                if ("Champ".equals(type) &&  scorer.isGoalkeeper(p)) return false;
                if ("GB".equals(type)    && !scorer.isGoalkeeper(p)) return false;
                if (p.age != null && (p.age < aMin || p.age > aMax)) return false;
                if (!selectedPos.isEmpty()) {
                    boolean anyPos = false;
                    for (String sp : selectedPos) if (hasPosition(p, sp)) { anyPos = true; break; }
                    if (!anyPos) return false;
                }
                if (!search.isEmpty()) {
                    String name = p.name != null ? p.name.toLowerCase() : "";
                    String club = p.club != null ? p.club.toLowerCase() : "";
                    if (!name.contains(search) && !club.contains(search)) return false;
                }
                if (!nat.isEmpty()) {
                    String nats = p.nationalities != null ? p.nationalities.toLowerCase() : "";
                    if (!nats.contains(nat)) return false;
                }
                if (p.wages != null && p.wages > 0) {
                    double salaryM = p.wages * 52.0 / 1_000_000.0;
                    if (salaryM < wMin || salaryM > wMax) return false;
                }
                if (p.askingPrice != null && p.askingPrice > 0) {
                    double priceM = p.askingPrice / 1_000_000.0;
                    if (priceM < pMin || priceM > pMax) return false;
                }
                if (!"TOUS".equals(contractF)) {
                    Integer mo = PlayerTableView.contractMonths(p.expireDate);
                    if ("FIN".equals(contractF)) { if (mo == null || mo >= 0) return false; }
                    else if ("6M".equals(contractF)) { if (mo == null || mo > 6) return false; }
                }
                if (!"Toutes les équipes".equals(teamFilter) && !teamFilter.equals(p.team)) return false;
                if (!"Tous TJC".equals(ptFilter) && !ptFilter.equals(p.agreedPlayingTime)) return false;
                for (int i = 0; i < attrFns.size(); i++) {
                    Integer v = attrFns.get(i).apply(p);
                    if (v == null || v < attrThr.get(i)) return false;
                }
                for (Predicate<Player> t : badgeTests) if (!t.test(p)) return false;
                if (onlySelected) {
                    boolean inSquad = ctx.squads.entrySet().stream()
                            .filter(en -> !com.fm.assman.services.LineupService.CUP_KEY.equals(en.getKey()))
                            .map(java.util.Map.Entry::getValue)
                            .filter(sq -> sq != null)
                            .anyMatch(sq -> Arrays.asList(sq).contains(p));
                    if (!inSquad) return false;
                }
                return true;
            });
            refreshStatus.run();
        };

        // ── Listeners ─────────────────────────────────────────────────────────────
        searchText.addListener((o, ov, nv)  -> refresh.run());
        ctx.typeFilter.addListener((o, ov, nv)    -> refresh.run());
        teamProp.addListener((o, ov, nv)    -> refresh.run());
        ageMinP.addListener((o, ov, nv) -> refresh.run());
        ageMaxP.addListener((o, ov, nv) -> refresh.run());
        selectedPos.addListener((SetChangeListener<String>) c -> { refresh.run(); updateIndicator.run(); });
        ptProp.addListener((o, ov, nv)      -> { refresh.run(); updateIndicator.run(); });
        natField.textProperty().addListener((o, ov, nv)  -> { refresh.run(); updateIndicator.run(); });
        salMin.textProperty().addListener((o, ov, nv)    -> { refresh.run(); updateIndicator.run(); });
        salMax.textProperty().addListener((o, ov, nv)    -> { refresh.run(); updateIndicator.run(); });
        priceMin.textProperty().addListener((o, ov, nv)  -> { refresh.run(); updateIndicator.run(); });
        priceMax.textProperty().addListener((o, ov, nv)  -> { refresh.run(); updateIndicator.run(); });
        contractProp.addListener((o, ov, nv)             -> { refresh.run(); updateIndicator.run(); });
        showOnlySelected.selectedProperty().addListener((o, ov, nv) -> { refresh.run(); updateIndicator.run(); });
        attrValues.values().forEach(v -> v.addListener((o, ov, nv) -> { refresh.run(); updateIndicator.run(); }));
        badgeStates.values().forEach(s -> s.addListener((o, ov, nv) -> { refresh.run(); updateIndicator.run(); }));
        badgeStep.values().forEach(s -> s.addListener((o, ov, nv) -> refresh.run()));
        updateIndicator.run();   // état initial des boutons Finances / Effacer

        VBox bar = new VBox(0, primaryRow);
        bar.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";"
                + "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");
        return bar;
    }

    // ─── Stepper numérique (− valeur +) ────────────────────────────────────────────

    /**
     * Compteur compact avec boutons − / +.
     *
     * @param value   propriété entière liée
     * @param min     borne basse
     * @param max     borne haute
     * @param zeroText texte affiché quand {@code value == min} (ex. "—") ; {@code null} = toujours le nombre
     */
    private static HBox stepper(IntegerProperty value, int min, int max, String zeroText) {
        Button minus = stepBtn("−");
        Button plus  = stepBtn("+");
        Label val = new Label();
        val.setMinWidth(26);
        val.setAlignment(Pos.CENTER);

        Runnable render = () -> {
            int v = value.get();
            boolean off = zeroText != null && v <= min;
            val.setText(off ? zeroText : String.valueOf(v));
            val.setStyle("-fx-font-size:12px;-fx-font-weight:bold;-fx-text-fill:"
                    + (off ? Theme.TEXT_MUTED : Theme.ACCENT) + ";");
            minus.setDisable(v <= min);
            plus.setDisable(v >= max);
        };
        minus.setOnAction(e -> { if (value.get() > min) value.set(value.get() - 1); });
        plus.setOnAction(e  -> { if (value.get() < max) value.set(value.get() + 1); });
        value.addListener((o, ov, nv) -> render.run());
        render.run();

        HBox box = new HBox(minus, val, plus);
        box.setAlignment(Pos.CENTER);
        box.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:8;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:8;-fx-border-width:1;");
        box.setOnScroll(e -> {
            int delta = e.getDeltaY() > 0 ? 1 : -1;
            int nv = value.get() + delta;
            if (nv >= min && nv <= max) value.set(nv);
            e.consume();
        });
        return box;
    }

    private static Button stepBtn(String glyph) {
        Button b = new Button(glyph);
        b.setFocusTraversable(false);
        String base = "-fx-background-color:transparent;-fx-text-fill:" + Theme.ACCENT + ";"
                + "-fx-font-size:14px;-fx-font-weight:bold;-fx-padding:1 8 2 8;-fx-cursor:hand;"
                + "-fx-background-radius:8;-fx-border-color:transparent;";
        b.setStyle(base);
        b.setOnMouseEntered(e -> { if (!b.isDisabled())
                b.setStyle(base + "-fx-background-color:" + Theme.ACCENT + "26;"); });
        b.setOnMouseExited(e -> b.setStyle(base));
        return b;
    }

    // ─── Filtre par attributs — popup de steppers ──────────────────────────────────

    private Button buildAttributeFilter(Map<String, IntegerProperty> values, List<AttrGroup> groups) {
        Button btn = new Button();
        Popup popup = new Popup();
        popup.setAutoHide(true);

        Runnable updateText = () -> {
            long active = values.values().stream().filter(v -> v.get() > 0).count();
            btn.setText((active == 0 ? "Choisir" : String.valueOf(active)) + "  ▾");
            btn.setStyle(posFilterBtnStyle(active > 0));
        };
        values.values().forEach(v -> v.addListener((o, ov, nv) -> updateText.run()));
        updateText.run();

        btn.setOnAction(e -> {
            if (popup.isShowing()) { popup.hide(); return; }
            popup.getContent().setAll(buildAttrPanel(values, groups));
            var b = btn.localToScreen(btn.getBoundsInLocal());
            popup.show(btn, b.getMinX(), b.getMaxY() + 4);
        });
        return btn;
    }

    private Node buildAttrPanel(Map<String, IntegerProperty> values, List<AttrGroup> groups) {
        HBox cols = new HBox(20);
        cols.setAlignment(Pos.TOP_LEFT);
        cols.setPadding(new Insets(4, 10, 10, 10));

        for (AttrGroup g : groups) {
            VBox col = new VBox(5);
            Label gl = new Label(g.title().toUpperCase());
            gl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY
                    + ";-fx-font-size:10px;-fx-font-weight:bold;-fx-letter-spacing:1;-fx-padding:0 0 2 0;");
            col.getChildren().add(gl);
            for (AttrDef a : g.attrs()) {
                Label name = new Label(a.label());
                name.setMinWidth(40);
                name.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;-fx-font-weight:600;");
                Tooltip tt = new Tooltip(a.name());
                tt.setShowDelay(javafx.util.Duration.millis(250));
                Tooltip.install(name, tt);
                HBox row = new HBox(8, name, stepper(values.get(a.label()), 0, 20, "—"));
                row.setAlignment(Pos.CENTER_LEFT);
                col.getChildren().add(row);
            }
            cols.getChildren().add(col);
        }

        Label title = new Label("Filtrer par attribut");
        title.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;-fx-font-weight:bold;");
        Label hint = new Label("note minimale (≥)");
        hint.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button reset = new Button("Réinitialiser");
        reset.setStyle(ghostBtnStyle());
        reset.setOnAction(e -> values.values().forEach(v -> v.set(0)));
        HBox header = new HBox(8, title, hint, sp, reset);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(10, 10, 8, 12));
        header.setStyle("-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");

        VBox panel = new VBox(0, header, cols);
        panel.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:8;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:8;-fx-border-width:1;"
                + "-fx-effect:dropshadow(gaussian, rgba(0,0,0,0.6), 18, 0, 0, 6);");
        return panel;
    }

    // ─── Helpers UI ───────────────────────────────────────────────────────────────

    /** Groupe « Label : min sep max » aligné. */
    private static HBox labeledRange(String label, Node a, String sep, Node b) {
        HBox box = new HBox(6, sectionTag(label), a, sepLabel(sep), b);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    /** Petite étiquette de section (uppercase, atténuée). */
    private static Label sectionTag(String text) {
        Label l = new Label(text.toUpperCase());
        l.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-font-size:10px;-fx-font-weight:bold;-fx-letter-spacing:0.5;");
        return l;
    }

    private static Label sepLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:12px;");
        return l;
    }

    /** Séparateur vertical fin entre sous-groupes. */
    private static Region sep() {
        Region r = new Region();
        r.setMinWidth(1); r.setPrefWidth(1); r.setMaxWidth(1);
        r.setMinHeight(18);
        r.setStyle("-fx-background-color:" + Theme.BORDER + ";");
        return r;
    }

    /** Pilule à bascule (style badge accent on / contour off). */
    private static ToggleButton togglePill(String text, boolean selected) {
        ToggleButton t = new ToggleButton(text);
        t.setSelected(selected);
        t.setFocusTraversable(false);
        Runnable r = () -> t.setStyle(t.isSelected() ? pillOn() : pillOff());
        t.selectedProperty().addListener((o, ov, nv) -> r.run());
        r.run();
        return t;
    }

    private static String pillOn() {
        return "-fx-background-color:" + Theme.ACCENT + "30;-fx-text-fill:" + Theme.ACCENT + ";"
                + "-fx-font-size:11px;-fx-font-weight:600;-fx-padding:4 12 4 12;-fx-cursor:hand;"
                + "-fx-background-radius:20;-fx-border-color:transparent;-fx-border-radius:20;";
    }

    private static String pillOff() {
        return "-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_SECONDARY + ";"
                + "-fx-font-size:11px;-fx-padding:4 12 4 12;-fx-cursor:hand;"
                + "-fx-background-radius:20;-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:20;";
    }

    private static String ghostBtnStyle() {
        return "-fx-background-color: transparent;-fx-text-fill: " + Theme.TEXT_MUTED + ";"
                + "-fx-font-size: 11px; -fx-padding: 3 10 3 10; -fx-cursor: hand;"
                + "-fx-border-color: transparent;-fx-background-radius: 20;";
    }

    /** Variante de {@link #badgeGroup} avec couleurs par équipe pour l'état sélectionné. */
    private static HBox teamBadgeGroup(String[] labels, String[] values, int defaultIdx,
                                        SimpleStringProperty selectedProp) {
        HBox box = new HBox(4);
        box.setAlignment(Pos.CENTER_LEFT);
        List<Button> btns = new ArrayList<>();

        for (int i = 0; i < labels.length; i++) {
            String val = values[i];
            Button b = new Button(labels[i]);
            b.setStyle(i == defaultIdx ? teamBadgeOn(val) : badgeOff());
            btns.add(b);
            b.setOnAction(e -> selectedProp.set(val));
            box.getChildren().add(b);
        }

        selectedProp.addListener((obs, ov, nv) -> {
            for (int i = 0; i < values.length; i++)
                btns.get(i).setStyle(values[i].equals(nv) ? teamBadgeOn(values[i]) : badgeOff());
        });

        return box;
    }

    private static String teamBadgeOn(String value) {
        String bg, fg;
        switch (value) {
            case "Seniors"             -> { bg = Theme.SENIORS_BG; fg = Theme.SENIORS_TEXT; }
            case "U21"                 -> { bg = Theme.U21_BG;     fg = Theme.U21_TEXT;     }
            case "U19"                 -> { bg = Theme.U19_BG;     fg = Theme.U19_TEXT;     }
            case "Centre de Formation" -> { bg = Theme.CENTRE_BG;  fg = Theme.CENTRE_TEXT;  }
            default -> { return badgeOn(); }
        }
        return "-fx-background-color:" + bg + ";-fx-text-fill:" + fg + ";-fx-font-weight:600;"
                + "-fx-font-size:11px;-fx-padding:3 12 3 12;-fx-cursor:hand;"
                + "-fx-border-color:transparent;-fx-background-radius:20;";
    }

    /** Crée un groupe de badges à sélection unique. La sélection courante est stockée dans {@code selectedProp}. */
    private static HBox badgeGroup(String[] labels, String[] values, int defaultIdx,
                                    SimpleStringProperty selectedProp) {
        HBox box = new HBox(4);
        box.setAlignment(Pos.CENTER_LEFT);
        List<Button> btns = new ArrayList<>();

        for (int i = 0; i < labels.length; i++) {
            String val = values[i];
            Button b = new Button(labels[i]);
            b.setStyle(i == defaultIdx ? badgeOn() : badgeOff());
            btns.add(b);
            b.setOnAction(e -> selectedProp.set(val));
            box.getChildren().add(b);
        }

        selectedProp.addListener((obs, ov, nv) -> {
            for (int i = 0; i < values.length; i++)
                btns.get(i).setStyle(values[i].equals(nv) ? badgeOn() : badgeOff());
        });

        return box;
    }

    private static String badgeOn() {
        return "-fx-background-color: " + Theme.ACCENT + "30; -fx-text-fill: " + Theme.ACCENT + ";"
                + "-fx-font-size: 11px; -fx-font-weight: 600; -fx-padding: 3 12 3 12; -fx-cursor: hand;"
                + "-fx-border-color: transparent; -fx-background-radius: 20;";
    }

    private static String badgeOff() {
        return "-fx-background-color: transparent; -fx-text-fill: " + Theme.TEXT_SECONDARY + ";"
                + "-fx-font-size: 11px; -fx-padding: 3 12 3 12; -fx-cursor: hand;"
                + "-fx-border-color: transparent; -fx-background-radius: 20;";
    }

    private static String advToggleStyle(boolean active) {
        String color = active ? Theme.ACCENT : Theme.TEXT_SECONDARY;
        return "-fx-background-color: " + (active ? Theme.ACCENT + "20" : "transparent") + ";"
                + "-fx-text-fill: " + color + ";"
                + "-fx-font-size: 11px; -fx-padding: 3 10 3 10; -fx-cursor: hand;"
                + "-fx-border-color: transparent; -fx-background-radius: 20;";
    }

    // ─── Filtre de poste — terrain cliquable ──────────────────────────────────────

    /** Emplacement d'un poste sur le terrain (coordonnées relatives 0-1, attaque en haut). */
    private record PosSpot(String key, double x, double y) {}

    private static final PosSpot[] PITCH_SPOTS = {
        new PosSpot("BU",  0.50, 0.13),
        new PosSpot("AG",  0.16, 0.30),
        new PosSpot("MOC", 0.50, 0.32),
        new PosSpot("AD",  0.84, 0.30),
        new PosSpot("MG",  0.16, 0.48),
        new PosSpot("MC",  0.50, 0.48),
        new PosSpot("MD",  0.84, 0.48),
        new PosSpot("PIG", 0.10, 0.62),
        new PosSpot("MDC", 0.50, 0.62),
        new PosSpot("PID", 0.90, 0.62),
        new PosSpot("DG",  0.16, 0.77),
        new PosSpot("DC",  0.50, 0.79),
        new PosSpot("DD",  0.84, 0.77),
        new PosSpot("GB",  0.50, 0.92),
    };

    private static final javafx.scene.paint.Color PITCH_STROKE = javafx.scene.paint.Color.web("#ffffff", 0.5);

    /** Bouton de la barre principale ouvrant le terrain cliquable (multi-sélection). */
    private Button buildPositionFilter(ObservableSet<String> selected) {
        Button btn = new Button();
        Popup popup = new Popup();
        popup.setAutoHide(true);

        Runnable updateText = () -> {
            if (selected.isEmpty())        btn.setText("Tous  ▾");
            else if (selected.size() <= 3) btn.setText(String.join(", ", selected) + "  ▾");
            else                           btn.setText(selected.size() + " postes  ▾");
            btn.setStyle(posFilterBtnStyle(!selected.isEmpty()));
        };
        updateText.run();
        selected.addListener((SetChangeListener<String>) c -> updateText.run());

        btn.setOnAction(e -> {
            if (popup.isShowing()) { popup.hide(); return; }
            popup.getContent().setAll(buildPitchPanel(selected));
            var b = btn.localToScreen(btn.getBoundsInLocal());
            popup.show(btn, b.getMinX(), b.getMaxY() + 4);
        });
        return btn;
    }

    private Node buildPitchPanel(ObservableSet<String> selected) {
        final double W = 240, H = 320;
        Pane pitch = new Pane();
        pitch.setMinSize(W, H); pitch.setPrefSize(W, H); pitch.setMaxSize(W, H);
        pitch.setStyle("-fx-background-color: " + Theme.PITCH_DARK + "; -fx-background-radius: 6;");
        pitch.getChildren().addAll(
                pitchLine(0, H / 2, W, H / 2),
                pitchCircle(W / 2, H / 2, 30),
                pitchBox(W * 0.22, 0,        W * 0.56, H * 0.15),
                pitchBox(W * 0.22, H * 0.85, W * 0.56, H * 0.15));

        List<ToggleButton> markers = new ArrayList<>();
        for (PosSpot s : PITCH_SPOTS) {
            ToggleButton m = new ToggleButton(s.key());
            m.setSelected(selected.contains(s.key()));
            m.setFocusTraversable(false);
            final double mw = 36, mh = 22;
            m.setPrefSize(mw, mh); m.setMinSize(mw, mh);
            m.setLayoutX(s.x() * W - mw / 2);
            m.setLayoutY(s.y() * H - mh / 2);
            stylePosMarker(m);
            m.setOnAction(e -> {
                if (m.isSelected()) selected.add(s.key()); else selected.remove(s.key());
                stylePosMarker(m);
            });
            markers.add(m);
            pitch.getChildren().add(m);
        }

        Label title = new Label("Postes  ·  clic pour (dé)sélectionner");
        title.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + "; -fx-font-size: 11px; -fx-font-weight: bold;");
        Button clear = new Button("Effacer");
        clear.setStyle("-fx-background-color: transparent; -fx-text-fill: " + Theme.TEXT_MUTED
                + "; -fx-font-size: 10px; -fx-cursor: hand; -fx-padding: 2 8 2 8; -fx-background-radius: 20;");
        clear.setOnAction(e -> {
            selected.clear();
            for (ToggleButton m : markers) { m.setSelected(false); stylePosMarker(m); }
        });
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        HBox header = new HBox(6, title, sp, clear);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(8, 8, 8, 10));

        VBox panel = new VBox(0, header, pitch);
        panel.setPadding(new Insets(0, 8, 8, 8));
        panel.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + "; -fx-background-radius: 8;"
                + "-fx-border-color: " + Theme.BORDER + "; -fx-border-radius: 8; -fx-border-width: 1;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.6), 18, 0, 0, 6);");
        return panel;
    }

    private static void stylePosMarker(ToggleButton m) {
        boolean on = m.isSelected();
        m.setStyle("-fx-font-size: 9px; -fx-font-weight: bold; -fx-cursor: hand; -fx-padding: 0;"
                + "-fx-background-radius: 11; -fx-border-radius: 11; -fx-border-width: 1;"
                + "-fx-background-color: " + (on ? Theme.ACCENT : "rgba(0,0,0,0.55)") + ";"
                + "-fx-text-fill: " + (on ? "white" : Theme.TEXT_PRIMARY) + ";"
                + "-fx-border-color: " + (on ? "white" : "rgba(255,255,255,0.5)") + ";");
    }

    private static String posFilterBtnStyle(boolean active) {
        return "-fx-background-color: " + (active ? Theme.ACCENT + "30" : "transparent") + ";"
                + "-fx-text-fill: " + (active ? Theme.ACCENT : Theme.TEXT_SECONDARY) + ";"
                + "-fx-font-size: 11px; -fx-font-weight: 600; -fx-padding: 3 12 3 12; -fx-cursor: hand;"
                + "-fx-border-color: " + (active ? "transparent" : Theme.BORDER)
                + "; -fx-border-radius: 20; -fx-background-radius: 20;";
    }

    private static Line pitchLine(double x1, double y1, double x2, double y2) {
        Line l = new Line(x1, y1, x2, y2);
        l.setStroke(PITCH_STROKE);
        l.setStrokeWidth(1.2);
        return l;
    }

    private static Circle pitchCircle(double cx, double cy, double r) {
        Circle c = new Circle(cx, cy, r);
        c.setFill(javafx.scene.paint.Color.TRANSPARENT);
        c.setStroke(PITCH_STROKE);
        c.setStrokeWidth(1.2);
        return c;
    }

    private static Rectangle pitchBox(double x, double y, double w, double h) {
        Rectangle r = new Rectangle(x, y, w, h);
        r.setFill(javafx.scene.paint.Color.TRANSPARENT);
        r.setStroke(PITCH_STROKE);
        r.setStrokeWidth(1.2);
        return r;
    }

    // ─── Helpers statiques ────────────────────────────────────────────────────────

    /** Vrai si {@code p} est <b>naturel</b> (note = 20) sur le poste {@code pos}. */
    private static boolean hasPosition(Player p, String pos) {
        Integer rating = switch (pos) {
            case "GB"  -> p.goalKeeper;
            case "DG"  -> p.defenderLeft;
            case "DC"  -> p.defenderCenter;
            case "DD"  -> p.defenderRight;
            case "PIG" -> p.wingbackLeft;
            case "PID" -> p.wingbackRight;
            case "MDC" -> p.defensiveMidfielder;
            case "MG"  -> p.midfielderLeft;
            case "MC"  -> p.midfielderCenter;
            case "MD"  -> p.midfielderRight;
            case "AG"  -> p.attackingMidLeft;
            case "MOC" -> p.attackingMidCenter;
            case "AD"  -> p.attackingMidRight;
            case "BU"  -> p.striker;
            default    -> null;
        };
        return rating != null && rating == 20;
    }

    private static double parseDouble(TextField field, double defaultValue) {
        try {
            String text = field.getText().trim().replace(',', '.');
            return text.isEmpty() ? defaultValue : Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static TextField rangeField(String prompt) {
        return styledField(prompt, 60);
    }

    // ─── Filtre Salaire / Prix — un seul menu déroulant ───────────────────────────

    private Button buildFinanceFilter(TextField salMin, TextField salMax, TextField priceMin, TextField priceMax) {
        Button btn = new Button("Choisir  ▾");
        btn.setStyle(posFilterBtnStyle(false));
        Popup popup = new Popup();
        popup.setAutoHide(true);
        btn.setOnAction(e -> {
            if (popup.isShowing()) { popup.hide(); return; }
            VBox panel = new VBox(10,
                    financeRow("Salaire M€", salMin, salMax),
                    financeRow("Prix M€",    priceMin, priceMax));
            panel.setPadding(new Insets(12, 14, 12, 14));
            panel.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:8;"
                    + "-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:8;-fx-border-width:1;"
                    + "-fx-effect:dropshadow(gaussian, rgba(0,0,0,0.6), 18, 0, 0, 6);");
            popup.getContent().setAll(panel);
            var b = btn.localToScreen(btn.getBoundsInLocal());
            popup.show(btn, b.getMinX(), b.getMaxY() + 4);
        });
        return btn;
    }

    /** Ligne Salaire/Prix du popup Finances : libellé à largeur fixe → champs alignés verticalement. */
    private static HBox financeRow(String label, TextField min, TextField max) {
        Label tag = sectionTag(label);
        tag.setMinWidth(78); tag.setPrefWidth(78);
        HBox row = new HBox(6, tag, min, sepLabel("→"), max);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static String clearActiveStyle() {
        return "-fx-background-color:" + Theme.ACCENT + "20;-fx-text-fill:" + Theme.ACCENT + ";"
                + "-fx-font-size:11px;-fx-font-weight:600;-fx-padding:3 10 3 10;-fx-cursor:hand;"
                + "-fx-border-color:transparent;-fx-background-radius:20;";
    }

    // ─── Filtre Badges — bouton déroulant + chips amovibles ────────────────────────

    private HBox buildBadgeFilter(Map<String, IntegerProperty> step,
                                  Map<String, ObjectProperty<BadgeState>> states, List<BadgeDef> defs) {
        Button btn = new Button();
        Popup popup = new Popup();
        popup.setAutoHide(true);

        HBox chips = new HBox(6);
        chips.setAlignment(Pos.CENTER_LEFT);

        Runnable updateBtn = () -> {
            long n = states.values().stream().filter(s -> s.get() != BadgeState.OFF).count();
            btn.setText((n == 0 ? "Choisir" : String.valueOf(n)) + "  ▾");
            btn.setStyle(posFilterBtnStyle(n > 0));
        };
        Runnable updateChips = () -> {
            chips.getChildren().clear();
            for (BadgeDef d : defs) {
                BadgeState st = states.get(d.key()).get();
                if (st != BadgeState.OFF) chips.getChildren().add(badgeChip(d, st, step.get(d.key()).get(), states));
            }
        };
        states.values().forEach(s -> s.addListener((o, ov, nv) -> { updateBtn.run(); updateChips.run(); }));
        step.values().forEach(s -> s.addListener((o, ov, nv) -> updateChips.run()));
        updateBtn.run(); updateChips.run();

        btn.setOnAction(e -> {
            if (popup.isShowing()) { popup.hide(); return; }
            popup.getContent().setAll(buildBadgeMenu(step, states, defs));
            var b = btn.localToScreen(btn.getBoundsInLocal());
            popup.show(btn, b.getMinX(), b.getMaxY() + 4);
        });

        HBox box = new HBox(8, btn, chips);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    /** Menu Badges : par badge, le choix du cran (icônes) + « est » / « n'est pas ». */
    private Node buildBadgeMenu(Map<String, IntegerProperty> step,
                                Map<String, ObjectProperty<BadgeState>> states, List<BadgeDef> defs) {
        VBox list = new VBox(6);
        list.setPadding(new Insets(10));
        for (BadgeDef d : defs) {
            IntegerProperty stepP = step.get(d.key());
            ObjectProperty<BadgeState> st = states.get(d.key());

            Label lbl = new Label(d.label());
            lbl.setMinWidth(124);
            lbl.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;");

            // Crans : une icône par étape, l'étape choisie est mise en avant.
            HBox stepsBox = new HBox(3);
            stepsBox.setAlignment(Pos.CENTER_LEFT);
            List<StackPane> cells = new ArrayList<>();
            for (int i = 0; i < d.steps().size(); i++) {
                int idx = i;
                StackPane cell = new StackPane(badgeIcon(d.steps().get(i).iconFile(), 24));
                Tooltip.install(cell, new Tooltip("≥ " + d.steps().get(i).threshold()));
                cell.setOnMouseClicked(e -> {
                    stepP.set(idx);
                    if (st.get() == BadgeState.OFF) st.set(BadgeState.IS);
                });
                cells.add(cell);
                stepsBox.getChildren().add(cell);
            }
            // « est » colore le cran choisi ET tous les supérieurs (≥ inclut les meilleurs) ;
            // « n'est pas » colore le cran choisi et tous les inférieurs (< exclut ce cran et +).
            Runnable restyleSteps = () -> {
                int selIdx = stepP.get();
                BadgeState s = states.get(d.key()).get();
                String col = s == BadgeState.NOT ? Theme.RED : Theme.GREEN;
                for (int i = 0; i < cells.size(); i++) {
                    boolean sel     = i == selIdx;
                    boolean inRange = s == BadgeState.NOT ? i <= selIdx : i >= selIdx;
                    String style = "-fx-padding:2;-fx-cursor:hand;-fx-background-radius:6;-fx-border-radius:6;";
                    if (sel)          style += "-fx-background-color:" + col + "33;-fx-border-color:" + col + ";-fx-border-width:1;";
                    else if (inRange) style += "-fx-background-color:" + col + "1f;";
                    cells.get(i).setStyle(style);
                    cells.get(i).setOpacity(sel ? 1.0 : inRange ? 0.8 : 0.35);
                }
            };
            stepP.addListener((o, ov, nv) -> restyleSteps.run());
            states.get(d.key()).addListener((o, ov, nv) -> restyleSteps.run());
            restyleSteps.run();

            Button bIs  = new Button("est");
            Button bNot = new Button("n'est pas");
            bIs.setFocusTraversable(false); bNot.setFocusTraversable(false);
            Runnable restyleState = () -> {
                bIs.setStyle(statePill(Theme.GREEN, st.get() == BadgeState.IS));
                bNot.setStyle(statePill(Theme.RED,  st.get() == BadgeState.NOT));
            };
            bIs.setOnAction(e  -> st.set(st.get() == BadgeState.IS  ? BadgeState.OFF : BadgeState.IS));
            bNot.setOnAction(e -> st.set(st.get() == BadgeState.NOT ? BadgeState.OFF : BadgeState.NOT));
            st.addListener((o, ov, nv) -> restyleState.run());
            restyleState.run();

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(8, lbl, stepsBox, spacer, bIs, bNot);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(2, 4, 2, 4));
            list.getChildren().add(row);
        }
        list.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:8;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:8;-fx-border-width:1;"
                + "-fx-effect:dropshadow(gaussian, rgba(0,0,0,0.6), 18, 0, 0, 6);");
        return list;
    }

    private static String statePill(String color, boolean on) {
        return "-fx-background-color:" + (on ? color + "30" : "transparent") + ";"
                + "-fx-text-fill:" + (on ? color : Theme.TEXT_SECONDARY) + ";"
                + "-fx-font-size:10px;-fx-font-weight:600;-fx-padding:2 10 2 10;-fx-cursor:hand;"
                + "-fx-background-radius:14;-fx-border-color:" + (on ? "transparent" : Theme.BORDER) + ";-fx-border-radius:14;";
    }

    /** Chip amovible : icône du cran choisi + couleur d'état (vert « est » / rouge « n'est pas »). */
    private Node badgeChip(BadgeDef d, BadgeState st, int stepIdx, Map<String, ObjectProperty<BadgeState>> states) {
        String color = st == BadgeState.IS ? Theme.GREEN : Theme.RED;
        int idx = Math.max(0, Math.min(stepIdx, d.steps().size() - 1));
        ImageView icon = badgeIcon(d.steps().get(idx).iconFile(), 16);
        Label x = new Label("✕");
        x.setStyle("-fx-text-fill:" + color + ";-fx-font-size:9px;-fx-cursor:hand;");
        x.setOnMouseClicked(e -> states.get(d.key()).set(BadgeState.OFF));
        HBox chip = new HBox(4, icon, x);   // juste le badge + la croix (l'état est porté par la couleur)
        chip.setAlignment(Pos.CENTER);
        chip.setStyle("-fx-background-color:" + color + "22;-fx-border-color:" + color + "77;"
                + "-fx-border-width:1;-fx-border-radius:20;-fx-background-radius:20;-fx-padding:2 7 2 6;");
        Tooltip.install(chip, new Tooltip((st == BadgeState.IS ? "est : " : "n'est pas : ") + d.label()
                + " ≥ " + d.steps().get(idx).threshold()));
        return chip;
    }

    // ─── Filtre Temps de jeu — bouton + popup (même style que Postes / Attributs) ──

    private Button buildPlayingTimeFilter(SimpleStringProperty prop, String[] values) {
        Button btn = new Button();
        Popup popup = new Popup();
        popup.setAutoHide(true);

        Runnable updateText = () -> {
            String v = prop.get();
            boolean active = !"Tous TJC".equals(v);
            btn.setText((active ? v : "Tous TJC") + "  ▾");
            btn.setStyle(posFilterBtnStyle(active));
        };
        prop.addListener((o, ov, nv) -> updateText.run());
        updateText.run();

        btn.setOnAction(e -> {
            if (popup.isShowing()) { popup.hide(); return; }
            popup.getContent().setAll(buildMenuPanel(prop, values, popup));
            var b = btn.localToScreen(btn.getBoundsInLocal());
            popup.show(btn, b.getMinX(), b.getMaxY() + 4);
        });
        return btn;
    }

    /** Panneau de menu (liste d'options cliquables, survol accent) pour un filtre à choix unique. */
    private Node buildMenuPanel(SimpleStringProperty prop, String[] values, Popup popup) {
        VBox list = new VBox(2);
        list.setPadding(new Insets(6));
        String base = "-fx-font-size:11px;-fx-padding:5 14 5 12;-fx-cursor:hand;-fx-background-radius:6;";
        for (String v : values) {
            Label row = new Label(v);
            row.setMaxWidth(Double.MAX_VALUE);
            Runnable style = () -> row.setStyle(base + (v.equals(prop.get())
                    ? "-fx-background-color:" + Theme.ACCENT + "30;-fx-text-fill:" + Theme.ACCENT + ";-fx-font-weight:600;"
                    : "-fx-background-color:transparent;-fx-text-fill:" + Theme.TEXT_PRIMARY + ";"));
            style.run();
            row.setOnMouseEntered(e -> { if (!v.equals(prop.get()))
                    row.setStyle(base + "-fx-background-color:rgba(255,255,255,0.05);-fx-text-fill:" + Theme.TEXT_PRIMARY + ";"); });
            row.setOnMouseExited(e -> style.run());
            row.setOnMouseClicked(e -> { prop.set(v); popup.hide(); });
            list.getChildren().add(row);
        }
        list.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:8;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:8;-fx-border-width:1;"
                + "-fx-effect:dropshadow(gaussian, rgba(0,0,0,0.6), 18, 0, 0, 6);");
        return list;
    }

    private static TextField styledField(String prompt, double width) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setPrefWidth(width);
        tf.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:8;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:8;-fx-border-width:1;"
                + "-fx-prompt-text-fill:" + Theme.TEXT_PROMPT + ";-fx-text-fill:" + Theme.TEXT_PRIMARY + ";"
                + "-fx-font-size:11px;-fx-padding:4 8 4 8;");
        return tf;
    }
}

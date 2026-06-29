package com.fm.assman.view;

import com.fm.assman.services.PlayerScorer;
import com.fm.assman.ui.Styles;
import com.fm.assman.ui.Theme;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.HashMap;
import java.util.Map;

public class ScoreToolsView {

    // ─── Catégories Joueur de champ ───────────────────────────────────────────

    private static final String[] PHYS = {
        "Vitesse", "Accélération", "Endurance", "Détente",
        "Équilibre", "Force", "Agilité", "Condition"
    };
    private static final String[] MENTAL = {
        "Anticipation", "Volume de jeu", "Concentration", "Détermination",
        "Décisions", "Sang-froid", "Consistance"
    };
    private static final String[] TECH = {
        "Dribble", "Finition", "Frappe lointaine", "Jeu de tête",
        "Centres", "Contrôle", "Passes", "Technique", "Tacle",
        "Corners", "Coups francs"
    };

    // ─── Catégories Gardien ───────────────────────────────────────────────────

    private static final String[] GK_PHYS   = { "Agilité", "Accélération" };
    private static final String[] GK_SPEC   = {
        "Réflexes", "Arrêts 1c1", "Portée aérienne",
        "Commandement", "Communication", "Mains"
    };
    private static final String[] GK_MENTAL = { "Anticipation", "Concentration", "Consistance" };

    // Score max théorique (all-20) utilisé pour proportionner le slider
    private static final double MAX_OUTFIELD = 1053.0;
    private static final double MAX_GK       = 97.0;

    private final PlayerScorer scorer;

    public ScoreToolsView(PlayerScorer scorer) {
        this.scorer = scorer;
    }

    public Node build() {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");
        tabs.getTabs().add(buildTab("Joueur de champ", false));
        tabs.getTabs().add(buildTab("Gardien", true));
        return tabs;
    }

    // ─── Construction d'un onglet ─────────────────────────────────────────────

    private Tab buildTab(String title, boolean gk) {
        Tab tab = new Tab(title);
        tab.setClosable(false);

        Map<String, Label> chips = new HashMap<>();
        double sliderMax = gk ? MAX_GK : 1000.0;

        // Slider
        Slider slider = new Slider(0, sliderMax, 0);
        slider.setMajorTickUnit(gk ? 20 : 200);
        slider.setMinorTickCount(gk ? 1 : 3);
        slider.setShowTickMarks(true);
        slider.setShowTickLabels(true);
        slider.setSnapToTicks(false);
        slider.setStyle("-fx-accent: " + Theme.ACCENT + ";");
        HBox.setHgrow(slider, Priority.ALWAYS);

        Label scoreLbl = new Label("0");
        scoreLbl.setMinWidth(52);
        scoreLbl.setAlignment(Pos.CENTER_RIGHT);
        scoreLbl.setStyle(scoreLblStyle(0, sliderMax));

        Label ptsSuffix = new Label(" pts");
        ptsSuffix.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 12px;");

        Label prefLbl = new Label("Score cible : ");
        prefLbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 12px;");

        HBox sliderRow = new HBox(8, prefLbl, slider, scoreLbl, ptsSuffix);
        sliderRow.setAlignment(Pos.CENTER_LEFT);
        sliderRow.setPadding(new Insets(10, 14, 10, 14));
        sliderRow.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + ";"
                + "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");

        // Grille de catégories
        HBox catRow = buildCatRow(gk, chips);
        catRow.setPadding(new Insets(10));

        ScrollPane scroll = new ScrollPane(catRow);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: " + Theme.BG_WINDOW + "; -fx-background: " + Theme.BG_WINDOW + ";");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        // Listener slider → mise à jour des chips
        slider.valueProperty().addListener((obs, oldV, newV) -> {
            double t = newV.doubleValue();
            scoreLbl.setText(String.valueOf((int) t));
            scoreLbl.setStyle(scoreLblStyle(t, sliderMax));
            Map<String, Integer> minVals = gk ? scorer.gkMinValues(t) : scorer.outfieldMinValues(t);
            minVals.forEach((name, val) -> {
                Label chip = chips.get(name);
                if (chip != null) applyChip(chip, val);
            });
        });

        VBox content = new VBox(0, sliderRow, scroll);
        content.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");
        tab.setContent(content);
        return tab;
    }

    private HBox buildCatRow(boolean gk, Map<String, Label> chips) {
        HBox row;
        if (gk) {
            row = new HBox(10,
                    buildSection("Physique",   GK_PHYS,   chips),
                    buildSection("Spécifique", GK_SPEC,   chips),
                    buildSection("Mental",     GK_MENTAL, chips));
        } else {
            row = new HBox(10,
                    buildSection("Physique",   PHYS,   chips),
                    buildSection("Mental",     MENTAL, chips),
                    buildSection("Technique",  TECH,   chips));
        }
        for (Node n : row.getChildren()) HBox.setHgrow(n, Priority.ALWAYS);
        row.setStyle("-fx-background-color: " + Theme.BG_WINDOW + ";");
        return row;
    }

    // ─── Section d'attributs ─────────────────────────────────────────────────

    private VBox buildSection(String title, String[] attrs, Map<String, Label> chips) {
        Label titleLbl = new Label(title);
        titleLbl.setStyle("-fx-font-size: 11px; -fx-font-weight: bold;"
                + "-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-padding: 0 0 6 0;");

        VBox rows = new VBox(5);
        for (String attr : attrs) {
            Label nameLbl = new Label(attr);
            nameLbl.setMinWidth(116);
            nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_PRIMARY + "; -fx-font-size: 11px;");

            Label chip = new Label("8");
            applyChip(chip, 8);
            chips.put(attr, chip);

            HBox row = new HBox(8, nameLbl, chip);
            row.setAlignment(Pos.CENTER_LEFT);
            rows.getChildren().add(row);
        }

        VBox section = new VBox(6, titleLbl, rows);
        section.setPadding(new Insets(10, 12, 12, 12));
        section.setStyle("-fx-background-color: " + Theme.BG_ELEVATED + ";"
                + "-fx-background-radius: 8;"
                + "-fx-border-color: " + Theme.BORDER + ";"
                + "-fx-border-radius: 8; -fx-border-width: 1;");
        return section;
    }

    // ─── Helpers visuels ─────────────────────────────────────────────────────

    private static void applyChip(Label chip, int value) {
        chip.setText(String.valueOf(value));
        chip.setAlignment(Pos.CENTER);
        chip.setMinWidth(28);
        chip.setPrefWidth(28);
        chip.setMinHeight(20);
        chip.setStyle("-fx-background-color: " + Styles.ratingBgColor(value) + "; -fx-background-radius: 4;"
                + "-fx-border-color: " + Styles.ratingBorderColor(value) + "; -fx-border-width: 1; -fx-border-radius: 4;"
                + "-fx-text-fill: " + Styles.ratingTextColor(value) + "; -fx-font-size: 11px; -fx-font-weight: bold;"
                + "-fx-padding: 2 4 2 4;");
    }

    private static String scoreLblStyle(double score, double max) {
        double ratio = max > 0 ? score / max : 0;
        String color;
        if (ratio >= 0.6)    color = Theme.SCORE_GREAT;
        else if (ratio >= 0.35) color = Theme.SCORE_GOOD;
        else if (ratio >= 0.15) color = Theme.SCORE_NEUTRAL;
        else if (ratio > 0)     color = Theme.SCORE_BELOW;
        else                    color = Theme.TEXT_MUTED;
        return "-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: " + color + ";";
    }
}

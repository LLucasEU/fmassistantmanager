package com.fm.assman.view;

import com.fm.assman.entities.Player;
import com.fm.assman.entities.StaffMember;
import com.fm.assman.services.PlayerScorer;
import com.fm.assman.ui.Styles;
import com.fm.assman.ui.Theme;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

public class DashboardView {

    private final PlayerScorer scorer;

    // (KPIs de scores/joueurs supprimés : désormais dans l'en-tête de ClubPageView)

    // Charts
    private BarChart<String, Number> ageChart;
    private BarChart<String, Number> scoreChart;
    private BarChart<String, Number> tjcChart;
    private BarChart<String, Number> attrChart;

    // Top players custom list
    private VBox topPlayersBox;

    // ─── Salaires ─────────────────────────────────────────────────────────────────
    private Label salPlayersVal, salStaffVal, salTotalVal;
    private BarChart<String, Number> salDistChart, salTeamChart;
    private VBox topSalairesBox;

    public DashboardView(PlayerScorer scorer) {
        this.scorer = scorer;
    }

    // ─── Construction ──────────────────────────────────────────────────────────────

    public Node build() {
        ageChart   = makeBarChart("Répartition des âges",      false);
        scoreChart = makeBarChart("Distribution des scores",    false);
        tjcChart   = makeBarChart("Nb joueurs par TDJ",         true);
        attrChart  = makeBarChart("Attributs moyens / 20",      false);

        HBox row1 = chartRow(chartCard(ageChart),  chartCard(scoreChart));
        HBox row2 = chartRow(chartCard(tjcChart),  chartCard(attrChart));
        row1.setPadding(new Insets(0, 16, 10, 16));
        row2.setPadding(new Insets(0, 16, 10, 16));

        topPlayersBox = new VBox(3);
        Label topTitle = new Label("TOP 15 JOUEURS");
        topTitle.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-font-size:10px;-fx-font-weight:bold;-fx-padding:0 0 10 0;");
        VBox topCard = new VBox(0, topTitle, topPlayersBox);
        topCard.setPadding(new Insets(14, 18, 16, 18));
        topCard.setStyle("-fx-background-color:" + Theme.BG_ELEVATED
                + ";-fx-border-color:transparent"
                + ";-fx-border-radius:10;-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);");

        HBox topWrapper = new HBox(topCard);
        topWrapper.setPadding(new Insets(0, 16, 16, 16));
        HBox.setHgrow(topCard, Priority.ALWAYS);

        // ─── Section masse salariale ──────────────────────────────────────────────
        salPlayersVal = kpiVal();
        salStaffVal   = kpiVal();
        salTotalVal   = kpiVal();
        // Les 3 cartes sont exposées via buildSalaryKpiCards() pour la KPI row de ClubPageView.

        salDistChart = makeBarChart("Salaires par tranche (£/sem.)", false);
        salTeamChart = makeBarChart("Masse salariale par équipe (k£/an)", false);
        HBox salChartsRow = chartRow(chartCard(salDistChart), chartCard(salTeamChart));
        salChartsRow.setPadding(new Insets(0, 0, 10, 0));

        topSalairesBox = new VBox(3);
        Label salTopTitle = new Label("TOP 15 SALAIRES");
        salTopTitle.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY
                + ";-fx-font-size:10px;-fx-font-weight:bold;-fx-padding:0 0 10 0;");
        VBox salTopCard = new VBox(0, salTopTitle, topSalairesBox);
        salTopCard.setPadding(new Insets(14, 18, 16, 18));
        salTopCard.setStyle("-fx-background-color:" + Theme.BG_ELEVATED
                + ";-fx-border-color:transparent"
                + ";-fx-border-radius:10;-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);");
        HBox salTopWrapper = new HBox(salTopCard);
        salTopWrapper.setPadding(new Insets(0, 0, 16, 0));
        HBox.setHgrow(salTopCard, Priority.ALWAYS);

        Label salSectionLbl = new Label("MASSE SALARIALE");
        salSectionLbl.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE
                + ";-fx-font-size:12px;-fx-font-weight:bold;");
        Region divider = new Region();
        divider.setPrefHeight(1);
        divider.setStyle("-fx-background-color:" + Theme.BORDER + ";");

        VBox salSection = new VBox(10, salSectionLbl, salChartsRow, salTopWrapper);
        salSection.setPadding(new Insets(12, 16, 10, 16));

        Label chartsSectionLbl = new Label("STATISTIQUES JOUEURS");
        chartsSectionLbl.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE
                + ";-fx-font-size:12px;-fx-font-weight:bold;");
        Region divider2 = new Region();
        divider2.setPrefHeight(1);
        divider2.setStyle("-fx-background-color:" + Theme.BORDER + ";");
        VBox chartsSection = new VBox(10, chartsSectionLbl, row1, row2, topWrapper);
        chartsSection.setPadding(new Insets(12, 16, 16, 16));

        VBox page = new VBox(0, salSection, divider, divider2, chartsSection);
        page.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");

        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background:" + Theme.BG_WINDOW + ";-fx-background-color:" + Theme.BG_WINDOW + ";");
        return scroll;
    }

    // ─── Rafraîchissement ──────────────────────────────────────────────────────────

    public void refresh(List<Player> players) {
        refresh(players, List.of());
    }

    /**
     * Retourne les 3 cartes KPI salaires pour intégration dans la KPI row de ClubPageView.
     * Doit être appelé après {@link #build()}.
     */
    public HBox buildSalaryKpiCards() {
        HBox row = new HBox(8,
                kpiCard(salPlayersVal, "joueurs / an"),
                kpiCard(salStaffVal,   "staff / an"),
                kpiCard(salTotalVal,   "total masse"));
        HBox.setHgrow(row.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(row.getChildren().get(1), Priority.ALWAYS);
        HBox.setHgrow(row.getChildren().get(2), Priority.ALWAYS);
        return row;
    }

    public void refresh(List<Player> players, List<StaffMember> staff) {
        if (players == null) players = List.of();
        if (staff    == null) staff   = List.of();

        if (players.isEmpty()) {
            clearChart(ageChart); clearChart(scoreChart);
            clearChart(tjcChart); clearChart(attrChart);
            topPlayersBox.getChildren().clear();
        } else {
            List<Double> scores = players.stream().map(scorer::score).collect(Collectors.toList());
            refreshAgeChart(players);
            refreshScoreChart(scores);
            refreshTjcChart(players);
            refreshAttrChart(players);
            refreshTopPlayers(players);
        }

        refreshSalaries(players, staff);
    }

    // ─── Graphes individuels ──────────────────────────────────────────────────────

    private void refreshAgeChart(List<Player> players) {
        String[] buckets = {"< 18", "18–20", "21–23", "24–26", "27–29", "30+"};
        long[]   counts  = new long[6];
        for (Player p : players) {
            if (p.age == null) continue;
            int i;
            if      (p.age < 18)  i = 0;
            else if (p.age <= 20) i = 1;
            else if (p.age <= 23) i = 2;
            else if (p.age <= 26) i = 3;
            else if (p.age <= 29) i = 4;
            else                  i = 5;
            counts[i]++;
        }
        ageChart.getData().setAll(series(buckets, counts));
    }

    private void refreshScoreChart(List<Double> scores) {
        String[] buckets = {"< 0", "0–100", "100–200", "200–300", "300+"};
        long[]   counts  = new long[5];
        for (double sc : scores) {
            int i;
            if      (sc < 0)    i = 0;
            else if (sc < 100)  i = 1;
            else if (sc < 200)  i = 2;
            else if (sc < 300)  i = 3;
            else                i = 4;
            counts[i]++;
        }
        scoreChart.getData().setAll(series(buckets, counts));
    }

    private void refreshTjcChart(List<Player> players) {
        Map<String, Long> raw = players.stream()
                .filter(p -> p.agreedPlayingTime != null && !p.agreedPlayingTime.isBlank())
                .collect(Collectors.groupingBy(p -> p.agreedPlayingTime, Collectors.counting()));

        String[] order = {
            "Vedette","Important","Régulier","Rotation","Supersub",
            "Espoir","Prometteur","Jeune","Goal Titu","Goal Coupe",
            "Remplaçant","Secondaire","Pas utile","Crise"
        };
        XYChart.Series<String, Number> s = new XYChart.Series<>();
        for (String key : order) {
            long v = raw.getOrDefault(key, 0L);
            if (v > 0) s.getData().add(new XYChart.Data<>(key, v));
        }
        tjcChart.getData().setAll(s);
    }

    private void refreshAttrChart(List<Player> players) {
        List<Player> out = players.stream().filter(p -> !scorer.isGoalkeeper(p)).collect(Collectors.toList());
        List<Player> gks = players.stream().filter(scorer::isGoalkeeper).collect(Collectors.toList());

        XYChart.Series<String, Number> s = new XYChart.Series<>();
        if (!out.isEmpty()) {
            s.getData().add(new XYChart.Data<>("PHY", r1(avg(out,
                p -> mean(p.pace, p.acceleration, p.stamina, p.jumping, p.balance, p.strength, p.agility, p.naturalFitness)))));
            s.getData().add(new XYChart.Data<>("MEN", r1(avg(out,
                p -> mean(p.anticipation, p.workrate, p.concentration, p.determination, p.decisions, p.composure)))));
            s.getData().add(new XYChart.Data<>("TEC", r1(avg(out,
                p -> mean(p.dribbling, p.finishing, p.longshots, p.heading, p.crossing,
                          p.firstTouch, p.passing, p.technique, p.tackling, p.corners, p.freekicks)))));
        }
        if (!gks.isEmpty()) {
            s.getData().add(new XYChart.Data<>("GB", r1(avg(gks,
                p -> mean(p.reflexes, p.oneOnOnes, p.aerialAbility, p.commandOfArea,
                          p.communication, p.handling, p.marking)))));
        }
        attrChart.getData().setAll(s);
    }

    private void refreshTopPlayers(List<Player> players) {
        topPlayersBox.getChildren().clear();
        List<Player> top = players.stream()
                .sorted(Comparator.comparingDouble(p -> -scorer.score(p)))
                .limit(15)
                .collect(Collectors.toList());
        if (top.isEmpty()) return;

        double maxSc = scorer.score(top.get(0));

        for (int i = 0; i < top.size(); i++) {
            Player p   = top.get(i);
            double sc  = scorer.score(p);

            Label rank = new Label(String.format("%2d.", i + 1));
            rank.setMinWidth(22);
            rank.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:10px;");

            Label name = new Label(p.name != null ? p.name : "?");
            name.setMinWidth(170);
            name.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;");

            Label info = new Label(playerInfo(p));
            info.setMinWidth(160);
            info.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;");

            double ratio = maxSc > 0 ? Math.max(0, sc) / maxSc : 0;
            Region bar = new Region();
            bar.setPrefHeight(5);
            bar.setPrefWidth(Math.max(2, 220 * ratio));
            bar.setMinWidth(2);
            bar.setStyle("-fx-background-color:" + Styles.scoreColor(sc) + ";-fx-background-radius:2;");

            Label scoreLbl = new Label(String.format("%.0f", sc));
            scoreLbl.setMinWidth(44);
            scoreLbl.setStyle("-fx-text-fill:" + Styles.scoreColor(sc)
                    + ";-fx-font-size:11px;-fx-font-weight:bold;");

            HBox row = new HBox(8, rank, name, info, bar, scoreLbl);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(2, 4, 2, 4));
            row.setStyle("-fx-background-radius:4;");
            row.setOnMouseEntered(e -> row.setStyle("-fx-background-color:" + Theme.BG_PRIMARY + ";-fx-background-radius:4;"));
            row.setOnMouseExited( e -> row.setStyle("-fx-background-radius:4;"));
            topPlayersBox.getChildren().add(row);
        }
    }

    // ─── Graphes salaires ─────────────────────────────────────────────────────────

    private void refreshSalaries(List<Player> players, List<StaffMember> staff) {
        long playersWeekly = players.stream()
                .filter(p -> p.wages != null && p.wages > 0)
                .mapToLong(p -> p.wages).sum();
        List<StaffMember> myStaff = staff.stream()
                .filter(s -> "MON CLUB".equals(s.source)).collect(Collectors.toList());
        long staffWeekly = myStaff.stream().mapToLong(s -> parseWages(s.wages)).sum();

        long playersAnnual = playersWeekly * 52;
        long staffAnnual   = staffWeekly   * 52;
        long totalAnnual   = playersAnnual + staffAnnual;

        salPlayersVal.setText(fmtM(playersAnnual));
        salStaffVal  .setText(fmtM(staffAnnual));
        salTotalVal  .setText(fmtM(totalAnnual));

        // Distribution des salaires joueurs (£/sem.)
        String[] brackets = {"< 1k", "1–5k", "5–10k", "10–25k", "25–50k", "> 50k"};
        long[]   bcCounts  = new long[6];
        for (Player p : players) {
            if (p.wages == null || p.wages <= 0) continue;
            int i;
            if      (p.wages < 1_000)  i = 0;
            else if (p.wages < 5_000)  i = 1;
            else if (p.wages < 10_000) i = 2;
            else if (p.wages < 25_000) i = 3;
            else if (p.wages < 50_000) i = 4;
            else                       i = 5;
            bcCounts[i]++;
        }
        salDistChart.getData().setAll(series(brackets, bcCounts));

        // Masse par équipe (joueurs) + Staff (k£/an)
        Map<String, Long> teamMap = new LinkedHashMap<>();
        for (Player p : players) {
            if (p.wages == null || p.wages <= 0) continue;
            String key = p.team != null ? p.team : "Scouting";
            teamMap.merge(key, (long) p.wages * 52 / 1000, Long::sum);
        }
        if (staffAnnual > 0) teamMap.put("Staff", staffAnnual / 1000);
        if (teamMap.isEmpty()) { clearChart(salTeamChart); }
        else {
            XYChart.Series<String, Number> ts = new XYChart.Series<>();
            teamMap.forEach((k, v) -> ts.getData().add(new XYChart.Data<>(k, v)));
            salTeamChart.getData().setAll(ts);
        }

        // Top 15 salaires
        topSalairesBox.getChildren().clear();
        record Earner(String name, String info, long weekly) {}
        List<Earner> all = new ArrayList<>();
        for (Player p : players) {
            if (p.wages == null || p.wages <= 0) continue;
            String info = "";
            if (p.age  != null)  info += p.age + " ans";
            if (p.team != null)  info += (info.isEmpty() ? "" : " · ") + p.team;
            else if (p.club != null) info += (info.isEmpty() ? "" : " · ") + p.club;
            all.add(new Earner(p.name != null ? p.name : "?", info, p.wages));
        }
        for (StaffMember s : myStaff) {
            long w = parseWages(s.wages);
            if (w <= 0) continue;
            String info = s.role != null ? s.roleDisplay() : "Staff";
            all.add(new Earner(s.name != null ? s.name : "?", info, w));
        }
        List<Earner> top = all.stream()
                .sorted(Comparator.comparingLong(e -> -e.weekly()))
                .limit(15).collect(Collectors.toList());
        if (top.isEmpty()) return;

        long maxWeekly = top.get(0).weekly();
        for (int i = 0; i < top.size(); i++) {
            Earner e      = top.get(i);
            long annual   = e.weekly() * 52;
            double pct    = totalAnnual > 0 ? (annual * 100.0 / totalAnnual) : 0;

            Label rank = new Label(String.format("%2d.", i + 1));
            rank.setMinWidth(22);
            rank.setStyle("-fx-text-fill:" + Theme.TEXT_MUTED + ";-fx-font-size:10px;");

            Label name = new Label(e.name());
            name.setMinWidth(170);
            name.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;");

            Label info = new Label(e.info());
            info.setMinWidth(150);
            info.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;");

            double ratio = maxWeekly > 0 ? (double) e.weekly() / maxWeekly : 0;
            Region bar = new Region();
            bar.setPrefHeight(5);
            bar.setPrefWidth(Math.max(2, 160 * ratio));
            bar.setMinWidth(2);
            bar.setStyle("-fx-background-color:" + Theme.ACCENT + ";-fx-background-radius:2;");

            Label wageLbl = new Label(String.format("%.0f k£/an", annual / 1000.0));
            wageLbl.setMinWidth(72);
            wageLbl.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-size:11px;-fx-font-weight:bold;");

            Label pctLbl = new Label(String.format("%.1f%%", pct));
            pctLbl.setMinWidth(40);
            pctLbl.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;");

            HBox row = new HBox(8, rank, name, info, bar, wageLbl, pctLbl);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(2, 4, 2, 4));
            row.setStyle("-fx-background-radius:4;");
            row.setOnMouseEntered(ev -> row.setStyle("-fx-background-color:" + Theme.BG_PRIMARY + ";-fx-background-radius:4;"));
            row.setOnMouseExited( ev -> row.setStyle("-fx-background-radius:4;"));
            topSalairesBox.getChildren().add(row);
        }
    }

    private static long parseWages(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        String digits = raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return 0;
        try { return Long.parseLong(digits); }
        catch (NumberFormatException e) { return 0; }
    }

    private static String fmtM(long annual) {
        if (annual <= 0) return "—";
        double m = annual / 1_000_000.0;
        if (m >= 1.0) return String.format("%.2f M£", m);
        return String.format("%.0f k£", annual / 1000.0);
    }

    // ─── Helpers constructeurs ────────────────────────────────────────────────────

    private static BarChart<String, Number> makeBarChart(String title, boolean rotateLabels) {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis   yAxis = new NumberAxis();
        if (rotateLabels) xAxis.setTickLabelRotation(-40);
        yAxis.setMinorTickVisible(false);
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setTitle(title);
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setBarGap(3);
        chart.setCategoryGap(8);
        chart.setPrefHeight(230);
        chart.setMaxWidth(Double.MAX_VALUE);
        chart.getStylesheets().add(chartCss());
        chart.setStyle("-fx-background-color:transparent;");
        return chart;
    }

    private static VBox chartCard(BarChart<String, Number> chart) {
        VBox card = new VBox(chart);
        card.setStyle("-fx-background-color:" + Theme.BG_ELEVATED
                + ";-fx-border-color:transparent"
                + ";-fx-border-radius:10;-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);");
        card.setPadding(new Insets(6));
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private static HBox chartRow(Node left, Node right) {
        HBox row = new HBox(10, left, right);
        HBox.setHgrow(left,  Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);
        return row;
    }

    private static Label kpiVal() {
        Label l = new Label("—");
        l.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE + ";-fx-font-size:28px;-fx-font-weight:bold;");
        return l;
    }

    private static VBox kpiCard(Label valueLabel, String subtitle) {
        Label sub = new Label(subtitle.toUpperCase());
        sub.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:10px;-fx-font-weight:bold;");
        VBox card = new VBox(2, valueLabel, sub);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(14, 20, 14, 20));
        card.setStyle("-fx-background-color:" + Theme.BG_ELEVATED
                + ";-fx-border-color:transparent"
                + ";-fx-border-radius:10;-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);");
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    // ─── Helpers données ──────────────────────────────────────────────────────────

    private static XYChart.Series<String, Number> series(String[] keys, long[] vals) {
        XYChart.Series<String, Number> s = new XYChart.Series<>();
        for (int i = 0; i < keys.length; i++)
            s.getData().add(new XYChart.Data<>(keys[i], vals[i]));
        return s;
    }

    private static void clearChart(BarChart<?, ?> chart) { chart.getData().clear(); }

    private static double mean(Integer... vals) {
        return Arrays.stream(vals).filter(Objects::nonNull).mapToInt(i -> i).average().orElse(0);
    }

    private static double avg(List<Player> players, Function<Player, Double> fn) {
        return players.stream().mapToDouble(fn::apply).filter(d -> d > 0).average().orElse(0);
    }

    private static double r1(double d) { return Math.round(d * 10.0) / 10.0; }

    private static String playerInfo(Player p) {
        List<String> parts = new ArrayList<>();
        if (p.age  != null) parts.add(p.age + " ans");
        if (p.team != null) parts.add(p.team);
        else if (p.club != null) parts.add(p.club);
        return String.join(" · ", parts);
    }

    // ─── CSS dark theme pour les charts ──────────────────────────────────────────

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
            ".chart-legend{-fx-background-color:transparent;}" +
            ".chart-legend-item{-fx-text-fill:" + Theme.TEXT_SECONDARY + ";}" +
            ".default-color0.chart-bar{-fx-bar-fill:" + Theme.ACCENT + ";}" +
            ".default-color1.chart-bar{-fx-bar-fill:" + Theme.RATING_EXCELLENT_BORDER + ";}" +
            ".default-color2.chart-bar{-fx-bar-fill:" + Theme.RATING_BON_BORDER + ";}" +
            ".default-color3.chart-bar{-fx-bar-fill:" + Theme.RATING_PASSABLE_BORDER + ";}" +
            ".default-color4.chart-bar{-fx-bar-fill:" + Theme.RATING_MAUVAIS_BORDER + ";}";
        return "data:text/css;base64," +
            Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
    }
}

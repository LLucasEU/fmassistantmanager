package com.fm.assman.view;

import com.fm.assman.ui.Theme;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Page « Wiki » : rend le guide markdown ({@code /wiki/guide.md}) dans le thème de
 * l'application — chaque section {@code ## } devient une tuile élevée, avec un mini
 * moteur de rendu markdown (titres, paragraphes, listes, tableaux, blocs de code,
 * citations, gras/code/liens en ligne).
 */
public class WikiView {

    private static final double MAX_W = 1040;   // largeur de lecture confortable

    public Node build() {
        VBox content = new VBox(16);
        content.setPadding(new Insets(20, 24, 32, 24));
        content.setMaxWidth(MAX_W);
        content.setFillWidth(true);

        List<String> lines = readGuide();
        renderDocument(lines, content);

        StackPane centerer = new StackPane(content);
        centerer.setAlignment(Pos.TOP_CENTER);
        centerer.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";");

        ScrollPane scroll = new ScrollPane(centerer);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";-fx-background:" + Theme.BG_WINDOW
                + ";-fx-border-color:transparent;");
        scroll.getStylesheets().add("data:text/css;base64," + java.util.Base64.getEncoder().encodeToString((
                ".scroll-pane>.viewport{-fx-background-color:" + Theme.BG_WINDOW + ";}" +
                ".scroll-bar:vertical{-fx-background-color:transparent;}" +
                ".scroll-bar:vertical .track{-fx-background-color:transparent;}" +
                ".scroll-bar:vertical .thumb{-fx-background-color:rgba(255,255,255,0.14);-fx-background-radius:4;}"
                ).getBytes(StandardCharsets.UTF_8)));
        return scroll;
    }

    // ─── Lecture du markdown ───────────────────────────────────────────────────────

    private List<String> readGuide() {
        List<String> out = new ArrayList<>();
        InputStream is = getClass().getResourceAsStream("/wiki/guide.md");
        if (is == null) { out.add("# Guide introuvable"); return out; }
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String l;
            while ((l = br.readLine()) != null) out.add(l);
        } catch (Exception e) {
            out.add("# Erreur de lecture du guide");
        }
        return out;
    }

    // ─── Découpage en hero + sections (tuiles) ─────────────────────────────────────

    private void renderDocument(List<String> lines, VBox content) {
        int i = 0;
        // Préambule : titre H1 + sous-titre en italique avant la 1ère section ##.
        String h1 = null, subtitle = null;
        while (i < lines.size() && !lines.get(i).startsWith("## ")) {
            String l = lines.get(i).trim();
            if (l.startsWith("# "))        h1 = l.substring(2).trim();
            else if (l.startsWith("*") && l.endsWith("*") && l.length() > 2)
                subtitle = l.substring(1, l.length() - 1).trim();
            i++;
        }
        if (h1 != null) content.getChildren().add(buildHero(h1, subtitle));

        // Sections ## → tuiles.
        while (i < lines.size()) {
            if (!lines.get(i).startsWith("## ")) { i++; continue; }
            String title = stripAnchor(lines.get(i).substring(3).trim());
            int j = i + 1;
            List<String> body = new ArrayList<>();
            while (j < lines.size() && !lines.get(j).startsWith("## ")) { body.add(lines.get(j)); j++; }
            i = j;
            if (title.equalsIgnoreCase("Table des matières")) continue;   // navigation : inutile en tuiles
            content.getChildren().add(buildTile(title, body));
        }
    }

    private Node buildHero(String title, String subtitle) {
        Label t = new Label(title);
        t.setWrapText(true);
        t.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE + ";-fx-font-size:24px;-fx-font-weight:bold;");
        VBox box = new VBox(6, t);
        if (subtitle != null) {
            Label s = new Label(subtitle);
            s.setWrapText(true);
            s.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:12px;-fx-font-style:italic;");
            box.getChildren().add(s);
        }
        box.setPadding(new Insets(20, 22, 20, 22));
        box.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:12;"
                + "-fx-border-color:" + Theme.ACCENT + "55;-fx-border-width:0 0 0 3;-fx-border-radius:12;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),12,0,0,3);");
        return box;
    }

    private Node buildTile(String title, List<String> body) {
        Rectangle bar = new Rectangle(4, 18);
        bar.setArcWidth(4); bar.setArcHeight(4);
        bar.setFill(javafx.scene.paint.Color.web(Theme.ACCENT));
        Label t = new Label(title);
        t.setWrapText(true);
        t.setStyle("-fx-text-fill:" + Theme.TEXT_WHITE + ";-fx-font-size:16px;-fx-font-weight:bold;");
        HBox titleRow = new HBox(8, bar, t);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        VBox inner = new VBox(8);
        renderBlocks(body, inner);

        VBox tile = new VBox(12, titleRow, inner);
        tile.setPadding(new Insets(16, 18, 18, 18));
        tile.setStyle("-fx-background-color:" + Theme.BG_ELEVATED + ";-fx-background-radius:10;"
                + "-fx-effect:dropshadow(gaussian,rgba(0,0,0,0.30),10,0,0,2);");
        return tile;
    }

    // ─── Rendu des blocs d'une section ─────────────────────────────────────────────

    private void renderBlocks(List<String> lines, VBox out) {
        int i = 0;
        while (i < lines.size()) {
            String raw = lines.get(i);
            String l = raw.trim();

            if (l.isEmpty()) { i++; continue; }

            if (l.startsWith("```")) {                       // bloc de code
                List<String> code = new ArrayList<>();
                i++;
                while (i < lines.size() && !lines.get(i).trim().startsWith("```")) { code.add(lines.get(i)); i++; }
                i++;   // ligne ``` de fin
                out.getChildren().add(buildCodeBlock(code));
                continue;
            }
            if (l.startsWith("|")) {                         // tableau
                List<String> rows = new ArrayList<>();
                while (i < lines.size() && lines.get(i).trim().startsWith("|")) { rows.add(lines.get(i).trim()); i++; }
                Node table = buildTable(rows);
                if (table != null) out.getChildren().add(table);
                continue;
            }
            if (l.startsWith("> ")) {                         // citation
                List<String> quote = new ArrayList<>();
                while (i < lines.size() && lines.get(i).trim().startsWith(">")) {
                    quote.add(lines.get(i).trim().replaceFirst("^>\\s?", "")); i++;
                }
                out.getChildren().add(buildQuote(quote));
                continue;
            }
            if (l.startsWith("#### ")) { out.getChildren().add(subHeading(stripAnchor(l.substring(5).trim()), 12)); i++; continue; }
            if (l.startsWith("### "))  { out.getChildren().add(subHeading(stripAnchor(l.substring(4).trim()), 13)); i++; continue; }
            if (l.equals("---")) { i++; continue; }          // séparateur (tuiles déjà séparées)

            if (isListItem(l)) {                             // liste (à puces ou numérotée)
                VBox list = new VBox(4);
                while (i < lines.size() && isListItem(lines.get(i).trim())) {
                    list.getChildren().add(buildListItem(lines.get(i).trim()));
                    i++;
                }
                out.getChildren().add(list);
                continue;
            }

            // paragraphe : agrège les lignes de texte consécutives
            StringBuilder para = new StringBuilder(l);
            i++;
            while (i < lines.size()) {
                String n = lines.get(i).trim();
                if (n.isEmpty() || n.startsWith("|") || n.startsWith("```") || n.startsWith(">")
                        || n.startsWith("#") || isListItem(n) || n.equals("---")) break;
                para.append(' ').append(n);
                i++;
            }
            out.getChildren().add(inline(para.toString(), Theme.TEXT_PRIMARY, 12.5));
        }
    }

    private Label subHeading(String text, double size) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.setStyle("-fx-text-fill:" + Theme.ACCENT + ";-fx-font-size:" + size + "px;-fx-font-weight:bold;"
                + "-fx-padding:6 0 0 0;");
        return l;
    }

    private static boolean isListItem(String l) {
        return l.startsWith("- ") || l.startsWith("* ") || l.matches("^\\d+\\.\\s.*");
    }

    private Node buildListItem(String l) {
        String text;
        String bulletChar = "•";
        if (l.matches("^\\d+\\.\\s.*")) {
            int dot = l.indexOf('.');
            bulletChar = l.substring(0, dot + 1);
            text = l.substring(dot + 1).trim();
        } else {
            text = l.replaceFirst("^[-*]\\s+", "");
        }
        // cases à cocher de la checklist
        text = text.replaceFirst("^\\[ \\]\\s*", "").replaceFirst("^\\[x\\]\\s*", "");
        Label bullet = new Label(bulletChar);
        bullet.setMinWidth(bulletChar.length() > 1 ? 22 : 12);
        bullet.setStyle("-fx-text-fill:" + Theme.ACCENT + ";-fx-font-size:12.5px;-fx-font-weight:bold;");
        TextFlow flow = inline(text, Theme.TEXT_PRIMARY, 12.5);
        HBox row = new HBox(6, bullet, flow);
        row.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(flow, Priority.ALWAYS);
        return row;
    }

    private Node buildQuote(List<String> lines) {
        VBox box = new VBox(4);
        for (String l : lines) box.getChildren().add(inline(l, Theme.TEXT_PRIMARY, 12.5));
        box.setPadding(new Insets(8, 12, 8, 14));
        box.setStyle("-fx-background-color:" + Theme.ACCENT + "14;-fx-background-radius:6;"
                + "-fx-border-color:" + Theme.ACCENT + ";-fx-border-width:0 0 0 3;-fx-border-radius:6;");
        return box;
    }

    private Node buildCodeBlock(List<String> code) {
        Label l = new Label(String.join("\n", code));
        l.setStyle("-fx-text-fill:" + Theme.TEXT_PRIMARY + ";-fx-font-family:'monospace';-fx-font-size:11.5px;");
        l.setWrapText(false);
        VBox box = new VBox(l);
        box.setPadding(new Insets(10, 12, 10, 12));
        box.setMaxWidth(Double.MAX_VALUE);
        box.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";-fx-background-radius:6;"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-radius:6;-fx-border-width:1;");
        return box;
    }

    // ─── Tableaux ──────────────────────────────────────────────────────────────────

    private Node buildTable(List<String> rows) {
        if (rows.size() < 2) return null;
        List<String[]> cells = new ArrayList<>();
        for (String r : rows) {
            String trimmed = r.replaceAll("^\\|", "").replaceAll("\\|$", "");
            cells.add(trimmed.split("\\|", -1));
        }
        // rows.get(1) = séparateur |---|---| → ignoré
        String[] header = cells.get(0);
        int n = header.length;

        GridPane g = new GridPane();
        g.setMaxWidth(Double.MAX_VALUE);
        for (int c = 0; c < n; c++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setFillWidth(true);
            if (c == 0 && n == 2) { cc.setMinWidth(120); cc.setPrefWidth(200); cc.setHgrow(Priority.NEVER); }
            else                  { cc.setMinWidth(40);  cc.setHgrow(Priority.ALWAYS); }
            g.getColumnConstraints().add(cc);
        }

        int rowIdx = 0;
        // en-tête
        for (int c = 0; c < n; c++) g.add(headerCell(header[c].trim(), c, n), c, rowIdx);
        rowIdx++;
        // données (en sautant la ligne séparatrice index 1)
        for (int r = 2; r < cells.size(); r++) {
            String[] row = cells.get(r);
            for (int c = 0; c < n; c++) {
                String val = c < row.length ? row[c].trim() : "";
                g.add(dataCell(val, c, n), c, rowIdx);
            }
            rowIdx++;
        }
        return g;
    }

    private Node headerCell(String text, int col, int n) {
        TextFlow flow = inline(text, Theme.TEXT_SECONDARY, 11);
        for (Node t : flow.getChildren())
            t.setStyle(t.getStyle() + "-fx-font-weight:bold;");
        StackPane cell = new StackPane(flow);
        cell.setAlignment(col == 0 || n == 2 ? Pos.CENTER_LEFT : Pos.CENTER);
        cell.setMaxWidth(Double.MAX_VALUE);
        cell.setPadding(new Insets(6, 10, 6, 10));
        cell.setStyle("-fx-background-color:" + Theme.BG_WINDOW + ";"
                + "-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");
        return cell;
    }

    private Node dataCell(String text, int col, int n) {
        TextFlow flow = inline(text, Theme.TEXT_PRIMARY, 11.5);
        StackPane cell = new StackPane(flow);
        cell.setAlignment(col == 0 || n == 2 ? Pos.CENTER_LEFT : Pos.CENTER);
        cell.setMaxWidth(Double.MAX_VALUE);
        cell.setPadding(new Insets(6, 10, 6, 10));
        cell.setStyle("-fx-border-color:" + Theme.BORDER + ";-fx-border-width:0 0 1 0;");
        return cell;
    }

    // ─── Rendu en ligne (gras / code / liens) ──────────────────────────────────────

    private TextFlow inline(String s, String color, double size) {
        TextFlow tf = new TextFlow();
        tf.setLineSpacing(2);
        tf.setMaxWidth(Double.MAX_VALUE);
        StringBuilder buf = new StringBuilder();
        boolean bold = false, code = false;
        int i = 0;
        while (i < s.length()) {
            if (s.startsWith("**", i)) { flush(tf, buf, bold, code, color, size); bold = !bold; i += 2; continue; }
            char c = s.charAt(i);
            if (c == '`') { flush(tf, buf, bold, code, color, size); code = !code; i++; continue; }
            if (c == '[' && !code) {
                int close = s.indexOf(']', i);
                if (close > i && close + 1 < s.length() && s.charAt(close + 1) == '(') {
                    int end = s.indexOf(')', close + 1);
                    if (end > close) {
                        flush(tf, buf, bold, code, color, size);
                        Text t = new Text(s.substring(i + 1, close));
                        t.setStyle("-fx-fill:" + Theme.ACCENT + ";-fx-font-size:" + size + "px;");
                        tf.getChildren().add(t);
                        i = end + 1;
                        continue;
                    }
                }
            }
            buf.append(c);
            i++;
        }
        flush(tf, buf, bold, code, color, size);
        return tf;
    }

    private static void flush(TextFlow tf, StringBuilder buf, boolean bold, boolean code, String color, double size) {
        if (buf.length() == 0) return;
        Text t = new Text(buf.toString());
        String style = "-fx-fill:" + (code ? Theme.ACCENT : color) + ";-fx-font-size:" + size + "px;";
        if (bold) style += "-fx-font-weight:bold;";
        if (code) style += "-fx-font-family:'monospace';";
        t.setStyle(style);
        tf.getChildren().add(t);
        buf.setLength(0);
    }

    private static String stripAnchor(String s) {
        return s.replaceAll("\\s*\\{#[^}]*}", "").trim();
    }
}

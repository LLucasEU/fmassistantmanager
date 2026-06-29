package com.fm.assman.view;

import com.fm.assman.entities.Player;
import com.fm.assman.services.LineupService;
import com.fm.assman.ui.Theme;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;

/**
 * Info-bulle affichée au survol du badge de poste : un mini-terrain vertical
 * (même rendu que l'aperçu des compositions) avec la note du joueur à chaque
 * poste, colorée. Gauche = G, droite = D ; haut = attaque, bas = gardien.
 */
final class PosTooltip {

    private PosTooltip() {}

    // Un seul Popup réutilisé : créer un Popup par badge à chaque rafraîchissement
    // de cellule rendait le scroll des tables très lent.
    private static final Popup SHARED_POP = new Popup();
    static { SHARED_POP.setAutoHide(false); }

    /** Attache l'info-bulle au survol du nœud {@code badge}, affichée juste au-dessus. */
    static void attach(Node badge, Player p, LineupService lineups) {
        badge.setOnMouseEntered(e -> {
            SHARED_POP.getContent().setAll(buildPanel(p));
            Bounds b = badge.localToScreen(badge.getBoundsInLocal());
            if (b == null) return;
            SHARED_POP.show(badge, b.getMinX(), b.getMinY());
            SHARED_POP.setY(b.getMinY() - SHARED_POP.getHeight() - 4);   // juste au-dessus
        });
        badge.setOnMouseExited(e -> SHARED_POP.hide());
    }

    private static VBox buildPanel(Player p) {
        VBox panel = new VBox(buildPitch(p, 150, 200));
        panel.setPadding(new Insets(6));
        panel.setStyle("-fx-background-color: " + Theme.BG_POPUP + "; -fx-background-radius: 8;"
                + "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 1; -fx-border-radius: 8;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.6), 16, 0, 0, 5);");
        return panel;
    }

    /** Mini-terrain vertical avec un badge de note par poste (seuls les postes &gt; 1 sont affichés). */
    private static StackPane buildPitch(Player p, double W, double H) {
        Canvas canvas = OnzeView.drawPitchCanvas(W, H);

        Pane posLayer = new Pane();
        posLayer.setPrefSize(W, H);
        posLayer.setMouseTransparent(true);

        // x : 0 = gauche → 1 = droite ; y : 0 = haut (attaque) → 1 = bas (GB)
        Object[][] positions = {
            {"BU",  p.striker,             0.50, 0.10},
            {"AG",  p.attackingMidLeft,    0.16, 0.26},
            {"MOC", p.attackingMidCenter,  0.50, 0.27},
            {"AD",  p.attackingMidRight,   0.84, 0.26},
            {"MG",  p.midfielderLeft,      0.12, 0.46},
            {"MC",  p.midfielderCenter,    0.50, 0.46},
            {"MD",  p.midfielderRight,     0.88, 0.46},
            {"MDC", p.defensiveMidfielder, 0.50, 0.60},
            {"DLG", p.wingbackLeft,        0.11, 0.71},
            {"DG",  p.defenderLeft,        0.30, 0.75},
            {"DC",  p.defenderCenter,      0.50, 0.75},
            {"DD",  p.defenderRight,       0.70, 0.75},
            {"DLD", p.wingbackRight,       0.89, 0.71},
            {"GB",  p.goalKeeper,          0.50, 0.91},
        };
        double badgeW = 26;

        for (Object[] pos : positions) {
            String  lbl  = (String)  pos[0];
            Integer val  = (Integer) pos[1];
            double  xRel = (double)  pos[2];
            double  yRel = (double)  pos[3];
            if (val == null || val <= 1) continue;

            Label posLbl = new Label(lbl);
            posLbl.setStyle("-fx-font-size: 6px; -fx-font-weight: bold; -fx-text-fill: " + Theme.TEXT_PRIMARY + ";");
            posLbl.setMinWidth(badgeW); posLbl.setAlignment(Pos.CENTER);

            Label valLbl = new Label(String.valueOf(val));
            valLbl.setStyle("-fx-font-size: 9px; -fx-font-weight: bold; -fx-text-fill: " + noteColor(val) + ";");
            valLbl.setMinWidth(badgeW); valLbl.setAlignment(Pos.CENTER);

            VBox badge = new VBox(0, posLbl, valLbl);
            badge.setAlignment(Pos.CENTER);
            badge.setPrefWidth(badgeW);
            badge.setPadding(new Insets(1, 2, 1, 2));
            badge.setStyle("-fx-background-color: " + noteBg(val) + "; -fx-background-radius: 4;"
                    + "-fx-border-color: " + noteColor(val) + "; -fx-border-radius: 4; -fx-border-width: 1;");
            badge.setLayoutX(xRel * W - badgeW / 2);
            badge.setLayoutY(yRel * H - 11);
            posLayer.getChildren().add(badge);
        }

        StackPane pitch = new StackPane(canvas, posLayer);
        pitch.setAlignment(Pos.TOP_LEFT);
        pitch.setPrefSize(W, H); pitch.setMaxSize(W, H);
        return pitch;
    }

    /** Couleur de la note d'un poste : vert foncé réservé à 20, sinon lime · orange · rouge. */
    private static String noteColor(int v) {
        if (v >= 20) return Theme.RATING_EXCELLENT_BORDER;   // vert foncé : uniquement 20
        if (v >= 15) return Theme.RATING_BON_BORDER;         // lime
        if (v >= 10) return Theme.RATING_PASSABLE_BORDER;    // orange
        return Theme.RATING_MAUVAIS_BORDER;                  // rouge
    }

    private static String noteBg(int v) {
        if (v >= 20) return Theme.RATING_EXCELLENT_BG;
        if (v >= 15) return Theme.RATING_BON_BG;
        if (v >= 10) return Theme.RATING_PASSABLE_BG;
        return Theme.RATING_MAUVAIS_BG;
    }
}

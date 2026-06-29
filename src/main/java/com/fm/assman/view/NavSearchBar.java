package com.fm.assman.view;

import com.fm.assman.controller.TabContext;
import com.fm.assman.entities.Player;
import com.fm.assman.entities.StaffMember;
import com.fm.assman.ui.Theme;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.*;
import javafx.stage.Popup;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Barre de navigation globale avec recherche omnisearch (joueurs, staff, clubs). */
public class NavSearchBar {

    private static final int MAX_PLAYERS = 6;
    private static final int MAX_STAFF   = 4;

    /** Nom de l'équipe détecté, affiché à gauche à côté du titre. */
    private final Label teamLabel = new Label();

    /** Logo de mon club (img/clubs/mine.png), affiché à gauche du nom d'équipe. */
    private final javafx.scene.image.ImageView clubLogo = buildClubLogo();

    private static javafx.scene.image.ImageView buildClubLogo() {
        javafx.scene.image.ImageView iv = new javafx.scene.image.ImageView();
        iv.setImage(loadClubLogoImage());
        iv.setFitHeight(38);
        iv.setPreserveRatio(true);
        iv.setSmooth(true);
        return iv;
    }

    /** 1) logo importé (cache) ; 2) repli sur le logo bundle {@code mine.png}. */
    private static javafx.scene.image.Image loadClubLogoImage() {
        try {
            java.io.File f = java.nio.file.Path.of(
                    System.getProperty("user.home"), ".fm-assman", "club-logo.png").toFile();
            if (f.exists()) return new javafx.scene.image.Image(f.toURI().toString());
        } catch (Exception ignored) {}
        var is = NavSearchBar.class.getResourceAsStream("/img/clubs/mine.png");
        if (is != null) {
            try (is) { return new javafx.scene.image.Image(is); } catch (Exception ignored) {}
        }
        return null;
    }

    /** Recharge le logo du club (après import/suppression) sans redémarrer l'app. */
    public void refreshClubLogo() {
        clubLogo.setImage(loadClubLogoImage());
    }

    private javafx.scene.control.Tooltip clubLogoTip;

    /** Logo de mon club depuis le dossier importé (par id) ; repli sur mine.png. Tooltip = nom. */
    public void setClubLogoId(String clubId, String clubName) {
        javafx.scene.image.Image img = com.fm.assman.services.ClubLogos.logo(clubId);
        clubLogo.setImage(img != null ? img : loadClubLogoImage());
        if (clubLogoTip == null) {
            clubLogoTip = new javafx.scene.control.Tooltip();
            clubLogoTip.setShowDelay(javafx.util.Duration.millis(250));
            javafx.scene.control.Tooltip.install(clubLogo, clubLogoTip);
        }
        clubLogoTip.setText(clubName != null ? clubName : "");
    }

    /** Met à jour le nom de l'équipe affiché ({@code null}/vide = masqué). */
    public void setTeamName(String name) {
        boolean show = name != null && !name.isBlank();
        teamLabel.setText(show ? name : "");
        teamLabel.setVisible(show);
        teamLabel.setManaged(show);
    }

    public Region build(
            FilterBarView            filterView,
            Supplier<List<Player>>   playersSupplier,
            Function<Player, String> playerOrigin,
            BiConsumer<Player, String> onPlayerOpen,
            Supplier<List<StaffMember>> staffSupplier,
            Supplier<TabContext>     ctxSupplier,
            javafx.scene.Node        rightNode) {

        TextField searchField = new TextField();
        searchField.setPromptText("Rechercher un joueur, un club…");
        searchField.setPrefWidth(360);
        searchField.setStyle(
                "-fx-background-color: " + Theme.BG_ELEVATED + ";"
                + "-fx-text-fill: " + Theme.ACCENT + ";"
                + "-fx-prompt-text-fill: " + Theme.TEXT_SECONDARY + ";"
                + "-fx-border-color: transparent;"
                + "-fx-border-radius: 6; -fx-background-radius: 6;"
                + "-fx-padding: 6 12 6 12; -fx-font-size: 14px; -fx-font-weight: bold;");

        searchField.textProperty().bindBidirectional(filterView.searchTextProperty());

        Popup dropdown = new Popup();
        dropdown.setAutoHide(true);

        VBox dropBox = new VBox(0);
        dropBox.setStyle(
                "-fx-background-color: " + Theme.BG_ELEVATED + ";"
                + "-fx-border-color: " + Theme.BORDER + ";"
                + "-fx-border-radius: 8; -fx-background-radius: 8;"
                + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.70), 20, 0, 0, 6);");
        dropBox.setMinWidth(400);
        dropdown.getContent().add(dropBox);

        searchField.textProperty().addListener((obs, ov, nv) -> {
            String q = nv == null ? "" : nv.trim();
            if (q.length() < 2) {
                dropdown.hide();
                return;
            }
            String lower = q.toLowerCase();

            List<Player>      players = playersSupplier.get();
            List<StaffMember> staff   = staffSupplier.get();

            List<Player> matchPlayers = players.stream()
                    .filter(p -> (p.name != null && p.name.toLowerCase().contains(lower))
                              || (p.club != null && p.club.toLowerCase().contains(lower)))
                    .limit(MAX_PLAYERS)
                    .toList();

            List<StaffMember> matchStaff = staff.stream()
                    .filter(s -> s.name != null && s.name.toLowerCase().contains(lower))
                    .limit(MAX_STAFF)
                    .toList();

            dropBox.getChildren().clear();

            if (matchPlayers.isEmpty() && matchStaff.isEmpty()) {
                Label none = new Label("Aucun résultat");
                none.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED
                        + "; -fx-padding: 10 14 10 14; -fx-font-size: 12px;");
                dropBox.getChildren().add(none);
            } else {
                if (!matchPlayers.isEmpty()) {
                    dropBox.getChildren().add(sectionHeader("Joueurs"));
                    for (Player p : matchPlayers)
                        dropBox.getChildren().add(playerRow(p, dropdown,
                                playerOrigin != null ? playerOrigin.apply(p) : null, onPlayerOpen));
                }
                if (!matchStaff.isEmpty()) {
                    dropBox.getChildren().add(sectionHeader("Staff"));
                    for (StaffMember s : matchStaff)
                        dropBox.getChildren().add(staffRow(s));
                }
            }

            if (searchField.getScene() == null || searchField.getScene().getWindow() == null) return;
            var b = searchField.localToScreen(searchField.getBoundsInLocal());
            if (b != null) dropdown.show(searchField.getScene().getWindow(), b.getMinX(), b.getMaxY() + 4);
        });

        Label title = new Label("FM ASSISTANT MANAGER");
        title.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: " + Theme.TEXT_WHITE + ";");

        Region sep = new Region();
        sep.setMinWidth(1); sep.setPrefWidth(1); sep.setMaxWidth(1);
        sep.setMinHeight(16); sep.setMaxHeight(16);
        sep.setStyle("-fx-background-color: " + Theme.BORDER + ";");

        teamLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: " + Theme.ACCENT + ";");
        teamLabel.setVisible(false); teamLabel.setManaged(false);
        sep.visibleProperty().bind(teamLabel.managedProperty());
        sep.managedProperty().bind(teamLabel.managedProperty());

        // Le logo suit le même affichage que le nom d'équipe.
        clubLogo.visibleProperty().bind(teamLabel.managedProperty());
        clubLogo.managedProperty().bind(teamLabel.managedProperty());

        HBox titleBox = new HBox(10, title, sep, clubLogo, teamLabel);
        titleBox.setAlignment(Pos.CENTER_LEFT);

        // Recherche centrée sur la fenêtre (StackPane) ; titre à gauche, contrôles à droite.
        searchField.setMaxWidth(360);
        StackPane bar = new StackPane(titleBox, rightNode, searchField);
        StackPane.setAlignment(titleBox,    Pos.CENTER_LEFT);
        StackPane.setAlignment(rightNode,   Pos.CENTER_RIGHT);
        StackPane.setAlignment(searchField, Pos.CENTER);
        bar.setPadding(new Insets(18, 16, 18, 16));
        bar.setStyle("-fx-background-color: " + Theme.BG_TOOLBAR + ";"
                + "-fx-border-color: " + Theme.BORDER + "; -fx-border-width: 0 0 1 0;");

        return bar;
    }

    private static Label sectionHeader(String text) {
        Label lbl = new Label(text.toUpperCase());
        lbl.setStyle("-fx-text-fill: " + Theme.TEXT_MUTED
                + "; -fx-font-size: 10px; -fx-font-weight: bold; -fx-padding: 8 14 3 14;");
        return lbl;
    }

    private static HBox playerRow(Player p, Popup parentDropdown, String origin,
                                  BiConsumer<Player, String> onPlayerOpen) {
        Label nameLbl = new Label(p.name != null ? p.name : "?");
        nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_WHITE
                + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        HBox.setHgrow(nameLbl, Priority.ALWAYS);

        String clubStr = p.club != null ? p.club : "";
        String ageStr  = p.age  != null ? "· " + p.age + " ans" : "";
        Label infoLbl = new Label(clubStr + (ageStr.isEmpty() ? "" : "  " + ageStr));
        infoLbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 11px;");

        HBox row = new HBox(10, nameLbl, infoLbl);
        if (origin != null) row.getChildren().add(originChip(origin));   // « Mon Club » / « Scouting »
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(6, 14, 6, 20));
        row.setStyle("-fx-cursor: hand;");

        row.setOnMouseEntered(e -> row.setStyle("-fx-cursor: hand; -fx-background-color: " + Theme.BG_PRIMARY + ";"));
        row.setOnMouseExited( e -> row.setStyle("-fx-cursor: hand;"));
        row.setOnMouseClicked(e -> {
            parentDropdown.hide();
            if (onPlayerOpen != null) onPlayerOpen.accept(p, origin);   // navigation vers l'écran
        });

        return row;
    }

    /** Petit badge coloré indiquant où le joueur a été trouvé (Mon Club = vert, Scouting = orange). */
    private static Label originChip(String origin) {
        String color = "Mon Club".equals(origin) ? Theme.GREEN : Theme.ORANGE;
        Label chip = new Label(origin);
        chip.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: " + color + ";"
                + "-fx-background-color: " + color + "22; -fx-border-color: " + color + "77;"
                + "-fx-border-width: 1; -fx-border-radius: 4; -fx-background-radius: 4; -fx-padding: 1 7 1 7;");
        return chip;
    }

    private static HBox staffRow(StaffMember s) {
        Label nameLbl = new Label(s.name != null ? s.name : "?");
        nameLbl.setStyle("-fx-text-fill: " + Theme.TEXT_WHITE
                + "; -fx-font-size: 12px; -fx-font-weight: bold;");
        HBox.setHgrow(nameLbl, Priority.ALWAYS);

        String roleStr = s.role != null ? s.roleDisplay() : "";
        String srcStr  = s.source != null ? "· " + s.source
                       : s.team   != null ? "· " + s.team : "";
        Label infoLbl = new Label(roleStr + (srcStr.isEmpty() ? "" : "  " + srcStr));
        infoLbl.setStyle("-fx-text-fill: " + Theme.TEXT_SECONDARY + "; -fx-font-size: 11px;");

        HBox row = new HBox(10, nameLbl, infoLbl);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(6, 14, 6, 20));

        return row;
    }
}

package com.fm.assman.controller;

import com.fm.assman.entities.Player;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.StackPane;

import javafx.beans.property.SimpleStringProperty;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * État isolé d'un onglet (Mon Club ou Scouting).
 *
 * <p>Chaque onglet possède sa propre instance, garantissant l'isolation complète
 * des listes de joueurs, des filtres, des compositions et des profils.</p>
 *
 * <p><b>Identité des joueurs :</b> la comparaison par référence ({@code ==}) est
 * intentionnellement utilisée pour la gestion des compositions, car un même objet
 * {@link Player} ne peut apparaître qu'une fois par équipe importée.</p>
 */
public class TabContext {

    /** Liste source de tous les joueurs chargés dans cet onglet. */
    public final ObservableList<Player> allPlayers = FXCollections.observableArrayList();

    /** Vue filtrée dérivée de {@link #allPlayers}, pilotée par la barre de filtres. */
    public FilteredList<Player> filtered;

    /** Tableau de joueurs affiché. */
    public TableView<Player> table;

    /** Colonne score — conservée pour piloter le tri par défaut après import. */
    public TableColumn<Player, Double> scoreCol;

    /** Colonne rating — pilote le tri par défaut après import (décroissant). */
    public TableColumn<Player, String> ratingCol;

    /** Gestionnaire des colonnes (visibilité, ordre, persistance) du tableau. */
    public com.fm.assman.view.ColumnManager columnManager;

    /** Label de statut (nombre de joueurs, erreurs d'import…). */
    public Label status;

    /** Clé de persistance disque (ex. {@code "club"}, {@code "scouting"}). */
    public String cacheKey;

    /** {@code true} pour l'onglet Mon Club (multi-équipes + Onze). */
    public boolean isClub = false;

    /** {@code true} : noms affichés au format compact « P. Nom » (vue agrandie). */
    public boolean compactNames = false;

    /** Filtre type actif : "Tous" | "Champ" | "GB" — pilote les colonnes de stats affichées. */
    public final SimpleStringProperty typeFilter = new SimpleStringProperty("Tous");

    /** Joueurs par équipe — peuplé uniquement dans Mon Club. */
    public final Map<String, List<Player>> teamPlayers = new LinkedHashMap<>();

    /** Profils calculés depuis les compositions : "CLE" | "SEC" | "DEV" | "GK". */
    public Map<Player, String> profiles = new HashMap<>();

    /**
     * Compositions des 4 matchs pour la formation active : nom du match
     * (H1/H2/E1/E2) → tableau de 11 joueurs. Les cases vides sont {@code null}.
     */
    public final Map<String, Player[]> squads = new LinkedHashMap<>();

    /**
     * Mémoire du placement par composition : nom de formation → compositions des
     * 4 matchs. Permet de retrouver l'agencement exact en revenant à une formation.
     */
    public final Map<String, Map<String, Player[]>> squadsByFormation = new LinkedHashMap<>();

    /** Conteneur stable de la vue Onze, mis à jour lors des rafraîchissements. */
    public StackPane onzeContainer;

    /** Met à jour le label de statut avec le nombre de joueurs filtrés / total. */
    public void refreshStatus() {
        int shown = filtered != null ? filtered.size() : 0;
        int total = allPlayers.size();
        if (total == 0) {
            status.setText("Aucun joueur importé");
        } else if (shown == total) {
            status.setText(total + " joueur(s) importé(s)");
        } else {
            status.setText(shown + " joueur(s) affiché(s)  sur  " + total + " importés");
        }
    }
}

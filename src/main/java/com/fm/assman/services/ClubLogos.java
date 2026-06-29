package com.fm.assman.services;

import com.fm.assman.ui.Theme;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Logos de clubs chargés depuis un dossier externe référencé (non copié), fichiers
 * nommés {@code <clubId>.png}. Accès direct id → fichier, décodage à taille réduite,
 * cache LRU borné, et mémorisation des ids absents pour éviter les accès disque répétés.
 */
public final class ClubLogos {

    private ClubLogos() {}

    /** Taille de décodage (px) ; les ImageView redimensionnent en dessous. */
    private static final int DECODE = 80;
    private static final int MAX_CACHE = 800;

    private static volatile String dir;   // dossier des logos, ou null

    private static final Map<String, Image> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(128, 0.75f, true) {
                @Override protected boolean removeEldestEntry(Map.Entry<String, Image> e) {
                    return size() > MAX_CACHE;
                }
            });
    private static final java.util.Set<String> MISSING = ConcurrentHashMap.newKeySet();

    /** Configure (ou change) le dossier des logos ; vide les caches. */
    public static void setDir(String d) {
        dir = (d != null && !d.isBlank()) ? d : null;
        CACHE.clear();
        MISSING.clear();
    }

    /** Image du logo pour un id, ou {@code null} si dossier non configuré / fichier absent. */
    public static Image logo(String clubId) {
        if (clubId == null || clubId.isBlank() || dir == null) return null;
        Image cached = CACHE.get(clubId);
        if (cached != null) return cached;
        if (MISSING.contains(clubId)) return null;
        File f = new File(dir, clubId + ".png");
        if (!f.isFile()) { MISSING.add(clubId); return null; }
        try {
            Image img = new Image(f.toURI().toString(), DECODE, DECODE, true, true, true); // background loading
            CACHE.put(clubId, img);
            return img;
        } catch (Exception e) {
            MISSING.add(clubId);
            return null;
        }
    }

    /** ImageView dimensionné du logo, ou {@code null} si indisponible. */
    public static ImageView view(String clubId, double size) {
        Image img = logo(clubId);
        if (img == null) return null;
        ImageView iv = new ImageView(img);
        iv.setFitWidth(size); iv.setFitHeight(size);
        iv.setPreserveRatio(true); iv.setSmooth(true);
        iv.setPickOnBounds(true);   // survol/tooltip déclenché sur toute la zone (pas seulement les pixels opaques)
        return iv;
    }

    /**
     * Nœud de cellule club : logo si dispo, sinon l'id en texte (ou « — »).
     * Un tooltip affiche le nom du club au survol.
     */
    public static Node cellNode(String clubId, String clubName, double size) {
        Node n = view(clubId, size);
        if (n == null) {
            Label l = new Label(clubId != null && !clubId.isBlank() ? clubId : "—");
            l.setStyle("-fx-text-fill:" + Theme.TEXT_SECONDARY + ";-fx-font-size:11px;");
            n = l;
        }
        installTooltip(n, clubName);
        return n;
    }

    /** Installe un tooltip « nom du club » sur un nœud (sans effet si nom vide). */
    public static void installTooltip(Node node, String clubName) {
        if (node == null || clubName == null || clubName.isBlank()) return;
        javafx.scene.control.Tooltip tip = new javafx.scene.control.Tooltip(clubName);
        tip.setShowDelay(javafx.util.Duration.millis(250));
        javafx.scene.control.Tooltip.install(node, tip);
    }
}

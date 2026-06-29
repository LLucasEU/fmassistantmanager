package com.fm.assman.services;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fm.assman.entities.Player;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Gère la persistance sur disque des exports FMRTE (TSV) et des compositions
 * d'équipe (JSON). Tous les fichiers sont stockés dans {@code ~/.fm-assman/}.
 *
 * <p>Les erreurs d'I/O sont silencieusement ignorées : l'application reste
 * fonctionnelle sans cache disque.</p>
 */
public final class CacheService {

    private static final Path CACHE_DIR = Path.of(System.getProperty("user.home"), ".fm-assman");

    private final ObjectMapper json;

    /** @param json instance partagée du mapper Jackson */
    public CacheService(ObjectMapper json) {
        this.json = json;
    }

    /**
     * Sauvegarde un export brut TSV sous la clé donnée.
     *
     * @param key identifiant du cache (ex. {@code "club-seniors"})
     * @param raw contenu brut TSV copié depuis FMRTE
     */
    public void saveExport(String key, String raw) {
        try {
            Files.createDirectories(CACHE_DIR);
            Files.writeString(CACHE_DIR.resolve(key + ".tsv"), raw, StandardCharsets.UTF_8);
        } catch (IOException ignored) {}
    }

    /**
     * Supprime un export TSV du cache disque.
     * Sans effet si le fichier n'existe pas.
     */
    public void deleteExport(String key) {
        try { Files.deleteIfExists(CACHE_DIR.resolve(key + ".tsv")); }
        catch (IOException ignored) {}
    }

    // ─── Logo du club (image importée) ────────────────────────────────────────────

    /** {@code true} si un logo de club a été importé dans le cache. */
    public boolean hasClubLogo() {
        return Files.exists(CACHE_DIR.resolve("club-logo.png"));
    }

    /** URI du logo de club importé, ou {@code null} s'il n'existe pas. */
    public String clubLogoUri() {
        Path p = CACHE_DIR.resolve("club-logo.png");
        return Files.exists(p) ? p.toUri().toString() : null;
    }

    /** Copie un fichier image vers le cache comme logo du club. */
    public void saveClubLogo(java.io.File src) {
        try {
            Files.createDirectories(CACHE_DIR);
            Files.copy(src.toPath(), CACHE_DIR.resolve("club-logo.png"),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {}
    }

    /** Supprime le logo de club importé. */
    public void deleteClubLogo() {
        try { Files.deleteIfExists(CACHE_DIR.resolve("club-logo.png")); }
        catch (IOException ignored) {}
    }

    /** Chemin du dossier des logos de clubs (référencé, non copié), ou {@code null}. */
    public String logosDir() {
        String dir = loadSettings("logos").get("dir");
        return (dir != null && !dir.isBlank()) ? dir : null;
    }

    private static final String[] JOURS_SEMAINE =
            {"Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"};

    /**
     * Date relative du dernier import (date de dernière modification du fichier cache) :
     * « Aujourd'hui », « Hier », « Avant-hier », le jour de la semaine (cette semaine),
     * « &lt;jour&gt; dernier » (semaine précédente), sinon la date « dd/MM/yyyy »,
     * chaque libellé suivi de l'heure « à HH:mm ».
     *
     * @return libellé relatif, ou {@code null} si l'export n'existe pas
     */
    public String exportDate(String key) {
        return fileDate(key + ".tsv");
    }

    /** Date relative (même format que {@link #exportDate}) d'un fichier nommé du cache. */
    public String fileDate(String filename) {
        Path file = CACHE_DIR.resolve(filename);
        if (!Files.exists(file)) return null;
        try {
            java.time.LocalDateTime dateTime = java.time.LocalDateTime.ofInstant(
                    Files.getLastModifiedTime(file).toInstant(),
                    java.time.ZoneId.systemDefault());
            java.time.LocalDate date = dateTime.toLocalDate();
            String heure = dateTime.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
            java.time.LocalDate today = java.time.LocalDate.now();
            long days = java.time.temporal.ChronoUnit.DAYS.between(date, today);
            if (days <= 0) return "Aujourd'hui à " + heure;
            if (days == 1) return "Hier à " + heure;
            if (days == 2) return "Avant-hier à " + heure;

            java.time.LocalDate weekStart = today.with(java.time.DayOfWeek.MONDAY);
            String jour = JOURS_SEMAINE[date.getDayOfWeek().getValue() - 1];
            if (!date.isBefore(weekStart))                  return jour + " à " + heure;             // cette semaine
            if (!date.isBefore(weekStart.minusWeeks(1)))    return jour + " dernier à " + heure;      // semaine dernière
            return date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " à " + heure;
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Charge un export TSV depuis le cache disque.
     *
     * @param key identifiant du cache
     * @return contenu brut TSV, ou {@code null} si absent ou illisible
     */
    public String loadExport(String key) {
        Path file = CACHE_DIR.resolve(key + ".tsv");
        if (!Files.exists(file)) return null;
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Sauvegarde un dictionnaire de paramètres simples (clé → valeur string) sous la clé donnée.
     * Utilisé pour persister les préférences UI (filtres entraînement, etc.).
     */
    public void saveSettings(String key, Map<String, String> data) {
        try {
            Files.createDirectories(CACHE_DIR);
            Files.writeString(CACHE_DIR.resolve(key + "-settings.json"),
                    json.writeValueAsString(data), StandardCharsets.UTF_8);
        } catch (IOException ignored) {}
    }

    /**
     * Charge un dictionnaire de paramètres depuis le cache.
     *
     * @return map des paramètres, vide si le fichier est absent ou illisible
     */
    public Map<String, String> loadSettings(String key) {
        Path file = CACHE_DIR.resolve(key + "-settings.json");
        if (!Files.exists(file)) return new HashMap<>();
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            return json.readValue(raw, new TypeReference<Map<String, String>>() {});
        } catch (IOException e) {
            return new HashMap<>();
        }
    }

    /**
     * Charge l'ancien format mono-formation ({@code {key}-onze.json}). Conservé
     * uniquement pour migrer les caches antérieurs vers {@link #loadAllSquads}.
     *
     * @return map nom du match → tableau de 11 joueurs, vide si le fichier est absent
     */
    public Map<String, Player[]> loadSquads(String key, List<Player> allPlayers) {
        Path file = CACHE_DIR.resolve(key + "-onze.json");
        Map<String, Player[]> result = new LinkedHashMap<>();
        if (!Files.exists(file)) return result;
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            Map<String, String[]> data = json.readValue(raw, new TypeReference<>() {});
            resolveSquads(data, byName(allPlayers), result);
        } catch (IOException ignored) {}
        return result;
    }

    /**
     * Sauvegarde l'agencement de toutes les compositions sous forme JSON
     * (noms de joueurs uniquement) : formation → match (H1/H2/E1/E2) → 11 noms.
     *
     * @param key          identifiant du cache (ex. {@code "club"})
     * @param byFormation  map nom de formation → compositions des 4 matchs
     */
    public void saveAllSquads(String key, Map<String, Map<String, Player[]>> byFormation) {
        try {
            Files.createDirectories(CACHE_DIR);
            Map<String, Map<String, String[]>> data = new LinkedHashMap<>();
            for (Map.Entry<String, Map<String, Player[]>> fe : byFormation.entrySet()) {
                Map<String, String[]> games = new LinkedHashMap<>();
                for (Map.Entry<String, Player[]> e : fe.getValue().entrySet()) {
                    Player[] squad = e.getValue();
                    if (squad == null) continue;
                    String[] names = new String[squad.length];
                    for (int i = 0; i < squad.length; i++)
                        names[i] = (squad[i] != null && squad[i].name != null) ? squad[i].name : null;
                    games.put(e.getKey(), names);
                }
                data.put(fe.getKey(), games);
            }
            Files.writeString(CACHE_DIR.resolve(key + "-onze-all.json"),
                    json.writeValueAsString(data), StandardCharsets.UTF_8);
        } catch (IOException ignored) {}
    }

    /**
     * Charge l'agencement de toutes les compositions et résout les noms vers les
     * objets {@link Player}. Vide si le fichier est absent.
     *
     * @param key        identifiant du cache
     * @param allPlayers joueurs actuellement chargés
     * @return map nom de formation → (match → tableau de 11 joueurs)
     */
    public Map<String, Map<String, Player[]>> loadAllSquads(String key, List<Player> allPlayers) {
        Path file = CACHE_DIR.resolve(key + "-onze-all.json");
        Map<String, Map<String, Player[]>> result = new LinkedHashMap<>();
        if (!Files.exists(file)) return result;
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            Map<String, Map<String, String[]>> data = json.readValue(raw, new TypeReference<>() {});
            Map<String, Player> byName = byName(allPlayers);
            for (Map.Entry<String, Map<String, String[]>> fe : data.entrySet()) {
                Map<String, Player[]> games = new LinkedHashMap<>();
                resolveSquads(fe.getValue(), byName, games);
                result.put(fe.getKey(), games);
            }
        } catch (IOException ignored) {}
        return result;
    }

    /** Index nom → joueur (premier gagnant en cas de doublon). */
    private static Map<String, Player> byName(List<Player> allPlayers) {
        return allPlayers.stream()
                .filter(p -> p.name != null)
                .collect(Collectors.toMap(p -> p.name, p -> p, (a, b) -> a));
    }

    /** Résout une map match → noms vers match → joueurs dans {@code out}. */
    private static void resolveSquads(Map<String, String[]> data, Map<String, Player> byName,
                                      Map<String, Player[]> out) {
        for (Map.Entry<String, String[]> e : data.entrySet()) {
            String[] names = e.getValue();
            Player[] squad = new Player[names.length];
            for (int i = 0; i < names.length; i++)
                squad[i] = names[i] != null ? byName.get(names[i]) : null;
            out.put(e.getKey(), squad);
        }
    }
}

# FM Scouting Tool

Outil desktop JavaFX pour le scouting sur Football Manager, avec import depuis **FMRTE** (Football Manager Real-Time Editor).

## Fonctionnalités

### Onglet Mon Club
- Import séparé pour 4 équipes : **Seniors**, **U21**, **U19**, **Centre de Formation**
- Tableau de joueurs avec filtres avancés
- **Constructeur de compositions** (4-2-2-2) sur 4 matchs : H1, H2, E1, E2
  - Glisser-déposer des joueurs entre les postes
  - Sélecteur de joueur avec tri par note de poste
  - Badges de profil **CLE** / **SEC** / **DEV** / **GK** calculés depuis les compositions
  - Indicateurs d'atteinte des objectifs de temps de jeu convenu
- Cache disque automatique dans `~/.fm-assman/`

### Onglet Scouting
- Import unique depuis le presse-papier
- Mêmes filtres et tableau que Mon Club

### Filtres disponibles
| Filtre | Description |
|--------|-------------|
| Nom / Club | Recherche textuelle |
| Nationalité | Recherche dans les nationalités multiples |
| Type | Joueurs de champ / Gardiens |
| Poste | GB, DG, DC, DD, MDC, AG, AD, BU… (seuil ≥ 10) |
| Âge | Plage min–max |
| Score | Plage de score calculé |
| Salaire | Plage en M€/an |
| Prix demandé | Plage en M€ |
| Blessés / Regens | Cases à cocher |

### Score calculé
Algorithme de pondération par attribut avec 26 tables de valeurs (joueurs de champ) ou 11 tables (gardiens). Le baseline est l'attribut 8 : en dessous = malus, au-dessus = bonus. Plage typique : -500 à +500.

## Prérequis

- **Java 21** ou supérieur
- **Maven 3.x**

## Lancement

```bash
mvn javafx:run
```

## Import FMRTE

1. Dans FMRTE, sélectionner tous les joueurs dans la vue souhaitée
2. `Ctrl+C` pour copier
3. Dans l'application, cliquer sur le bouton d'import correspondant (l'équipe ou "Coller depuis FMRTE")

> Le format attendu est le TSV exporté par FMRTE. Chaque ligne doit comporter au moins 62 colonnes.

## Architecture

```
src/main/java/com/fm/assman/
├── AssmantoolApplication.java   — Application JavaFX principale (~1750 lignes)
├── entities/
│   └── Player.java              — Modèle joueur (62 champs publics)
├── services/
│   ├── CacheService.java        — Persistance disque (TSV + JSON)
│   ├── CountryFlags.java        — Drapeaux emoji + codes ISO 3166-1
│   ├── FlagImageCache.java      — Cache d'images PNG flagcdn.com
│   ├── FmrteParser.java         — Parser TSV FMRTE
│   ├── LineupService.java       — Constants de formation, profils, notes de poste
│   └── PlayerScorer.java        — Algorithme de score pondéré
└── ui/
    └── Styles.java              — Styles CSS inline centralisés
```

### Flux de données

```
FMRTE (Ctrl+C)
    ↓
FmrteParser.parse()  →  List<Player>
    ↓
CacheService.saveExport()   (~/.fm-assman/{key}.tsv)
    ↓
ObservableList<Player>  →  FilteredList  →  SortedList  →  TableView
    ↓ (drag-and-drop / picker)
Map<String, Player[]> squads
    ↓
CacheService.saveSquads()   (~/.fm-assman/{key}-onze.json)
    ↓
LineupService.recomputeProfiles()  →  Map<Player, String> profiles
```

## Cache disque

| Fichier | Contenu |
|---------|---------|
| `~/.fm-assman/club-seniors.tsv` | Export brut Seniors |
| `~/.fm-assman/club-u21.tsv` | Export brut U21 |
| `~/.fm-assman/club-u19.tsv` | Export brut U19 |
| `~/.fm-assman/club-centre.tsv` | Export brut Centre de Formation |
| `~/.fm-assman/club-onze.json` | Compositions sauvegardées (noms) |
| `~/.fm-assman/scouting.tsv` | Export brut Scouting |

## Dépendances

| Bibliothèque | Version | Usage |
|---|---|---|
| JavaFX Controls | 21.0.4 | Interface graphique |
| Jackson Databind | 2.17.2 | Sérialisation JSON des compositions |
| JUnit Jupiter | 5.11.0 | Tests |

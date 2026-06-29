# Guide d'utilisation — FM Assistant Manager

Application desktop **JavaFX** de scouting pour Football Manager, alimentée par les exports **FMRTE** (Football Manager Real-Time Editor).

---

## 1. Prérequis

- **Java 21** (Amazon Corretto recommandé).
  ```bash
  # Vérifier qu'un JDK 21 est installé
  /usr/libexec/java_home -v 21
  ```
  S'il n'est pas installé : `brew install --cask corretto@21` (ou via le site Amazon Corretto).
- **FMRTE** ouvert sur ta partie FM (c'est lui qui extrait les données du jeu, y compris les attributs cachés : CA/PA, Pressure, Consistency…).
- Le projet inclut le **wrapper Maven** (`./mvnw`) — pas besoin d'installer Maven.

---

## 2. Lancer l'application

### a) En une commande (développement)

```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
./mvnw javafx:run
```

### b) Lanceur double-clic macOS (le plus simple au quotidien)

Crée à la racine du projet un fichier **`FM-Assman.command`** :

```bash
#!/bin/bash
cd "$(dirname "$0")"
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
exec ./mvnw -q javafx:run
```

Puis rends-le exécutable :

```bash
chmod +x FM-Assman.command
```

Désormais un **double-clic** sur `FM-Assman.command` (dans le Finder) lance l'app. *(Au premier lancement, macOS peut demander une confirmation — voir §6.)*

---

## 3. Construire un vrai exécutable macOS (.app / .dmg)

Pour obtenir une **application native** (`.app`) ou un **installeur `.dmg`** lançable sans terminal, on utilise **`jpackage`** (fourni avec le JDK 21).

```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"

# 1. Compiler et produire le jar de l'app
./mvnw -q clean package -DskipTests

# 2. Rassembler toutes les dépendances runtime (JavaFX, Jackson…) dans target/lib
./mvnw -q dependency:copy-dependencies -DoutputDirectory=target/lib -DincludeScope=runtime
cp target/assman-1.0.0.jar target/lib/        # ajoute le module de l'app au module-path

# 3. Générer l'app macOS (image .app)
jpackage \
  --type app-image \
  --name "FM Assistant Manager" \
  --app-version 1.0.0 \
  --module-path target/lib \
  --module com.fm.assman/com.fm.assman.AssmantoolApplication \
  --dest dist

# → dist/FM Assistant Manager.app  (double-cliquable, JRE embarqué)
```

Pour un **installeur `.dmg`** à la place, remplace `--type app-image` par `--type dmg` (le `.dmg` est créé dans `dist/`).

> **Apple Silicon (arm64)** : la commande ci-dessus produit une app pour ta machine. Les jars JavaFX récupérés par Maven portent déjà les bibliothèques natives `mac-aarch64`, donc `jpackage` embarque le bon runtime automatiquement.

> **Icône / signature** : l'app n'est pas signée Apple. Pour distribuer à d'autres Macs, ajoute `--mac-sign` avec un certificat Developer ID, ou indique aux utilisateurs la procédure du §6.

---

## 4. Utiliser l'app avec FMRTE

### Étape 1 — Configurer les colonnes dans FMRTE (une seule fois)

L'app lit les exports FMRTE **par position de colonne** : l'ordre des colonnes doit être exact.

1. Dans l'app, ouvre **Import** (en haut à droite) puis clique l'icône **« ? »**.
2. Télécharge les fiches **PNG** :
   - **JOUEURS** — à configurer dans FMRTE, catégorie *Players*, vues **« Search result »** + **« Club/Nation »** (les colonnes *Name* et *Unique Id* du club viennent de *Club/Nation*).
   - **STAFF** — catégorie *Staff*, mêmes vues *Search result* + *Club/Nation*.
   - **POIDS SCORING** — fiche de référence des poids FM26 (GK · DC/BU · OTHERS), pour configurer le scoring si tu utilises Genie Scout / FM26 Scoring System.
3. Reproduis l'ordre des colonnes indiqué dans FMRTE (séparateur : tabulation).

### Étape 2 — Importer les données

Dans FMRTE, sélectionne les lignes (joueurs ou staff) → **copie** (la vue configurée passe dans le presse-papier au format TSV).

Dans l'app → fenêtre **Import**, clique le bouton **↓** de la ligne voulue :

| Section | Lignes d'import |
|---------|-----------------|
| **Joueurs** | Senior · Réserve/U21 · U19 · Youth Intake · Scout |
| **Joueurs - Ligue** | Ligue · Ligue des Champions (analyse concurrentielle) |
| **Staff** | Mon Club · Base de données |
| **Club** | Couleur (HEX du club) · Logos Path (dossier de logos) |

- **Couleur** : copie un code HEX (`#RRGGBB` ou ARGB `FFRRGGBB`) puis ↓ — l'accent de l'app s'applique partout.
- **Logos Path** : importe un dossier de logos nommés `<idClub>.png` ; les ids de club présents dans les exports affichent alors le logo correspondant.

### Étape 3 — Exploiter

- **Club** : tableau de l'effectif, éditeur de compositions (H1/H2/E1/E2 + Coupe), optimiseur d'entraînement, alerte joueurs non-seniors alignés.
- **Scouting** : base de données filtrable (filtres avancés : attributs, badges Obs, contrat, salaire/prix…).
- **League Dashboard** : comparaison de ton équipe à la ligue (ratings, TOP attributs, meilleur XI).
- **Wiki** : guide d'optimisation FM intégré.
- **Recherche** globale (barre du haut) : indique si un joueur est trouvé dans *Mon Club* ou *Scouting* et y renvoie au clic.

---

## 5. Données & cache

- Tous les imports et réglages sont mis en cache sur le disque dans **`~/.fm-assman/`** (exports TSV + réglages JSON).
- Supprimer ce dossier réinitialise l'app (aucun import conservé).
- Le dossier de **logos** n'est pas copié : seul son **chemin** est mémorisé (référence externe).

---

## 6. Dépannage

**« invalid target release: 21 » / l'app ne se lance pas**
JAVA_HOME ne pointe pas sur un JDK 21. Toujours faire d'abord :
```bash
export JAVA_HOME="$(/usr/libexec/java_home -v 21)"
```

**macOS bloque l'app (« développeur non identifié »)**
L'app/le `.command` n'est pas signé. Solutions :
- **Clic droit → Ouvrir** (au lieu de double-clic) la première fois, puis *Ouvrir* dans la boîte de dialogue ; ou
- lever la quarantaine :
  ```bash
  xattr -dr com.apple.quarantine "dist/FM Assistant Manager.app"
  ```

**Les colonnes importées semblent décalées**
L'ordre des colonnes FMRTE ne correspond pas à la fiche PNG. Re-vérifie via Import → « ? » → JOUEURS / STAFF (la colonne *Inf* en tête et l'*id club* après le nom du club sont les pièges fréquents).

**Rien ne s'importe**
Le presse-papier est vide ou n'est pas un export FMRTE : recopie depuis FMRTE juste avant de cliquer ↓.

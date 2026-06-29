---
name: FM Scouting Tool
description: Outil d'analyse d'effectif Football Manager — sobre, classé, moderne.
colors:
  toolbar: "#0d0e13"
  window: "#131318"
  elevated: "#1c1d27"
  accent: "#6c72e8"
  accent-dark: "#16144a"
  ink-primary: "#eceef8"
  ink-secondary: "#63667a"
  ink-muted: "#2e3146"
  ink-white: "#ffffff"
  border-subtle: "#ffffff0f"
  score-great: "#4ade80"
  score-good: "#facc15"
  score-neutral: "#94a3b8"
  score-below: "#fb923c"
  score-bad: "#f87171"
  rating-excellent-fg: "#4ade80"
  rating-excellent-bg: "#0c2a22"
  rating-bon-fg: "#a3e635"
  rating-bon-bg: "#1e2a0e"
  rating-passable-fg: "#fb923c"
  rating-passable-bg: "#271a0c"
  rating-bad-fg: "#f87171"
  rating-bad-bg: "#200c0c"
  profile-cle: "#facc15"
  profile-sec: "#60a5fa"
  profile-dev: "#4ade80"
  profile-gk: "#c084fc"
typography:
  display:
    fontFamily: "System UI, -apple-system, sans-serif"
    fontSize: "26px"
    fontWeight: 700
    lineHeight: 1.1
  title:
    fontFamily: "System UI, -apple-system, sans-serif"
    fontSize: "13px"
    fontWeight: 700
    lineHeight: 1.2
  body:
    fontFamily: "System UI, -apple-system, sans-serif"
    fontSize: "12px"
    fontWeight: 400
    lineHeight: 1.4
  label:
    fontFamily: "System UI, -apple-system, sans-serif"
    fontSize: "10px"
    fontWeight: 700
    lineHeight: 1
    letterSpacing: "0.05em"
  data:
    fontFamily: "System UI, -apple-system, sans-serif"
    fontSize: "11px"
    fontWeight: 700
    lineHeight: 1
rounded:
  sm: "4px"
  md: "8px"
  lg: "10px"
  xl: "12px"
  pill: "20px"
spacing:
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "20px"
components:
  filter-pill-active:
    backgroundColor: "#6c72e830"
    textColor: "#6c72e8"
    rounded: "20px"
    padding: "3px 12px"
  filter-pill-inactive:
    backgroundColor: "transparent"
    textColor: "#63667a"
    rounded: "20px"
    padding: "3px 12px"
  attribute-badge-excellent:
    backgroundColor: "#0c2a22"
    textColor: "#4ade80"
    rounded: "3px"
    padding: "1px 4px"
  attribute-badge-bon:
    backgroundColor: "#1e2a0e"
    textColor: "#a3e635"
    rounded: "3px"
    padding: "1px 4px"
  attribute-badge-passable:
    backgroundColor: "#271a0c"
    textColor: "#fb923c"
    rounded: "3px"
    padding: "1px 4px"
  attribute-badge-bad:
    backgroundColor: "#200c0c"
    textColor: "#f87171"
    rounded: "3px"
    padding: "1px 4px"
  tile:
    backgroundColor: "#1c1d27"
    textColor: "#eceef8"
    rounded: "10px"
    padding: "0px"
  kpi-card:
    backgroundColor: "#1c1d27"
    textColor: "#ffffff"
    rounded: "8px"
    padding: "14px 20px"
---

# Design System: FM Scouting Tool

## 1. Overview

**Creative North Star: "La Salle d'Analyse de Nuit"**

Un coach, seul, après minuit. Écrans sombres, données qui brillent. La pièce disparaît — il ne reste que les chiffres. FM Scouting Tool est conçu pour cet état : concentration totale, friction zéro. L'interface ne s'impose pas. Elle présente les données au bon endroit, dans le bon ordre, et se tait.

Le système rejette trois anti-références par principe : le tableur Excel (grilles omniprésentes, aucune hiérarchie), le dashboard analytics générique (charts empilés sans contexte, palette plate), et l'app SaaS crémeuse (breathing room excessif, typographie marketing). Ici, la densité est une qualité, pas un défaut. Chaque pixel utilisé transporte de l'information.

Le fond est charcoal-bleu quasi-noir. Les cartes émergent du fond uniquement par leur couleur de surface — aucune bordure ne sépare quoi que ce soit. La valeur numérique est toujours l'élément le plus lumineux de son groupe. Les labels reculent dans le gris. L'accent violet est rare : il signale l'interactivité, rien d'autre.

**Key Characteristics:**
- 3 niveaux de fond distincts (toolbar → window → elevated), séparation par luminosité seule
- Zéro bordure décorative — uniquement des `rgba(255,255,255,0.06)` comme hints de séparation
- Valeurs numériques en blanc pur (`#ffffff`) sur fond sombre : elles "émergent"
- Accent violet (#6c72e8) utilisé sur ≤ 5% de la surface à tout moment
- Densité de données maximale sans chaos : hiérarchie typographique stricte

## 2. Colors

Palette charcoal à trois niveaux avec un seul accent chromatique.

### Primary
- **Violet Scout** (`#6c72e8`): L'accent unique. Boutons actifs, pills sélectionnées, focus states, titres de l'app. Jamais décoratif. Sa rareté est son pouvoir.

### Neutral — Fonds (du plus sombre au plus clair)
- **Nuit Absolue** (`#0d0e13`): Barre de navigation uniquement. Le niveau le plus bas, le plus sombre.
- **Charcoal Nuit** (`#131318`): Fond principal de la fenêtre et des tableaux.
- **Surface Élevée** (`#1c1d27`): Cartes, tuiles, popups. Seul élément qui les distingue du fond : cette couleur.
- **Encre Principale** (`#eceef8`): Texte primaire, valeurs de données. Blanc légèrement teinté bleu-gris pour réduire la fatigue oculaire sur fond sombre.
- **Encre Secondaire** (`#63667a`): Labels, métadonnées, sous-titres. Lisible mais en retrait.
- **Encre Muette** (`#2e3146`): Placeholders, éléments inactifs, hints. Presque invisible.

### Tertiary — Scores et Attributs
Système de couleurs fonctionnelles pour les scores joueurs et les notes d'attributs (1-20). Ces couleurs ne sont jamais utilisées hors de ces contextes précis.
- **Vert Excellence** (`#4ade80` sur `#0c2a22`): Attribut ≥ 16, score ≥ 300.
- **Vert Bon** (`#a3e635` sur `#1e2a0e`): Attribut 11–15.
- **Orange Passable** (`#fb923c` sur `#271a0c`): Attribut 6–10, score négatif modéré.
- **Rouge Mauvais** (`#f87171` sur `#200c0c`): Attribut ≤ 5, score très négatif.

### Named Rules
**The Lumenarchie Rule.** La valeur numérique importante (score, attribut, salaire) est toujours l'élément le plus lumineux de son groupe. Si un label et une valeur sont côte à côte, le label est en `ink-secondary`, la valeur en `ink-white`. Jamais l'inverse.

**The One Voice Rule.** Le violet `#6c72e8` est le seul accent chromatique du système. Il n'apparaît pas en fond de section, pas en gradient, pas en décoration. Il signale : "tu peux agir ici."

## 3. Typography

**Font principale:** System UI / -apple-system (sans-serif système natif)

JavaFX utilise la police système par défaut. Sur macOS : San Francisco. Sur Windows : Segoe UI. Ces deux polices sont excellentes pour la densité de données : espacement optimisé, chiffres tabulaires, très lisibles à petite taille.

**Caractère:** Une seule famille. La hiérarchie est portée exclusivement par la taille et le poids — jamais par la fantaisie typographique. Sobre et fonctionnel comme un score de match.

### Hierarchy
- **Display** (700, 26px, line-height 1.1): Valeurs KPI uniquement — score maximum, masse salariale. Ces chiffres "flottent" dans leur carte, sans label concurrent de même taille.
- **Title** (700, 13–15px, line-height 1.2): Noms de joueurs dans le popup de fiche, titres de sections principales.
- **Body** (400, 12px, line-height 1.4): Texte courant — noms dans la table, infos de club, contrat.
- **Label** (700, 10px, letter-spacing 0.05em, UPPERCASE): En-têtes de colonnes, libellés de sections (JOUEURS, MASSE SALARIALE). Toujours courts (≤ 3 mots). Toujours en `ink-secondary`, jamais en blanc.
- **Data** (700, 10–11px, line-height 1): Badges d'attributs, badges de profil. Monospace mental — uniformité visuelle dans les cellules.

### Named Rules
**The Uppercase Ceiling Rule.** Les labels UPPERCASE ne s'appliquent qu'aux en-têtes de colonnes et libellés de section. Les noms propres, les valeurs, et tout texte de plus de 4 mots restent en casse normale. L'UPPERCASE n'est pas une emphase — c'est un rôle.

## 4. Elevation

Ce système est plat par philosophie. La profondeur est exprimée exclusivement par la couleur de fond, pas par les ombres ni les bordures.

Les trois niveaux de fond (`#0d0e13` → `#131318` → `#1c1d27`) créent une hiérarchie spatiale claire sans aucune bordure. Une carte "devant" le fond n'a pas de contour — elle a simplement un fond plus clair.

Les ombres portées (`dropshadow`) n'apparaissent que pour les éléments qui flottent réellement au-dessus de l'UI : popups de fiche joueur, overlays d'expansion. Jamais sur les cartes statiques dans la page.

### Shadow Vocabulary
- **Hover flottant** (`dropshadow(gaussian, rgba(0,0,0,0.30), 10, 0, 0, 2)`): Tiles et KPI cards en état normal. Très subtil — 30% opacité, rayon 10px.
- **Popup de fiche** (`dropshadow(gaussian, rgba(0,0,0,0.85), 32, 0, 0, 8)`): Le popup joueur au survol. Fort et directionnel — 85% opacité, rayon 32px.

### Named Rules
**The No-Border Rule.** Zéro bordure colorée sur les cartes, tiles, et conteneurs. Les séparateurs entre zones sont uniquement `rgba(255,255,255,0.06)` — une ligne visible à 6% d'opacité, pas une bordure. Si une couleur franche est nécessaire pour délimiter un élément, reconsidérer l'architecture de la vue.

## 5. Components

### Filter Pills
Contrôles de filtrage dans la barre de filtres. Aucun chrome — juste du texte qui s'allume.
- **Shape:** Pill (border-radius 20px)
- **Actif:** Fond `#6c72e830` (violet à 19%), texte `#6c72e8` (violet plein), font-weight 600. Aucune bordure.
- **Inactif:** Fond transparent, texte `#63667a`. Aucune bordure. Padding identique pour éviter le saut au changement d'état.
- **Hover (inactif):** Texte vers `#eceef8`. Pas de fond apparu.

### Attribute Badges
Système de notation visuelle des attributs (1-20) dans la table et la fiche joueur. Fond teinté + texte couleur de même famille hue.
- **Shape:** Gently rounded (border-radius 3px)
- **4 niveaux:** Excellent (vert/vert-foncé), Bon (vert-jaune/vert sombre), Passable (orange/brun), Mauvais (rouge/rouge-foncé). Voir le token `rating-*` dans le frontmatter.
- **Taille:** 10–11px bold, padding 1px 4px. Compact et dense.
- **Valeur 0 ou nulle:** Fond transparent, aucun badge rendu.

### Profile Badges
Badges de rôle (CLE / SEC / DEV / GK) et de temps de jeu. Fond teinté + texte couleur.
- **Shape:** Rounded (border-radius 4px)
- **CLE:** Or `#facc15` sur `#271f00` — le joueur clé brille.
- **SEC:** Bleu `#60a5fa` sur `#0e1d38`.
- **DEV:** Vert `#4ade80` sur `#0d2518`.
- **GK:** Violet clair `#c084fc` sur `#1a1030`.

### Tiles (Joueurs / Dashboard / Onze)
Conteneurs de section principaux dans la vue Club.
- **Shape:** Corner radius 10px avec clip.
- **Background:** `#1c1d27` — surface élevée.
- **Border:** Aucune. Shadow subtil (`rgba(0,0,0,0.30)` gaussian 10px).
- **Header:** Fond identique (`#1c1d27`), label UPPERCASE 10px en `ink-secondary`, séparé du contenu par un trait `rgba(255,255,255,0.06)`. Le header ne s'impose pas — il donne le contexte et disparaît.
- **Growth:** Les tiles s'étirent pour remplir la hauteur disponible de la fenêtre.

### KPI Cards
Cartes métriques dans l'en-tête de la page Club et la section salaires.
- **Shape:** Rounded 8px, shadow subtil.
- **Valeur:** Typography display (700, 26–28px, blanc pur).
- **Label:** Typography label (700, 10px UPPERCASE, `ink-secondary`).
- **Background:** `#1c1d27`. Aucune bordure.

### Table
La table joueurs est le composant central. Dense, scrollable, sans décoration.
- **Header:** Fond `#1c1d27`, texte UPPERCASE 10px `ink-secondary`. Séparateur bottom `rgba(255,255,255,0.06)`.
- **Rows:** Fond `#131318`. Séparateur bottom `rgba(255,255,255,0.06)`. Hover: `rgba(255,255,255,0.03)`.
- **Sélection:** Fond `#6c72e818` (violet à 9%).
- **Colonnes data:** Texte `#eceef8`, alignement centré. Nom du joueur : texte primaire + icône info `ⓘ` en accent violet.
- **Scrollbar:** Thumb `rgba(255,255,255,0.12)`, track transparent.

### Player Card Popup
Popup au survol de l'icône ⓘ dans la table.
- **Largeur:** 600px fixe.
- **Shape:** Border-radius 12px.
- **Background header:** `#1c1d27` (identique à elevated). Background body : même.
- **Border:** `rgba(255,255,255,0.06)` — à peine visible.
- **Shadow:** Forte (`rgba(0,0,0,0.85)` gaussian 32px, offset-y 8px). Seul composant avec une ombre forte.
- **Mini-pitch:** Canvas dessiné, border-radius 8px, séparateur `rgba(255,255,255,0.06)`.

### NavBar
Barre de navigation fixe en haut, niveau le plus sombre.
- **Background:** `#0d0e13` — plus sombre que tout le reste.
- **Bordure bottom:** `rgba(255,255,255,0.06)`.
- **Search field:** Fond `#1c1d27`, aucune bordure, border-radius 6px, placeholder en `ink-muted`.
- **Titre app:** Blanc pur, 13px bold.

## 6. Do's and Don'ts

### Do:
- **Do** séparer les zones par la couleur de fond, jamais par une bordure colorée. Les seuls traits permis sont `rgba(255,255,255,0.06)` comme séparateurs de lignes ou de sections.
- **Do** afficher les valeurs numériques importantes (scores, attributs, KPIs) en blanc pur (`#ffffff`) ou `#eceef8`, toujours plus lumineuses que leurs labels.
- **Do** utiliser le violet `#6c72e8` uniquement pour les éléments interactifs actifs (pill sélectionnée, focus, titre app). Sur ≤ 5% de la surface à tout moment.
- **Do** maintenir la densité : les tiles doivent remplir toute la hauteur disponible. Le contenu ne flotte pas dans un vide confortable.
- **Do** colorer les badges d'attribut et de score avec le système fonctionnel à 4 niveaux (vert/vert-jaune/orange/rouge). Les couleurs portent l'information, pas la décoration.
- **Do** garder les labels en UPPERCASE 10px `ink-secondary` — courts (≤ 4 mots), toujours en retrait par rapport aux valeurs.

### Don't:
- **Don't** ajouter des bordures colorées sur les cartes, tuiles, ou conteneurs. Ni `border: 1px solid #accent`, ni `border-left: 4px`. Si l'élément a besoin d'être délimité, c'est sa couleur de fond qui le fait.
- **Don't** ressembler à Excel : pas de grilles avec bordures sur chaque cellule, pas de fond blanc, pas de couleurs de cellule sans hiérarchie.
- **Don't** ressembler à un dashboard analytics générique (Grafana-style) : pas de charts empilés sans contexte, pas de palette plate monochrome gris-bleu.
- **Don't** utiliser l'accent violet en fond de section, en gradient, ou sur plusieurs éléments simultanément. Sa rareté est sa force.
- **Don't** utiliser des ombres portées sur les cartes et tiles statiques. Uniquement sur les éléments qui flottent réellement (popups, overlays).
- **Don't** afficher du texte en UPPERCASE sur plus de 4 mots. Les phrases en UPPERCASE sont illisibles et trahissent le registre.
- **Don't** introduire une deuxième couleur d'accent. Le violet est la seule voix chromatique. Ajouter un teal, un rose, ou un vert "pour différencier" dilue le système.
- **Don't** créer de nouvelles surfaces avec fond blanc ou crème. Ce projet est dark-only. Même les popups et overlays restent dans la gamme charcoal.

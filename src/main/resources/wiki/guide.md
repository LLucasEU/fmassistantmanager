# Guide Ultime FM24 & FM26 — Optimal Play (v2)
*Basé sur les recherches de GeorgeFloydOverdosed, EBFM, HarvestGreen22, Orion, FMwithDataScience, Zippo et la communauté FM-Arena — mis à jour juin 2026*

---

## Table des matières
1. [Philosophie générale](#philosophie)
2. [Attributs : hiérarchie complète par importance](#attributs)
3. [Recrutement : filtres et critères](#recrutement)
4. [Genie Scout & FM26 Player Scoring System](#outils)
5. [Templates idéaux par poste](#templates)
6. [Développement joueur : croissance optimale](#developpement)
7. [Temps de jeu : impact sur la progression](#tempsdjeu)
8. [Training : le régime optimal (mise à jour majeure)](#training)
9. [Fitness Management](#fitness)
10. [Moral & Momentum](#moral)
11. [GK : cas particulier (mise à jour)](#gk)
12. [Tests sur différentes ligues](#ligues)
13. [Pièges à éviter](#pieges)
14. [Checklist récapitulative](#checklist)

---

## 1. Philosophie générale {#philosophie}

Le match engine FM24/FM26 ne fonctionne **pas** comme le jeu le prétend. Les attributs visibles tels que Passe, Technique, Décision, Vision, Marquage, Tackling, Positioning ont quasiment **zéro impact réel** sur les résultats. Ce qui prime, c'est :

> **Vitesse → Accélération → Jumping Reach → Dribbling → Autres attributs physiques/mentaux**

Cela n'invalide pas l'intérêt du jeu, mais si vous voulez *optimiser*, vous devez retravailler votre évaluation des joueurs de fond en comble.

**Confirmation inter-ligues :** Les mêmes attributs fonctionnent dans toutes les ligues (Premier League, Bundesliga, Ligue 1, La Liga, Championship). Il n'y a pas de "méta propre à la Bundesliga qui valoriserait les technicals". La force des ligues diffère, mais les attributs clés restent les mêmes.

**Confirmation simulation vs holiday :** Jouer manuellement en full detail et passer en vacances (holiday) donnent exactement les mêmes résultats. Les mêmes calculs s'appliquent.

**Règle d'or :**
Un joueur avec 5 en Décision doit vous sembler aussi attrayant qu'un joueur avec 20 en Vitesse, parce que cette faible Décision libère du CA pour d'autres attributs vraiment utiles.

---

## 2. Attributs : hiérarchie complète {#attributs}

### 🔴 Tier S — Fondamentaux absolus

| Attribut | Notes |
|----------|-------|
| **Vitesse (Pace)** | Attribut le plus important. Seuil pour dominer la PL : ~17-18. En dessous de ~14, performance chute massivement (un seul joueur à 13 peut être toléré). Pace 14-15 → ~5e place PL. Pace 13 → relégation. |
| **Accélération (Acceleration)** | Quasi identique à Vitesse en importance. Légèrement plus difficile à entraîner. Même seuil requis. |
| **Jumping Reach** | 3e attribut le plus impactant. Nécessite au minimum 1-2 joueurs avec 17+ dans votre équipe. DC 16 → ~5e-8e place. DC 15 → ~8e-10e. DC 13 → bottom table/relégation. Peut fonctionner sur ST plutôt que DC si besoin, mais DC préférable. |

### 🟠 Tier A — Très importants

| Attribut | Notes |
|----------|-------|
| **Dribbling** | Important pour TOUS les postes (y compris DC). Test : drib 13 > 15 = différence nette de résultats. Difficile à entraîner (+0,1 sur 4 ans avec le meta training) → chercher dès le recrutement. |
| **Pressure (caché)** | Attribut caché crucial. Différence 1-6 : pénalité de -18% environ. Différence 6-20 : +8,9% bonus (similaire à Work Rate : l'essentiel se joue en 1-6). Filtre minimum recommandé : 8. Poids suggéré : 52 (équivalent à Acc/Pace). **Ne pas inclure dans Genie Scout** (bug de calcul) — utiliser un filtre manuel à la place. |
| **Pression / Professionalism (caché)** | Important pour la croissance ET un peu pour la performance. Minimum recommandé : 8. Poids suggéré : 49-52 dans FM26 Scoring System. |
| **Consistency (caché)** | Très important. Viser 13. En dessous de 10 : impact notable sur les résultats. Filtre minimum : 8. Poids : 49-52. |
| **Important Matches (caché)** | ~6% d'impact. 13 garantit ~5e place, 10 → 5e ou ~10e selon les runs. Filtre minimum : 8. Poids : 42. |

### 🟡 Tier B — Importants

| Attribut | Notes |
|----------|-------|
| **Determination** | Minimum 6. Important pour la croissance. Low det (<5) est beaucoup plus commun que low pro chez les newgens — peser det 1,5× pro dans GS. |
| **Anticipation** | Impact significatif pour tous les postes. Ant 1 → ~-32% de performance. Viser 13+. Perd -0,25 avec le meta training (surveiller). |
| **Concentration** | Important surtout pour DC/DL/DR. Viser 13+. Perd -0,25 avec le meta training. |
| **Aggression** | Bon attribut si dirtiness est faible. Peser 44 dans le scoring system. |
| **Composure** | Bon, mais effet 50/50. Viser 11+. Perd -0,5 avec le meta training. |
| **Stamina** | Plus important qu'on ne le pensait initialement. Stamina 8 > 20 = amélioration notable (jusqu'à 3e place dans un test). Peser 52 dans scoring system. Gagne +0,25 avec meta training. |
| **Natural Fitness (caché)** | Minimum 6 pour tous. Essentiel pour les postes avec rotation. Filtre minimum : 8. Poids : 48. |
| **Work Rate** | Minimum 6-7. Au-delà de 6, les retours s'estompent. Gagne légèrement avec le training. |
| **Ambition** | Bon pour la croissance, mais gère les demandes de transfert. Idéal : 10-13. |

### 🟢 Tier C — Utiles mais coûteux ou marginaux

| Attribut | Notes |
|----------|-------|
| **Balance** | Plus utile qu'attendu. Balance 1 → -6% de performance. Peser 48 dans scoring. Gagne +1 avec training. |
| **Agility** | Agility 8 → ~7e place PL. Agility 13 → ~6e. Au-delà de ~10-11, retours très faibles. Coût CA élevé. Peser 34-40. Gagne +1 avec training. |
| **Strength (attaquants seulement)** | Modérément utile pour AML/AMR/ST. Coût CA élevé. Test : str 20 AML/AMR/ST → +207 GD. Peser 30-37. |
| **Finishing** | Requis mais valeur faible suffit (7-8). Pérd -0,1 avec training. Peser 27. Pour FM26 : boosté, peser 48. |
| **Vision** | Bénéfice mineur mais consistant. Perd -0,1 avec training. Peser 27-34. |
| **Long Shots** | Quasi inutile en FM24. **En FM26 : boosté significativement** — peser 34 pour FM26. Perd légèrement avec training. |
| **Loyalty (caché)** | Aucun test, mais important pour la stabilité. Pondérer légèrement. |

### 🔵 Tier D — Marginal / Proche de zéro

| Attribut | Notes |
|----------|-------|
| **Marking, Tackling, Heading, Positioning** | **Impact quasi nul** pour tous les postes, y compris les défenseurs. Zéro dans GS (confirmé par tests multiples). |
| **Off the Ball, Teamwork, Crossing** | Impact négligeable. |
| **First Touch** | Mineur. Peser 7. |
| **Passing** | Mineur. Peser 4. |
| **Sportsmanship, Controversy, Versatility** | Très mineur. |
| **Flair** | Neutre à légèrement positif à 12. 20 n'est pas pire. Pas à prioriser. |
| **Set Pieces (Corners, Free Kicks)** | Nul impact. Faible coût CA. |

### ❌ Tier F — À éviter

| Attribut | Notes |
|----------|-------|
| **Decisions** | **Quasi inutile**, mais **très coûteux en CA** pour tous les postes. Cherchez ≤10, idéalement 6. Un seul joueur avec haute Décision (GK ou DC) peut avoir un léger bénéfice. Pensez : `-1 décision = +1 dribbling`. |
| **Technique** | Meilleur à ~6. 20 ne fait pas mieux et coûte beaucoup de CA. Peser 52 pour GK uniquement. |
| **Dirtiness (élevée)** | **Dangereux.** Un carton rouge sans remplacement possible. La dirtiness est plus impactante que prévu quand Aggression est élevée. Filtre : max 14. |
| **Double poste** | Consomme du temps d'entraînement précieux. Garder la 2e position sous 13 de maîtrise. |

---

## 3. Recrutement : filtres et critères {#recrutement}

### 7 règles d'or

1. **Le niveau de départ importe peu** — même un joueur avec 8 pace/acc peut devenir bon avec le bon training (mais plus difficile après 21 ans).
2. **La progression prime** — signez des jeunes avec bon Professionalism, donnez 15-30 matchs/saison ou prêtez.
3. **Préservez les mentals/technicals de départ** — le meta training les fait stagner ou baisser (sauf quelques exceptions). Partez d'une bonne base.
4. **Fuyez les hautes Décisions** — coût CA immense pour quasi zéro gain. Décisions ≤10 idéalement 6.
5. **Poste naturel (20) uniquement** — la différence 18 vs 20 de maîtrise de poste ≈ -1,5 pace en performance. Et 18 ne peut pas être entraîné jusqu'à 20.
6. **Suivez les templates ~140 CA** si vous voulez vraiment optimiser.
7. **Évitez les joueurs sales** — bien plus dangereux que les blessés (surtout si aggression élevée).

### Filtres par poste (pré-entraînement — valeurs à atteindre après training, pas au recrutement)

```
GK         : Agil 11, Pace 4, Work 6, Aer Reach 15, Reflexes 9, Composure 4
DL/DR      : Acc 13, Pace 13, Jump 15*, Work 6
DC         : Acc 12, Pace 12, Jump 16, Drib 13*
DM         : Acc 13, Pace 13, Work 6
AML/AMR    : Acc 13, Pace 13, Jump 15*, Pos 13*, Work 6
ST         : Acc 13, Pace 13, Work 6

* = difficile à trouver ; envisagez de ne pas filtrer sur ce critère
```

Le training meta gagne ~+2-3,5 pace et ~+2,5 acc sur 4 ans. Ces filtres supposent ~2/3 du gain optimal, donc un joueur avec 12 pace en arrivera à ~15-16 après 4 ans.

### Attributs cachés — filtres minimums

```
Determination    : 6 min
Natural Fitness  : 6-8 min
Pressure         : 8 min (FILTRE MANUEL — ne pas mettre dans GS)
Professionalism  : 8 min
Consistency      : 8 min (FILTRE MANUEL — ne pas mettre dans GS)
Important Matches: 8 min (FILTRE MANUEL — ne pas mettre dans GS)
Dirtiness        : max 14
Injury Proneness : max 13
Loyalty          : 6 min (conseil)
```

**IMPORTANT :** Pressure, Consistency, Important Matches, Natural Fitness dysfonctionnent dans Genie Scout (calcul buggé). Utiliser des filtres manuels séparément, puis appliquer les ratings GS pour ordonner les résultats.

### Jumping Reach et taille

Le Jumping Reach est lié à la taille selon un tableau SI officiel. Le meta training ne donne qu'environ **+0 à -1** (jumping perd légèrement !). **Recruter des joueurs déjà grands est indispensable.**

Objectif squad : avoir 2-4 joueurs avec 15-17+ de Jumping Reach, répartis sur différents postes pour couvrir les remplacements/blessures.

### Profil wonderkid idéal

| Attribut | Minimum | Correct | Idéal |
|----------|---------|---------|-------|
| Vitesse | 11 | 14 | 16 |
| Accélération | 14 | 15 | 18 |
| Dribbling | 10 | 13 | 19 |
| Anticipation | 10 | 13 | 19 |
| Concentration (DC/DL/DR) | 10 | 12 | 17 |

**Profil wonderkid GK idéal :**

| Attribut | Minimum | Correct | Idéal |
|----------|---------|---------|-------|
| Agility | 10 | 12 | 15 |
| Aerial Reach | 12 | 15 | 19 |
| Reflexes | 10+ | 12+ | 15+ (diminishing returns après ~11) |

---

## 4. Genie Scout & FM26 Player Scoring System {#outils}

### Hiérarchie des outils (du meilleur au moins bon)

Pour FM24 :
```
FM26 Scoring System (avec poids perso) > Poids perso dans Genie Scout > Fichier "Blended" > Fichier "FM24 v1"
```

Pour FM26 :
```
FM26 Scoring System (avec poids perso) > Poids perso dans Genie Scout > Fichier "Premier League 1.0" > Fichier FM26 v1
```

### Fichiers Genie Scout

**⭐ Premier League 1.0 (recommandé — FM24 ET FM26) :**
`https://files.catbox.moe/zhf2yl.grf`

Autres fichiers (moins récents) :
- FM24 Blended : `https://files.catbox.moe/f8hmj7.grf`
- FM24 Performance : `https://files.catbox.moe/8wskjk.grf`
- FM24 Youth : `https://files.catbox.moe/owbw3u.grf`
- FM26 (ancien) : `https://files.catbox.moe/r5xm3t.grf`

**Installation Genie Scout :**
1. `.grf` → `[Dossier GS] > Ratings`
2. Dans GS : bouton haut-gauche → Rating → Charger le fichier
3. Recharger à chaque mise à jour de GS

**Bugs connus de Genie Scout :**
- Les ratings de potential et de club sont incorrects
- Mettre des poids sur les attributs cachés (pressure, consistency, etc.) inverse les calculs
- Pour FM26 Scoring System (outil web, sans export), utiliser les rôles FM24 (Legacy) uniquement — les rôles FM26 ne sont pas éditables

### Poids FM26 Scoring System — Tous les postes outfield

```
Acceleration  78     Agility       34     Anticipation  50
Balance       46     Composure     44     Concentration 50
Determination 52     Dribbling     50     Finishing     27 (FM26: 48)
First Touch    7     Heading        4     Jumping Reach 53
Long Shots    10     Off the Ball   2     Pace          78
Passing        4     Stamina       35     Strength      30
Vision        27     Work Rate     43     Aggression    42
```

**Poids cachés (FM26 Scoring System uniquement) :**
```
Pressure          49     Professionalism   49
Consistency       49     Important Matches 42
Injury Proneness  50 (négatif)     Dirtiness  50 (négatif)
```

**Pour FM26, ajuster :**
```
Finishing 48 (au lieu de 27)
Long Shots 34 (au lieu de 10)
```

**Pour les rôles GK :** Utiliser la position GK avec ses poids spécifiques (voir section GK).

### Comment utiliser les ratings correctement

- Toujours trier par "Best [Position] Rating" — jamais par "Best Role Rating"
- Les rôles (Mezzala, Enganche, etc.) sont trompeurs — la pace/acc est importante même dans les rôles qui ne la "requièrent" pas
- Utiliser le rating **position** (ex : ST), pas le rating **rôle** (ex : Pressing Forward)
- Pour le "Target Striker" : utiliser la position SW (Sweeper) pour éviter que GS priorise les joueurs avec haute proficiency ST/AMC

---

## 5. Templates idéaux par poste {#templates}

### Concept

Les templates représentent les attributs d'un joueur après ~4 ans d'entraînement optimal. La version 115 CA est réaliste (≥50 joueurs disponibles dans le jeu). La version 200 CA est le plafond théorique.

### Attributs communs à TOUS les postes outfield (identiques !)

Les tests extensifs montrent que les attributs clés sont **essentiellement les mêmes pour tous les postes**, avec très peu de différences positionnelles significatives :

```
Pace/Acc      17-20  (le seuil le plus critique)
Jumping Reach 15-17  (au moins 1-2 joueurs à 17+ dans l'équipe)
Dribbling     13-16  (difficile à trouver/entraîner)
Anticipation  13+
Concentration 13+
Determination 13-14
Work Rate     8+
Composure     10-12
Balance       12
Stamina       12-13
Agility       10 (rendements décroissants au-delà)
Natural Fitness 10+
Strength      8 (attaquants : 8-10)
Finishing     7-8
Vision        7-8
Decisions     6-8 MAX (jamais plus !)
Dirtiness     ≤ 10 idéalement
Pressure      13+ (caché)
Consistency   13+ (caché)
```

**Attributs à 0 ou quasi-0 : Marking, Tackling, Heading, Positioning** pour tous les postes outfield.

### GK — Attributs spécifiques

```
Agility        14-17  (le plus important)
Aerial Reach   15-19
Reflexes       12-15  (diminishing returns après ~11, mais minimum nécessaire)
Concentration  13
Pace           8-12
First Touch    12
Technique      12
Command of Area 11
```

Poids Genie Scout GK (fichier Premier League 1.0) :
```
Agility 56, Aerial 56, Pace 52, Acc 52, Jump 56, First Touch 52, Technique 52,
Command of Area 48, Reflexes 44, Concentration 52
```

### Résultats de tests (Premier League, Man City)

```
Template 200 CA                               → 114 pts, +409 GD
Template 200 CA (str 20 + first touch 20)     → 114 pts, +242 GD (combo fort)
Template 115 CA (~118 CA moyen)               → ~112 pts, +183 GD (moyenne 5 runs)
20 pace/acc/jump/drib + 14 autres (169 CA)    → 114 pts, +251 GD
20 pace/acc/jump/drib + 12 autres (133 CA)    → 111 pts, +138 GD
1 CA templates (meilleur run)                 → 91 pts, +78 GD
```

→ **+25% de performance avec 11% de CA en moins** vs le joueur all-20-physicals basique.

---

## 6. Développement joueur : croissance optimale {#developpement}

### Conditions optimales de croissance

| Critère | Minimum | Idéal |
|---------|---------|-------|
| PA | 130 (PL standard) | 200 |
| Différence CA-PA | maximale | maximale |
| Installations d'entraînement | 17 étoiles | 20 |
| Matchs par saison | 15 min | 28-30 |
| Minutes cumulées | — | 2520 min (36 × 70 min) |
| Ambition | 6 | 10-13 |
| Détermination | 6 | 13 |
| Professionnalisme | 13 | 20 |

### CA growth cap annuel

```
Sans matchs       : ~12,5 CA/saison (max)
Avec matchs       : ~25,5 CA/saison (max)
```

La **différence CA-PA est un multiplicateur** : ne "remplissez" pas trop tôt le CA avec des mentals/technicals si la vitesse/acc est encore basse. Entraînez d'abord les physiques.

### Gains de training réels attendus (meta training, ~4 ans, cadre réaliste)

```
Pace             +3,5  (peut être +6/7 sur jeunes joueurs à faible pace)
Acceleration     +2,5  (peut être +4 sur jeunes)
Agility          +1,0
Balance          +1,0
Stamina          +0,25
Dribbling        +0,1  (quasi nul !)
Strength         +0,1

Jumping Reach    -1,0  (baisse !)
Natural Fitness  -0,5  (baisse légèrement)
Anticipation     -0,25 (baisse)
Concentration    -0,25 (baisse)
Work Rate        -0,25 (baisse)
Composure        -0,5  (baisse)

Finishing        -0,1  (baisse légèrement)
Vision           -0,1  (baisse légèrement)
```

**Conclusion cruciale :** Le meta training est excellent pour pace/acc/agility/balance, mais **fait baisser** la plupart des mentals et certains technicals. Partir de bonnes valeurs de base en mentals est donc essentiel puisqu'ils ne s'amélioreront pas.

---

## 7. Temps de jeu : impact sur la progression {#tempsdjeu}

### Par tranche d'âge

```
14-18 ans : sans matchs → ~60% du potentiel (~12 CA/saison)
            avec 20-30 matchs → ~20 CA/saison
19-20 ans : sans matchs → ~35% (~5 CA/saison)
            avec 20-30 matchs → ~14 CA/saison
21-26 ans : sans matchs → ~0 CA
            avec 20-30 matchs → ~12 CA/saison
GK        : sans matchs viable jusqu'à 20 ans (~20-35% du potentiel max)
```

### Valeur des matchs U18/U23 vs seniors

```
14-18 ans : U18/U23 ≈ 75% des matchs seniors
19-20 ans : ≈ 64%
21-23 ans : ≈ 50%
24-26 ans : ≈ 30%  → prêt senior indispensable
```

**Points clés :**
- Le jeu compte les **minutes jouées**, pas les apparitions
- Entrer après la 70e minute peut être **moins efficace que pas d'apparition** (minutes d'entraînement perdues)
- Le résultat du match n'a **aucun impact** sur la progression
- Les matchs amicaux seniors sont légèrement moins efficaces que U18/U23

### Ligue optimale pour les prêts

D'après les tests de force relative des ligues (du plus au moins fort) :
```
La Liga > Premier League  [gap important]  Bundesliga > Ligue 1 > Championship
```

**Recommandation prêt :** Ligue 1 offre un bon équilibre entre niveau suffisant et temps de jeu accessible pour les jeunes joueurs.

### Placement d'équipe

```
14-18 ans : U18/U21 ≈ 95% aussi efficace que l'équipe première
19-23 ans : ≈ 90%
24-26 ans : ≈ 55%  → prêt senior indispensable
```

**FM26 — bug training U18/U21 :** L'entraînement général des équipes jeunes n'est pas modifiable. **Solution :** Intégrer les meilleurs jeunes dans l'effectif principal avec l'option "disponible pour U18/U21".

---

## 8. Training : le régime optimal {#training}

### Classement des régimes d'entraînement

Tests réalisés sur 43 combinaisons de training différentes, évaluées selon trois critères (gains globaux CA, gains dribbling, gains pace/acc, et efficacité CA).

**Classement "performance absolue" :**
```
1. [Physical][Match Practice][Attacking][Defending]
2. [Physical][Match Practice][Attacking]×2
3. Handling, Shot Stopping, Attacking, Physical, Chance Conversion, Aerial Defence, Ground Defence, Distribution
4. [Physical][Quickness][Attacking]×3
5. [Quickness] + [Match Practice] + [Attacking]×2  ← ancien méta, encore bon
```

**Classement "efficacité CA" (gains/CA dépensé) :**
```
1. [Physical]×2[Resistance][Attacking]×2
2. [Physical]×2[Attacking]×2
3. [Physical][Quickness][Attacking]×3
4. [Quickness][Attacking][Match Practice]
```

**Recommandations pratiques :**

- **Si faible gap CA-PA ou physiques insuffisants → Régime 1 : [Physical]×2[Attacking]×2**
- **Si bon gap CA-PA et focus mentals → Régime 1 du classement absolu : [Physical][Match Practice][Attacking][Defending]**
- **L'ancien meta [Quickness + Match Practice + Attacking×2]** reste dans le top 5, mais n'est plus le #1.

### Paramètres de récupération (inchangés)

- 3 premières icônes cœur : "No pitch or gym work"
- 2 dernières icônes cœur : "Double intensity"

### Full Rest (cas spécifiques)

Avantages : meilleur gain pace/acc absolu  
Inconvénients : technicals/mentals baissent et **ne se récupèrent jamais**

Recommandé seulement si :
- Joueur avec très faible gap CA-PA
- Vitesse/acc de départ < 11
- Ligue de faible niveau
- Besoin urgent de résultats

**Pré-saison :** 3-5 semaines de full rest dans tous les cas pour un boost physique sans conséquences.

### Stratégie pour les jeunes (U18)

Phase U18 (15-18 ans) : Envisager full rest pour maximiser la base physique.  
Phase U21 (18-20 ans) : Basculer sur le régime standard.

Dilemme : le dribbling est quasi-impossible à récupérer une fois perdu. Mais pace/acc est plus important. À vous de choisir selon la situation.

### Rôles en entraînement individuel

**Ne jamais assigner de rôle spécifique** (Enganche, Mezzala...) dans l'entraînement individuel. Laisser sur le poste par défaut. Les rôles dévient les gains CA vers les attributs du rôle (+3%), pénalisant la pace/acc.

### Exploit assistant manager

Configurez votre calendrier pour toute la saison → **déléguez "entraînement général"** à un staff member. Zéro plainte de mécontentement liée à l'entraînement.

### Import calendrier FM26

1. Modifier le calendrier → Créer nouveau → Calendriers personnalisés → Charger → Sauvegarder
2. Avancer d'un jour (ou relancer le jeu si ça n'apparaît pas)

---

## 9. Fitness Management {#fitness}

### Hiérarchie d'importance

**Match Sharpness > Condition > Fatigue**

```
100% → 90% sharpness = -33% win rate
(Plus grand que l'impact maximal de la fatigue)
```

Plus la match sharpness est basse, plus les blessures augmentent exponentiellement (atténué par le low-intensity meta training).

### Exemple de semaine type (match le samedi)

```
Dimanche  : 3× Rest (récupération post-match)
Lundi     : Recovery complète
Mardi     : Attacking / Recovery / Rest
Mercredi  : Match Practice / Recovery / Rest
Jeudi     : Physical / Recovery / Rest
Vendredi  : Quickness focus / Rest (léger)
Samedi    : Match + 2× Rest
```

---

## 10. Moral & Momentum {#moral}

### Impact du moral sur les win rates (vs "Okay")

| Niveau | Win rate |
|--------|----------|
| Perfect | 50,2% |
| Very Good | 49,1% |
| Okay | 38,7% |
| Quite Poor | 37,2% |
| Abysmal | 33,0% |

→ Différence réaliste : **~12%** de win rate. Equivalent à consistency 8 vs 20.

- La **rotation** est significativement néfaste au momentum positif
- Exploit assistant manager (délégation entraînement) supprime les plaintes qui nuisent au moral

---

## 11. GK : cas particulier {#gk}

### Révision des priorités (mise à jour majeure)

**L'ancienne hiérarchie Agility > Aerial Reach > Reflexes s'est complexifiée :**

- **Reflexes** : frappe diminishing returns après ~10-11. Un minimum est nécessaire pour fonctionner (HarvestGreen le teste en réduisant de 20 à 1 — ce qui capte surtout la pénalité en dessous d'un seuil, pas l'avantage au-dessus).
- **Agility + Aerial Reach** : restent très importants, confirmés.
- **Pace/Acc pour GK** : optimaux autour de 5-8, pas 20. Les meilleurs GK en base ont souvent 8-10 acc. Ne pas chercher un GK ultra-rapide.
- **Agil + Ref + Aer seul n'est pas suffisant** pour atteindre le meilleur résultat — d'autres attributs GK contribuent (en cours de tests).
- **First Touch et Technique** semblent avoir plus d'impact GK que d'autres attributs (inclus dans les poids à 52 dans le fichier Premier League 1.0).

### Exploit penalties (toujours valable)

Les attributs set pieces ont un poids CA de **0** pour le GK. Trouvez un GK avec bonne Composure + Penalty Taking → faites-en votre tireur de penalties. Aucun coût.

### GK dans la valeur d'équipe

Un GK boosté de 104 CA à 135 CA (agil/ref/aer à 20) n'a pas fait monter l'équipe de position. **Le GK a une valeur plafonnée** et n'est pas un game-changer au niveau Premier League.

---

## 12. Tests dans différentes ligues {#ligues}

Les mêmes attributs fonctionnent partout. Les ligues varient en force, pas en attributs requis.

**Classement de force (mesuré avec le même template 15 pace/acc) :**
```
La Liga (1ère)          ← plus compétitif
Premier League (1ère)
[gap significatif]
Bundesliga (1ère)
Ligue 1 (1ère)
Championship (2e div anglaise)
```

**Implications pour les prêts :** Prêter en Ligue 1 est probablement le meilleur équilibre (suffisamment fort pour le développement, assez accessible pour du temps de jeu régulier).

---

## 13. Pièges à éviter {#pieges}

### ❌ Erreurs courantes

**Mettre Decisions > 10** — coût CA immense, impact quasi nul. Un seul joueur avec hautes Decisions (GK ou DC) peut avoir un léger bénéfice.

**Ignorer Jumping Reach** — c'est le 3e attribut le plus important. DC avec 13 JR = risque de relégation.

**Ne pas recruter plusieurs joueurs avec JR élevé** — si votre seul joueur JR 17 est blessé/en vacances/suspendu, vous avez un problème sérieux.

**Pondérer les attributs cachés dans Genie Scout** — bug de calcul, inverse les résultats. Utiliser des filtres manuels.

**Utiliser le "Best Potential" rating de Genie Scout** — incorrecte à cause d'un bug.

**Utiliser les ratings de rôle au lieu de position** — les rôles ignorent la pace/acc dans leurs calculs.

**Assigner un rôle dans l'entraînement individuel** — pénalise les gains de pace/acc.

**Laisser des joueurs sans matchs après 21 ans** — progression = quasi 0 sans matchs seniors.

**Ignorer Stamina** — plus importante qu'estimé initialement. Stamina 8 vs 20 = amélioration notable de classement.

**Entraîner le Dribbling** — +0,1 sur 4 ans. Chercher dès le recrutement.

**Mettre des joueurs 70+ min en fin de match systématiquement** — compte pour moins que pas d'apparition du tout dans certains cas.

**Surestimer Reflexes pour les GK** — diminishing returns après ~11. Priorité à Agility + Aerial Reach.

**Surestimer Pace pour les GK** — optimum autour de 5-8, pas 15-20.

---

## 14. Checklist récapitulative {#checklist}

### Avant de signer un joueur

- [ ] Poste naturel (20 proficiency) dans le poste visé ?
- [ ] Pace/Acc ≥ seuil minimum pour votre division ?
- [ ] Decisions ≤ 10 ?
- [ ] Dirtiness ≤ 14 ?
- [ ] Professionalism ≥ 8 ?
- [ ] Determination ≥ 6 ?
- [ ] Work Rate ≥ 6 ?
- [ ] Pressure ≥ 8 (caché — filtre manuel) ?
- [ ] Consistency ≥ 8 (caché — filtre manuel) ?
- [ ] Important Matches ≥ 8 (caché — filtre manuel) ?
- [ ] Natural Fitness ≥ 7 ?
- [ ] Jumping Reach : ai-je déjà assez de joueurs avec 15-17+ dans le squad ?
- [ ] Pour GK : Agility 12+ et Aerial Reach 15+ ?
- [ ] Stamina ≥ 8 ?

### Chaque début de saison

- [ ] 3-5 semaines de full rest en pré-saison
- [ ] Calendrier d'entraînement configuré selon objectif (performance absolue ou efficacité CA)
- [ ] Focus individuel Quickness/Physical activé sur double intensité
- [ ] Délégation de l'entraînement général à l'assistant manager
- [ ] Vérifier Jumping Reach des nouveaux recrues

### Chaque semaine

- [ ] Vérifier match sharpness (priorité absolue)
- [ ] Ajuster rest/recovery selon état de forme
- [ ] Éviter la rotation excessive (nuisible au momentum)
- [ ] Surveiller le moral global

### Recrutement continu

- [ ] Utiliser fichier Premier League 1.0 (zhf2yl.grf) dans Genie Scout
- [ ] OU utiliser FM26 Player Scoring System avec les poids du §4
- [ ] Filtrer manuellement sur Pressure/Consistency/Important Matches/Dirtiness
- [ ] Trier par "Best [Position] Rating" — jamais par rôle
- [ ] Prêter systématiquement les 21+ sans temps de jeu senior

---

*Guide v2 compilé à partir du thread FM-Arena (Oct 2025 – Juin 2026), pages 1-12, basé principalement sur les recherches de GeorgeFloydOverdosed, EBFM, HarvestGreen22, Orion et la communauté FM-Arena. Les données évoluant encore activement, consulter les dernières pages du thread pour les mises à jour sur le fichier GS et les poids FM26 Scoring System.*

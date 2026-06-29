# Product

## Register

product

## Users

Un seul utilisateur : le manager FM lui-même. Contexte d'usage : session de jeu active, besoin de décisions rapides sur l'effectif. Il jongle entre FM et cet outil, souvent en plein écran. Il est à l'aise avec la densité de données (FM en génère beaucoup) et attend une interface qui lui rende l'information immédiatement lisible, sans friction.

## Product Purpose

FM Scouting Tool est un outil desktop JavaFX qui ingère des exports FMRTE (TSV) pour analyser un effectif de Football Manager. Il permet de scorer les joueurs selon des critères personnalisés, de filtrer, comparer, et composer des onzes. Il existe parce que l'interface native FM rend certaines analyses trop fastidieuses ; cet outil les fait en quelques secondes.

Succès = l'utilisateur trouve le bon joueur pour le bon poste en moins de 30 secondes.

## Brand Personality

Sobre · Classé · Moderne

L'outil ne cherche pas à impressionner, il aide à décider. Le ton est celui d'un outil professionnel discret : il ne s'impose pas, il rend service. Aucune animation décorative, aucun chrome inutile. L'identité visuelle est dictée par le contenu, pas l'inverse.

## Anti-references

- **Excel / tableur générique** : grilles lourdes, bordures partout, pas d'identité, aucune hiérarchie visuelle autre que la couleur de cellule.
- **Dashboard analytics générique** (Grafana, Metabase) : charts empilés sans contexte, palette flat, trop utilitaire.
- **App SaaS crémeuse** (Notion, Linear en mode "onboarding") : trop de breathing room, typographie trop lisible-marketing, pas assez dense pour un usage data.

## Design Principles

1. **Densité sans bruit** : maximiser l'information à l'écran sans jamais sacrifier la lisibilité des données clés. La densité doit être perçue comme de la puissance, pas du désordre.
2. **Séparation par la lumière, pas par le chrome** : les bordures ne séparent pas les zones — la couleur de fond le fait. Zéro bordure décorative.
3. **Les données parlent en blanc** : les valeurs numériques importantes (scores, attributs, salaires) sont toujours dans la couleur la plus lumineuse. Les labels et métadonnées reculent.
4. **Un seul accent, utilisé avec parcimonie** : la couleur violette (#6c72e8) sert uniquement pour les éléments interactifs actifs et les indicateurs de focus. Elle n'est pas décorative.
5. **Le contexte précède le détail** : chaque vue montre d'abord la vue d'ensemble (KPIs, synthèse), puis laisse l'utilisateur plonger dans le détail (table, fiche joueur).

## Accessibility & Inclusion

- Usage solo sur desktop macOS/Windows, pas de besoins d'accessibilité spécifiques déclarés.
- Contraste texte principal sur fond : minimum 4.5:1 visé.
- JavaFX : pas de WCAG strict applicable, mais les principes de contraste et de taille de cible (≥ 44px pour les éléments cliquables) sont respectés.
- Couleurs fonctionnelles (vert/rouge/orange pour les scores) toujours accompagnées de valeurs numériques — pas de couleur seule comme seul indicateur.

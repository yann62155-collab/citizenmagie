# Citizen Magie

Mod NeoForge 21.1.215 (Minecraft 1.21.1) du serveur RP Citizen : barrières magiques et runes posées sur une sélection WorldEdit.

Le mod va sur le serveur **et** chez les joueurs. Sans lui (console), la magie est affichée en particules et la barrière bloque quand même.

## Poser une magie (permission 2)

1. Sélectionner la zone avec WorldEdit (`//wand`, `//sel sphere`, `//sel cyl`...), ou `/magie pos1` puis `/magie pos2`.
2. Créer :

| Commande | Effet |
|---|---|
| `/magie barriere <magie>` | mur magique ; une sélection épaisse devient une enceinte fermée |
| `/magie dome <magie>` | dôme de protection |
| `/magie cercle <magie>` | cercle rituel au sol |
| `/magie runes <magie>` | runes gravées sur les murs de la sélection |

Magies : `luminomancie`, `pyromancie`, `hematomancie`, `furynocturne`, `dragonblanc`, `dragonnoir`.

## Régler la magie la plus proche

| Commande | Effet |
|---|---|
| `/magie passage personne` | personne ne passe |
| `/magie passage joueurs` | tout le monde passe |
| `/magie passage faction:dragonnier mancie:toutes` | plusieurs choix possibles : factions de Citizen Factions, mancies de Citizen Mancie |
| `/magie voir toujours` ou `approche` | runes toujours visibles, ou seulement quand on s'approche |
| `/magie couleur <magie>` | change la couleur |
| `/magie puissance <0.3 à 1.6>` | intensité |
| `/magie liste` | magies du monde |
| `/magie enlever [numéro]` | retire la magie |

Une barrière neuve ne laisse passer personne ; un cercle laisse passer tout le monde. Les joueurs en créatif et en spectateur passent toujours. Les monstres sont bloqués.

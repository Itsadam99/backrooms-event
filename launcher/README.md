# Takuma Launcher · Backrooms

Launcher Electron de l’événement Takuma Backrooms pour Minecraft 1.20.1 avec Fabric. Le profil de jeu est défini dans `backrooms-profile.js`. L’interface se trouve dans `index.html` et `ui/`.

## Lancer en développement

Depuis la racine du dépôt, exécuter `npm ci`, puis `npm start`.

## Construire l’installeur Windows

La commande `npm run build` attend les archives `ressource/backrooms-pack.zip` et `ressource/takuma-gamefiles-21.1.228.1.zip`. Elles sont distribuées séparément des sources.

`npm run build` produit deux fichiers :

- `dist/Takuma Launcher Setup <version>.exe` : le setup à envoyer aux joueurs (environ 860 Mo) ;
- `installer/dist/Takuma Launcher Setup <version>.exe` : l'installeur HTML qui embarque ce setup. Il est en simple stockage (`"compression": "store"` dans `installer/package.json`) : le setup est déjà compressé, et 7-Zip en compression maximale manquait de mémoire.

Le pack du profil Backrooms (`ressource/backrooms-pack.zip`) contient les mods, dont le jar construit depuis `mod/` : après un changement du mod, on le remplace dans le pack avant de reconstruire le launcher.

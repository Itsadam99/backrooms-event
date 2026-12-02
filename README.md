# Takuma Backrooms

Tout l'event Backrooms de Takuma : le launcher, le mod, le serveur et le guide de l'event. Minecraft 1.20.1 avec Fabric, par-dessus le mod SP-Backrooms Revamped.

| Dossier | Ce que c'est |
|---|---|
| `launcher/` | Le Takuma Launcher (Electron) et son profil Backrooms. Voir `launcher/README.md`. |
| `mod/` | Notre mod d'addons : règles de l'event, rôles, énigmes, Skinwalker, lobby, `/bk`. Voir `mod/README.md`. |
| `serveur/` | Config du serveur, scripts de lancement et guides (`LISEZ-MOI.md` pour la régie, `JOUER-AVEC-UN-AMI.md`). Les mods à y mettre sont listés dans `serveur/MODS.md`. |
| `site/` | Le guide de l'event (`dist/`) et le récap du format (`RECAP-BACKROOMS.md`). |

Ce qui n'est pas dans le dépôt, parce que c'est trop gros ou que ça appartient à quelqu'un d'autre :

- les jars des mods, dont SP-Backrooms Revamped (`serveur/MODS.md` explique comment les récupérer) ;
- les archives du launcher (`backrooms-pack.zip`, `takuma-gamefiles-*.zip`) ;
- les mondes, journaux et fichiers de joueurs du serveur.

## Travailler à deux

1. Récupérer le dépôt : `git clone https://github.com/Itsadam99/backrooms-event.git`.
2. Avant de commencer : `git pull` sur `main`, puis une branche à soi, par exemple `git checkout -b nouvelle-idee`.
3. Faire ses changements, puis `git add`, `git commit` et `git push -u origin nouvelle-idee`.
4. Ouvrir une pull request sur GitHub vers `main`, la relire à deux, puis la fusionner.

Une branche par sujet, et on évite de toucher aux mêmes fichiers en même temps. Le jar du mod doit être exactement le même sur le serveur et chez tous les joueurs : après un changement dans `mod/`, on reconstruit, puis on remet le jar à jour des deux côtés.

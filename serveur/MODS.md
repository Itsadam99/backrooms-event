# Les mods du serveur

Les jars ne sont pas dans le dépôt : ils sont trop gros et appartiennent à leurs auteurs. Ce sont les mêmes que dans le pack du launcher (`launcher/ressource/backrooms-pack.zip`, hors dépôt aussi). Le plus simple : installer le launcher, lancer une fois le profil Backrooms, puis copier les jars depuis `%APPDATA%\takuma-launcher\.takuma-backrooms\mods`.

À mettre dans `serveur/mods/` :

| Fichier | Rôle |
|---|---|
| `fabric-api-0.92.12+1.20.1.jar` | Fabric API |
| `spb-revamped-1.20.1-1.2.0.jar` | SP-Backrooms Revamped, les Backrooms eux-mêmes (licence LGPL-3.0) |
| `takuma-backrooms-addons-0.1.0.jar` | Notre mod, construit depuis `mod/` |
| `geckolib-fabric-1.20.1-4.8.6.jar` | Dépendance de spb-revamped |
| `tacz-refabricated-1.0.1-forge1.2.0-hotfix+mc1.20.1.jar` | Armes (TaCZ) |
| `ForgeConfigAPIPort-v8.0.3-1.20.1-Fabric.jar` | Dépendance de TaCZ |
| `voicechat-fabric-1.20.1-2.6.27.jar` | Chat vocal de proximité |
| `ferritecore-6.0.1-fabric.jar`, `modernfix-fabric-5.25.2+mc1.20.1.jar` | Mémoire et démarrage plus rapide |

Côté joueurs, le pack ajoute ModMenu, Replay Mod et Sound Physics Remastered, plus deux mods pour les petits PC : EntityCulling 1.12.2 (ne dessine pas les entités cachées derrière les murs) et Dynamic FPS 3.11.4 (baisse les FPS quand le jeu est en arrière-plan). Ils sont inutiles sur le serveur. Sodium, Embeddium, Rubidium et OptiFine sont incompatibles avec le rendu du mod Backrooms (Veil).

Le serveur lui-même : Fabric 1.20.1 (`fabric-server-launch.jar`, Fabric Loader 0.20.1 comme le serveur actuel), Java 17 ou plus. Au premier lancement, il télécharge Minecraft et crée le monde. Le lobby (le plateau de tournage) se construit tout seul.

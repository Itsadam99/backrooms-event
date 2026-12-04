# Le mod d'addons Takuma Backrooms

Mod Fabric 1.20.1 (`takuma-backrooms`, paquet `fr.takuma.backrooms`) qui ajoute les règles de l'event par-dessus SP-Backrooms Revamped : escouades, rôles et leurs outils, énigmes, Skinwalker, lobby, commande `/bk`, menus du launcher dans le jeu.

## Construire

1. Java 21 (JDK). Le mod vise Java 17, Gradle tourne avec 21.
2. Mettre `spb-revamped-1.20.1-1.2.0.jar` dans `mod/libs/` (voir `serveur/MODS.md` pour le récupérer). Il n'est pas dans le dépôt : 116 Mo, au-dessus de la limite de GitHub.
3. Dans `mod/` : `./gradlew build` (ou `gradlew.bat build` sous Windows).
4. Le jar sort dans `mod/build/libs/takuma-backrooms-addons-0.1.0.jar`. Il faut le même jar sur le serveur et chez les joueurs.

## Tester sans lancer le jeu

Un serveur lancé avec `-Dtakuma.selftest=true` joue une partie avec de faux joueurs dans les vrais niveaux, puis s'arrête et écrit `SELFTEST OK` ou la liste des échecs dans son journal. Exemple depuis le dossier du serveur, sur un monde jetable :

```
java -Dtakuma.selftest=true -jar fabric-server-launch.jar nogui --port 25570 --universe test --world selftest
```

## Où trouver quoi

| Dossier | Contenu |
|---|---|
| `src/main/java/fr/takuma/backrooms/game` | Règles de l'event : départ (`GameStarter`, `Descent`), lobby (`Lobby`, `VillageLobby` en secours), énigmes (`Puzzles`), Skinwalker, messages (`Msg`) |
| `src/main/java/fr/takuma/backrooms/client` | Côté joueur : menus, HUD, écrans des objets (téléphone, panneau à symboles, carnet), effets |
| `src/main/java/fr/takuma/backrooms/mixin` | Modifications du jeu et de spb-revamped |
| `tools/items/gen_items.py` | Génère les modèles 3D et textures des objets. `thirdperson.html` montre les objets tenus en main (lancer d'abord `python gen_items.py items_bundle.js`) |
| `tools/gui/gen_gui.py` | Textures du téléphone et des symboles du panneau |
| `tools/menu/` | Outils du menu principal (rendu du Level 0, lettrage) |
| `src/main/java/fr/takuma/backrooms/tournage` | Le lobby plateau de tournage : lecture de `plateau.json` (`Plateau`) et construction du décor (`PlateauBuilder`) |
| `src/main/java/fr/takuma/backrooms/client/tournage` | Les figurants du plateau et la cinématique d'intro jouée dans le jeu (`Tournage`) |
| `tools/tournage/gen_plateau.py` | Écrit `plateau.json` (décor, étages de la chute, figurants, caméra, sous-titres, sons, effets) et les skins des figurants |
| `tools/tournage/gen_voix.py` | Les voix de la cinématique (synthèse edge-tts, son de caméscope) et leurs durées (`voix.json`). Pour une vraie voix : poser son `.ogg` à la place, puis `python gen_voix.py --durees` |
| `tools/tournage/gen_skins.py` | Les skins des figurants, dessinées pixel par pixel (visage, ombres, calque extérieur). `skins.html` les montre en 3D |
| `tools/deco/gen_deco.py` | Les modèles 3D du décor (conteneurs, voitures, camion, caravanes, fauteuils, projecteurs, caméra...), affichés par le jeu à leur place (`props` dans `plateau.json`), avec des barrières invisibles dedans. `deco.html` est le catalogue |
| `tools/tournage/animatique.html` | Rejoue la cinématique et montre le décor dans le navigateur (`?t=12`, `?view=x,y,z,lacet,tangage,champ`). Les vraies textures viennent de `python textures.py` (hors dépôt) |

Le lobby est un plateau de tournage dans sa propre dimension (`takuma-backrooms:plateau`). Au lancement d'une partie, chaque joueur voit la cinématique dans le jeu (vue du caméraman, il recule, passe à travers le sol et les étages des Backrooms construits sous le plateau) ; le serveur le pose au Level 0 pendant la neige de la cassette, puis la caméra crève le plafond du Level 0 et se relève. `/bk intro` la rejoue sans lancer de partie, `/bk lobby construire` reconstruit le plateau. Pour changer la mise en scène, modifier `gen_plateau.py`, le relancer, puis recompiler.

Les textes de l'event sont en français, au vouvoiement, en phrases complètes. Chaque message du chat commence par le préfixe « Backrooms » (`Msg.of`).

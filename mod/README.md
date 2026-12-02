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
| `src/main/java/fr/takuma/backrooms/game` | Règles de l'event : départ (`GameStarter`, `Descent`), lobby (`Lobby`, `VillageLobby`), énigmes (`Puzzles`), Skinwalker, messages (`Msg`) |
| `src/main/java/fr/takuma/backrooms/client` | Côté joueur : menus, HUD, écrans des objets (téléphone, panneau à symboles, carnet), effets |
| `src/main/java/fr/takuma/backrooms/mixin` | Modifications du jeu et de spb-revamped |
| `tools/items/gen_items.py` | Génère les modèles 3D et textures des objets. `thirdperson.html` montre les objets tenus en main (lancer d'abord `python gen_items.py items_bundle.js`) |
| `tools/gui/gen_gui.py` | Textures du téléphone et des symboles du panneau |
| `tools/menu/` | Outils du menu principal (rendu du Level 0, lettrage) |

Les textes de l'event sont en français, au vouvoiement, en phrases complètes. Chaque message du chat commence par le préfixe « Backrooms » (`Msg.of`).

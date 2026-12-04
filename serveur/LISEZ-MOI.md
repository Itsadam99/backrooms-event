# Serveur Backrooms · Takuma

Minecraft 1.20.1 avec Fabric. Les joueurs passent par le profil « Backrooms » du Takuma Launcher, qui installe les mêmes mods.

## Ce qu'il y a dans `mods/`

| Mod | Rôle |
|---|---|
| spb-revamped 1.2.0 | Les Backrooms elles-mêmes (niveaux, Skinwalker, shaders côté joueur) |
| takuma-backrooms-addons | Les règles de l'event, le lobby, l'accueil Takuma, les modules HUD, `/bk` |
| fabric-api, geckolib | Dépendances |
| voicechat | Chat vocal de proximité (le Skinwalker du mod s'en sert aussi) |
| ferritecore, modernfix | Moins de mémoire, démarrage plus rapide |

Côté joueurs, le pack ajoute aussi Sound Physics Remastered (écho et réverbération dans les couloirs) et ModMenu.
Le jar des addons doit être le même sur le serveur et dans le pack des joueurs.

## Installation sur le VPS

1. Installer Java 17 (ou plus) : `apt install openjdk-17-jre-headless`
2. Copier tout ce dossier sur le VPS.
3. Premier lancement : `./start.sh`. Si le serveur demande d'accepter l'EULA de Minecraft, lis-la (https://aka.ms/MinecraftEULA), mets `eula=true` dans `eula.txt` et relance.
4. Ouvrir les ports : **25565 en TCP** (Minecraft) et **24454 en UDP** (chat vocal).
5. Mémoire : `RAM=10G ./start.sh`. Compte environ 8 Go pour 48 joueurs.

Le **lobby est un plateau de tournage**, dans un monde à part (`takuma-backrooms:plateau`) qui se construit tout seul au premier démarrage : sol en béton, conteneurs, entrepôt, projecteurs, camion de l'équipe, chaise du réalisateur, table du catering, à la tombée du jour (l'heure est figée). L'équipe du film est là : le réalisateur, l'assistant au clap, le perchiste, un acteur, et quelqu'un en costume de singe sur le conteneur. Un grillage (et un mur invisible au-dessus) entoure le plateau : qui s'en échappe quand même est ramené au point d'apparition. Au lobby, on est invincible et on n'a jamais faim, et le rendu reste celui de Minecraft classique (l'effet VHS et la lampe torche du mod ne s'activent que dans les Backrooms). Les joueurs y apparaissent tant qu'aucune partie ne tourne.

La liste des joueurs (Tab) reste vide pendant tout l'event : personne ne peut voir qui est encore là, mort ou transformé. Un monde qui avait encore un ancien lobby (le village ou celui dans le ciel) bascule tout seul sur le plateau au prochain démarrage.

## Lancer une partie

Une seule commande, pour un opérateur : **`/bk start`** (ou `/backroom start`, `/br start`). Par défaut 120 minutes : `/bk start 90` pour 1 h 30.

Tout se fait ensuite tout seul :

1. Escouades de 4 tirées au sort parmi les joueurs connectés (ceux en spectateur ne jouent pas : la régie se met en spectateur avant).
2. La cinématique de départ (voir plus bas).
3. À l'arrivée seulement : rôles et outils (caméraman, opérateur radio, cartographe, électricien avec 2 fusibles), 32 steaks et 2 piles pour chacun, et les 5 morceaux de clé de chaque escouade, qui partent chez les autres escouades.
4. Règles du jeu : coordonnées cachées (F3 et module), pas de garde d'inventaire.
5. Portes de sortie posées au Level 0, loin du centre, et au Level 1, chacune avec un boîtier électrique.
6. La cinématique, jouée dans le jeu pour chaque joueur : on voit par le caméscope du caméraman, image 4:3 de cassette. Le clap, la scène du singe sur le conteneur, « Coupez ! », puis le réalisateur demande de reculer encore un peu... et le caméraman passe à travers le sol. Pendant l'écran noir, chaque escouade est posée à un endroit différent du Level 0, loin des portes ; la caméra tombe du plafond, choc au sol, et on se relève. La partie démarre à ce moment. Pendant la cinématique, on ne peut pas bouger et les autres joueurs sont cachés. Un joueur déconnecté pendant le départ rejoint son escouade à sa reconnexion.

Avec une seule escouade (une partie de test), il n'y a pas de clé à reconstituer : la dernière sortie est déjà ouverte.

## Le déroulé

Le mod enchaîne ses niveaux : Level 0 → Level 1 → Level 2 (ou 324) → Poolrooms → Champ infini → surface. Chacun change de niveau quand lui-même trouve la sortie, mais **la sortie de chaque étage reste fermée tant que l'escouade n'a pas résolu son énigme** : le joueur est remonté, avec un message.

- **Level 0 · le code de l'interphone** : le caméraman filme les symboles cachés sur les murs (« symbole n°2 = lune ») ; l'opérateur radio, près d'un interphone, entend l'ordre (« 3, 1, 4, 2 »). On entre les 4 symboles sur un panneau à symboles (clic droit, puis cliquer dans le chat). Ensuite, trouver un trou dans le sol.
- **Level 1 · le tableau électrique** : le journal du cartographe donne le schéma (« II → I → III ») ; l'électricien, multimètre en main, répare les boîtiers numérotés d'un tableau dans cet ordre. Mauvais ordre : coupure de courant pour tout le monde autour.
- **Level 2 · le message coupé** : les caisses contiennent les 3 cassettes de l'escouade ; il faut qu'un membre les écoute toutes (une cassette volée bloque l'autre escouade).
- **Champ infini · la clé** : la dernière sortie ne s'ouvre qu'avec la clé complète. Elle se reconstitue toute seule dès qu'un membre a les 5 morceaux sur lui. Arriver à la surface = sorti.
- **Caisses** (tous les niveaux) : fusibles, soins, nourriture, munitions, parfois un Glock ou un AK (TaCZ). Le premier qui ouvre prend tout.
- Chaque escouade a **sa propre solution** : une info donnée par une autre escouade peut être fausse.
- **Traits secrets** (un joueur sur cinq environ) : Tueur, Possédé (ses outils lui mentent), Génie, Peureux, Blessé, Bavard. Chacun a un bonus et un défaut, annoncés en privé à l'atterrissage.
- **Lampe torche** (touche du mod) : elle a maintenant une pile, environ huit minutes de lumière. Une pile neuve (clic droit) la recharge. Les caisses en contiennent.
- **Panneau à symboles** : clic droit ouvre un clavier de seize symboles à l'écran. Des flèches peintes sur les murs mènent aux panneaux, aux interphones et aux tableaux électriques.
- **Interphones du Level 0** : les événements du mod (coupures, grésillements, musiques, annonces) arrivent un peu plus souvent pendant une partie, et la voix « Would you like to be my friend? » passe au moins une fois, entre 5 et 9 minutes après l'arrivée.
- **Caméscope** (caméraman) : clic droit maintenu pour filmer. Le viseur zoome, encadre les traces cachées sur les murs (même derrière une cloison) et enregistre celles qui sont dans le cadre à moins de 12 blocs. On avance lentement en filmant.
- **Talkie** (opérateur radio) : la transmission s'affiche sur l'écran du talkie, avec une aiguille vers la source. Interphone à côté : l'ordre du code. Sinon la direction de l'objectif le plus proche de l'étage, ou les appels d'un coéquipier enfermé.
- **Carnet** (cartographe) : s'ouvre à l'écran. L'état de l'escouade, l'avancée des énigmes, le plan recopié près d'un plan mural, et qui détient chacun de vos morceaux.
- **Multimètre** (électricien) : tenu en main, son aiguille monte et il crépite à l'approche d'un boîtier électrique ; les boîtiers proches s'affichent (jaune sans courant, vert alimenté).
- **Couteau** : un coup dans le dos fait double dégâts. **Combinaison complète** : on respire sous l'eau. **Eau d'amande** : 2 coeurs, Régénération II pendant 5 secondes et Absorption I pendant 1 minute.
- **Cassettes** : elles passent sur l'écran du lecteur. Quand une escouade reconstitue sa clé, ses membres voient les cinq morceaux se rejoindre à l'écran.
- **Skinwalker** : toutes les 15 à 28 minutes, il traque un joueur isolé de chaque escouade. S'il l'attrape, une cage se construit plus loin dans le niveau. Les autres ont 5 minutes pour venir ouvrir le verrou, sinon le joueur devient un fantôme.
- **PvP** : autorisé. Le tueur est marqué 10 minutes (visible à travers les murs).
- Messages à 30, 10, 5 et 1 minute(s) de la fermeture, barre jaune pendant les 10 dernières minutes.

## Les commandes

| Commande | Effet |
|---|---|
| `/bk start [minutes]` | Lance tout |
| `/bk pause` / `/bk reprendre` | Met la partie en pause (chrono et Skinwalkers gelés) |
| `/bk etat` | Qui est en vie, sorti, en cage, mort ; temps restant |
| `/bk fin` | Ferme les Backrooms : titres, fichier de résultats |
| `/bk titres` | Aperçu des titres en cours de partie |
| `/bk give <joueurs> kit` | Redonne l'outil de leur rôle (et les fusibles) |
| `/bk give <joueurs> outil <rôle>` / `fusible [n]` / `cle <escouade> <n>` / `cassette <id>` / `combinaison` / `pile` | Donne un objet précis |
| `/bk skinwalker <joueur>` | Lance un Skinwalker sur ce joueur (test, ou pour pimenter) |
| `/bk lobby tous` | Renvoie tout le monde au lobby |
| `/bk lobby construire` | Reconstruit le plateau de tournage et en refait le lobby |
| `/bk intro [joueurs]` | Rejoue la cinématique de départ (sans le passage au Level 0), pour la voir ou la tester |
| `/bk regie …` | Réglages à la main : escouades, rôles, clés, cassettes, infos radio/plan, sortie, cage |

La régie (opérateurs) garde toujours son **comparateur** : au lobby, il ouvre la configuration de la partie ; pendant la partie, il ouvre les commandes (pause, temps restant et état des escouades, lancer un Skinwalker, terminer la partie en deux clics).

## Titres de fin

Survivant, Escouade complète, Dernier debout, Héros (a rendu un morceau ou ouvert une cage), Traître (a tué un coéquipier), Fantôme (mort), Perdu (encore dedans à la fermeture). Les résultats sont aussi écrits dans `backrooms/takuma-backrooms/resultats-<date>.json`.

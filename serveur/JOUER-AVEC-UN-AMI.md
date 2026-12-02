# Jouer aux Backrooms avec un ami

Il te faut deux choses : **le serveur** (ce zip) et **le launcher** pour chaque joueur.

## 1. Le launcher (toi et ton ami)

Fichier : `Takuma Launcher Setup 1.0.30-backrooms.9.exe` (environ 860 Mo, à envoyer par WeTransfer ou Google Drive). Toi et ton ami devez avoir la même version que le serveur, sinon la connexion est refusée.

1. Lancer l'installeur.
2. Dans le launcher, choisir le profil **Backrooms (Event)**, puis **Entrer**. Le premier lancement installe Minecraft 1.20.1 et les mods (quelques minutes).
3. Dans le jeu : **Entrer dans les Backrooms** → **Connexion directe** → l'adresse du serveur.

Il faut un compte Minecraft officiel (le serveur vérifie les comptes).

## 2. Le serveur

### Option A · chez un hébergeur (le plus simple pour jouer à deux)

1. Prendre un serveur Minecraft **Fabric 1.20.1**, ou un serveur « personnalisé » avec Java 17 ou plus. Compter **4 Go de mémoire** pour un test à deux.
2. Envoyer **tout le contenu de ce zip** dans le dossier du serveur.
3. Fichier à lancer : `fabric-server-launch.jar` (ou `start.sh` sur un VPS Linux).
4. Au premier démarrage, le serveur télécharge Minecraft puis s'arrête pour l'EULA. Lis-la (https://aka.ms/MinecraftEULA), mets `eula=true` dans `eula.txt`, et relance.
5. Chat vocal : il faut un **port UDP en plus**. Ouvre-le chez l'hébergeur (souvent « allocation » ou « port supplémentaire »), puis mets ce numéro à la ligne `port=` de `config/voicechat/voicechat-server.properties`. Ce fichier se crée au premier démarrage. Sans ce port, tout marche sauf le vocal.
6. Dans la console de l'hébergeur : `op TonPseudo`.

Pour passer à une nouvelle version du mod : arrêter le serveur, remplacer `mods/takuma-backrooms-addons-0.1.0.jar` par le nouveau fichier, puis relancer.

### Option B · sur ton PC

1. Double-clic sur `start.bat`, et attendre la ligne `Done`.
2. Toi, tu te connectes à `localhost`.
3. Ton ami se connecte à **ton adresse IP publique**. Il faut que ta box redirige vers ton PC le port **25565 en TCP** (Minecraft) et **24454 en UDP** (vocal).
4. Dans la fenêtre du serveur : `op TonPseudo`.

## 3. Lancer une partie

- Tu arrives dans le **lobby** : un vrai village de plaine près du spawn, trouvé tout seul au premier démarrage, au sol près de la cloche.
- En tant qu'opérateur, tu as un **comparateur** dans la barre : clic droit pour régler la partie (durée, escouades au choix ou aléatoires, rôles, traits secrets, Skinwalker, armes, PvP), puis **Lancer la partie**.
- Ou plus vite : `/bk start`.
- Pour tester le Skinwalker sans attendre : `/bk skinwalker <pseudo>`.
- `/bk etat` pour voir où en est tout le monde, `/bk fin` pour arrêter.

À deux, vous serez dans la même escouade ou dans deux escouades, selon les réglages. Les morceaux de clé vont aux autres escouades : à deux en escouades séparées, vous devrez donc vous échanger vos clés.

Le guide complet des commandes et des règles est dans `LISEZ-MOI.md`.

# Outils du menu Backrooms

Ce qui a produit le menu validé le 30/11/2026 :

- `level0-render.html` calcule la vidéo de fond. Le Level 0 est rendu par lancer de rayons sur la carte graphique, dans un navigateur, en boucle parfaite de 16 s. Les images sortent en JPEG 1280x720, servies et enregistrées par `proto_server.py` (POST /save/<nom>). Exemple : `render.html?mode=batch&w=1280&h=720&s=32&q=0.84&from=0&to=320`.
- `gen_wordmark.py` dessine « BACKROOMS » dans la grammaire du logo Mojang. Les formes sont tracées nettes, puis arrondies par fermeture et ouverture morphologiques.
- `gen_menu_assets.py` génère le reste et le copie dans `src/main/resources` : logo et halo, vignettage, grain, lignes de balayage, ombre, icônes des modules. Il copie aussi la vidéo.
- `maquette-menu.html` est la maquette animée du démarrage et de l'accueil. Les touches 1 à 4 changent la police ; la police retenue est B, Poppins.

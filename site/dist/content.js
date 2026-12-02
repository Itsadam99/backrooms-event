const event = {
  name:'Backrooms',
  players:'8–48',
  duration:'2 h 30',
  squad:4,
  mod:{name:'Backrooms Found Footage',url:'https://www.curseforge.com/minecraft/mc-mods/backrooms-found-footage',author:'SpacePotato',version:'1.20.1 · Fabric',license:'GPLv3'}
};

/* Le principe : sortir vivant. Tout le monde peut sortir, mais personne n'y arrive seul :
   la clé de la porte est éclatée entre les escouades. Pas de chrono qui départage, pas de classement à la vitesse. */
const goal = {
  pitch:'Sors vivant. Tout le monde peut sortir des Backrooms, mais personne n’y arrive seul : la clé de la porte est éclatée entre les escouades. À toi de choisir avec qui tu t’allies, à qui tu mens, et qui tu laisses derrière.',
  why:[
    ['Sortir vivant','C’est le seul objectif. Il n’y a pas de course : tout le monde peut sortir, et une escouade lente mais soudée a autant de chances qu’une escouade rapide.'],
    ['Réunir ta clé','Chaque énigme résolue donne un morceau de clé. Il en faut cinq, aux couleurs de ton escouade. Mais les morceaux que tu trouves ne sont pas toujours les tiens : certains appartiennent à d’autres escouades.'],
    ['S’allier, négocier ou trahir','Sur la fréquence commune, tout s’échange : morceaux de clé, fusibles, informations. Tu peux tenir parole, garder un morceau en otage ou donner une fausse piste.'],
    ['Le combat a un prix','Tu peux frapper ou tuer un autre joueur, mais ça se paie : le tueur est marqué, sa lampe grésille et les entités le repèrent de plus loin.'],
    ['Repartir avec un titre','Survivant, Héros, Traître, Dernier debout… À la fin, chaque joueur repart avec ce qu’il a vécu, et les titres sont gravés au Hall of fame.']
  ]
};
const roles = [
  {name:'Caméraman',tool:'Le caméscope',body:'Lui seul voit ce que l’œil ne voit pas : à travers le caméscope, des symboles, des chemins et des inscriptions apparaissent sur les murs. Il filme aussi les preuves.'},
  {name:'Opérateur radio',tool:'Le talkie longue portée',body:'Lui seul capte les fréquences cachées du niveau : chiffres, annonces, voix. Il parle aussi aux autres escouades sur la fréquence commune.'},
  {name:'Cartographe',tool:'Le journal d’expédition',body:'Lui seul a la carte, qui se dessine au fur et à mesure qu’il avance, et les plans techniques trouvés dans les niveaux. Il guide les autres.'},
  {name:'Électricien',tool:'La trousse et les batteries',body:'Lui seul ouvre les boîtiers, branche les fusibles et porte les objets lourds. Il garde les batteries de toute l’escouade.'}
];
// Titres de fin de partie (pas de points, pas de classement).
const score = [
  ['Survivant','Sortir vivant par la porte du champ infini.','Le titre que tout le monde peut avoir.'],
  ['Escouade complète','Sortir avec les quatre membres de l’escouade.','La preuve qu’on s’est serré les coudes jusqu’au bout.'],
  ['Héros','Libérer un joueur de la cage du Skinwalker, ou donner à une autre escouade le morceau qui lui permet de sortir.','Il faut l’avoir fait pour quelqu’un d’autre que soi.'],
  ['Traître','Trahir une alliance (tuer un allié, garder sa clé, l’envoyer vers une entité) et sortir quand même.','Annoncé à tout le serveur au débrief.'],
  ['Dernier debout','Être le dernier joueur à franchir la porte avant que les Backrooms se referment.','Souvent celui qui a attendu les autres… ou qui les a doublés.'],
  ['Fantôme','Mourir à l’intérieur.','Tu suis la fin de la partie depuis les murs.'],
  ['Perdu','Être encore dedans quand les Backrooms se referment.','Tu restes là-bas. Pour toujours.']
];
const levels = [
  {id:'level0',code:'Level 0',name:'Les couloirs jaunes',tag:'Prise en main',swatch:'l0',roles:'Caméraman, cartographe',
    intro:'Moquette humide, papier peint jaune et le bourdonnement des néons. Tout le monde commence ici.',
    goal:'Apprendre à jouer ensemble avant que ça se corse.',
    puzzle:'La porte de sortie est fermée par un code à trois symboles. Ces symboles sont peints sur des murs du niveau, mais on ne les voit qu’à travers le caméscope. Le caméraman les repère, le cartographe note où ils sont, et l’ordre est donné par les flèches.',
    blocker:'Rien de méchant : c’est le niveau d’entraînement. Une escouade qui ne communique pas tourne en rond.',
    danger:'Se séparer et se perdre. Aucune entité ne tue ici.',
    reward:'Premier morceau de clé, toujours à tes couleurs. Une cassette cachée derrière une fausse cloison.',
    tip:'Mettez-vous d’accord sur qui fait quoi dès la première minute.'},
  {id:'level1',code:'Level 1',name:'La centrale',tag:'Énergie',swatch:'l1',roles:'Électricien, radio, cartographe',
    intro:'Un entrepôt de béton plongé dans le noir. Les ascenseurs sont là, mais rien ne marche.',
    goal:'Rétablir le courant pour faire monter le monte-charge vers le Level 2.',
    puzzle:'Le tableau électrique a six disjoncteurs. Le bon réglage dépend de trois choses réparties dans le niveau : le schéma de câblage (que seul le cartographe peut lire), la tension annoncée par un haut-parleur dans une autre salle (que seule la radio capte), et les fusibles à brancher (que seul l’électricien manipule). Un mauvais réglage fait sauter le courant pour tout le niveau pendant trente secondes, et réveille ce qui dort dans le noir.',
    blocker:'Les fusibles sont rares : il y en a moins que d’escouades. Il faut les trouver, les échanger, s’entendre pour partager le courant… ou en voler un.',
    danger:'Les coupures plongent tout le niveau dans le noir. Une entité rôde quand le courant saute.',
    reward:'Un morceau de clé, parfois aux couleurs d’une autre escouade. Deux cassettes dans le bureau du gardien.',
    tip:'Une coupure provoquée par une autre escouade vous touche aussi : parlez-vous sur la fréquence commune.'},
  {id:'level2',code:'Level 2',name:'Pipe Dreams',tag:'Pression',swatch:'l2',roles:'Toute l’escouade',
    intro:'Des couloirs étroits, des tuyaux brûlants et une chaleur qui monte.',
    goal:'Faire baisser la pression du réseau pour ouvrir la trappe de maintenance.',
    puzzle:'Quatre vannes sont réparties dans quatre salles éloignées. Le manomètre est dans une cinquième. Chaque joueur tient une vanne et la tourne quand on lui dit : la radio lit le manomètre, le cartographe calcule, et les quatre doivent tourner en même temps. Une erreur relâche de la vapeur qui brouille les radios pendant une minute.',
    blocker:'Il faut quatre joueurs vivants pour tenir quatre vannes. Une escouade qui a perdu quelqu’un doit demander de l’aide à une autre, qui peut en profiter pour poser ses conditions.',
    danger:'La vapeur coupe la radio, et les bruits couvrent les voix.',
    reward:'Un morceau de clé. Une cassette qui ne s’ouvre qu’avec deux escouades en même temps.',
    tip:'Comptez à voix haute : « trois, deux, un, maintenant ».'},
  {id:'level324',code:'Level 324',name:'La station oubliée',tag:'Déchiffrage',swatch:'l324',roles:'Radio, cartographe, caméraman',
    intro:'Une station de métro vide. Les panneaux affichent des destinations qui n’existent pas.',
    goal:'Faire arriver la bonne rame, celle qui mène aux Poolrooms.',
    puzzle:'Une voix diffuse des horaires codés sur une fréquence cachée. Le cartographe a le plan des lignes, mais il lui manque la moitié de la légende. L’autre moitié est donnée à une autre escouade. Il faut décoder les horaires, régler trois aiguillages, et monter dans la rame au bon moment.',
    blocker:'Sans l’autre moitié de la légende, il faut la négocier, l’échanger contre un fusible, une cassette ou une info, ou la deviner.',
    danger:'Les fausses annonces, et les rames qui ne s’arrêtent pas.',
    reward:'Un morceau de clé. Une cassette dans la cabine du conducteur.',
    tip:'L’escouade qui détient l’autre moitié n’a aucune obligation de vous la donner.'},
  {id:'poolrooms',code:'Poolrooms',name:'Les Poolrooms',tag:'Reflets',swatch:'pool',roles:'Caméraman, cartographe',
    intro:'Du carrelage blanc à perte de vue, de l’eau claire et un silence trop calme.',
    goal:'Trouver la seule porte qui mène au champ infini.',
    puzzle:'Le chemin vers la porte n’apparaît que dans les reflets de l’eau, filmés au caméscope. Le caméraman doit filmer la surface sous le bon angle, pendant que le cartographe reporte le chemin sur la carte. Les cassettes ramassées dans les niveaux précédents montrent chacune un morceau du chemin : plus on en a, plus c’est facile.',
    blocker:'Le chemin n’apparaît que dans les reflets. Les cassettes ramassées avant montrent chacune un bout du chemin : une escouade qui n’en a aucune peut toujours en négocier une.',
    danger:'L’écho trompe sur la position des autres. C’est ici que le Skinwalker commence à rôder.',
    reward:'Le dernier morceau de clé à trouver ici.',
    tip:'Gardez vos cassettes : elles servent ici.'},
  {id:'grass',code:'Sortie',name:'Le champ infini',tag:'Finale',swatch:'grass',roles:'Toute l’escouade',
    intro:'Une prairie sans fin sous un ciel trop bleu. Celui-ci est différent.',
    goal:'Ouvrir la porte avec ta clé complète et sortir vivant.',
    puzzle:'La porte est quelque part dans le champ. Elle s’ouvre pour chaque joueur qui présente une clé complète aux couleurs de son escouade, et reste ouverte pour tout le monde jusqu’à la fermeture. Pendant ce temps, le Skinwalker chasse : il prend l’apparence d’un joueur et imite sa voix. Avant de suivre quelqu’un, demandez-lui le mot de passe de l’escouade.',
    blocker:'Sans tes cinq morceaux, la porte reste fermée. C’est ici que les derniers échanges, les dernières promesses et les dernières trahisons se jouent.',
    danger:'Le Skinwalker, la panique et la course à découvert.',
    reward:'La sortie, et le titre de Survivant.',
    tip:'Ne courez pas vers une voix que vous n’avez pas vérifiée.'}
];
const anomalies = [
  ['Coupure générale','Régie · mod','Toutes les lumières du niveau s’éteignent quelques dizaines de secondes. Seules les lampes des joueurs éclairent.'],
  ['Le Skinwalker','Mod','Une entité prend l’apparence et le pseudo d’un joueur, puis l’imite. Le joueur pris n’est pas mort tout de suite : n’importe qui peut encore le sauver.'],
  ['Faux appel radio','Addon Takuma','Un message brouillé arrive sur le talkie avec la voix d’un coéquipier et donne une mauvaise direction. Le mot de passe de l’escouade permet de le démasquer.'],
  ['La porte de trop','Addon Takuma','Une porte apparaît là où il n’y en avait pas. Elle mène parfois à une cassette, parfois à un détour.'],
  ['Les pas','Régie · mod','Des bruits de pas se rapprochent sans que personne ne soit visible. Rien ne se passe si l’escouade reste groupée.'],
  ['Le marqué','Addon Takuma','Un joueur qui en a tué un autre est marqué pendant dix minutes : sa lampe grésille et les entités le repèrent de plus loin.']
];
const addons = [
  {name:'Les quatre outils',kind:'Rôles',body:'Caméscope, talkie longue portée, journal d’expédition et trousse d’électricien. Chaque outil n’existe qu’en un exemplaire par escouade.'},
  {name:'Morceaux de clé',kind:'Objectif',body:'Cinq morceaux par escouade, à ses couleurs, répartis dans les niveaux selon la graine de la session. Ils se ramassent, se donnent, s’échangent… et se volent.'},
  {name:'Énigmes de niveau',kind:'Progression',body:'Une énigme par niveau, qui ouvre la sortie et révèle des morceaux de clé. Les solutions changent à chaque session.'},
  {name:'Cassettes',kind:'Indices',body:'Bandes VHS cachées, en un seul exemplaire par session. Chacune montre un bout du chemin des Poolrooms ou un secret du niveau.'},
  {name:'Fréquence commune',kind:'Communication',body:'Un canal radio partagé par toutes les escouades, en plus du canal privé de chaque escouade. C’est là que se jouent les alliances et les trahisons.'},
  {name:'Le marquage',kind:'Combat',body:'Le combat entre joueurs est activé, mais tuer quelqu’un marque le tueur pendant dix minutes : lampe qui grésille, entités attirées.'},
  {name:'La cage',kind:'Skinwalker',body:'Quand le Skinwalker prend un joueur, celui-ci est enfermé. N’importe quel joueur a cinq minutes pour démasquer l’imposteur et le libérer.'},
  {name:'Console de régie',kind:'Staff',body:'Regroupe les commandes du mod (événements, niveaux, Skinwalker, inventaires) et celles des addons : clés, cassettes, marquage, titres, journal.'}
];
const phases = [
  ['Accueil et briefing','15 min','Contrôle du pack, test du micro, formation des escouades. Chaque escouade répartit les quatre rôles, reçoit sa couleur et choisit un mot de passe secret.'],
  ['Noclip et Level 0','≈ 15 min','Toutes les escouades traversent le mur ensemble. Le Level 0 sert à apprendre à jouer ensemble.'],
  ['Exploration libre','≈ 2 h','Chaque escouade avance à son rythme, résout les énigmes et cherche sa clé. Les morceaux circulent, les alliances se font et se défont.'],
  ['Pause','10 min','Une vraie pause au milieu, annoncée. Tout est gelé.'],
  ['Fermeture','—','Les Backrooms se referment. Ceux qui sont sortis sont sauvés, les autres sont perdus.'],
  ['Débrief','15 min','Qui est sorti, qui a trahi qui, les titres de chacun et les meilleurs moments filmés.']
];
const rules = [
  ['Le but','Sortir vivant par la porte du champ infini, avec une clé complète aux couleurs de ton escouade. Tout le monde peut sortir. Il n’y a ni classement ni chrono qui départage.'],
  ['Escouades et rôles','De 8 à 48 joueurs, en escouades de 4. Chaque joueur a un rôle et l’outil qui va avec : caméraman, opérateur radio, cartographe ou électricien.'],
  ['Une seule vie','Chaque joueur n’a qu’une vie. Un joueur mort passe en mode fantôme jusqu’à la fin, et son outil est perdu pour l’escouade.'],
  ['L’exception du Skinwalker','Un joueur pris par le Skinwalker n’est pas mort : il est enfermé dans une cage et l’entité se fait passer pour lui. N’importe quel joueur a cinq minutes pour démasquer l’imposteur et le libérer. Sinon, il est perdu.'],
  ['Entre escouades','Les escouades peuvent s’aider, échanger, négocier, mentir ou se trahir. Le combat entre joueurs est autorisé, mais tuer quelqu’un te marque pendant dix minutes : ta lampe grésille et les entités te repèrent de plus loin.'],
  ['Les titres','À la fin, chaque joueur reçoit un ou plusieurs titres selon ce qu’il a vécu : Survivant, Escouade complète, Héros, Traître, Dernier debout, Fantôme ou Perdu.'],
  ['Communication','Pendant la partie, on parle uniquement avec Simple Voice Chat : voix de proximité, canal privé d’escouade et fréquence commune. Les appels Discord en parallèle sont interdits.'],
  ['Matériel et fair-play','Seul le pack du Launcher est autorisé. Sodium, Iris, packs de textures, mini-cartes, x-ray et macros sont refusés. Exploiter un bug pour sauter une énigme te fait perdre ta clé.'],
  ['Déconnexion','Tu as cinq minutes pour revenir avec le Launcher. Passé ce délai, tu passes en mode fantôme et tes morceaux de clé tombent au sol.']
];
const launchSteps = [
  ['Vérifier ton PC','Il te faut Windows, une carte graphique dédiée de préférence et un micro. Le mod ne fonctionne pas sur Mac et peut avoir des soucis avec les puces graphiques intégrées.'],
  ['Installer le profil Backrooms','Dans le Takuma Launcher, connecte ton compte Microsoft et choisis le profil Backrooms. Il installe Minecraft 1.20.1 avec Fabric, le mod, Simple Voice Chat, GeckoLib et les addons Takuma. Veil est déjà inclus dans le mod.'],
  ['Régler le jeu','Laisse le pack de ressources de Veil activé. Choisis les graphismes Rapides ou Détaillés, jamais Fabuleux. N’ajoute ni Sodium ni Iris : ils sont incompatibles avec les effets de caméra du mod.'],
  ['Tester ta voix','Au sas, ouvre le menu de Simple Voice Chat, choisis ton micro et vérifie que la barre réagit. Le staff fait un test de voix avec chaque escouade avant le noclip.']
];
const basics = [
  ['Sors vivant','C’est le seul but. Tout le monde peut sortir, personne n’y arrive seul.'],
  ['Une escouade, quatre rôles','Caméraman, radio, cartographe, électricien : chacun voit ou fait quelque chose que les autres ne peuvent pas.'],
  ['Une clé en cinq morceaux','Une énigme par niveau. Les morceaux trouvés ne sont pas toujours les tiens : il faut échanger.'],
  ['Alliés ou traîtres','On s’aide, on négocie, on bluffe. On peut se battre, mais tuer te marque.'],
  ['Une seule vie','Mort, tu deviens fantôme. Pris par le Skinwalker, quelqu’un peut encore te sauver.']
];
const glossary = [
  ['Noclip','Le passage à travers un mur qui fait tomber dans les Backrooms.'],
  ['Escouade','Ton équipe de quatre joueurs, chacun avec un rôle. Elle a sa couleur et son mot de passe.'],
  ['Morceau de clé','Un des cinq morceaux qui ouvrent la porte de sortie. Il porte la couleur d’une escouade.'],
  ['Cassette','Une bande VHS cachée en un seul exemplaire. Elle montre un bout de chemin ou un secret.'],
  ['Fréquence commune','Le canal radio que toutes les escouades entendent. C’est là qu’on négocie… et qu’on ment.'],
  ['Marqué','Un joueur qui vient d’en tuer un autre. Pendant dix minutes, sa lampe grésille et les entités le repèrent de plus loin.'],
  ['Skinwalker','Une entité du mod qui prend l’apparence et la voix d’un joueur.'],
  ['Cage','L’endroit où est enfermé un joueur pris par le Skinwalker, en attendant qu’on le sauve.'],
  ['Mot de passe','Un mot choisi par l’escouade au briefing pour reconnaître un vrai coéquipier.'],
  ['Fantôme','Un joueur mort. Il regarde sans interagir.'],
  ['Titre','Ce que chaque joueur rapporte de la partie : Survivant, Héros, Traître, Dernier debout…'],
  ['Fermeture','Le moment où les Backrooms se referment. Ceux encore dedans sont perdus.']
];
const faq = [
  ['C’est une course ?','Non. Tout le monde peut sortir, et personne ne gagne parce qu’il est sorti le premier. Ce qui compte, c’est de sortir vivant, et comment tu t’y es pris.'],
  ['Pourquoi s’allier avec d’autres escouades ?','Parce que tu tomberas sur des morceaux de clé qui ne sont pas les tiens, et que d’autres auront les tiens. Sans échanges, presque personne ne sort.'],
  ['On peut tuer les autres joueurs ?','Oui, mais ce n’est pas le but et ça se paie : le tueur est marqué pendant dix minutes et les entités le traquent.'],
  ['Je meurs, c’est fini ?','Oui, tu passes en fantôme. Sauf si c’est le Skinwalker : n’importe quel joueur a cinq minutes pour te sauver.'],
  ['Et si mon escouade bloque sur une énigme ?','Négocie une info avec une autre escouade, ou demande un indice à la régie. Mais les Backrooms finissent par se refermer.'],
  ['Ça marche sur Mac ?','Non. Le mod ne fonctionne pas sur macOS.'],
  ['Il faut absolument un micro ?','Oui. Tout passe par la voix : sans micro, impossible de négocier ni de résoudre les énigmes.'],
  ['Je peux streamer ?','Oui, avec un délai d’au moins cinq minutes.']
];
const rewards = [
  ['Les survivants','Leur nom est gravé au Hall of fame du portail Takuma, avec le rôle Discord « Survivant des Backrooms ».'],
  ['Les titres rares','Héros, Traître et Dernier debout sont annoncés au débrief et apparaissent au Hall of fame.'],
  ['La meilleure trahison','Diffusée au débrief et sur les réseaux de Takuma.'],
  ['Tous les participants','Le débrief révèle les solutions, les cassettes oubliées et qui a trahi qui.']
];
const cdc = [
  {title:'1. Objet et périmètre',intro:'Ce cahier des charges décrit ce que l’équipe Takuma doit préparer pour faire jouer l’événement Backrooms : le pack, les addons, les énigmes de chaque niveau, le score et la régie.',
    list:['Base : le mod Backrooms Found Footage de SpacePotato (porté en Fabric 1.21.1 par Takuma, licence LGPL-3.0.','Inclus : le profil du Launcher, les addons Takuma, les énigmes, les morceaux de clé et les cassettes de chaque niveau, la console de régie et ce guide.','Exclus : la modification du code du mod d’origine. Les addons s’ajoutent à côté.']},
  {title:'2. Principe de jeu',intro:'L’objectif est simple : sortir vivant. Il n’y a pas de course ni de classement.',
    list:['Chaque escouade a une couleur et doit réunir cinq morceaux de clé à ses couleurs pour ouvrir la porte du champ infini.','Les morceaux sont répartis dans les niveaux de façon à ce que chaque escouade en trouve aussi pour les autres : les échanges sont obligatoires.','Le combat entre joueurs est actif ; tuer marque le tueur pendant dix minutes (lampe qui grésille, entités attirées).','Une seule vie par joueur ; seul le Skinwalker laisse une chance de sauvetage, ouverte à tous.','Les Backrooms se referment après environ deux heures : ceux encore dedans sont perdus.']},
  {title:'3. Cadre technique',table:{head:['Élément','Valeur'],rows:[
    ['Minecraft','Java 1.20.1, chargeur Fabric'],
    ['Mods requis','Backrooms Found Footage, Simple Voice Chat, GeckoLib (Veil est inclus)'],
    ['Interdits','Sodium, Iris, graphismes Fabuleux, retrait du pack de ressources de Veil'],
    ['Plateforme','Windows, carte graphique dédiée conseillée, pas de macOS'],
    ['Joueurs','8 à 48, escouades de 4'],
    ['Durée','2 h de jeu + briefing, pause et débrief (≈ 2 h 50)']]}},
  {title:'4. Titres de fin',scoreTable:true},
  {title:'5. Énigmes par niveau',levelsTable:true},
  {title:'6. Addons Takuma à développer',addonsTable:true},
  {title:'7. Régie',table:{head:['Besoin','Outil'],rows:[
    ['Déclencher une anomalie','Commande /backroomsevent du mod ou bouton de la console'],
    ['Débloquer une escouade (bug)','Commande /level du mod'],
    ['Gérer le Skinwalker et la cage','Commandes /skinwalker et /release du mod, minuteur de sauvetage'],
    ['Rendre un inventaire perdu (bug)','Commande /gimmemyinventoryback du mod'],
    ['Clés, cassettes, marquage, titres','Console de régie des addons']]},
    list:['Un responsable de partie, un technicien et un observateur pour quatre escouades.','La régie valide les preuves filmées et vend les indices.','Toute intervention est notée dans le journal avec l’heure.']},
  {title:'8. Exigences techniques',list:['Tenir 48 joueurs avec la voix de proximité, les canaux d’escouade et la fréquence commune, sans coupure.','Les effets visuels du mod ne doivent pas faire tomber le serveur sous 18 TPS.','Les solutions des énigmes changent à chaque session (graine) pour que les vidéos ne spoilent pas.','Sauvegarder l’état de chaque escouade (niveau, rôles vivants, morceaux de clé, cassettes, titres) à chaque changement.']},
  {title:'9. Recette',table:{head:['Test','Critère de réussite'],rows:[
    ['Partie complète à 8 joueurs','Les clés circulent entre les deux escouades, les titres attribués sont justes'],
    ['Test de charge à 48 joueurs','Voix claire sur les trois canaux, pas de chute sous 18 TPS'],
    ['Chaque énigme','Impossible à résoudre avec un seul rôle'],
    ['Fusibles du Level 1','Moins de fusibles que d’escouades, comptage correct'],
    ['Skinwalker et cage','Sauvetage réussi avant 5 min, perte du joueur après'],
    ['Marquage','Un joueur qui en tue un autre est marqué dix minutes, puis plus']]}},
  {title:'10. Étapes',table:{head:['Étape','Livrable'],rows:[
    ['Préproduction','Format validé, points du chapitre 11 tranchés'],
    ['Addons','Les huit modules fonctionnent en solo'],
    ['Énigmes','Les six énigmes construites et testées par des joueurs extérieurs'],
    ['Intégration','Profil Launcher en test, guide relu'],
    ['Recette','Tous les tests du chapitre 9 validés'],
    ['Ouverture','Date annoncée, inscriptions ouvertes']]}},
  {title:'11. Points à décider',list:['Date, inscriptions et nombre maximal réel selon le serveur.','Récompenses exactes des titres.','Répartition des morceaux de clé entre escouades, à calibrer en test (assez d’échanges forcés, sans bloquer tout le monde).','Liste exacte des événements du mod utilisables avec /backroomsevent.','Crédit des auteurs du mod et respect de la licence GPLv3 dans le pack.']}
];

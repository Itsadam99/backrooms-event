# Composants embarques dans Takuma

Le JAR universel contient TakumaClient 1.0-SNAPSHOT (code du projet Takuma),
MCEF 2.1.6 pour Minecraft 1.21.1 et GeckoLib 4.8.4 pour Minecraft 1.21.1.

| Composant | Licence | Source |
| --- | --- | --- |
| NeoForge et FancyModLoader | LGPL 2.1 | https://github.com/neoforged/NeoForge et https://github.com/neoforged/FancyModLoader |
| MCEF | LGPL 2.1 | https://github.com/CinemaMod/mcef/tree/1.21.1 |
| GeckoLib | MIT | https://github.com/bernie-g/geckolib |
| java-cef et CEF, telecharges par MCEF au premier lancement | BSD | https://github.com/chromiumembedded/java-cef et https://github.com/chromiumembedded/cef |

Les licences des composants doivent accompagner toute distribution publique.
L'archive nommee `mcef-fork-1.21.5.zip` fournie pour ce travail annonce en
realite Minecraft 1.21.4 dans sa configuration et n'est pas utilisee ici.
Le JAR MCEF integre correspond au depot officiel pour 1.21.1.

L'empaquetage Jar-in-Jar permet le chargement sans JAR individuel dans `mods`.
Il ne chiffre pas les classes et n'empeche pas leur extraction.

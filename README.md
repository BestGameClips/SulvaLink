# SulvaLink — Paper + BungeeCord

Cette branche contient le module Paper existant et la configuration pour fonctionner avec le module proxy.

## Installation réseau

1. Compile le module Paper à la racine avec JDK 21+ et Maven : `mvn clean package`.
2. Installe `target/SulvaLink.jar` dans le dossier `plugins` du backend Paper.
3. Compile séparément le module proxy depuis le dossier `bungee` de la branche `bungee` : `mvn -f bungee/pom.xml clean package`.
4. Installe `bungee/target/SulvaLink-Bungee.jar` dans `plugins` de BungeeCord.
5. Configure la même URL API et la même clé secrète dans les deux fichiers config.yml. Ne partage jamais la clé.
6. Redémarre d'abord le proxy puis le backend.

## Répartition des tâches

- BungeeCord : statut réseau global (joueurs connectés à tous les serveurs, liste et capacité).
- Paper : liaison Discord, soutien, votes, profils, placeholders et événements de boss.
- Sur Paper, `push.status-enabled: false` évite que le statut d'un backend écrase le compteur global du proxy.

## Compatibilité

Le module Paper de cette branche compile avec l'API Paper 1.21.11 et Java 21. Il est destiné aux versions Paper récentes, dont le serveur de test 26.2 sous réserve de validation sur ton environnement.

La compatibilité Spigot 1.8.8 et 1.7.x nécessite un adaptateur legacy séparé : le code actuel utilise MiniMessage et des API modernes, donc ne prétend pas les supporter.

## Vérification

- Paper : `/sulvalink test`, `/soutien`, `/discord`.
- Proxy : `/sulvalink push`.
- Vérifie les réponses HTTP et les logs des deux serveurs.

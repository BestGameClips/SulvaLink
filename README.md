# SulvaLink 2.0

Reconstruction multi-modules pour le réseau Sulvania.

- **SulvaLink-Bukkit.jar** : Spigot/Paper, commandes Discord/lier/soutien, profils, votes, placeholders et événements de boss.
- **SulvaLink-Bungee.jar** : BungeeCord, statut global du proxy et nombre total de joueurs.
- **SulvaLink Common** : client HTTP/JSON commun.

## Compilation
Prérequis : JDK 17+ et Maven 3.8+.

```bash
mvn clean package
```

JAR produits :
- `sulvalink-bukkit/target/SulvaLink-Bukkit.jar`
- `sulvalink-bungee/target/SulvaLink-Bungee.jar`

## Installation
1. Installer SulvaLink-Bungee.jar dans le proxy BungeeCord, démarrer une fois, puis configurer `plugins/SulvaLink/config.yml`.
2. Installer SulvaLink-Bukkit.jar dans chaque backend Spigot/Paper, démarrer une fois, puis configurer `plugins/SulvaLink/config.yml`.
3. Renseigner la même URL API et le même secret sur toutes les installations. Le secret doit correspondre à `API_SECRET` du bot.
4. Garder `status.enabled: false` sur Bukkit : le proxy est l'unique émetteur du statut réseau global.
5. Tester avec `/sulvalink test` sur proxy et backend.

## Compatibilité
Bytecode Java 8 et compilation contre Spigot API 1.8.8 pour maximiser la compatibilité Bukkit historique. Ce choix ne garantit pas chaque version intermédiaire ou future : tester sur les versions déployées, en particulier 26.x. Le module proxy cible l'API BungeeCord 1.21.

## Routes API conservées
POST `/api/status`, `/api/profile`, `/api/link/confirm`, `/api/support`, `/api/vote`, `/api/event`. Authentification par en-tête `x-api-key`.

## Docker
Depuis un conteneur Minecraft, `127.0.0.1` désigne ce conteneur, pas celui du bot. Utiliser le nom DNS du service API sur le réseau Docker et son port interne. Ne jamais commiter le vrai secret.

## Limites à valider
Les grades conservent la détection historique `group.<nom>`; une intégration LuckPerms API native devra être ajoutée si les permissions de groupe ne sont pas présentes. Les payloads reprennent le contrat supposé de la version 1.0 : il faut vérifier les routes/champs côté bot avant production.

> Build CI: l'exclusion de l'ancien artefact bungeecord-chat a été ajoutée au module Bukkit pour corriger la résolution Maven de Spigot 1.8.8.

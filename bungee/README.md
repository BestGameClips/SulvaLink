# SulvaLink — BungeeCord

Ce module est le plugin **proxy BungeeCord**. Il est distinct du module Paper.

## Installation

1. Télécharge l'artefact **SulvaLink-Bungee** depuis le workflow GitHub Actions « Build SulvaLink Bungee ».
2. Dans Pterodactyl, ouvre le serveur qui exécute `BungeeCord.jar`.
3. Supprime de `plugins/` toute ancienne copie de SulvaLink (notamment un ancien `SulvaLink.jar` compilé pour Paper).
4. Place uniquement `SulvaLink-Bungee.jar` dans `plugins/`.
5. Démarre le proxy une première fois pour générer `plugins/SulvaLink/config.yml`.
6. Renseigne `api.url` avec l'adresse joignable depuis le conteneur Bungee, et `api.secret` avec la même valeur que `API_SECRET` côté API.
7. Redémarre le proxy.

**Ne place jamais le JAR Paper dans le dossier plugins du proxy.** Le JAR Paper contient `plugin.yml` et charge une classe Bukkit `JavaPlugin`; BungeeCord ne fournit pas cette API. Le JAR Bungee contient `bungee.yml` et sa classe principale étend l'API BungeeCord.

## Commandes

- `/sulvalink test` : effectue une requête réelle vers `/api/status`.
- `/sulvalink push` : renvoie le statut du réseau.
- `/sulvalink reload` : recharge la configuration.

Permission : `sulvalink.admin` (opérateur par défaut selon la configuration du proxy).

## Compilation

Depuis la racine du dépôt :

```bash
mvn -B -f bungee/pom.xml package
```

JAR produit : `bungee/target/SulvaLink-Bungee.jar`.

Le module est compilé en bytecode Java 8 et utilise l'API BungeeCord en dépendance `provided` (elle n'est pas embarquée dans le JAR).

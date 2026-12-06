# SulvaLink — réseau Minecraft + bot Discord

SulvaLink est séparé en deux modules pour un réseau derrière BungeeCord :

- **BungeeCord** : source de vérité pour le statut global du réseau (joueurs connectés sur tous les serveurs, liste des joueurs, capacité et version du proxy).
- **Paper** : fonctionnalités en jeu sur chaque serveur backend (liaison Discord, soutien, votes, grades, placeholders et événements de boss).

Les deux modules doivent utiliser la même URL d'API et exactement la même clé secrète que `API_SECRET` du bot Discord.

## Compilation

### Plugin BungeeCord
- JDK 17 ou supérieur et Maven.
- Depuis la racine du dépôt : `mvn -B -f bungee/pom.xml package`.
- JAR : `bungee/target/SulvaLink-Bungee.jar`.
- GitHub Actions : workflow **Build SulvaLink Bungee**, artefact **SulvaLink-Bungee**.

### Plugin Paper
Le module Paper reste dans le projet Maven racine. Consulte son workflow et son POM pour la version Paper ciblée.

## Installation du réseau

1. Installer `SulvaLink-Bungee.jar` dans le dossier `plugins/` du proxy BungeeCord.
2. Démarrer le proxy une fois pour générer `plugins/SulvaLink/config.yml`, puis l'arrêter.
3. Configurer `api.url` et `api.secret` dans ce fichier.
4. Installer le JAR Paper sur chaque backend Paper et configurer la même API et la même clé.
5. Redémarrer le proxy et les serveurs backend.
6. Sur le proxy, exécuter `/sulvalink test`. La commande effectue un vrai POST vers `/api/status` et affiche le code HTTP.

Exemple de configuration Bungee :

```yaml
api:
  url: "http://127.0.0.1:3000"
  secret: "REMPLACER_PAR_LA_CLE_API_SECRET_DU_BOT"
  timeout-seconds: 5

push:
  status-every-seconds: 30

network:
  name: "Sulvania"
```

**Docker :** si le bot/API tourne dans un autre conteneur, `127.0.0.1` désigne le conteneur du proxy, pas celui du bot. Utilise le nom DNS du service Docker et le port réellement exposé sur le réseau interne.

## Compatibilité des versions Minecraft

Le module BungeeCord compile contre l'API du proxy et ne dépend pas de l'API Bukkit/Paper. La compatibilité des clients 1.8.8 et des versions plus récentes dépend toutefois de la version de BungeeCord utilisée et de sa configuration de protocoles (par exemple ViaVersion/ViaBackwards si nécessaire). Ce JAR ne rend pas à lui seul un proxy récent compatible avec toutes les anciennes versions.

## Commandes proxy

- `/sulvalink test` : effectue une requête réelle à l'API et affiche le résultat HTTP.
- `/sulvalink push` : force la synchronisation du statut.
- `/sulvalink reload` : recharge la configuration.
- Alias : `/sl`.

Permission : `sulvalink.admin` (opérateur/permission Bungee).

# SulvaLink — plugin Paper pour le bot Discord Sulvania

## Ce qu'il fait
| En jeu | Effet |
|---|---|
| `/lier CODE` ou `/discord lier CODE` | Lie le compte MC au Discord (le code vient de `/lier` sur Discord) |
| `/soutien` | Points de soutien, prochain palier, récompenses (données du bot) |
| `/discord` | Aide + lien d'invitation |
| `/sulvalink test` | Vérifie la connexion avec le bot |
| `/sulvalink reload` / `push` | Recharge la config / force l'envoi |
| `/sulvalink vote <pseudo> [service]` | À appeler depuis ton plugin de vote : +points de soutien |

Automatique : statut du serveur envoyé toutes les 30 s (et « hors ligne » à l'arrêt), profil des joueurs
(grade, argent, temps de jeu) toutes les 5 min + à la connexion, annonce Discord quand un boss est tué.

## 1. Compiler (une seule fois)
- **Avec GitHub** : pousse ce dossier dans un dépôt, onglet *Actions* > *Build SulvaLink* > télécharge l'artefact `SulvaLink.jar`.
- **En local** : JDK 21 + Maven, puis `mvn package` → `target/SulvaLink.jar`.
- Version de l'API : propriété `paper.version` dans `pom.xml` (1.21.11 par défaut). Pour une version 26.x,
  mets la version indiquée sur docs.papermc.io.

## 2. Installer
1. Copie le jar dans `plugins/` du serveur, démarre une fois, puis arrête.
2. Ouvre `plugins/SulvaLink/config.yml` : **`api.secret`** et **`api.url`** (voir ci-dessous).
3. Redémarre, puis tape `/sulvalink test` : tu dois voir « ✔ Le bot répond ».

## 3. Les réglages à mettre
Génère une clé secrète (n'importe quelle longue chaîne) :
```
node -e "console.log(require('crypto').randomBytes(24).toString('hex'))"
```

**`.env` du bot**
```
MC_IP=play.sulvania.net
MC_VERSIONS=26.2 / 1.21.11
API_SECRET=la_cle_generee
API_PORT=3000
```
**`config.yml` du plugin**
```
api:
  url: "http://127.0.0.1:3000"     # même machine. Sinon http://IP_DU_BOT:3000
  secret: "la_cle_generee"         # IDENTIQUE à API_SECRET
```
Si le bot est sur une autre machine : ouvre le port `API_PORT` (TCP) uniquement pour l'IP du serveur Minecraft.
L'API est en HTTP simple : ne l'expose pas à tout Internet.

## 4. Pour que les grades se synchronisent
- Crée dans LuckPerms des groupes dont les noms correspondent à `rp-ranks` / `community-ranks` (ex : `chevalier`, `vip`, `vipplus`, `legende`).
- Les rôles Discord doivent avoir le même nom affiché (Chevalier, VIP, VIP+, Légende…). `/admin` > « Créer les rôles manquants » les crée.
- Argent / tags / métiers : PlaceholderAPI (+ Vault pour `%vault_eco_balance%`), placeholders à renseigner dans `config.yml`.
- Votes : dans ton plugin de vote, ajoute la commande de récompense `sulvalink vote %player% %service%` (console).

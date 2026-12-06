package net.sulvania.link.bungee;

import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.PlayerDisconnectEvent;
import net.md_5.bungee.api.event.PostLoginEvent;
import net.md_5.bungee.api.plugin.Command;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.config.Configuration;
import net.md_5.bungee.config.ConfigurationProvider;
import net.md_5.bungee.config.YamlConfiguration;
import net.md_5.bungee.event.EventHandler;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class SulvaLinkBungee extends Plugin implements Listener {
    private String apiUrl;
    private String apiSecret;
    private int timeoutSeconds;
    private int statusInterval;
    private String networkName;
    private volatile boolean stopping;

    @Override
    public void onEnable() {
        if (!saveDefaultConfig()) {
            getLogger().severe("Impossible de préparer config.yml; SulvaLink Bungee ne sera pas activé.");
            return;
        }

        try {
            reloadSettings();
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE, "Configuration invalide dans plugins/SulvaLink/config.yml", exception);
            return;
        }

        getProxy().getPluginManager().registerListener(this, this);
        getProxy().getPluginManager().registerCommand(this, new AdminCommand());

        getProxy().getScheduler().schedule(this, new Runnable() {
            @Override
            public void run() {
                if (!stopping) {
                    pushStatus(null, true, "synchronisation périodique");
                }
            }
        }, 5L, statusInterval, TimeUnit.SECONDS);

        getLogger().info("SulvaLink Bungee 2.0.1 activé. Joueurs réseau: " + getProxy().getOnlineCount());
        pushStatus(null, true, "démarrage");
    }

    @Override
    public void onDisable() {
        // Dernière tentative synchrone : les tâches du scheduler sont arrêtées avec le plugin.
        try {
            int code = postStatus(false);
            getLogger().info("Statut hors ligne envoyé à l'API (HTTP " + code + ").");
        } catch (Exception exception) {
            getLogger().warning("Impossible d'envoyer le statut hors ligne: " + exception.getMessage());
        }
        stopping = true;
    }

    private boolean saveDefaultConfig() {
        File folder = getDataFolder();
        if (!folder.exists() && !folder.mkdirs()) {
            getLogger().severe("Impossible de créer le dossier plugins/SulvaLink.");
            return false;
        }

        File file = new File(folder, "config.yml");
        if (file.exists()) {
            return true;
        }

        try (InputStream input = getResourceAsStream("config.yml")) {
            if (input == null) {
                getLogger().severe("La ressource config.yml est absente du JAR.");
                return false;
            }
            Files.copy(input, file.toPath());
            return true;
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE, "Impossible de créer config.yml", exception);
            return false;
        }
    }

    private void reloadSettings() throws Exception {
        File file = new File(getDataFolder(), "config.yml");
        Configuration config = ConfigurationProvider.getProvider(YamlConfiguration.class).load(file);

        String configuredUrl = config.getString("api.url", "http://127.0.0.1:3000").trim();
        while (configuredUrl.endsWith("/")) {
            configuredUrl = configuredUrl.substring(0, configuredUrl.length() - 1);
        }

        URL parsed = new URL(configuredUrl);
        if (!"http".equalsIgnoreCase(parsed.getProtocol()) && !"https".equalsIgnoreCase(parsed.getProtocol())) {
            throw new IllegalArgumentException("api.url doit commencer par http:// ou https://");
        }
        if (parsed.getHost() == null || parsed.getHost().isEmpty()) {
            throw new IllegalArgumentException("api.url ne contient pas de nom d'hôte valide.");
        }

        String configuredSecret = config.getString("api.secret", "").trim();
        if (configuredSecret.isEmpty() || "CHANGE_MOI".equalsIgnoreCase(configuredSecret)) {
            throw new IllegalArgumentException("Configure api.secret avec la même clé que API_SECRET du bot Discord.");
        }

        apiUrl = configuredUrl;
        apiSecret = configuredSecret;
        timeoutSeconds = Math.max(2, Math.min(15, config.getInt("api.timeout-seconds", 5)));
        statusInterval = Math.max(10, Math.min(300, config.getInt("push.status-every-seconds", 30)));
        networkName = config.getString("network.name", "Sulvania").trim();
        if (networkName.isEmpty()) {
            networkName = "Minecraft";
        }
    }

    private void pushStatus(final CommandSender requester, final boolean online, final String reason) {
        if (stopping) {
            if (requester != null) {
                requester.sendMessage(new TextComponent("§cSulvaLink est en cours d'arrêt."));
            }
            return;
        }

        getProxy().getScheduler().runAsync(this, new Runnable() {
            @Override
            public void run() {
                try {
                    int code = postStatus(online);
                    if (code >= 200 && code < 300) {
                        getLogger().fine("Statut réseau transmis à l'API (HTTP " + code + ", " + reason + ").");
                        if (requester != null) {
                            requester.sendMessage(new TextComponent("§aAPI SulvaLink joignable (HTTP " + code + ")."));
                        }
                    } else {
                        getLogger().warning("API /api/status a répondu HTTP " + code + ".");
                        if (requester != null) {
                            requester.sendMessage(new TextComponent("§cL'API a répondu HTTP " + code + ". Vérifie l'URL et API_SECRET."));
                        }
                    }
                } catch (Exception exception) {
                    getLogger().log(Level.WARNING, "Échec de " + reason + ": " + exception.getMessage());
                    if (requester != null) {
                        requester.sendMessage(new TextComponent("§cConnexion à l'API impossible: " + exception.getMessage()));
                    }
                }
            }
        });
    }

    private int postStatus(boolean online) throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(apiUrl + "/api/status").openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(timeoutSeconds * 1000);
            connection.setReadTimeout(timeoutSeconds * 1000);
            connection.setDoOutput(true);
            connection.setUseCaches(false);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("x-api-key", apiSecret);

            byte[] body = createStatusJson(online).getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(body.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
                output.flush();
            }

            int responseCode = connection.getResponseCode();
            // Consume the response so the HTTP connection can be reused/closed cleanly.
            java.io.InputStream response = responseCode >= 400
                    ? connection.getErrorStream() : connection.getInputStream();
            if (response != null) {
                try (java.io.InputStream input = response) {
                    byte[] buffer = new byte[1024];
                    while (input.read(buffer) != -1) {
                        // Response body is intentionally not logged.
                    }
                }
            }
            return responseCode;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String createStatusJson(boolean online) {
        List<String> names = new ArrayList<String>();
        if (online) {
            for (ProxiedPlayer player : getProxy().getPlayers()) {
                names.add("\"" + json(player.getName()) + "\"");
            }
        }

        StringBuilder list = new StringBuilder("[");
        for (int index = 0; index < names.size(); index++) {
            if (index > 0) {
                list.append(',');
            }
            list.append(names.get(index));
        }
        list.append(']');

        int count = online ? getProxy().getOnlineCount() : 0;
        int maximum = getProxy().getConfig().getPlayerLimit();
        return "{\"online\":" + online
                + ",\"players\":" + count
                + ",\"max\":" + maximum
                + ",\"version\":\"" + json(getProxy().getVersion()) + "\""
                + ",\"list\":" + list
                + ",\"network\":\"" + json(networkName) + "\"}";
    }

    private static String json(String value) {
        if (value == null) {
            return "";
        }

        StringBuilder escaped = new StringBuilder(value.length() + 16);
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"': escaped.append("\\\""); break;
                case '\\': escaped.append("\\\\"); break;
                case '\b': escaped.append("\\b"); break;
                case '\f': escaped.append("\\f"); break;
                case '\n': escaped.append("\\n"); break;
                case '\r': escaped.append("\\r"); break;
                case '\t': escaped.append("\\t"); break;
                default:
                    if (character < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
            }
        }
        return escaped.toString();
    }

    @EventHandler
    public void onJoin(PostLoginEvent event) {
        schedulePlayerRefresh();
    }

    @EventHandler
    public void onQuit(PlayerDisconnectEvent event) {
        schedulePlayerRefresh();
    }

    private void schedulePlayerRefresh() {
        getProxy().getScheduler().schedule(this, new Runnable() {
            @Override
            public void run() {
                if (!stopping) {
                    pushStatus(null, true, "changement de joueurs");
                }
            }
        }, 1L, TimeUnit.SECONDS);
    }

    private final class AdminCommand extends Command {
        AdminCommand() {
            super("sulvalink", "sulvalink.admin", "sl");
        }

        @Override
        public void execute(final CommandSender sender, String[] args) {
            if (!sender.hasPermission("sulvalink.admin")) {
                sender.sendMessage(new TextComponent("§cTu n'as pas la permission."));
                return;
            }

            String subcommand = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
            if ("push".equals(subcommand)) {
                sender.sendMessage(new TextComponent("§eSynchronisation du statut réseau..."));
                pushStatus(sender, true, "commande manuelle");
            } else if ("test".equals(subcommand)) {
                sender.sendMessage(new TextComponent("§eTest réel de l'API SulvaLink en cours..."));
                pushStatus(sender, true, "test API");
            } else if ("reload".equals(subcommand)) {
                try {
                    reloadSettings();
                    sender.sendMessage(new TextComponent("§aConfiguration SulvaLink rechargée."));
                } catch (Exception exception) {
                    sender.sendMessage(new TextComponent("§cConfiguration invalide: " + exception.getMessage()));
                }
            } else {
                sender.sendMessage(new TextComponent("§6SulvaLink Bungee §7- /sulvalink <push|test|reload>"));
            }
        }
    }
}

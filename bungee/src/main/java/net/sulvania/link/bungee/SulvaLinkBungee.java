package net.sulvania.link.bungee;

import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Command;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.event.EventHandler;
import net.md_5.bungee.api.event.PostLoginEvent;
import net.md_5.bungee.api.event.PlayerDisconnectEvent;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class SulvaLinkBungee extends Plugin implements Listener {
    private String apiUrl;
    private String apiSecret;
    private int timeoutSeconds;
    private int statusInterval;
    private volatile boolean stopping;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadSettings();
        getProxy().getPluginManager().registerListener(this, this);
        getProxy().getPluginManager().registerCommand(this, new AdminCommand());
        getProxy().getScheduler().schedule(this, new Runnable() {
            @Override public void run() { if (!stopping) pushStatus(true); }
        }, 5L, statusInterval, TimeUnit.SECONDS);
        getLogger().info("SulvaLink Bungee 2.0.0 activé. Joueurs globaux: " + getProxy().getOnlineCount());
        pushStatus(true);
    }

    @Override
    public void onDisable() {
        stopping = true;
        // L'envoi hors ligne est volontairement court pour ne pas bloquer l'arrêt du proxy.
        pushStatus(false);
        getLogger().info("SulvaLink Bungee désactivé.");
    }

    private void saveDefaultConfig() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Impossible de créer le dossier de configuration.");
        }
        java.io.File file = new java.io.File(getDataFolder(), "config.yml");
        if (!file.exists()) {
            try {
                java.io.InputStream in = getResourceAsStream("config.yml");
                if (in == null) return;
                java.nio.file.Files.copy(in, file.toPath());
                in.close();
            } catch (Exception e) {
                getLogger().log(Level.SEVERE, "Impossible de créer config.yml", e);
            }
        }
    }

    private void reloadSettings() {
        net.md_5.bungee.config.Configuration cfg =
                net.md_5.bungee.config.ConfigurationProvider.getProvider(net.md_5.bungee.config.YamlConfiguration.class)
                        .load(new java.io.File(getDataFolder(), "config.yml"));
        apiUrl = cfg.getString("api.url", "http://127.0.0.1:3000").replaceAll("/+$", "");
        apiSecret = cfg.getString("api.secret", "");
        timeoutSeconds = Math.max(2, Math.min(15, cfg.getInt("api.timeout-seconds", 5)));
        statusInterval = Math.max(10, cfg.getInt("push.status-every-seconds", 30));
    }

    private void pushStatus(final boolean online) {
        final String payload = createStatusJson(online);
        getProxy().getScheduler().runAsync(this, new Runnable() {
            @Override public void run() {
                HttpURLConnection connection = null;
                try {
                    URL url = new URL(apiUrl + "/api/status");
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("POST");
                    connection.setConnectTimeout(timeoutSeconds * 1000);
                    connection.setReadTimeout(timeoutSeconds * 1000);
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                    connection.setRequestProperty("x-api-key", apiSecret);
                    byte[] data = payload.getBytes(StandardCharsets.UTF_8);
                    connection.setFixedLengthStreamingMode(data.length);
                    OutputStream out = connection.getOutputStream();
                    out.write(data);
                    out.flush();
                    out.close();
                    int code = connection.getResponseCode();
                    if (code < 200 || code >= 300) {
                        getLogger().warning("API /api/status a répondu HTTP " + code + ".");
                    }
                } catch (Exception e) {
                    if (!stopping) getLogger().log(Level.WARNING, "Échec de synchronisation du statut réseau.", e);
                } finally {
                    if (connection != null) connection.disconnect();
                }
            }
        });
    }

    private String createStatusJson(boolean online) {
        List<String> names = new ArrayList<String>();
        if (online) {
            for (ProxiedPlayer player : getProxy().getPlayers()) names.add(json(player.getName()));
        }
        StringBuilder list = new StringBuilder("[");
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) list.append(',');
            list.append('"').append(names.get(i)).append('"');
        }
        list.append(']');
        int count = online ? getProxy().getOnlineCount() : 0;
        int max = getProxy().getConfig().getPlayerLimit();
        String version = json(getProxy().getVersion());
        return "{\"online\":" + online + ",\"players\":" + count + ",\"max\":" + max
                + ",\"version\":\"" + version + "\",\"list\":" + list.toString()
                + ",\"network\":\"" + json(getNetworkName()) + "\"}";
    }

    private String getNetworkName() {
        try {
            net.md_5.bungee.config.Configuration cfg =
                    net.md_5.bungee.config.ConfigurationProvider.getProvider(net.md_5.bungee.config.YamlConfiguration.class)
                            .load(new java.io.File(getDataFolder(), "config.yml"));
            return cfg.getString("network.name", "Sulvania");
        } catch (Exception ignored) {
            return "Sulvania";
        }
    }

    private static String json(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    @EventHandler
    public void onJoin(PostLoginEvent event) {
        getProxy().getScheduler().schedule(this, new Runnable() {
            @Override public void run() { pushStatus(true); }
        }, 1L, TimeUnit.SECONDS);
    }

    @EventHandler
    public void onQuit(PlayerDisconnectEvent event) {
        getProxy().getScheduler().schedule(this, new Runnable() {
            @Override public void run() { pushStatus(true); }
        }, 1L, TimeUnit.SECONDS);
    }

    private final class AdminCommand extends Command {
        AdminCommand() { super("sulvalink", "sulvalink.admin", "sl"); }

        @Override
        public void execute(final CommandSender sender, String[] args) {
            if (!sender.hasPermission("sulvalink.admin")) {
                sender.sendMessage(new TextComponent("§cTu n'as pas la permission."));
                return;
            }
            String sub = args.length == 0 ? "help" : args[0].toLowerCase(java.util.Locale.ROOT);
            if ("push".equals(sub)) {
                pushStatus(true);
                sender.sendMessage(new TextComponent("§aSynchronisation du statut réseau demandée."));
            } else if ("test".equals(sub)) {
                sender.sendMessage(new TextComponent("§eTest API lancé; vérifie la console pour la réponse HTTP."));
                pushStatus(true);
            } else if ("reload".equals(sub)) {
                try {
                    reloadSettings();
                    sender.sendMessage(new TextComponent("§aConfiguration SulvaLink rechargée."));
                } catch (Exception e) {
                    sender.sendMessage(new TextComponent("§cErreur de configuration: " + e.getMessage()));
                }
            } else {
                sender.sendMessage(new TextComponent("§6SulvaLink §7- /sulvalink <push|test|reload>"));
            }
        }
    }
}

package net.sulvania.link;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Method;

/** Envoie périodiquement le statut du serveur et les profils des joueurs au bot. */
public final class Pusher {
    private final SulvaLink plugin;
    private final Api api;
    private BukkitTask statusTask;
    private BukkitTask profileTask;

    public Pusher(SulvaLink plugin, Api api) {
        this.plugin = plugin;
        this.api = api;
    }

    public void start() {
        stop();
        long status = Math.max(5, plugin.getConfig().getLong("push.status-every-seconds", 30)) * 20L;
        long profile = Math.max(30, plugin.getConfig().getLong("push.profile-every-seconds", 300)) * 20L;
        statusTask = Bukkit.getScheduler().runTaskTimer(plugin, this::pushStatus, 100L, status);
        profileTask = Bukkit.getScheduler().runTaskTimer(plugin, this::pushProfiles, 200L, profile);
    }

    public void stop() {
        if (statusTask != null) statusTask.cancel();
        if (profileTask != null) profileTask.cancel();
        statusTask = null;
        profileTask = null;
    }

    public JsonObject statusBody(boolean online) {
        JsonObject o = new JsonObject();
        o.addProperty("online", online);
        o.addProperty("players", online ? Bukkit.getOnlinePlayers().size() : 0);
        o.addProperty("max", Bukkit.getMaxPlayers());
        o.addProperty("version", Bukkit.getMinecraftVersion());
        JsonArray list = new JsonArray();
        if (online) for (Player p : Bukkit.getOnlinePlayers()) list.add(p.getName());
        o.add("list", list);
        return o;
    }

    public void pushStatus() {
        api.post("/api/status", statusBody(true));
    }

    public void pushProfiles() {
        for (Player p : Bukkit.getOnlinePlayers()) pushProfile(p);
    }

    public void pushProfile(Player p) {
        JsonObject o = new JsonObject();
        o.addProperty("uuid", p.getUniqueId().toString());
        o.addProperty("name", p.getName());

        // Grade RP (le plus haut trouvé) + grades communautaires (tous)
        String rank = firstRank(p, "rp-ranks");
        if (rank != null) o.addProperty("rank", rank);
        JsonArray extra = new JsonArray();
        ConfigurationSection community = plugin.getConfig().getConfigurationSection("community-ranks");
        if (community != null) {
            for (String group : community.getKeys(false)) {
                if (p.hasPermission("group." + group.toLowerCase())) extra.add(community.getString(group, group));
            }
        }
        o.add("extra", extra);

        o.addProperty("coins", number(papi(p, "placeholders.coins")));
        o.addProperty("sulvacoins", number(papi(p, "placeholders.sulvacoins")));
        o.add("tags", list(papi(p, "placeholders.tags")));
        o.add("jobs", list(papi(p, "placeholders.jobs")));
        o.addProperty("playtime", playSeconds(p));

        api.post("/api/profile", o);
    }

    private String firstRank(Player p, String section) {
        ConfigurationSection cs = plugin.getConfig().getConfigurationSection(section);
        if (cs == null) return null;
        for (String group : cs.getKeys(false)) {
            if (p.hasPermission("group." + group.toLowerCase())) return cs.getString(group, group);
        }
        return null;
    }

    /** Résout un placeholder PlaceholderAPI par réflexion (aucune dépendance obligatoire). */
    private String papi(Player p, String configPath) {
        String text = plugin.getConfig().getString(configPath, "");
        if (text == null || text.isBlank()) return null;
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) return null;
        try {
            Class<?> clazz = Class.forName("me.clip.placeholderapi.PlaceholderAPI");
            Method m = clazz.getMethod("setPlaceholders", OfflinePlayer.class, String.class);
            return (String) m.invoke(null, p, text);
        } catch (Throwable t) {
            return null;
        }
    }

    private static double number(String s) {
        if (s == null) return 0;
        try {
            return Double.parseDouble(s.replaceAll("[^0-9.\\-]", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static JsonArray list(String s) {
        JsonArray arr = new JsonArray();
        if (s == null || s.isBlank()) return arr;
        for (String part : s.split(",")) {
            String t = part.trim();
            if (!t.isEmpty() && !t.startsWith("%")) arr.add(t);
        }
        return arr;
    }

    private static long playSeconds(Player p) {
        // Le nom de la statistique varie selon les versions de Minecraft
        for (String name : new String[]{"PLAY_ONE_MINUTE", "PLAY_TIME"}) {
            try {
                return p.getStatistic(Statistic.valueOf(name)) / 20L;
            } catch (Throwable ignored) {
                // on essaie le nom suivant
            }
        }
        return 0;
    }
}

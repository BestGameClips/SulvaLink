package net.sulvania.link;

import com.google.gson.JsonObject;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.List;
import java.util.Locale;

public final class BossListener implements Listener {
    private final SulvaLink plugin;

    public BossListener(SulvaLink plugin) {
        this.plugin = plugin;
    }

    /** Annonce Discord quand un boss est vaincu par un joueur. */
    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        if (!plugin.getConfig().getBoolean("events.boss-kill.enabled", true)) return;
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;

        List<String> bosses = plugin.getConfig().getStringList("events.boss-kill.entities");
        String type = event.getEntityType().name();
        if (bosses.stream().noneMatch(b -> b.equalsIgnoreCase(type))) return;

        String pretty = prettify(type);
        JsonObject body = new JsonObject();
        body.addProperty("title", "🐉 Boss vaincu !");
        body.addProperty("text", "**" + killer.getName() + "** a terrassé **" + pretty + "** !");
        plugin.api().post("/api/event", body);
    }

    /** Synchronise les grades dès qu'un joueur se connecte. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (event.getPlayer().isOnline()) plugin.pusher().pushProfile(event.getPlayer());
        }, 60L);
    }

    private static String prettify(String enumName) {
        StringBuilder sb = new StringBuilder();
        for (String part : enumName.toLowerCase(Locale.ROOT).split("_")) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }
}

package net.sulvania.link;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Commands implements CommandExecutor, TabCompleter {
    private static final Pattern CODE = Pattern.compile("^[A-Za-z0-9]{4,10}$");
    private final SulvaLink plugin;

    public Commands(SulvaLink plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "lier" -> link(sender, args.length > 0 ? args[0] : null);
            case "soutien" -> support(sender);
            case "discord" -> discord(sender, args);
            case "sulvalink" -> admin(sender, args);
            default -> { }
        }
        return true;
    }

    // ---------- /discord ----------
    private void discord(CommandSender sender, String[] args) {
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "aide";
        switch (sub) {
            case "lier" -> link(sender, args.length > 1 ? args[1] : null);
            case "soutien" -> support(sender);
            default -> {
                plugin.send(sender, "<#B57EDC>Discord Sulvania</#B57EDC>");
                plugin.sendRaw(sender, "<gray> • <white>/lier CODE</white> : lier ton compte (code obtenu avec <#B57EDC>/lier</#B57EDC> sur Discord)");
                plugin.sendRaw(sender, "<gray> • <white>/soutien</white> : voir tes points et récompenses");
                String invite = plugin.getConfig().getString("discord-invite", "");
                if (!invite.isBlank()) plugin.sendRaw(sender, "<gray> • Rejoins-nous : <#D4AF37><click:open_url:'" + invite + "'>" + plugin.esc(invite) + "</click></#D4AF37>");
            }
        }
    }

    // ---------- /lier ----------
    private void link(CommandSender sender, String code) {
        if (!(sender instanceof Player player)) {
            plugin.send(sender, "<red>Commande réservée aux joueurs.</red>");
            return;
        }
        if (code == null || code.isBlank()) {
            plugin.send(sender, plugin.msg("link-usage"));
            return;
        }
        if (!CODE.matcher(code.trim()).matches()) {
            plugin.send(sender, plugin.msg("link-invalid"));
            return;
        }
        JsonObject body = new JsonObject();
        body.addProperty("code", code.trim().toUpperCase(Locale.ROOT));
        body.addProperty("uuid", player.getUniqueId().toString());
        body.addProperty("name", player.getName());

        plugin.api().post("/api/link/confirm", body).thenAccept(r -> plugin.sync(() -> {
            int status = r.get("_status").getAsInt();
            if (isOk(r)) {
                plugin.send(player, plugin.msg("link-success"));
                plugin.pusher().pushProfile(player); // synchronise les grades tout de suite
            } else if (status == 404) {
                plugin.send(player, plugin.msg("link-invalid"));
            } else {
                warnApi(status);
                plugin.send(player, plugin.msg("api-down"));
            }
        }));
    }

    // ---------- /soutien ----------
    private void support(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.send(sender, "<red>Commande réservée aux joueurs.</red>");
            return;
        }
        JsonObject body = new JsonObject();
        body.addProperty("uuid", player.getUniqueId().toString());
        body.addProperty("name", player.getName());

        plugin.api().post("/api/support", body).thenAccept(r -> plugin.sync(() -> {
            int status = r.get("_status").getAsInt();
            if (!isOk(r)) {
                warnApi(status);
                plugin.send(player, plugin.msg("api-down"));
                return;
            }
            if (!r.has("linked") || !r.get("linked").getAsBoolean()) {
                plugin.send(player, plugin.msg("unlinked"));
                return;
            }
            int points = r.get("points").getAsInt();
            plugin.sendRaw(player, "<#7B2FBE><bold>━━━━━━ ⭐ Soutien Sulvania ━━━━━━</bold>");
            plugin.sendRaw(player, "<gray> Points : <#D4AF37><bold>" + points + "</bold>");

            JsonElement next = r.get("next");
            if (next != null && next.isJsonObject()) {
                JsonObject n = next.getAsJsonObject();
                int need = n.get("points").getAsInt() - points;
                plugin.sendRaw(player, "<gray> Prochain palier : <white>" + plugin.esc(n.get("name").getAsString()) + "</white> (encore <#D4AF37>" + need + "</#D4AF37> pts)");
            } else {
                plugin.sendRaw(player, "<#D4AF37> 🏆 Palier maximum atteint, merci !");
            }

            JsonArray tiers = r.getAsJsonArray("tiers");
            if (tiers != null) {
                for (JsonElement el : tiers) {
                    JsonObject t = el.getAsJsonObject();
                    boolean reached = t.get("reached").getAsBoolean();
                    plugin.sendRaw(player, (reached ? "<green> ✔ " : "<dark_gray> ✘ ")
                            + "<white>" + plugin.esc(t.get("name").getAsString()) + "</white>"
                            + "<gray> — " + t.get("points").getAsInt() + " pts : "
                            + plugin.esc(t.get("reward").getAsString()));
                }
            }
            plugin.sendRaw(player, "<dark_gray> Gagne des points en boostant le Discord, en votant chaque jour et en soutenant la boutique.");
        }));
    }

    // ---------- /sulvalink ----------
    private void admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("sulvalink.admin")) {
            plugin.send(sender, plugin.msg("no-permission"));
            return;
        }
        String sub = args.length > 0 ? args[0].toLowerCase(Locale.ROOT) : "";
        switch (sub) {
            case "reload" -> {
                plugin.reload();
                plugin.send(sender, "<green>Configuration rechargée.");
            }
            case "push" -> {
                plugin.pusher().pushStatus();
                plugin.pusher().pushProfiles();
                plugin.send(sender, "<green>Statut et profils envoyés au bot.");
            }
            case "test" -> plugin.api().post("/api/status", plugin.pusher().statusBody(true)).thenAccept(r -> plugin.sync(() -> {
                int status = r.get("_status").getAsInt();
                if (isOk(r)) plugin.send(sender, "<green>✔ Le bot répond : la clé et l'adresse sont correctes.");
                else if (status == 401) plugin.send(sender, "<red>✘ Clé refusée : api.secret ≠ API_SECRET du bot.");
                else if (status == 0) plugin.send(sender, "<red>✘ Bot injoignable : vérifie api.url, le port et le pare-feu. (" + plugin.esc(r.has("_error") ? r.get("_error").getAsString() : "?") + ")");
                else plugin.send(sender, "<red>✘ Réponse inattendue du bot (HTTP " + status + ").");
            }));
            case "vote" -> {
                // Utilisable depuis la console par ton plugin de vote : /sulvalink vote <pseudo> [service]
                if (args.length < 2) {
                    plugin.send(sender, "<gray>Utilisation : <white>/sulvalink vote <pseudo> [service]");
                    return;
                }
                JsonObject body = new JsonObject();
                body.addProperty("name", args[1]);
                body.addProperty("service", args.length > 2 ? args[2] : "site");
                plugin.api().post("/api/vote", body).thenAccept(r -> plugin.sync(() -> {
                    if (!isOk(r)) plugin.send(sender, "<red>✘ Échec de l'envoi du vote.");
                    else plugin.send(sender, r.has("linked") && r.get("linked").getAsBoolean()
                            ? "<green>✔ Vote enregistré, points de soutien ajoutés."
                            : "<yellow>Vote reçu, mais ce joueur n'a pas lié son compte Discord.");
                }));
            }
            default -> plugin.send(sender, "<gray>Utilisation : <white>/sulvalink <reload|push|test|vote>");
        }
    }

    private static boolean isOk(JsonObject r) {
        return r.has("ok") && r.get("ok").getAsBoolean();
    }

    private void warnApi(int status) {
        if (status == 401) plugin.getLogger().warning("Le bot refuse la clé (HTTP 401) : api.secret doit être identique à API_SECRET.");
        else if (status == 0) plugin.getLogger().warning("Bot Discord injoignable : vérifie api.url et que le bot tourne.");
    }

    // ---------- Complétion ----------
    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        String name = cmd.getName().toLowerCase(Locale.ROOT);
        if (name.equals("discord") && args.length == 1) out.addAll(List.of("lier", "soutien", "aide"));
        if (name.equals("sulvalink") && sender.hasPermission("sulvalink.admin")) {
            if (args.length == 1) out.addAll(List.of("reload", "push", "test", "vote"));
            if (args.length == 2 && args[0].equalsIgnoreCase("vote")) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        }
        String last = args.length > 0 ? args[args.length - 1].toLowerCase(Locale.ROOT) : "";
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}

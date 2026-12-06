package net.sulvania.link;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class SulvaLink extends JavaPlugin {
    private final MiniMessage mm = MiniMessage.miniMessage();
    private Api api;
    private Pusher pusher;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        api = new Api(this);
        pusher = new Pusher(this, api);

        Commands commands = new Commands(this);
        for (String name : new String[]{"discord", "lier", "soutien", "sulvalink"}) {
            PluginCommand command = getCommand(name);
            if (command != null) {
                command.setExecutor(commands);
                command.setTabCompleter(commands);
            }
        }
        getServer().getPluginManager().registerEvents(new BossListener(this), this);
        pusher.start();

        if ("CHANGE_MOI".equals(getConfig().getString("api.secret"))) {
            getLogger().warning("api.secret n'est pas configuré : mets la même valeur que API_SECRET dans le .env du bot, puis /sulvalink reload.");
        }
    }

    @Override
    public void onDisable() {
        if (pusher != null) pusher.stop();
        // Dit au bot que le serveur est hors ligne tout de suite (au lieu d'attendre l'expiration)
        if (api != null && pusher != null) api.postBlocking("/api/status", pusher.statusBody(false), 3);
    }

    public Api api() {
        return api;
    }

    public Pusher pusher() {
        return pusher;
    }

    public void reload() {
        reloadConfig();
        pusher.start();
    }

    /** Message avec le préfixe Sulvania (format MiniMessage). */
    public void send(CommandSender to, String mini) {
        to.sendMessage(mm.deserialize(getConfig().getString("messages.prefix", "") + mini));
    }

    /** Message sans préfixe. */
    public void sendRaw(CommandSender to, String mini) {
        to.sendMessage(mm.deserialize(mini));
    }

    public String msg(String key) {
        return getConfig().getString("messages." + key, key);
    }

    /** Échappe le texte venant d'un joueur ou du bot avant de l'insérer dans un message MiniMessage. */
    public String esc(String text) {
        return mm.escapeTags(text);
    }

    /** Revient sur le thread principal (les réponses HTTP arrivent sur un autre thread). */
    public void sync(Runnable task) {
        Bukkit.getScheduler().runTask(this, task);
    }
}

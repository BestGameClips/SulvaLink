package net.sulvania.link.bukkit;
import net.sulvania.link.common.ApiClient;import org.bukkit.Bukkit;import org.bukkit.ChatColor;import org.bukkit.command.CommandSender;import org.bukkit.plugin.java.JavaPlugin;import java.util.concurrent.TimeUnit;
public final class SulvaLinkBukkit extends JavaPlugin{
 private ApiClient api;private BukkitPusher pusher;
 public void onEnable(){saveDefaultConfig();configure();pusher=new BukkitPusher(this);Bukkit.getPluginManager().registerEvents(new BukkitEvents(this),this);BukkitCommands c=new BukkitCommands(this);for(String n:new String[]{"discord","lier","soutien","sulvalink"})if(getCommand(n)!=null){getCommand(n).setExecutor(c);getCommand(n).setTabCompleter(c);}pusher.start();if("CHANGE_MOI".equals(getConfig().getString("api.secret")))getLogger().warning("Configure api.secret = API_SECRET du bot.");}
 private void configure(){if(api!=null)api.shutdown();api=new ApiClient(getConfig().getString("api.url","http://127.0.0.1:3000"),getConfig().getString("api.secret",""),getConfig().getInt("api.timeout-seconds",8));}
 public void reloadPlugin(){reloadConfig();configure();pusher.start();}
 public void onDisable(){if(pusher!=null)pusher.stop();if(api!=null){if(getConfig().getBoolean("status.enabled",false))try{api.post("/api/status",pusher.statusBody(false)).get(2,TimeUnit.SECONDS);}catch(Exception ignored){}api.shutdown();}}
 public ApiClient api(){return api;}public BukkitPusher pusher(){return pusher;}public String msg(String k){return getConfig().getString("messages."+k,k);}
 public void send(CommandSender s,String m){s.sendMessage(ChatColor.translateAlternateColorCodes('&',getConfig().getString("messages.prefix","")+m));}
 public void sendRaw(CommandSender s,String m){s.sendMessage(ChatColor.translateAlternateColorCodes('&',m));}
}
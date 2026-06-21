package dev.wot.plugin;
import org.bukkit.plugin.java.JavaPlugin;
public class WOTPlugin extends JavaPlugin {
    private static WOTPlugin instance;
    @Override
    public void onEnable() {
        instance = this;
        getServer().getPluginManager().registerEvents(new WOTListener(this), this);
        getCommand("wot").setExecutor(new WOTCommand());
        getLogger().info("WandOfTeleportation enabled!");
    }
    @Override
    public void onDisable() { getLogger().info("WandOfTeleportation disabled."); }
    public static WOTPlugin getInstance() { return instance; }
}

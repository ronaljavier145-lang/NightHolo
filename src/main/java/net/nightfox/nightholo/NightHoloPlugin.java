package net.nightfox.nightholo;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class NightHoloPlugin extends JavaPlugin {

    private HoloManager manager;

    @Override
    public void onEnable() {
        getLogger().info("NightHolo Free");
        Presets presets = new Presets(this);
        ImageRenderer images = new ImageRenderer(this, presets);
        manager = new HoloManager(this, presets, images);
        getServer().getPluginManager().registerEvents(new ClickListener(this, manager, presets), this);
        HoloCommand handler = new HoloCommand(this, manager, presets);
        PluginCommand command = getCommand("nightholo");
        if (command != null) {
            command.setExecutor(handler);
            command.setTabCompleter(handler);
        }
        manager.loadAll();
        getServer().getScheduler().runTaskTimer(this, manager::tickText, presets.liveInterval(), presets.liveInterval());
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.despawnAll();
        }
    }
}

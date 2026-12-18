package com.tanriboss;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class TanriBossPlugin extends JavaPlugin {

    private BossManager manager;

    @Override
    public void onEnable() {
        manager = new BossManager(this);
        getServer().getPluginManager().registerEvents(manager, this);

        BossCommand executor = new BossCommand(manager);
        boolean bound = false;
        for (String name : new String[]{"tboss", "boss"}) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(executor);
                cmd.setTabCompleter(executor);
                bound = true;
                getLogger().info("TanriBoss aktif. /" + name + " spawn ile Kadim Tanri'yi uyandir.");
            }
        }
        if (!bound) {
            getLogger().severe("plugin.yml'de 'tboss' veya 'boss' komutu bulunamadi!");
        }
    }

    @Override
    public void onDisable() {
        if (manager != null) manager.remove();
    }
}

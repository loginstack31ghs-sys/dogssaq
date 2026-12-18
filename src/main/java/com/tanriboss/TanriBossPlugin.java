package com.tanriboss;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class TanriBossPlugin extends JavaPlugin {

    private BossManager manager;
    private BossCommand commandHandler;

    @Override
    public void onEnable() {
        manager = new BossManager(this);
        getServer().getPluginManager().registerEvents(manager, this);
        commandHandler = new BossCommand(manager);

        for (String name : new String[]{"tboss", "boss"}) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(commandHandler);
                cmd.setTabCompleter(commandHandler);
                getLogger().info("Komut baglandi: /" + name);
            }
        }
        getLogger().info("TanriBoss v" + getPluginMeta().getVersion() + " yuklendi. /tboss spawn ile Kadim Tanri'yi uyandir.");
    }

    // Yedek: komut baska bir sebeple baglanamazsa bile plugin'in kendisi isler.
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        getLogger().info("Komut alindi: /" + label + " " + String.join(" ", args) + " (" + sender.getName() + ")");
        return commandHandler.onCommand(sender, command, label, args);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return commandHandler.onTabComplete(sender, command, alias, args);
    }

    @Override
    public void onDisable() {
        if (manager != null) manager.remove();
    }
}

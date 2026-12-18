package com.tanriboss;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class BossCommand implements CommandExecutor, TabCompleter {

    private final BossManager manager;

    public BossCommand(BossManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("Kullanim: /tboss <spawn|kill|skill <isim>>", NamedTextColor.YELLOW));
            return true;
        }

        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "spawn" -> {
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("Bu komutu oyuncu kullanmali.");
                    return true;
                }
                try {
                    Location ahead = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(10));
                    manager.spawn(manager.groundPublic(ahead));
                    sender.sendMessage(Component.text("Kadim Tanri uyaniyor...", NamedTextColor.GOLD));
                } catch (Exception ex) {
                    sender.sendMessage(Component.text("Hata: " + ex, NamedTextColor.RED));
                    ex.printStackTrace();
                }
            }
            case "kill" -> {
                manager.remove();
                sender.sendMessage(Component.text("Boss kaldirildi.", NamedTextColor.GRAY));
            }
            case "skill" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Skill adi gir: " + skillNames(), NamedTextColor.YELLOW));
                    return true;
                }
                if (!manager.isActive()) {
                    sender.sendMessage(Component.text("Boss aktif degil (intro bitmeli).", NamedTextColor.RED));
                    return true;
                }
                try {
                    BossManager.Skill s = BossManager.Skill.valueOf(args[1].toUpperCase(java.util.Locale.ROOT));
                    Player target = sender instanceof Player pl ? pl : manager.anyPlayer();
                    if (target == null) {
                        sender.sendMessage("Hedef oyuncu yok.");
                        return true;
                    }
                    manager.cast(s, target);
                } catch (IllegalArgumentException ex) {
                    sender.sendMessage(Component.text("Bilinmeyen skill. Secenekler: " + skillNames(), NamedTextColor.RED));
                }
            }
            default -> sender.sendMessage(Component.text("Kullanim: /tboss <spawn|kill|skill <isim>>", NamedTextColor.YELLOW));
        }
        return true;
    }

    private String skillNames() {
        StringBuilder sb = new StringBuilder();
        for (BossManager.Skill s : BossManager.Skill.values()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(s.name().toLowerCase(java.util.Locale.ROOT));
        }
        return sb.toString();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("spawn", "kill", "skill")) {
                if (s.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) out.add(s);
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("skill")) {
            for (BossManager.Skill s : BossManager.Skill.values()) {
                if (s.name().toLowerCase(java.util.Locale.ROOT).startsWith(args[1].toLowerCase(java.util.Locale.ROOT))) out.add(s.name().toLowerCase(java.util.Locale.ROOT));
            }
        }
        return out;
    }
}

package dev.vanillafx;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class InmersivoCommand implements TabExecutor {
    private final VanillaFXPlugin plugin;

    InmersivoCommand(VanillaFXPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("debug") || sub.equals("reload")) {
            if (!sender.hasPermission("vanillafx.admin")) {
                sender.sendMessage(ChatColor.RED + "No tienes permiso.");
            } else if (sub.equals("debug")) {
                plugin.debugReport().forEach(sender::sendMessage);
            } else {
                plugin.reload();
                sender.sendMessage(ChatColor.GREEN + "VanillaFX recargado.");
            }
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Desde consola solo: /inmersivo debug | reload");
            return true;
        }
        if (plugin.platform().isBedrock(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "El modo inmersivo solo esta disponible en Java Edition. "
                    + "Desde Bedrock no se puede activar.");
            return true;
        }
        boolean enabled = plugin.settings().enabled(player.getUniqueId());
        if (sub.isEmpty()) {
            sub = enabled ? "off" : "on";
        }
        switch (sub) {
            case "on" -> {
                plugin.enable(player);
                player.sendMessage(ChatColor.GREEN + "Modo inmersivo activado.");
            }
            case "off" -> {
                plugin.disable(player);
                player.sendMessage(ChatColor.YELLOW + "Modo inmersivo desactivado.");
            }
            default -> {
                Feature feature = Feature.byId(sub);
                if (feature == null) {
                    return false;
                }
                plugin.toggle(player, feature);
                boolean on = plugin.settings().wants(player.getUniqueId(), feature);
                player.sendMessage(ChatColor.GRAY + "Efecto " + feature.id() + ": "
                        + (on ? ChatColor.GREEN + "activado" : ChatColor.YELLOW + "desactivado")
                        + (enabled ? "" : ChatColor.GRAY + " (usa /inmersivo para encender el modo)"));
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.add("on");
            options.add("off");
            for (Feature feature : Feature.values()) {
                options.add(feature.id());
            }
            if (sender.hasPermission("vanillafx.admin")) {
                options.add("debug");
                options.add("reload");
            }
            options.removeIf(o -> !o.startsWith(args[0].toLowerCase(Locale.ROOT)));
        }
        return options;
    }
}

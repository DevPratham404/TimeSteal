package com.timesteal.smp.commands;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.items.ItemManager;
import com.timesteal.smp.time.TimeFormatter;
import com.timesteal.smp.time.TimeManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * /time — balance, withdraw, admin check.
 */
public final class TimeCommand implements CommandExecutor, TabCompleter {

    private final TimeStealSMPPlugin plugin;
    private final TimeManager timeManager;
    private final ItemManager itemManager;
    private final Messages messages;

    public TimeCommand(TimeStealSMPPlugin plugin,
                       TimeManager timeManager,
                       ItemManager itemManager,
                       Messages messages) {
        this.plugin = plugin;
        this.timeManager = timeManager;
        this.itemManager = itemManager;
        this.messages = messages;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return showOwnTime(sender);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "withdraw" -> {
                return withdraw(sender, args);
            }
            case "check" -> {
                return check(sender, args);
            }
            case "help" -> {
                messages.sendList(sender, "time.help-lines");
                return true;
            }
            default -> {
                messages.sendList(sender, "time.help-lines");
                return true;
            }
        }
    }

    private boolean showOwnTime(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "general.player-only", Map.of());
            return true;
        }
        if (!player.hasPermission("timesteal.use")) {
            messages.send(player, "general.no-permission", Map.of());
            return true;
        }
        long seconds = timeManager.timeSeconds(player.getUniqueId());
        if (seconds < 0) {
            messages.send(player, "general.player-not-found-db", Map.of("player", player.getName()));
            return true;
        }
        messages.send(player, "time.balance", Map.of("time", TimeFormatter.format(seconds)));
        messages.send(player, "time.tip", Map.of());
        return true;
    }

    private boolean withdraw(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "general.player-only", Map.of());
            return true;
        }
        if (!player.hasPermission("timesteal.withdraw")) {
            messages.send(player, "general.no-permission", Map.of());
            return true;
        }
        if (args.length < 2) {
            messages.send(player, "time.help", Map.of());
            return true;
        }
        int hours;
        try {
            hours = Integer.parseInt(args[1]);
        } catch (NumberFormatException exception) {
            messages.send(player, "general.invalid-number", Map.of("input", args[1]));
            return true;
        }
        itemManager.withdraw(player, hours);
        return true;
    }

    private boolean check(CommandSender sender, String[] args) {
        if (!sender.hasPermission("timesteal.admin")) {
            messages.send(sender, "general.no-permission", Map.of());
            return true;
        }
        if (args.length < 2) {
            messages.send(sender, "general.unknown-player", Map.of("player", "?"));
            return true;
        }
        String name = args[1];
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            long seconds = timeManager.timeSeconds(online.getUniqueId());
            messages.send(sender, "time.other-balance", Map.of(
                    "player", online.getName(),
                    "time", TimeFormatter.format(Math.max(0L, seconds))));
            return true;
        }

        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        String resolvedName = offline.getName() == null ? name : offline.getName();
        plugin.storage().loadPlayer(offline.getUniqueId(), resolvedName).thenAccept(optional ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (optional.isEmpty()) {
                        messages.send(sender, "general.unknown-player", Map.of("player", name));
                    } else {
                        messages.send(sender, "time.other-balance", Map.of(
                                "player", resolvedName,
                                "time", TimeFormatter.format(optional.get().timeSeconds())));
                    }
                }));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (args.length == 1) {
            suggestions.add("help");
            if (sender.hasPermission("timesteal.withdraw")) {
                suggestions.add("withdraw");
            }
            if (sender.hasPermission("timesteal.admin")) {
                suggestions.add("check");
            }
            String prefix = args[0].toLowerCase(Locale.ROOT);
            suggestions.removeIf(value -> !value.startsWith(prefix));
            return suggestions;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("check")
                && sender.hasPermission("timesteal.admin")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                suggestions.add(player.getName());
            }
            suggestions.removeIf(value -> !value.toLowerCase(Locale.ROOT)
                    .startsWith(args[1].toLowerCase(Locale.ROOT)));
            return suggestions;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("withdraw")) {
            suggestions.addAll(List.of("1", "2", "4", "6", "12", "24"));
            suggestions.removeIf(value -> !value.startsWith(args[1]));
            return suggestions;
        }
        return suggestions;
    }
}

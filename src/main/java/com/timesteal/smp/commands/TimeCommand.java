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
            case "withdrawstone" -> {
                return withdrawStone(sender, args, 1);
            }
            case "transfer", "send", "pay" -> {
                return transfer(sender, args);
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
        if (args[1].equalsIgnoreCase("stone") || args[1].equalsIgnoreCase("timestone")) {
            return withdrawStone(sender, args, 2);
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

    private boolean withdrawStone(CommandSender sender, String[] args, int amountIndex) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "general.player-only", Map.of());
            return true;
        }
        if (!player.hasPermission("timesteal.withdraw")) {
            messages.send(player, "general.no-permission", Map.of());
            return true;
        }
        int count = 1;
        if (args.length > amountIndex) {
            try {
                count = Integer.parseInt(args[amountIndex]);
            } catch (NumberFormatException exception) {
                messages.send(player, "general.invalid-number", Map.of("input", args[amountIndex]));
                return true;
            }
        }
        itemManager.withdrawTimestone(player, count);
        return true;
    }

    private boolean transfer(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "general.player-only", Map.of());
            return true;
        }
        if (!player.hasPermission("timesteal.transfer")) {
            messages.send(player, "general.no-permission", Map.of());
            return true;
        }
        if (args.length < 3) {
            messages.send(player, "time.transfer-usage", Map.of());
            return true;
        }
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null || !target.isOnline()) {
            messages.send(player, "time.transfer-offline", Map.of("player", args[1]));
            return true;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            messages.send(player, "time.transfer-self", Map.of());
            return true;
        }
        int hours;
        try {
            hours = Integer.parseInt(args[2]);
        } catch (NumberFormatException exception) {
            messages.send(player, "general.invalid-number", Map.of("input", args[2]));
            return true;
        }
        if (hours < 1) {
            messages.send(player, "time.transfer-min", Map.of());
            return true;
        }

        long amount = hours * 3_600L;
        long current = timeManager.timeSeconds(player.getUniqueId());
        if (current < 0) {
            messages.send(player, "general.player-not-found-db", Map.of("player", player.getName()));
            return true;
        }
        long reserve = 3_600L;
        if (amount > current) {
            long max = Math.max(0L, (current - reserve) / 3_600L);
            messages.send(player, "time.transfer-insufficient", Map.of("max", String.valueOf(max)));
            return true;
        }
        if (current - amount < reserve) {
            messages.send(player, "time.transfer-reserve", Map.of("time", TimeFormatter.format(reserve)));
            return true;
        }

        long removed = timeManager.removeTime(player.getUniqueId(), amount);
        if (removed <= 0L) {
            long max = Math.max(0L, (current - reserve) / 3_600L);
            messages.send(player, "time.transfer-insufficient", Map.of("max", String.valueOf(max)));
            return true;
        }
        timeManager.addTime(target.getUniqueId(), removed);
        timeManager.refreshHud(player);
        timeManager.refreshHud(target);

        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.4f);
        target.playSound(target.getLocation(), org.bukkit.Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.6f);
        messages.send(player, "time.transfer-sent", Map.of(
                "time", TimeFormatter.formatHoursMinutes(removed),
                "player", target.getName()));
        messages.send(target, "time.transfer-received", Map.of(
                "time", TimeFormatter.formatHoursMinutes(removed),
                "player", player.getName()));
        return true;
    }

    private boolean check(CommandSender sender, String[] args) {
        if (!sender.hasPermission("timesteal.admin")) {
            messages.send(sender, "general.no-permission", Map.of());
            return true;
        }
        if (args.length < 2) {
            messages.send(sender, "time.check-usage", Map.of());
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
                suggestions.add("withdrawstone");
            }
            if (sender.hasPermission("timesteal.transfer")) {
                suggestions.add("transfer");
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
            suggestions.addAll(List.of("1", "2", "4", "6", "12", "24", "stone"));
            suggestions.removeIf(value -> !value.toLowerCase(Locale.ROOT)
                    .startsWith(args[1].toLowerCase(Locale.ROOT)));
            return suggestions;
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("withdraw")
                && (args[1].equalsIgnoreCase("stone") || args[1].equalsIgnoreCase("timestone"))) {
            suggestions.addAll(List.of("1", "2", "3"));
            suggestions.removeIf(value -> !value.startsWith(args[2]));
            return suggestions;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("withdrawstone")) {
            suggestions.addAll(List.of("1", "2", "3"));
            suggestions.removeIf(value -> !value.startsWith(args[1]));
            return suggestions;
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("transfer")
                || args[0].equalsIgnoreCase("send")
                || args[0].equalsIgnoreCase("pay"))
                && sender.hasPermission("timesteal.transfer")) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                if (sender instanceof Player self && self.getUniqueId().equals(player.getUniqueId())) {
                    continue;
                }
                suggestions.add(player.getName());
            }
            suggestions.removeIf(value -> !value.toLowerCase(Locale.ROOT)
                    .startsWith(args[1].toLowerCase(Locale.ROOT)));
            return suggestions;
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("transfer")
                || args[0].equalsIgnoreCase("send")
                || args[0].equalsIgnoreCase("pay"))
                && sender.hasPermission("timesteal.transfer")) {
            suggestions.addAll(List.of("1", "2", "4", "6", "12", "24"));
            suggestions.removeIf(value -> !value.startsWith(args[2]));
            return suggestions;
        }
        return suggestions;
    }
}

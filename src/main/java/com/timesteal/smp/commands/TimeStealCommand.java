package com.timesteal.smp.commands;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.items.CustomItemType;
import com.timesteal.smp.items.ItemFactory;
import com.timesteal.smp.time.TimeFormatter;
import com.timesteal.smp.time.TimeManager;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * /timesteal admin — beacon configuration, bans, timer edits, item grants, reload.
 */
public final class TimeStealCommand implements CommandExecutor, TabCompleter {

    private final TimeStealSMPPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final TimeManager timeManager;
    private final ItemFactory itemFactory;

    public TimeStealCommand(TimeStealSMPPlugin plugin,
                            ConfigManager config,
                            Messages messages,
                            TimeManager timeManager,
                            ItemFactory itemFactory) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.timeManager = timeManager;
        this.itemFactory = itemFactory;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("timesteal.admin")) {
            messages.send(sender, "general.no-permission", Map.of());
            return true;
        }
        if (args.length < 2 || !args[0].equalsIgnoreCase("admin")) {
            messages.sendList(sender, "admin.help");
            return true;
        }

        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "setbeacon" -> setBeacon(sender, args);
            case "unban" -> unban(sender, args);
            case "settime" -> setTime(sender, args);
            case "give" -> give(sender, args);
            case "reload" -> reload(sender);
            default -> messages.sendList(sender, "admin.help");
        }
        return true;
    }

    private void setBeacon(CommandSender sender, String[] args) {
        if (args.length >= 6) {
            String worldName = args[2];
            World world = Bukkit.getWorld(worldName);
            if (world == null) {
                messages.send(sender, "general.unknown-world", Map.of("world", worldName));
                return;
            }
            int x;
            int y;
            int z;
            try {
                x = Integer.parseInt(args[3]);
                y = Integer.parseInt(args[4]);
                z = Integer.parseInt(args[5]);
            } catch (NumberFormatException exception) {
                messages.send(sender, "general.invalid-number", Map.of("input", "?"));
                return;
            }
            Block block = world.getBlockAt(x, y, z);
            if (block.getType() != org.bukkit.Material.BEACON) {
                messages.send(sender, "admin.setbeacon-invalid", Map.of());
                return;
            }
            config.setBeacon(block.getLocation());
            messages.send(sender, "admin.setbeacon", Map.of(
                    "x", String.valueOf(x),
                    "y", String.valueOf(y),
                    "z", String.valueOf(z),
                    "world", world.getName()));
            return;
        }

        if (!(sender instanceof Player player)) {
            messages.send(sender, "general.player-only", Map.of());
            return;
        }
        Block block = player.getTargetBlockExact(10, FluidCollisionMode.NEVER);
        if (block == null || block.getType() != org.bukkit.Material.BEACON) {
            messages.send(player, "admin.setbeacon-look", Map.of());
            return;
        }
        config.setBeacon(block.getLocation());
        messages.send(player, "admin.setbeacon", Map.of(
                "x", String.valueOf(block.getX()),
                "y", String.valueOf(block.getY()),
                "z", String.valueOf(block.getZ()),
                "world", block.getWorld().getName()));
    }

    private void unban(CommandSender sender, String[] args) {
        if (args.length < 3) {
            messages.send(sender, "admin.usage", Map.of());
            return;
        }
        String name = args[2];
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        timeManager.unban(offline.getUniqueId(), name, config.beaconReviveTimeSeconds());
        messages.send(sender, "admin.unban", Map.of(
                "player", name,
                "time", TimeFormatter.format(config.beaconReviveTimeSeconds())));
    }

    private void setTime(CommandSender sender, String[] args) {
        if (args.length < 4) {
            messages.send(sender, "admin.usage", Map.of());
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            messages.send(sender, "admin.not-online", Map.of("player", args[2]));
            return;
        }
        double hours;
        try {
            hours = Double.parseDouble(args[3]);
        } catch (NumberFormatException exception) {
            messages.send(sender, "general.invalid-number", Map.of("input", args[3]));
            return;
        }
        long seconds = Math.max(0L, Math.round(hours * 3_600.0));
        timeManager.setTime(target.getUniqueId(), seconds);
        timeManager.refreshHud(target);
        messages.send(sender, "admin.settime", Map.of(
                "player", target.getName(),
                "time", TimeFormatter.format(seconds)));
    }

    private void give(CommandSender sender, String[] args) {
        if (args.length < 4) {
            messages.send(sender, "admin.usage", Map.of());
            return;
        }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) {
            messages.send(sender, "admin.not-online", Map.of("player", args[2]));
            return;
        }
        CustomItemType type = CustomItemType.byId(args[3]).orElse(null);
        if (type == null) {
            messages.send(sender, "admin.unknown-item", Map.of());
            return;
        }
        int amount = 1;
        if (args.length >= 5) {
            try {
                amount = Integer.parseInt(args[4]);
            } catch (NumberFormatException exception) {
                messages.send(sender, "general.invalid-number", Map.of("input", args[4]));
                return;
            }
        }
        amount = Math.max(1, Math.min(64, amount));

        ItemStack item = switch (type) {
            case TIME_BOTTLE -> itemFactory.createTimeBottle(3_600L);
            case CHRONO_VIAL -> itemFactory.createChronoVial();
            case TIMESTONE -> itemFactory.createTimestone();
            case TIMESTONE_SHARD -> itemFactory.createTimestoneShard();
        };
        item.setAmount(amount);
        itemFactory.giveOrDrop(target, item);
        messages.send(sender, "admin.give", Map.of(
                "amount", String.valueOf(amount),
                "item", type.id(),
                "player", target.getName()));
    }

    private void reload(CommandSender sender) {
        config.reload();
        messages.reload();
        itemFactory.registerRecipes();
        messages.send(sender, "general.reloaded", Map.of());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (!sender.hasPermission("timesteal.admin")) {
            return suggestions;
        }
        if (args.length == 1) {
            suggestions.add("admin");
            return filter(suggestions, args[0]);
        }
        if (!args[0].equalsIgnoreCase("admin")) {
            return suggestions;
        }
        if (args.length == 2) {
            suggestions.addAll(List.of("setbeacon", "unban", "settime", "give", "reload"));
            return filter(suggestions, args[1]);
        }

        String sub = args[1].toLowerCase(Locale.ROOT);
        if (args.length == 3) {
            if (sub.equals("setbeacon")) {
                for (World world : Bukkit.getWorlds()) {
                    suggestions.add(world.getName());
                }
                return filter(suggestions, args[2]);
            }
            if (sub.equals("unban") || sub.equals("settime") || sub.equals("give")) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    suggestions.add(player.getName());
                }
                return filter(suggestions, args[2]);
            }
        }
        if (args.length == 4 && sub.equals("give")) {
            for (CustomItemType type : CustomItemType.values()) {
                suggestions.add(type.id());
            }
            return filter(suggestions, args[3]);
        }
        if (args.length == 5 && sub.equals("give")) {
            suggestions.addAll(List.of("1", "2", "3", "5", "10"));
            return filter(suggestions, args[4]);
        }
        return suggestions;
    }

    private List<String> filter(List<String> values, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        values.removeIf(value -> !value.toLowerCase(Locale.ROOT).startsWith(lower));
        return values;
    }
}

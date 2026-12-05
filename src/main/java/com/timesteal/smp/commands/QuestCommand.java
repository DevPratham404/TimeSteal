package com.timesteal.smp.commands;

import com.timesteal.smp.config.Messages;
import com.timesteal.smp.quest.QuestGui;
import com.timesteal.smp.quest.QuestManager;
import com.timesteal.smp.time.TimeManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * /quest — opens the dual-tier quest GUI.
 */
public final class QuestCommand implements CommandExecutor, TabCompleter {

    private final Messages messages;
    private final QuestManager questManager;
    private final TimeManager timeManager;

    public QuestCommand(Messages messages, QuestManager questManager, TimeManager timeManager) {
        this.messages = messages;
        this.questManager = questManager;
        this.timeManager = timeManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            messages.send(sender, "general.player-only", Map.of());
            return true;
        }
        if (!player.hasPermission("timesteal.quest")) {
            messages.send(player, "general.no-permission", Map.of());
            return true;
        }
        new QuestGui(messages, questManager, timeManager, player).open(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return Collections.emptyList();
    }
}

package com.timesteal.smp.hud;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.time.TimeFormatter;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Renders the ticking time in the ActionBar and in a per-player scoreboard team
 * prefix (colored time next to the nametag). All methods must run on the main thread.
 */
public final class HudManager {

    private final ConfigManager config;
    private final Messages messages;
    private final Scoreboard scoreboard;
    private final Map<UUID, Team> teams = new HashMap<>();

    public HudManager(TimeStealSMPPlugin plugin, ConfigManager config, Messages messages) {
        this.config = config;
        this.messages = messages;
        this.scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
    }

    public void addPlayer(Player player) {
        if (!config.nametagEnabled()) {
            return;
        }
        String teamName = teamName(player.getUniqueId());
        Team team = scoreboard.getTeam(teamName);
        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
        }
        if (!team.hasEntry(player.getName())) {
            team.addEntry(player.getName());
        }
        teams.put(player.getUniqueId(), team);
        // Ensure the time prefix is actually rendered for this client.
        player.setScoreboard(scoreboard);
    }

    public void update(Player player, long seconds, boolean flashPhase) {
        if (config.actionbarEnabled()) {
            String color = TimeFormatter.colorTag(
                    seconds,
                    config.yellowUnderSeconds(),
                    config.flashUnderSeconds(),
                    flashPhase);
            player.sendActionBar(messages.componentParsed("hud.actionbar", Map.of(
                    "color", color,
                    "time", TimeFormatter.format(seconds))));
        }

        if (config.nametagEnabled()) {
            Team team = teams.get(player.getUniqueId());
            if (team == null) {
                return;
            }
            String color = TimeFormatter.colorTag(
                    seconds,
                    config.yellowUnderSeconds(),
                    config.flashUnderSeconds(),
                    flashPhase);
            Component prefix = messages.componentParsed("hud.nametag", Map.of(
                    "time", color + TimeFormatter.formatShort(seconds)))
                    .append(Component.text(" "));
            team.prefix(prefix);
        }
    }

    public void removePlayer(Player player) {
        Team team = teams.remove(player.getUniqueId());
        if (team == null) {
            return;
        }
        team.removeEntry(player.getName());
        if (team.getEntries().isEmpty()) {
            team.unregister();
        }
    }

    public void shutdown() {
        for (Team team : teams.values()) {
            if (team != null) {
                team.unregister();
            }
        }
        teams.clear();
    }

    private String teamName(UUID uuid) {
        return "ts_" + uuid.toString().replace("-", "").substring(0, 12);
    }
}

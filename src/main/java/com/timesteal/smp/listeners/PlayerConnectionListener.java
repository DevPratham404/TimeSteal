package com.timesteal.smp.listeners;

import com.timesteal.smp.combat.CombatManager;
import com.timesteal.smp.quest.QuestManager;
import com.timesteal.smp.time.TimeManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Connection lifecycle: ban gate at pre-login (async), offline drain on login,
 * HUD registration, and immediate save on quit.
 */
public final class PlayerConnectionListener implements Listener {

    private final TimeManager timeManager;
    private final CombatManager combatManager;
    private final QuestManager questManager;

    public PlayerConnectionListener(TimeManager timeManager,
                                    CombatManager combatManager,
                                    QuestManager questManager) {
        this.timeManager = timeManager;
        this.combatManager = combatManager;
        this.questManager = questManager;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        TimeManager.LoginResult result = timeManager.prepareLogin(
                event.getUniqueId(), event.getName());
        if (!result.allowed()) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, result.kickMessage());
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onJoin(PlayerJoinEvent event) {
        timeManager.handleJoin(event.getPlayer());
        questManager.onJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onQuit(PlayerQuitEvent event) {
        // Combat logout must be resolved before the normal quit save.
        combatManager.handleCombatLogout(event.getPlayer());
        timeManager.handleQuit(event.getPlayer());
        questManager.onQuit(event.getPlayer());
    }
}

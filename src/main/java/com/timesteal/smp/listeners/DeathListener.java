package com.timesteal.smp.listeners;

import com.timesteal.smp.combat.CombatManager;
import com.timesteal.smp.storage.model.DeathCause;
import com.timesteal.smp.time.TimeManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

/**
 * Routes deaths into the time economy: PvP steal vs. environment burn.
 */
public final class DeathListener implements Listener {

    private final TimeManager timeManager;
    private final CombatManager combatManager;

    public DeathListener(TimeManager timeManager, CombatManager combatManager) {
        this.timeManager = timeManager;
        this.combatManager = combatManager;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();

        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            boolean canSteal = combatManager.canSteal(killer, victim);
            timeManager.handlePvpDeath(victim, killer, canSteal, DeathCause.PVP);
            combatManager.recordPvpKill(killer, victim);
            combatManager.clear(victim.getUniqueId());
        } else {
            timeManager.handleEnvironmentDeath(victim);
        }
    }
}

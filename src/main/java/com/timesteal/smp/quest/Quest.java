package com.timesteal.smp.quest;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.time.TimeFormatter;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Dynamic-listener quest base. A quest is a Bukkit Listener that is registered
 * only while active and unregistered on completion/expiry/quit.
 */
public abstract class Quest implements Listener {

    protected final TimeStealSMPPlugin plugin;
    protected final QuestManager manager;
    private final String id;
    private final QuestTier tier;
    private final UUID owner;
    private final long startedAt;
    private long expiresAt;
    protected int progress;
    protected final int target;
    protected boolean completed;
    private boolean active;
    private final AtomicBoolean rewarded = new AtomicBoolean(false);

    protected Quest(TimeStealSMPPlugin plugin,
                    QuestManager manager,
                    String id,
                    QuestTier tier,
                    UUID owner,
                    int target,
                    long startedAt,
                    long expiresAt) {
        this.plugin = plugin;
        this.manager = manager;
        this.id = id;
        this.tier = tier;
        this.owner = owner;
        this.target = Math.max(1, target);
        this.startedAt = startedAt;
        this.expiresAt = expiresAt;
    }

    // ── metadata ────────────────────────────────────────────────────────────

    public abstract Component displayName();

    public abstract Component description();

    public abstract String plainName();

    public abstract String plainDescription();

    public String id() {
        return id;
    }

    public QuestTier tier() {
        return tier;
    }

    public UUID owner() {
        return owner;
    }

    public int progress() {
        return progress;
    }

    public int target() {
        return target;
    }

    public int percent() {
        return (int) Math.max(0L, Math.min(100L, progress * 100L / target));
    }

    public boolean completed() {
        return completed;
    }

    public long startedAt() {
        return startedAt;
    }

    public long expiresAt() {
        return expiresAt;
    }

    public void expiresAt(long expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isExpired(long now) {
        return expiresAt > 0L && now >= expiresAt;
    }

    public long remainingSeconds(long now) {
        if (expiresAt <= 0L) {
            return 0L;
        }
        return Math.max(0L, (expiresAt - now) / 1000L);
    }

    // ── lifecycle ───────────────────────────────────────────────────────────

    public final void activate() {
        if (active) {
            return;
        }
        active = true;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        onActivate();
    }

    public final void deactivate() {
        if (!active) {
            return;
        }
        active = false;
        HandlerList.unregisterAll(this);
        onDeactivate();
    }

    public boolean active() {
        return active;
    }

    protected void onActivate() {
    }

    protected void onDeactivate() {
    }

    /** Called once per second while active (global tick loop / personal sweep). */
    public void tick(long now) {
    }

    // ── progress ────────────────────────────────────────────────────────────

    /**
     * Advances progress monotonically and marks completion at the target.
     * Global quests with per-player score maps call this with their best score.
     */
    protected void updateProgress(int value) {
        if (completed) {
            return;
        }
        progress = Math.max(progress, Math.min(target, value));
        if (progress >= target) {
            completed = true;
        }
    }

    /** For personal contracts: adds progress and finishes for the owner. */
    protected void addProgress(int amount) {
        if (completed || amount <= 0) {
            return;
        }
        updateProgress(progress + amount);
        if (completed && owner != null) {
            finish(Bukkit.getPlayer(owner));
        }
    }

    protected void setProgressRaw(int value) {
        progress = Math.max(0, Math.min(target, value));
        completed = progress >= target;
    }

    protected void finish(Player winner) {
        manager.complete(this, winner);
    }

    public boolean markRewarded() {
        return rewarded.compareAndSet(false, true);
    }

    // ── persistence (personal contracts) ───────────────────────────────────

    public String serializeState() {
        return "";
    }

    public void deserializeState(String state) {
    }

    public String progressBar() {
        return TimeFormatter.progressBar(percent());
    }

    public Component progressComponent() {
        return Component.text(progress + "/" + target + " " + progressBar() + " " + percent() + "%");
    }
}

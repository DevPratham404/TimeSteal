package com.timesteal.smp.beacon;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.items.ItemFactory;
import com.timesteal.smp.storage.Storage;
import com.timesteal.smp.storage.model.BannedPlayer;
import com.timesteal.smp.time.TimeFormatter;
import com.timesteal.smp.time.TimeManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Spawn Time Beacon rituals. All ritual state is driven by epoch millis and a
 * repeating main-thread task; offerings are only consumed on completion.
 */
public final class BeaconManager {

    private static final Color GOLD = Color.fromRGB(255, 205, 70);
    private static final Color AQUA = Color.fromRGB(90, 235, 255);
    private static final Color VIOLET = Color.fromRGB(170, 95, 255);
    private static final Color ROSE = Color.fromRGB(255, 170, 235);

    private final TimeStealSMPPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final Storage storage;
    private final TimeManager timeManager;
    private final ItemFactory itemFactory;

    private final Map<UUID, Ritual> active = new ConcurrentHashMap<>();
    private BukkitTask tickTask;
    private int soundCounter;
    private int animationTick;

    public BeaconManager(TimeStealSMPPlugin plugin,
                         ConfigManager config,
                         Messages messages,
                         Storage storage,
                         TimeManager timeManager,
                         ItemFactory itemFactory) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.storage = storage;
        this.timeManager = timeManager;
        this.itemFactory = itemFactory;
    }

    public void start() {
        long interval = config.ritualParticleIntervalTicks();
        this.tickTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::tick, interval, interval);
    }

    public void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        active.clear();
    }

    // ── entry points ────────────────────────────────────────────────────────

    public void startSelfRitual(Player player) {
        if (active.containsKey(player.getUniqueId())) {
            messages.send(player, "beacon.ritual-active", Map.of());
            return;
        }
        Location beacon = validBeacon(player);
        if (beacon == null) {
            return;
        }
        if (itemFactory.countTimestones(player) < 1) {
            messages.send(player, "beacon.need-timestone", Map.of());
            return;
        }
        begin(player, Ritual.Type.SELF, null, null, beacon);
    }

    public void startReviveRitual(Player player, BannedPlayer target) {
        if (target == null) {
            return;
        }
        if (active.containsKey(player.getUniqueId())) {
            messages.send(player, "beacon.ritual-active", Map.of());
            return;
        }
        Location beacon = validBeacon(player);
        if (beacon == null) {
            return;
        }
        if (itemFactory.countTimestones(player) < 3) {
            messages.send(player, "beacon.need-three", Map.of());
            return;
        }
        begin(player, Ritual.Type.REVIVE, target.uuid(), target.username(), beacon);
    }

    public void openReviveGui(Player player) {
        Location beacon = validBeacon(player);
        if (beacon == null) {
            return;
        }
        if (itemFactory.countTimestones(player) < 3) {
            messages.send(player, "beacon.need-three", Map.of());
            return;
        }
        if (active.containsKey(player.getUniqueId())) {
            messages.send(player, "beacon.ritual-active", Map.of());
            return;
        }
        storage.loadBanned().thenAccept(banned -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (banned.isEmpty()) {
                messages.send(player, "beacon.revive-empty", Map.of());
                return;
            }
            new ReviveGui(messages, banned).open(player);
        }));
    }

    private void begin(Player player,
                       Ritual.Type type,
                       UUID targetId,
                       String targetName,
                       Location beacon) {
        long now = System.currentTimeMillis();
        long duration = config.ritualSeconds() * 1000L;
        Ritual ritual = new Ritual(
                player.getUniqueId(), type, targetId, targetName,
                beacon.clone(), now, now + duration);
        active.put(player.getUniqueId(), ritual);

        Map<String, String> placeholders = Map.of(
                "radius", String.valueOf((int) config.ritualRadius()),
                "seconds", String.valueOf(config.ritualSeconds()),
                "player", targetName == null ? "" : targetName);
        String key = type == Ritual.Type.SELF
                ? "beacon.ritual-start-self"
                : "beacon.ritual-start-revive";
        player.sendMessage(messages.prefixed(key, placeholders));

        broadcastWarning(beacon);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.2f);
        spawnStartBurst(beacon, type);
        showStartTitle(player, ritual);
        sendProgress(player, ritual, now);
    }

    private void showStartTitle(Player player, Ritual ritual) {
        boolean revive = ritual.type() == Ritual.Type.REVIVE;
        Component title = messages.component(revive
                ? "beacon.ritual-title-revive"
                : "beacon.ritual-title-self");
        Component subtitle = messages.component("beacon.ritual-subtitle", Map.of(
                "radius", String.valueOf((int) config.ritualRadius()),
                "seconds", String.valueOf(config.ritualSeconds())));
        player.showTitle(Title.title(title, subtitle));
    }

    private void showCompleteTitle(Player player, Ritual ritual, long seconds) {
        boolean revive = ritual.type() == Ritual.Type.REVIVE;
        Component title = messages.component(revive
                ? "beacon.ritual-complete-title-revive"
                : "beacon.ritual-complete-title-self");
        Component subtitle = messages.component(revive
                        ? "beacon.ritual-complete-subtitle-revive"
                        : "beacon.ritual-complete-subtitle-self",
                Map.of(
                        "player", ritual.targetName() == null ? "" : ritual.targetName(),
                        "time", TimeFormatter.formatHoursMinutes(seconds)));
        player.showTitle(Title.title(title, subtitle));
    }

    private Location validBeacon(Player feedback) {
        Optional<Location> optional = config.beaconLocation();
        if (optional.isEmpty()) {
            if (feedback != null) {
                messages.send(feedback, "beacon.not-set", Map.of());
            }
            return null;
        }
        Location location = optional.get();
        if (location.getWorld() == null
                || location.getBlock().getType() != Material.BEACON) {
            if (feedback != null) {
                messages.send(feedback, "beacon.invalid-block", Map.of());
            }
            return null;
        }
        return location;
    }

    private void broadcastWarning(Location beacon) {
        World world = beacon.getWorld();
        if (world == null) {
            return;
        }
        double max = config.ritualWarnRadius();
        double maxSquared = max * max;
        for (Player player : world.getPlayers()) {
            if (player.getLocation().distanceSquared(beacon) <= maxSquared) {
                player.sendMessage(messages.prefixed("beacon.ritual-warning", Map.of()));
            }
        }
    }

    // ── ticking ─────────────────────────────────────────────────────────────

    private void tick() {
        long now = System.currentTimeMillis();
        animationTick++;
        soundCounter++;

        if (active.isEmpty()) {
            if (config.beaconIdleParticles() && animationTick % 6 == 0) {
                spawnIdleAura();
            }
            return;
        }

        for (Ritual ritual : List.copyOf(active.values())) {
            Player player = Bukkit.getPlayer(ritual.owner());
            if (player == null || !player.isOnline()) {
                active.remove(ritual.owner());
                continue;
            }
            if (player.isDead()) {
                cancel(ritual, "beacon.ritual-cancelled-death");
                continue;
            }

            Location beacon = ritual.beacon();
            if (beacon.getWorld() == null
                    || beacon.getBlock().getType() != Material.BEACON) {
                cancel(ritual, "beacon.ritual-cancelled-block");
                continue;
            }
            double radius = config.ritualRadius();
            if (!player.getWorld().equals(beacon.getWorld())
                    || player.getLocation().distanceSquared(beacon) > radius * radius) {
                cancel(ritual, "beacon.ritual-cancelled-move");
                continue;
            }

            if (ritual.remainingMillis(now) <= 0L) {
                active.remove(ritual.owner());
                complete(ritual, player);
                continue;
            }

            spawnRitualAnimation(beacon, ritual, now);
            sendProgress(player, ritual, now);
            if (animationTick % 4 == 0) {
                playRitualChime(beacon, ritual, now);
            }
        }
    }

    // ── animation ───────────────────────────────────────────────────────────

    private void spawnIdleAura() {
        Location beacon = validBeacon(null);
        if (beacon == null) {
            return;
        }
        World world = beacon.getWorld();
        if (world == null) {
            return;
        }
        double phase = animationTick * 0.22;
        Location center = beacon.clone().add(0, 0.2, 0);
        for (int index = 0; index < 3; index++) {
            double angle = phase + index * (Math.PI * 2.0 / 3.0);
            double radius = 1.1 + 0.15 * Math.sin(phase * 1.7 + index);
            double y = center.getY() + 1.0 + 0.25 * Math.sin(phase + index * 1.4);
            world.spawnParticle(Particle.END_ROD,
                    center.getX() + Math.cos(angle) * radius,
                    y,
                    center.getZ() + Math.sin(angle) * radius,
                    1, 0, 0, 0, 0.005);
        }
        if (animationTick % 18 == 0) {
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION,
                    center.getX(), center.getY() + 1.2, center.getZ(),
                    1, 0, 0, 0, 0,
                    new Particle.DustTransition(GOLD, AQUA, 0.8f));
        }
    }

    private void spawnStartBurst(Location beacon, Ritual.Type type) {
        World world = beacon.getWorld();
        if (world == null) {
            return;
        }
        Color primary = type == Ritual.Type.REVIVE ? VIOLET : GOLD;
        Color secondary = type == Ritual.Type.REVIVE ? ROSE : AQUA;
        Location center = beacon.clone().add(0, 0.3, 0);
        double radius = Math.max(2.0, config.ritualRadius());

        spawnShockwave(world, center, radius, primary, secondary);
        for (int arm = 0; arm < 4; arm++) {
            double angle = arm * Math.PI / 2.0;
            for (int step = 0; step < 12; step++) {
                double y = center.getY() + step * 0.4;
                double spread = 0.5 + step * 0.09;
                world.spawnParticle(Particle.END_ROD,
                        center.getX() + Math.cos(angle) * spread,
                        y,
                        center.getZ() + Math.sin(angle) * spread,
                        1, 0, 0, 0, 0.01);
            }
        }
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 24, 0.8, 1.2, 0.8, 0.12);
        world.playSound(beacon, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.7f);
    }

    private void spawnRitualAnimation(Location beacon, Ritual ritual, long now) {
        World world = beacon.getWorld();
        if (world == null) {
            return;
        }
        boolean revive = ritual.type() == Ritual.Type.REVIVE;
        Color primary = revive ? VIOLET : GOLD;
        Color secondary = revive ? ROSE : AQUA;
        double progress = ritual.percent(now) / 100.0;
        double phase = animationTick * (0.5 + progress * 0.2);
        double radius = Math.max(2.0, config.ritualRadius());
        Location center = beacon.clone().add(0, 0.2, 0);

        // Two counter-rotating arcs on the ground.
        spawnArc(world, center, radius, phase, 16, primary, secondary, 1.25f);
        spawnArc(world, center, radius * 0.70, -phase * 1.35, 12, secondary, primary, 0.95f);

        // Double helix rising from the beacon.
        double height = 8.0 + progress * 4.0;
        for (int arm = 0; arm < 2; arm++) {
            double offset = phase * 1.5 + arm * Math.PI;
            for (int index = 0; index < 14; index++) {
                double fraction = index / 14.0;
                double angle = offset + fraction * Math.PI * 2.0;
                double spiralRadius = 0.65 + fraction * 1.55;
                double x = center.getX() + Math.cos(angle) * spiralRadius;
                double z = center.getZ() + Math.sin(angle) * spiralRadius;
                double y = center.getY() + 0.4 + fraction * height;
                world.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0,
                        new Particle.DustOptions(arm == 0 ? primary : secondary, 0.8f));
                if (index % 4 == 0) {
                    world.spawnParticle(Particle.END_ROD, x, y, z, 1, 0, 0, 0, 0.005);
                }
            }
        }

        // Shimmering beam and enchant glyphs.
        int beamPoints = 10 + (int) Math.round(progress * 4.0);
        for (int index = 0; index < beamPoints; index++) {
            double fraction = index / (double) beamPoints;
            double y = center.getY() + 1.0 + fraction * 14.0;
            double angle = phase * 0.9 + fraction * Math.PI * 4.0;
            double beamRadius = 0.12 + 0.10 * Math.sin(phase + index);
            world.spawnParticle(Particle.END_ROD,
                    center.getX() + Math.cos(angle) * beamRadius,
                    y,
                    center.getZ() + Math.sin(angle) * beamRadius,
                    1, 0, 0, 0, 0.008);
        }
        if (animationTick % 2 == 0) {
            world.spawnParticle(Particle.ENCHANT,
                    center.getX(), center.getY() + 4.0, center.getZ(),
                    3, 0.6, 3.0, 0.6, 0.02);
        }

        // Crown sparks and rising embers.
        world.spawnParticle(Particle.FIREWORK,
                center.getX(), center.getY() + height + 1.0, center.getZ(),
                2, 0.35, 0.2, 0.35, 0.02);
        if (animationTick % 2 == 0) {
            world.spawnParticle(Particle.SOUL_FIRE_FLAME,
                    center.getX(), center.getY() + 0.5, center.getZ(),
                    2, 0.5, 0.1, 0.5, 0.005);
        }

        // A full shockwave pulse roughly every two seconds.
        if (animationTick % 8 == 0) {
            spawnShockwave(world, center, radius, primary, secondary);
        }
    }

    private void spawnArc(World world,
                          Location center,
                          double radius,
                          double phase,
                          int points,
                          Color from,
                          Color to,
                          float size) {
        double step = (Math.PI * 2.0 / points) * 0.6;
        for (int index = 0; index < points; index++) {
            double angle = phase + index * step;
            double x = center.getX() + Math.cos(angle) * radius;
            double z = center.getZ() + Math.sin(angle) * radius;
            double y = center.getY() + 0.08 + 0.06 * Math.sin(angle * 3.0);
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, x, y, z, 1, 0, 0, 0, 0,
                    new Particle.DustTransition(from, to, size));
            if (index % 5 == 0) {
                world.spawnParticle(Particle.END_ROD, x, y + 0.08, z, 1, 0, 0, 0, 0.008);
            }
        }
    }

    private void spawnShockwave(World world,
                                Location center,
                                double radius,
                                Color from,
                                Color to) {
        int points = 48;
        for (int index = 0; index < points; index++) {
            double angle = index * Math.PI * 2.0 / points;
            double x = center.getX() + Math.cos(angle) * radius;
            double z = center.getZ() + Math.sin(angle) * radius;
            world.spawnParticle(Particle.DUST_COLOR_TRANSITION, x, center.getY() + 0.15, z,
                    1, 0, 0, 0, 0, new Particle.DustTransition(from, to, 1.5f));
            if (index % 6 == 0) {
                world.spawnParticle(Particle.END_ROD, x, center.getY() + 0.35, z,
                        1, 0, 0, 0, 0.01);
            }
        }
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center,
                8, radius * 0.2, 0.2, radius * 0.2, 0.05);
    }

    private void playRitualChime(Location beacon, Ritual ritual, long now) {
        World world = beacon.getWorld();
        if (world == null) {
            return;
        }
        double progress = ritual.percent(now) / 100.0;
        float pitch = (float) (0.75 + progress * 0.85);
        world.playSound(beacon, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, pitch);
        if (animationTick % 12 == 0) {
            world.playSound(beacon, Sound.BLOCK_BEACON_AMBIENT, 0.5f, 1.0f);
        }
    }

    private void sendProgress(Player player, Ritual ritual, long now) {
        int percent = ritual.percent(now);
        String bar = TimeFormatter.progressBar(percent);
        long seconds = ritual.remainingSeconds(now);
        player.sendActionBar(messages.component("beacon.ritual-progress", Map.of(
                "bar", bar,
                "percent", String.valueOf(percent),
                "seconds", String.valueOf(seconds))));
    }

    // ── completion / cancellation ──────────────────────────────────────────

    private void complete(Ritual ritual, Player player) {
        if (ritual.type() == Ritual.Type.SELF) {
            if (itemFactory.consumeTimestones(player, 1) != 1) {
                messages.send(player, "beacon.ritual-cancelled-missing", Map.of());
                return;
            }
            timeManager.addTime(player.getUniqueId(), config.beaconSelfBoostSeconds());
            timeManager.refreshHud(player);
            player.sendMessage(messages.prefixed("beacon.ritual-complete-self", Map.of(
                    "time", TimeFormatter.format(config.beaconSelfBoostSeconds()))));
            Bukkit.broadcast(messages.prefixed("beacon.ritual-broadcast-self", Map.of(
                    "player", player.getName())));
            showCompleteTitle(player, ritual, config.beaconSelfBoostSeconds());
            celebrate(player, ritual.beacon(), ritual.type());
            return;
        }

        if (ritual.targetId() == null) {
            return;
        }
        if (itemFactory.countTimestones(player) < 3) {
            messages.send(player, "beacon.ritual-cancelled-missing", Map.of());
            return;
        }

        storage.loadPlayer(ritual.targetId(), ritual.targetName()).thenAccept(optional ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    if (optional.isEmpty() || !optional.get().banned()) {
                        messages.send(player, "beacon.revive-unavailable", Map.of());
                        return;
                    }
                    if (itemFactory.consumeTimestones(player, 3) != 3) {
                        messages.send(player, "beacon.ritual-cancelled-missing", Map.of());
                        return;
                    }
                    timeManager.unban(ritual.targetId(), ritual.targetName(),
                            config.beaconReviveTimeSeconds());
                    player.sendMessage(messages.prefixed("beacon.ritual-complete-revive", Map.of(
                            "player", ritual.targetName(),
                            "time", TimeFormatter.format(config.beaconReviveTimeSeconds()))));
                    Bukkit.broadcast(messages.prefixed("beacon.ritual-broadcast-revive", Map.of(
                            "player", player.getName(),
                            "target", ritual.targetName())));
                    showCompleteTitle(player, ritual, config.beaconReviveTimeSeconds());
                    celebrate(player, ritual.beacon(), ritual.type());
                }));
    }

    private void cancel(Ritual ritual, String messageKey) {
        active.remove(ritual.owner());
        Player player = Bukkit.getPlayer(ritual.owner());
        if (player != null && player.isOnline()) {
            messages.send(player, messageKey, Map.of());
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 0.8f);
        }
    }

    public void cancelForDamage(Player player) {
        Ritual ritual = active.remove(player.getUniqueId());
        if (ritual != null) {
            messages.send(player, "beacon.ritual-cancelled-damage", Map.of());
            player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1.0f, 0.8f);
        }
    }

    public void cancelForDeath(Player player) {
        Ritual ritual = active.remove(player.getUniqueId());
        if (ritual != null) {
            messages.send(player, "beacon.ritual-cancelled-death", Map.of());
        }
    }

    public void cancelForQuit(Player player) {
        active.remove(player.getUniqueId());
    }

    public boolean isInRitual(UUID uuid) {
        return active.containsKey(uuid);
    }

    private void celebrate(Player player, Location beacon, Ritual.Type type) {
        World world = beacon.getWorld();
        if (world == null) {
            return;
        }
        boolean revive = type == Ritual.Type.REVIVE;
        Color primary = revive ? VIOLET : GOLD;
        Color secondary = revive ? ROSE : AQUA;
        Location center = beacon.clone().add(0, 0.3, 0);
        double radius = Math.max(2.0, config.ritualRadius());

        // Three expanding ground rings, each wider and lower.
        for (int ring = 0; ring < 3; ring++) {
            double ringRadius = radius * (0.5 + ring * 0.75);
            double y = center.getY() + 0.15 + ring * 0.12;
            int points = 48 + ring * 12;
            for (int index = 0; index < points; index++) {
                double angle = index * Math.PI * 2.0 / points;
                double x = center.getX() + Math.cos(angle) * ringRadius;
                double z = center.getZ() + Math.sin(angle) * ringRadius;
                world.spawnParticle(Particle.DUST_COLOR_TRANSITION, x, y, z,
                        1, 0, 0, 0, 0,
                        new Particle.DustTransition(primary, secondary, 1.6f - ring * 0.3f));
                if (index % 6 == 0) {
                    world.spawnParticle(Particle.END_ROD, x, y + 0.4, z,
                            1, 0, 0, 0, 0.02);
                }
            }
        }

        // Vertical pillar of light and a crown of fireworks.
        for (int index = 0; index < 40; index++) {
            double y = center.getY() + 1.0 + index * 0.35;
            double spread = 0.15 + 0.12 * Math.sin(index * 0.6);
            world.spawnParticle(Particle.END_ROD,
                    center.getX(), y, center.getZ(),
                    2, spread, 0, spread, 0.01);
        }
        world.spawnParticle(Particle.FIREWORK, center.getX(), center.getY() + 3.0,
                center.getZ(), 30, 1.2, 1.5, 1.2, 0.15);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 40, 0.8, 1.5, 0.8, 0.25);
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, center, 24, 0.6, 0.4, 0.6, 0.02);

        world.playSound(beacon, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.0f, 1.0f);
        world.playSound(beacon, Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 1.4f);
        world.playSound(beacon, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.6f);
        world.playSound(beacon, Sound.ITEM_TOTEM_USE, 0.8f, 1.2f);

        if (config.eliminationLightning()) {
            world.strikeLightningEffect(player.getLocation());
        }
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
    }
}

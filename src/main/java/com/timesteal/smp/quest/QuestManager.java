package com.timesteal.smp.quest;

import com.timesteal.smp.TimeStealSMPPlugin;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.items.ItemFactory;
import com.timesteal.smp.quest.global.BountyHunterQuest;
import com.timesteal.smp.quest.global.DragonSlayerQuest;
import com.timesteal.smp.quest.global.MobMassacreQuest;
import com.timesteal.smp.quest.global.NetherSprinterQuest;
import com.timesteal.smp.quest.global.TreasureSeekerQuest;
import com.timesteal.smp.quest.personal.CrossbowMarksmanQuest;
import com.timesteal.smp.quest.personal.DeepDiverQuest;
import com.timesteal.smp.quest.personal.EndermanHunterQuest;
import com.timesteal.smp.quest.personal.MasterBrewerQuest;
import com.timesteal.smp.quest.personal.NetherStriderQuest;
import com.timesteal.smp.quest.personal.VillagerTycoonQuest;
import com.timesteal.smp.storage.Storage;
import com.timesteal.smp.storage.model.PersonalQuestData;
import com.timesteal.smp.time.TimeManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Owns the global quest rotation and (from Milestone 7) personal contracts.
 * All scheduling/UI happens on the main thread; DB writes are async.
 */
public final class QuestManager {

    private static final String[] GLOBAL_IDS = {
            "bounty_hunter", "dragon_slayer", "mob_massacre",
            "nether_sprinter", "treasure_seeker"
    };

    private static final String[] PERSONAL_IDS = {
            "crossbow_marksman", "villager_tycoon", "enderman_hunter",
            "master_brewer", "deep_diver", "nether_strider"
    };

    private final TimeStealSMPPlugin plugin;
    private final ConfigManager config;
    private final Messages messages;
    private final TimeManager timeManager;
    private final ItemFactory itemFactory;
    private final Storage storage;
    private final Random random = new Random();

    private final Map<UUID, Quest> personal = new ConcurrentHashMap<>();
    private final Set<UUID> loadingPersonal = ConcurrentHashMap.newKeySet();

    private Quest activeGlobal;
    private String lastGlobalId;
    private BukkitTask globalTickTask;
    private BukkitTask rotationTask;
    private BukkitTask personalSweepTask;

    public QuestManager(TimeStealSMPPlugin plugin,
                        ConfigManager config,
                        Messages messages,
                        TimeManager timeManager,
                        ItemFactory itemFactory,
                        Storage storage) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.timeManager = timeManager;
        this.itemFactory = itemFactory;
        this.storage = storage;
    }

    public void start() {
        long intervalTicks = config.globalQuestIntervalMinutes() * 60L * 20L;
        this.globalTickTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::tickGlobal, 20L, 20L);
        this.rotationTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::rotateGlobal, intervalTicks, intervalTicks);
        long personalTicks = config.personalCheckIntervalSeconds() * 20L;
        this.personalSweepTask = Bukkit.getScheduler().runTaskTimer(
                plugin, this::sweepPersonal, personalTicks, personalTicks);

        if (config.globalQuestsEnabled()) {
            startGlobalQuest();
        }
    }

    public void shutdown() {
        if (globalTickTask != null) {
            globalTickTask.cancel();
        }
        if (rotationTask != null) {
            rotationTask.cancel();
        }
        if (personalSweepTask != null) {
            personalSweepTask.cancel();
        }
        if (activeGlobal != null) {
            activeGlobal.deactivate();
            activeGlobal = null;
        }
        for (Quest quest : List.copyOf(personal.values())) {
            savePersonal(quest);
            quest.deactivate();
        }
        personal.clear();
        loadingPersonal.clear();
    }

    // ── connection hooks ────────────────────────────────────────────────────

    public void onJoin(Player player) {
        ensurePersonal(player);
    }

    public void onQuit(Player player) {
        UUID uuid = player.getUniqueId();
        loadingPersonal.remove(uuid);
        Quest quest = personal.remove(uuid);
        if (quest != null) {
            savePersonal(quest);
            quest.deactivate();
        }
    }

    // ── global rotation ─────────────────────────────────────────────────────

    private void startGlobalQuest() {
        if (!config.globalQuestsEnabled()) {
            return;
        }
        String id = nextGlobalId();
        long now = System.currentTimeMillis();
        long expiresAt = now + config.globalQuestIntervalMinutes() * 60_000L;
        Quest quest = createGlobal(id, now, expiresAt);
        if (quest == null) {
            return;
        }
        this.activeGlobal = quest;
        this.lastGlobalId = id;
        quest.activate();

        Bukkit.broadcast(messages.prefixed("quests.global-started", Map.of(
                "name", quest.plainName(),
                "description", quest.plainDescription())));
        storage.setState("global_quest_last_id", id);
        storage.setState("global_quest_started_at", String.valueOf(now));
        plugin.getLogger().info("Started global quest: " + id);
    }

    private Quest createGlobal(String id, long now, long expiresAt) {
        return switch (id) {
            case "bounty_hunter" -> new BountyHunterQuest(plugin, this, now, expiresAt);
            case "dragon_slayer" -> new DragonSlayerQuest(plugin, this, now, expiresAt);
            case "mob_massacre" -> new MobMassacreQuest(plugin, this, now, expiresAt);
            case "nether_sprinter" -> new NetherSprinterQuest(plugin, this, now, expiresAt);
            case "treasure_seeker" -> new TreasureSeekerQuest(plugin, this, now, expiresAt);
            default -> null;
        };
    }

    private String nextGlobalId() {
        if (GLOBAL_IDS.length == 1) {
            return GLOBAL_IDS[0];
        }
        String candidate = lastGlobalId;
        for (int attempts = 0; attempts < 10 && (candidate == null || candidate.equals(lastGlobalId)); attempts++) {
            candidate = GLOBAL_IDS[random.nextInt(GLOBAL_IDS.length)];
        }
        return candidate == null ? GLOBAL_IDS[0] : candidate;
    }

    private void tickGlobal() {
        Quest quest = activeGlobal;
        if (quest == null) {
            return;
        }
        quest.tick(System.currentTimeMillis());
    }

    private void rotateGlobal() {
        if (activeGlobal != null) {
            Bukkit.broadcast(messages.prefixed("quests.global-ended", Map.of(
                    "name", activeGlobal.plainName())));
            endGlobal();
        }
        startGlobalQuest();
    }

    private void endGlobal() {
        if (activeGlobal != null) {
            activeGlobal.deactivate();
            activeGlobal = null;
        }
    }

    // ── completion / rewards ────────────────────────────────────────────────

    public void complete(Quest quest, Player winner) {
        if (quest.tier() == QuestTier.GLOBAL) {
            completeGlobal(quest, winner);
        } else {
            completePersonal(quest, winner);
        }
    }

    private void completeGlobal(Quest quest, Player winner) {
        if (activeGlobal != quest || !quest.markRewarded()) {
            return;
        }
        if (winner != null) {
            itemFactory.giveOrDrop(winner, itemFactory.createTimestone());
        }
        Bukkit.broadcast(messages.prefixed("quests.global-completed", Map.of(
                "player", winner == null ? "Someone" : winner.getName(),
                "name", quest.plainName())));
        endGlobal();
        storage.setState("global_quest_last_id", quest.id());
    }

    private void completePersonal(Quest quest, Player winner) {
        UUID owner = quest.owner();
        if (owner == null || personal.get(owner) != quest || !quest.markRewarded()) {
            return;
        }
        personal.remove(owner);
        quest.deactivate();
        storage.deletePersonalQuest(owner);

        Player player = Bukkit.getPlayer(owner);
        if (player != null && player.isOnline()) {
            itemFactory.giveOrDrop(player, itemFactory.createTimestoneShard());
            timeManager.addTime(owner, config.personalQuestRewardSeconds());
            timeManager.refreshHud(player);
            Map<String, String> placeholders = Map.of("name", quest.plainName());
            messages.sendRaw(player, "quests.personal-completed", placeholders);
            player.sendActionBar(messages.component("quests.personal-completed", placeholders));
        } else {
            // Time still belongs to the owner; the shard is only handed out while online.
            timeManager.addTime(owner, config.personalQuestRewardSeconds());
        }

        // Reset the 240m window from completion and assign the next contract shortly after.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player online = Bukkit.getPlayer(owner);
            if (online != null && online.isOnline()) {
                assignPersonal(owner);
            }
        }, 100L);
    }

    // ── personal contracts ─────────────────────────────────────────────────

    private void ensurePersonal(Player player) {
        if (!config.personalQuestsEnabled()) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (personal.containsKey(uuid) || !loadingPersonal.add(uuid)) {
            return;
        }
        storage.loadPersonalQuest(uuid).thenAccept(result -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                loadingPersonal.remove(uuid);
                Player online = Bukkit.getPlayer(uuid);
                if (online == null || !online.isOnline() || personal.containsKey(uuid)) {
                    return;
                }
                long now = System.currentTimeMillis();
                Optional<PersonalQuestData> loaded = result;
                if (loaded.isPresent()
                        && !loaded.get().expired(now)
                        && !loaded.get().completed()) {
                    PersonalQuestData data = loaded.get();
                    Quest quest = createPersonal(
                            data.questId(), uuid, data.assignedAt(), data.expiresAt());
                    if (quest != null) {
                        quest.setProgressRaw(data.progress());
                        quest.deserializeState(data.stateData());
                        personal.put(uuid, quest);
                        quest.activate();
                        return;
                    }
                }
                assignPersonal(uuid);
            });
        }).exceptionally(throwable -> {
            plugin.getLogger().warning(
                    "Failed to load personal contract for " + uuid + ": "
                            + throwable.getMessage());
            loadingPersonal.remove(uuid);
            return null;
        });
    }

    private void assignPersonal(UUID uuid) {
        if (!config.personalQuestsEnabled() || personal.containsKey(uuid)) {
            return;
        }
        Player player = Bukkit.getPlayer(uuid);
        if (player == null || !player.isOnline()) {
            return;
        }
        long now = System.currentTimeMillis();
        long expiresAt = now + config.personalQuestIntervalMinutes() * 60_000L;
        String id = PERSONAL_IDS[random.nextInt(PERSONAL_IDS.length)];
        Quest quest = createPersonal(id, uuid, now, expiresAt);
        if (quest == null) {
            return;
        }
        personal.put(uuid, quest);
        quest.activate();
        savePersonal(quest);
        messages.send(player, "quests.personal-assigned", Map.of(
                "name", quest.plainName(),
                "description", quest.plainDescription(),
                "minutes", String.valueOf(config.personalQuestIntervalMinutes())));
    }

    private Quest createPersonal(String id, UUID owner, long assignedAt, long expiresAt) {
        return switch (id) {
            case "crossbow_marksman" ->
                    new CrossbowMarksmanQuest(plugin, this, owner, assignedAt, expiresAt);
            case "villager_tycoon" ->
                    new VillagerTycoonQuest(plugin, this, owner, assignedAt, expiresAt);
            case "enderman_hunter" ->
                    new EndermanHunterQuest(plugin, this, owner, assignedAt, expiresAt);
            case "master_brewer" ->
                    new MasterBrewerQuest(plugin, this, owner, assignedAt, expiresAt);
            case "deep_diver" ->
                    new DeepDiverQuest(plugin, this, owner, assignedAt, expiresAt);
            case "nether_strider" ->
                    new NetherStriderQuest(plugin, this, owner, assignedAt, expiresAt);
            default -> null;
        };
    }

    private void savePersonal(Quest quest) {
        if (quest.owner() == null) {
            return;
        }
        storage.savePersonalQuest(new PersonalQuestData(
                quest.owner(),
                quest.id(),
                quest.startedAt(),
                quest.expiresAt(),
                quest.progress(),
                quest.target(),
                quest.completed(),
                quest.serializeState()));
    }

    private void sweepPersonal() {
        if (!config.personalQuestsEnabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            Quest quest = personal.get(uuid);
            if (quest == null) {
                ensurePersonal(player);
                continue;
            }
            if (quest.isExpired(now)) {
                personal.remove(uuid);
                quest.deactivate();
                messages.send(player, "quests.personal-expired", Map.of(
                        "name", quest.plainName()));
                assignPersonal(uuid);
            } else {
                // Periodic checkpoint so a crash loses at most one sweep of progress.
                savePersonal(quest);
            }
        }
    }

    public Quest activeGlobal() {
        return activeGlobal;
    }

    public Quest personalQuest(UUID uuid) {
        return personal.get(uuid);
    }
}

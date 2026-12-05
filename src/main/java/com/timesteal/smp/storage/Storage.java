package com.timesteal.smp.storage;

import com.timesteal.smp.storage.model.BannedPlayer;
import com.timesteal.smp.storage.model.PersonalQuestData;
import com.timesteal.smp.storage.model.PlayerTimeData;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Storage SPI. Async methods run on the storage's dedicated executor and never
 * touch Bukkit. The two {@code ...Now} methods are only for shutdown flushes.
 */
public interface Storage extends AutoCloseable {

    void init() throws Exception;

    CompletableFuture<Optional<PlayerTimeData>> loadPlayer(UUID uuid, String username);

    CompletableFuture<Void> savePlayer(PlayerTimeData data);

    CompletableFuture<Void> savePlayers(Collection<PlayerTimeData> players);

    /** Blocking flush used only during plugin disable. */
    void savePlayerNow(PlayerTimeData data);

    /** Blocking flush used only during plugin disable. */
    void savePlayersNow(Collection<PlayerTimeData> players);

    CompletableFuture<Void> updateBan(UUID uuid,
                                      String username,
                                      boolean banned,
                                      String reason,
                                      long timeSeconds,
                                      long lastSeen);

    CompletableFuture<List<BannedPlayer>> loadBanned();

    /** Key format: {@code killerUUID + ":" + victimUUID}, value: last steal epoch millis. */
    CompletableFuture<Map<String, Long>> loadCooldowns();

    CompletableFuture<Void> saveCooldown(UUID killer, UUID victim, long at);

    CompletableFuture<Void> savePersonalQuest(PersonalQuestData data);

    CompletableFuture<Optional<PersonalQuestData>> loadPersonalQuest(UUID uuid);

    CompletableFuture<Void> deletePersonalQuest(UUID uuid);

    CompletableFuture<Optional<String>> getState(String key);

    CompletableFuture<Void> setState(String key, String value);

    @Override
    void close();
}

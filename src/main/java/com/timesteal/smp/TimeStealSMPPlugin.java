package com.timesteal.smp;

import com.timesteal.smp.beacon.BeaconManager;
import com.timesteal.smp.combat.CombatManager;
import com.timesteal.smp.commands.QuestCommand;
import com.timesteal.smp.commands.TimeCommand;
import com.timesteal.smp.commands.TimeStealCommand;
import com.timesteal.smp.config.ConfigManager;
import com.timesteal.smp.config.Messages;
import com.timesteal.smp.hud.HudManager;
import com.timesteal.smp.items.ItemFactory;
import com.timesteal.smp.items.ItemKeys;
import com.timesteal.smp.items.ItemManager;
import com.timesteal.smp.listeners.BeaconListener;
import com.timesteal.smp.listeners.CombatListener;
import com.timesteal.smp.listeners.DeathListener;
import com.timesteal.smp.listeners.InventoryGuardListener;
import com.timesteal.smp.listeners.ItemListener;
import com.timesteal.smp.listeners.PlayerConnectionListener;
import com.timesteal.smp.listeners.QuestGuiListener;
import com.timesteal.smp.quest.QuestManager;
import com.timesteal.smp.storage.Storage;
import com.timesteal.smp.storage.StorageFactory;
import com.timesteal.smp.time.TimeManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * TimestealSMP entrypoint. Managers are constructed in dependency order and
 * shut down in reverse order so all online timers are flushed.
 */
public final class TimeStealSMPPlugin extends JavaPlugin {

    private ConfigManager configManager;
    private Messages messages;
    private Storage storage;
    private HudManager hudManager;
    private TimeManager timeManager;
    private CombatManager combatManager;
    private ItemFactory itemFactory;
    private ItemManager itemManager;
    private BeaconManager beaconManager;
    private QuestManager questManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.configManager = new ConfigManager(this);
        this.messages = new Messages(this);

        this.storage = StorageFactory.create(this, configManager);
        try {
            this.storage.init();
        } catch (Exception exception) {
            getLogger().severe("Failed to initialise storage: " + exception.getMessage());
            exception.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.hudManager = new HudManager(this, configManager, messages);
        this.timeManager = new TimeManager(this, configManager, messages, storage, hudManager);
        this.combatManager = new CombatManager(
                this, configManager, messages, storage, timeManager);

        ItemKeys itemKeys = new ItemKeys(this);
        this.itemFactory = new ItemFactory(this, configManager, messages, itemKeys);
        this.itemManager = new ItemManager(
                this, configManager, messages, timeManager, itemFactory);
        this.beaconManager = new BeaconManager(
                this, configManager, messages, storage, timeManager, itemFactory);
        this.questManager = new QuestManager(
                this, configManager, messages, timeManager, itemFactory, storage);
        this.itemFactory.registerRecipes();

        getServer().getPluginManager().registerEvents(
                new PlayerConnectionListener(timeManager, combatManager, questManager), this);
        getServer().getPluginManager().registerEvents(
                new CombatListener(combatManager), this);
        getServer().getPluginManager().registerEvents(
                new DeathListener(timeManager, combatManager), this);
        getServer().getPluginManager().registerEvents(
                new ItemListener(itemFactory, itemManager, messages), this);
        getServer().getPluginManager().registerEvents(
                new InventoryGuardListener(itemFactory, messages), this);
        getServer().getPluginManager().registerEvents(
                new BeaconListener(beaconManager, itemFactory, messages), this);
        getServer().getPluginManager().registerEvents(
                new QuestGuiListener(), this);

        TimeCommand timeCommand = new TimeCommand(this, timeManager, itemManager, messages);
        if (getCommand("time") != null) {
            getCommand("time").setExecutor(timeCommand);
            getCommand("time").setTabCompleter(timeCommand);
        }
        TimeStealCommand adminCommand = new TimeStealCommand(
                this, configManager, messages, timeManager, itemFactory);
        if (getCommand("timesteal") != null) {
            getCommand("timesteal").setExecutor(adminCommand);
            getCommand("timesteal").setTabCompleter(adminCommand);
        }
        QuestCommand questCommand = new QuestCommand(messages, questManager, timeManager);
        if (getCommand("quest") != null) {
            getCommand("quest").setExecutor(questCommand);
            getCommand("quest").setTabCompleter(questCommand);
        }

        this.timeManager.start();
        this.combatManager.start();
        this.beaconManager.start();
        this.questManager.start();
        getLogger().info("TimestealSMP enabled — " + configManager.storageType() + " storage.");
    }

    @Override
    public void onDisable() {
        if (questManager != null) {
            questManager.shutdown();
            questManager = null;
        }
        if (beaconManager != null) {
            beaconManager.shutdown();
            beaconManager = null;
        }
        if (itemFactory != null) {
            itemFactory.unregisterRecipes();
            itemFactory = null;
        }
        if (combatManager != null) {
            combatManager.shutdown();
            combatManager = null;
        }
        if (timeManager != null) {
            timeManager.shutdown();
            timeManager = null;
        }
        if (hudManager != null) {
            hudManager.shutdown();
            hudManager = null;
        }
        if (storage != null) {
            storage.close();
            storage = null;
        }
        getLogger().info("TimestealSMP disabled.");
    }

    public ConfigManager configManager() {
        return configManager;
    }

    public Messages messages() {
        return messages;
    }

    public Storage storage() {
        return storage;
    }

    public HudManager hudManager() {
        return hudManager;
    }

    public TimeManager timeManager() {
        return timeManager;
    }

    public CombatManager combatManager() {
        return combatManager;
    }

    public ItemFactory itemFactory() {
        return itemFactory;
    }

    public ItemManager itemManager() {
        return itemManager;
    }

    public BeaconManager beaconManager() {
        return beaconManager;
    }

    public QuestManager questManager() {
        return questManager;
    }
}

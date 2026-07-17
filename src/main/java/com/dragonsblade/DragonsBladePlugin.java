package com.dragonsblade;

import com.dragonsblade.altar.AltarManager;
import com.dragonsblade.commands.DragonsBladeCommand;
import com.dragonsblade.dragon.DragonRideManager;
import com.dragonsblade.listeners.AltarListener;
import com.dragonsblade.listeners.BladeInteractListener;
import com.dragonsblade.listeners.BladeProtectionListener;
import com.dragonsblade.listeners.DragonListener;
import com.dragonsblade.managers.AbilityManager;
import com.dragonsblade.managers.BladeManager;
import com.dragonsblade.managers.ConfigManager;
import com.dragonsblade.managers.CooldownManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * DragonsBlade - a single, unique Dragon Blade relic for SMP servers.
 *
 * Wiring overview:
 *   ConfigManager    - config-driven messages / sounds / particles
 *   BladeManager     - the one canonical blade + persistence (data.yml)
 *   CooldownManager  - per-player ability cooldowns
 *   AbilityManager   - breath / roar / dash / ride abilities
 *   DragonRideManager- summoned rideable dragons and their control tasks
 *   AltarManager     - the configurable summoning altar
 */
public final class DragonsBladePlugin extends JavaPlugin {

    private ConfigManager configManager;
    private BladeManager bladeManager;
    private CooldownManager cooldownManager;
    private DragonRideManager rideManager;
    private AbilityManager abilityManager;
    private AltarManager altarManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        configManager = new ConfigManager(this);
        bladeManager = new BladeManager(this);
        cooldownManager = new CooldownManager();
        rideManager = new DragonRideManager(this);
        abilityManager = new AbilityManager(this);
        altarManager = new AltarManager(this);

        // Clean up dragons left behind by a crash.
        rideManager.removeOrphanDragons();

        getServer().getPluginManager().registerEvents(new BladeInteractListener(this), this);
        getServer().getPluginManager().registerEvents(new AltarListener(this), this);
        getServer().getPluginManager().registerEvents(new DragonListener(this), this);
        getServer().getPluginManager().registerEvents(new BladeProtectionListener(this), this);

        PluginCommand command = getCommand("dragonsblade");
        if (command == null) {
            getLogger().severe("Command 'dragonsblade' is missing from plugin.yml - disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        DragonsBladeCommand executor = new DragonsBladeCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(executor);

        getLogger().info("DragonsBlade enabled. Blade exists: " + bladeManager.bladeExists()
                + (bladeManager.getOwnerName() != null ? " (owner: " + bladeManager.getOwnerName() + ")" : ""));
    }

    @Override
    public void onDisable() {
        // Remove all summoned dragons and flush persistent state.
        if (rideManager != null) {
            rideManager.endAllRides();
        }
        if (bladeManager != null) {
            bladeManager.save();
        }
        getLogger().info("DragonsBlade disabled.");
    }

    /** Reloads config.yml and everything derived from it. */
    public void reloadPluginConfig() {
        reloadConfig();
        altarManager.reloadRecipe();
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public BladeManager getBladeManager() {
        return bladeManager;
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public DragonRideManager getRideManager() {
        return rideManager;
    }

    public AbilityManager getAbilityManager() {
        return abilityManager;
    }

    public AltarManager getAltarManager() {
        return altarManager;
    }
}

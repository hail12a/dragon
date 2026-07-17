package com.dragonsblade.abilities;

import com.dragonsblade.DragonsBladePlugin;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * Base class for all Dragon Blade abilities.
 *
 * Handles the shared activation pipeline: permission check, cooldown check,
 * then {@link #perform(Player)}. The cooldown is only started when the
 * ability actually fired (perform returned true).
 */
public abstract class Ability {

    protected final DragonsBladePlugin plugin;
    private final String id;

    protected Ability(DragonsBladePlugin plugin, String id) {
        this.plugin = plugin;
        this.id = id;
    }

    /** Config/cooldown identifier, e.g. "breath". */
    public String getId() {
        return id;
    }

    /** Display name used in cooldown messages, e.g. "Breath". */
    public String getDisplayName() {
        return id.substring(0, 1).toUpperCase(Locale.ROOT) + id.substring(1);
    }

    public double cooldownSeconds() {
        return plugin.getConfig().getDouble("abilities." + id + ".cooldown", 10);
    }

    /** Runs the shared checks and fires the ability. */
    public void activate(Player player) {
        if (!player.hasPermission("dragonsblade.use")) {
            plugin.getConfigManager().send(player, "no-permission");
            return;
        }
        long remaining = plugin.getCooldownManager().remainingMillis(player.getUniqueId(), id);
        if (remaining > 0) {
            plugin.getConfigManager().send(player, "on-cooldown",
                    "%ability%", getDisplayName(),
                    "%seconds%", String.format(Locale.ROOT, "%.1f", remaining / 1000.0));
            return;
        }
        boolean fired;
        try {
            fired = perform(player);
        } catch (Exception ex) {
            plugin.getLogger().warning("Ability '" + id + "' failed for " + player.getName() + ": " + ex);
            return;
        }
        if (fired) {
            plugin.getCooldownManager().set(player.getUniqueId(), id, cooldownSeconds());
        }
    }

    /**
     * Executes the ability.
     *
     * @return true if the ability fired and the cooldown should start.
     */
    protected abstract boolean perform(Player player);

    // Convenience config accessors scoped to this ability's section.

    protected double cfgDouble(String key, double def) {
        return plugin.getConfig().getDouble("abilities." + id + "." + key, def);
    }

    protected int cfgInt(String key, int def) {
        return plugin.getConfig().getInt("abilities." + id + "." + key, def);
    }
}

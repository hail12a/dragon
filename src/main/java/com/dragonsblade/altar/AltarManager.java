package com.dragonsblade.altar;

import com.dragonsblade.DragonsBladePlugin;
import com.dragonsblade.utils.ParticleUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.logging.Level;

/**
 * The Dragon Altar.
 *
 * Structure: a 3x3 platform of {@code altar.structure.base-block} with the
 * {@code altar.structure.center-block} placed on top of the middle block.
 * A player right-clicks the center block while carrying every material from
 * the configurable {@code altar.recipe}; the materials are consumed, a short
 * ritual animation plays and the one true Dragon Blade is forged - but only
 * if no blade currently exists anywhere on the server.
 */
public class AltarManager {

    private static final int RITUAL_TICKS = 60;

    private final DragonsBladePlugin plugin;
    private final Map<Material, Integer> recipe = new LinkedHashMap<>();
    private boolean ritualRunning;

    public AltarManager(DragonsBladePlugin plugin) {
        this.plugin = plugin;
        reloadRecipe();
    }

    /** Re-parses the altar recipe from config; invalid materials are skipped with a warning. */
    public void reloadRecipe() {
        recipe.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("altar.recipe");
        if (section == null) {
            plugin.getLogger().warning("No altar.recipe section in config.yml - the altar cannot be activated.");
            return;
        }
        for (String key : section.getKeys(false)) {
            Material material = Material.matchMaterial(key);
            if (material == null || !material.isItem()) {
                plugin.getLogger().warning("Invalid altar recipe material '" + key + "' - skipping.");
                continue;
            }
            recipe.put(material, Math.max(1, section.getInt(key, 1)));
        }
        if (recipe.isEmpty()) {
            plugin.getLogger().warning("Altar recipe is empty - the altar cannot be activated.");
        }
    }

    public Material centerBlock() {
        return materialSetting("altar.structure.center-block", Material.LODESTONE);
    }

    public Material baseBlock() {
        return materialSetting("altar.structure.base-block", Material.OBSIDIAN);
    }

    private Material materialSetting(String path, Material fallback) {
        String name = plugin.getConfig().getString(path);
        Material material = name == null ? null : Material.matchMaterial(name);
        if (material == null || !material.isBlock()) {
            return fallback;
        }
        return material;
    }

    /** Checks the 3x3 base + center block structure around a center block. */
    public boolean isAltarBuilt(Block center) {
        if (center.getType() != centerBlock()) {
            return false;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (center.getRelative(dx, -1, dz).getType() != baseBlock()) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Builds a completed altar with its base layer on top of the given ground
     * block (admin command).
     *
     * @return the center block of the new altar.
     */
    public Block buildAltar(Block ground) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ground.getRelative(dx, 1, dz).setType(baseBlock());
            }
        }
        Block center = ground.getRelative(0, 2, 0);
        center.setType(centerBlock());
        return center;
    }

    /**
     * Attempts to activate the altar from a right-click on a block.
     *
     * @return true if the click was handled by the altar (event should be cancelled).
     */
    public boolean tryActivate(Player player, Block clicked) {
        // Only react to a fully built altar - random center-block clicks stay vanilla.
        if (clicked.getType() != centerBlock() || !isAltarBuilt(clicked)) {
            return false;
        }
        if (!player.hasPermission("dragonsblade.use")) {
            plugin.getConfigManager().send(player, "no-permission");
            return true;
        }
        if (ritualRunning) {
            plugin.getConfigManager().send(player, "altar-busy");
            return true;
        }
        // The altar only ever works while no blade exists.
        if (plugin.getBladeManager().bladeExists()) {
            plugin.getConfigManager().send(player, "altar-blade-exists");
            return true;
        }
        if (recipe.isEmpty()) {
            plugin.getConfigManager().send(player, "altar-missing-materials", "%materials%", "(recipe not configured)");
            return true;
        }
        // Verify the player carries every required material...
        for (Map.Entry<Material, Integer> entry : recipe.entrySet()) {
            if (!player.getInventory().containsAtLeast(new ItemStack(entry.getKey()), entry.getValue())) {
                plugin.getConfigManager().send(player, "altar-missing-materials",
                        "%materials%", recipeDescription());
                return true;
            }
        }
        // ...then consume them all at once.
        for (Map.Entry<Material, Integer> entry : recipe.entrySet()) {
            player.getInventory().removeItem(new ItemStack(entry.getKey(), entry.getValue()));
        }
        beginRitual(player, clicked);
        return true;
    }

    /** Plays the ritual animation, then forges and drops the blade. */
    private void beginRitual(Player activator, Block center) {
        ritualRunning = true;
        Location focus = center.getLocation().add(0.5, 1.2, 0.5);
        Particle ritualParticle = plugin.getConfigManager().particle("altar", Particle.PORTAL);

        plugin.getConfigManager().playSound(focus, "altar-start");
        plugin.getConfigManager().send(activator, "altar-activated");

        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                try {
                    if (tick >= RITUAL_TICKS) {
                        finishRitual(activator, focus);
                        cancel();
                        return;
                    }
                    ParticleUtil.helixStep(focus, ritualParticle, tick);
                    if (tick % 20 == 0) {
                        plugin.getConfigManager().playSound(focus, "altar-charge");
                    }
                    tick++;
                } catch (Exception ex) {
                    ritualRunning = false;
                    cancel();
                    plugin.getLogger().log(Level.SEVERE, "Altar ritual failed!", ex);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void finishRitual(Player activator, Location focus) {
        ritualRunning = false;
        // Re-check: an admin may have minted a blade mid-ritual.
        if (plugin.getBladeManager().bladeExists()) {
            plugin.getConfigManager().send(activator, "altar-blade-exists");
            return;
        }
        World world = focus.getWorld();
        ItemStack blade = plugin.getBladeManager().mintNewBlade();
        if (activator.isOnline()) {
            plugin.getBladeManager().setOwner(activator);
        }

        world.strikeLightningEffect(focus);
        world.spawnParticle(plugin.getConfigManager().particle("altar-finish", Particle.EXPLOSION_EMITTER),
                focus, 3, 0.5, 0.5, 0.5, 0);
        plugin.getConfigManager().playSound(focus, "altar-complete");

        Item drop = world.dropItem(focus.clone().add(0, 0.5, 0), blade);
        protectBladeItem(drop);

        if (plugin.getConfig().getBoolean("settings.broadcast-altar", true)) {
            plugin.getConfigManager().broadcast("altar-forged", "%player%", activator.getName());
        } else {
            plugin.getConfigManager().send(activator, "altar-forged", "%player%", activator.getName());
        }
    }

    /** Shared protection applied to any dropped blade item entity. */
    public static void protectBladeItem(Item item) {
        item.setInvulnerable(true);
        item.setGlowing(true);
        item.setUnlimitedLifetime(true);
        item.setPersistent(true);
    }

    /** Human-readable recipe list, e.g. "1x Dragon Egg, 2x Netherite Block". */
    public String recipeDescription() {
        StringJoiner joiner = new StringJoiner(", ");
        recipe.forEach((material, amount) -> joiner.add(amount + "x " + prettyName(material)));
        return joiner.length() == 0 ? "(empty)" : joiner.toString();
    }

    private String prettyName(Material material) {
        String[] parts = material.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (!builder.isEmpty()) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return builder.toString();
    }

    public boolean isRitualRunning() {
        return ritualRunning;
    }
}

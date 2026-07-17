package com.dragonsblade.dragon;

import com.dragonsblade.DragonsBladePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Manages summoned, rideable Ender Dragons.
 *
 * Each riding player owns one {@link RideSession}: the dragon entity, the
 * per-tick control task and the time the ride expires. Dragons are tagged
 * with a PDC key so they can be recognized (for invulnerability, block
 * protection, dismount locking) and cleaned up even after a crash - tagged
 * dragons found at startup with no session are orphans and get removed.
 */
public class DragonRideManager {

    /** One active ride: the player, their dragon, the control task and the expiry time. */
    public record RideSession(UUID playerId, EnderDragon dragon, DragonControlTask task, long endTime) {
    }

    private final DragonsBladePlugin plugin;
    private final NamespacedKey rideDragonKey;
    private final Map<UUID, RideSession> sessions = new HashMap<>();

    public DragonRideManager(DragonsBladePlugin plugin) {
        this.plugin = plugin;
        this.rideDragonKey = new NamespacedKey(plugin, "ride_dragon");
    }

    /**
     * Summons a dragon and mounts the player on it.
     *
     * @return true if the ride started (starts the ability cooldown).
     */
    public boolean startRide(Player player) {
        if (sessions.containsKey(player.getUniqueId())) {
            return false;
        }
        int durationSeconds = Math.max(5, plugin.getConfig().getInt("abilities.ride.duration-seconds", 60));
        Location spawnLocation = player.getLocation().add(0, 1.5, 0);
        try {
            EnderDragon dragon = player.getWorld().spawn(spawnLocation, EnderDragon.class, d -> {
                // Tag the dragon so every listener can recognize it, and so
                // orphans can be cleaned up after a crash.
                d.getPersistentDataContainer().set(rideDragonKey,
                        PersistentDataType.STRING, player.getUniqueId().toString());
                // HOVER is the only phase where the vanilla dragon controller
                // does not fight external velocity - this is how we override its AI.
                d.setPhase(EnderDragon.Phase.HOVER);
                // Never persist the dragon to disk; if the server crashes the
                // orphan cleanup (or natural despawn) removes it.
                d.setPersistent(false);
            });
            if (!dragon.addPassenger(player)) {
                dragon.remove();
                return false;
            }
            long endTime = System.currentTimeMillis() + durationSeconds * 1000L;
            DragonControlTask task = new DragonControlTask(plugin, player, dragon, endTime);
            task.runTaskTimer(plugin, 1L, 1L);
            sessions.put(player.getUniqueId(), new RideSession(player.getUniqueId(), dragon, task, endTime));

            plugin.getConfigManager().playSound(spawnLocation, "ride-start");
            plugin.getConfigManager().send(player, "ride-started",
                    "%seconds%", String.valueOf(durationSeconds));
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to start dragon ride for " + player.getName(), ex);
            return false;
        }
    }

    /**
     * Safely ends a ride: cancels the control task, removes the dragon and
     * softens the player's landing. Used by the timer, logout, death, world
     * change, manual dismissal and plugin shutdown.
     *
     * @param messageKey messages.* key sent to the player (if online).
     */
    public void endRide(UUID playerId, String messageKey) {
        // Remove the session FIRST so the dismount listener lets the eject through.
        RideSession session = sessions.remove(playerId);
        if (session == null) {
            return;
        }
        try {
            session.task().cancel();
        } catch (IllegalStateException ignored) {
            // Task was never scheduled or already cancelled - nothing to do.
        }
        EnderDragon dragon = session.dragon();
        if (dragon.isValid()) {
            Location location = dragon.getLocation();
            dragon.eject();
            location.getWorld().spawnParticle(Particle.PORTAL, location, 80, 2, 2, 2, 0.3);
            plugin.getConfigManager().playSound(location, "ride-end");
        }
        dragon.remove();

        Player player = Bukkit.getPlayer(playerId);
        if (player != null && player.isOnline()) {
            if (plugin.getConfig().getBoolean("settings.ride-safe-landing", true)) {
                player.addPotionEffect(new PotionEffect(
                        PotionEffectType.SLOW_FALLING, 200, 0, false, false, true));
            }
            plugin.getConfigManager().send(player, messageKey);
        }
    }

    /** Ends every active ride; called from onDisable. */
    public void endAllRides() {
        for (UUID playerId : new ArrayList<>(sessions.keySet())) {
            endRide(playerId, "ride-ended");
        }
    }

    /**
     * Removes tagged dragons left over from a crash (no session can exist for
     * them at startup). Called once from onEnable.
     */
    public void removeOrphanDragons() {
        int removed = 0;
        for (World world : Bukkit.getWorlds()) {
            for (EnderDragon dragon : world.getEntitiesByClass(EnderDragon.class)) {
                if (dragon.getPersistentDataContainer().has(rideDragonKey, PersistentDataType.STRING)) {
                    dragon.remove();
                    removed++;
                }
            }
        }
        if (removed > 0) {
            plugin.getLogger().info("Removed " + removed + " orphaned ride dragon(s).");
        }
    }

    public boolean isRiding(UUID playerId) {
        return sessions.containsKey(playerId);
    }

    public RideSession getSession(UUID playerId) {
        return sessions.get(playerId);
    }

    public int activeRideCount() {
        return sessions.size();
    }

    /** True if the entity is a dragon summoned by this plugin. */
    public boolean isRideDragon(Entity entity) {
        return entity instanceof EnderDragon
                && entity.getPersistentDataContainer().has(rideDragonKey, PersistentDataType.STRING);
    }
}

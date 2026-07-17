package com.dragonsblade.listeners;

import com.dragonsblade.DragonsBladePlugin;
import org.bukkit.entity.ComplexEntityPart;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EnderDragonChangePhaseEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Keeps summoned ride-dragons well behaved:
 *   - they cannot be damaged (configurable),
 *   - they never destroy blocks,
 *   - they deal no contact damage (configurable),
 *   - their AI phase cannot change away from HOVER,
 *   - the rider cannot be dismounted while a session is active
 *     (Shift is the "descend" key instead),
 * and ends rides safely on logout, death and world change.
 */
public class DragonListener implements Listener {

    private final DragonsBladePlugin plugin;

    public DragonListener(DragonsBladePlugin plugin) {
        this.plugin = plugin;
    }

    /** Resolves EnderDragonPart hits back to the parent dragon. */
    private Entity resolvePart(Entity entity) {
        if (entity instanceof ComplexEntityPart part) {
            return part.getParent();
        }
        return entity;
    }

    private boolean isRideDragon(Entity entity) {
        return plugin.getRideManager().isRideDragon(resolvePart(entity));
    }

    @EventHandler
    public void onDragonDamaged(EntityDamageEvent event) {
        if (plugin.getConfig().getBoolean("settings.dragon-invulnerable", true)
                && isRideDragon(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDragonDealsDamage(EntityDamageByEntityEvent event) {
        if (!plugin.getConfig().getBoolean("settings.dragon-contact-damage", false)
                && isRideDragon(event.getDamager())) {
            event.setCancelled(true);
        }
    }

    /** The dragon's flight destroys blocks via an explosion event - suppress it. */
    @EventHandler
    public void onDragonExplode(EntityExplodeEvent event) {
        if (isRideDragon(event.getEntity())) {
            event.blockList().clear();
        }
    }

    /** Pin the HOVER phase so the vanilla AI never takes back control. */
    @EventHandler
    public void onDragonPhaseChange(EnderDragonChangePhaseEvent event) {
        if (event.getNewPhase() != EnderDragon.Phase.HOVER
                && plugin.getRideManager().isRideDragon(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /**
     * Shift is the descend control while riding, so block the dismount it
     * would normally cause. endRide() removes the session before ejecting,
     * which is what lets its own dismount through this check.
     */
    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (isRideDragon(event.getDismounted())
                && plugin.getRideManager().isRiding(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getRideManager().endRide(event.getPlayer().getUniqueId(), "ride-ended");
        plugin.getCooldownManager().clear(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        plugin.getRideManager().endRide(event.getPlayer().getUniqueId(), "ride-ended");
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        plugin.getRideManager().endRide(event.getPlayer().getUniqueId(), "ride-ended");
    }
}

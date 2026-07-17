package com.dragonsblade.listeners;

import com.dragonsblade.DragonsBladePlugin;
import com.dragonsblade.altar.AltarManager;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Protects the one true blade and its uniqueness:
 *   - it can never be used as a crafting ingredient,
 *   - the dropped item entity is made invulnerable, glowing and immortal,
 *   - if the item is destroyed anyway (void, /kill, etc.) the loss is
 *     recorded and broadcast so an admin can /dragonsblade respawn it,
 *   - picking it up transfers ownership.
 */
public class BladeProtectionListener implements Listener {

    private final DragonsBladePlugin plugin;

    public BladeProtectionListener(DragonsBladePlugin plugin) {
        this.plugin = plugin;
    }

    /** The blade must never be a crafting ingredient (duplication/abuse guard). */
    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (item != null && plugin.getBladeManager().isBladeItem(item)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    /** Harden the dropped item entity so the blade survives lava, fire and explosions. */
    @EventHandler
    public void onDrop(org.bukkit.event.player.PlayerDropItemEvent event) {
        if (plugin.getBladeManager().isRealBlade(event.getItemDrop().getItemStack())) {
            AltarManager.protectBladeItem(event.getItemDrop());
        }
    }

    /**
     * Last line of defense: if the real blade's item entity is removed from the
     * world destructively (void damage, kill command, despawn), record the loss
     * so the altar re-activates and admins can restore it.
     */
    @EventHandler
    public void onItemRemoved(EntityRemoveEvent event) {
        if (!(event.getEntity() instanceof Item item)
                || !plugin.getBladeManager().isRealBlade(item.getItemStack())) {
            return;
        }
        switch (event.getCause()) {
            case DEATH, DESPAWN, EXPLODE, OUT_OF_WORLD, MERGE -> {
                plugin.getBladeManager().markLost();
                if (plugin.getConfig().getBoolean("settings.broadcast-blade-lost", true)) {
                    plugin.getConfigManager().broadcast("blade-lost");
                }
            }
            default -> {
                // PICKUP, UNLOAD, PLUGIN, ... - the item still exists somewhere.
            }
        }
    }

    /** Whoever picks up the real blade becomes its recorded owner. */
    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || !plugin.getBladeManager().isRealBlade(event.getItem().getItemStack())) {
            return;
        }
        boolean newOwner = !player.getUniqueId().equals(plugin.getBladeManager().getOwnerId());
        plugin.getBladeManager().setOwner(player);
        if (newOwner) {
            plugin.getConfigManager().send(player, "blade-picked-up");
        }
    }
}

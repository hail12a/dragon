package com.dragonsblade.listeners;

import com.dragonsblade.DragonsBladePlugin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Translates clicks with the Dragon Blade into ability activations:
 *   Right-Click          -> Dragon Breath
 *   Sneak + Right-Click  -> Dragon Roar
 *   Swap Hands (F)       -> Dragon Dash
 *   Sneak + Swap (F)     -> Dragon Ride (toggle)
 *
 * Counterfeit blades (any copy whose id no longer matches the canonical
 * one) are recognized but do nothing except taunt their holder.
 */
public class BladeInteractListener implements Listener {

    private final DragonsBladePlugin plugin;

    public BladeInteractListener(DragonsBladePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || !plugin.getBladeManager().isBladeItem(item)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!plugin.getBladeManager().isRealBlade(item)) {
            plugin.getConfigManager().send(player, "fake-blade");
            return;
        }
        plugin.getBladeManager().setOwner(player);
        if (player.isSneaking()) {
            plugin.getAbilityManager().roar().activate(player);
        } else {
            plugin.getAbilityManager().breath().activate(player);
        }
    }

    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        // The item moving to the offhand is the one currently held in the main hand.
        ItemStack item = event.getOffHandItem();
        if (!plugin.getBladeManager().isBladeItem(item)) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();

        // While riding, pressing F always dismisses the dragon.
        if (plugin.getRideManager().isRiding(player.getUniqueId())) {
            plugin.getRideManager().endRide(player.getUniqueId(), "ride-ended");
            return;
        }
        if (!plugin.getBladeManager().isRealBlade(item)) {
            plugin.getConfigManager().send(player, "fake-blade");
            return;
        }
        plugin.getBladeManager().setOwner(player);
        if (player.isSneaking()) {
            plugin.getAbilityManager().ride().activate(player);
        } else {
            plugin.getAbilityManager().dash().activate(player);
        }
    }
}

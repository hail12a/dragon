package com.dragonsblade.listeners;

import com.dragonsblade.DragonsBladePlugin;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Routes right-clicks on a completed altar's center block to the AltarManager.
 */
public class AltarListener implements Listener {

    private final DragonsBladePlugin plugin;

    public AltarListener(DragonsBladePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked == null) {
            return;
        }
        // Holding the blade means the blade listener owns this click.
        ItemStack held = event.getItem();
        if (held != null && plugin.getBladeManager().isBladeItem(held)) {
            return;
        }
        if (plugin.getAltarManager().tryActivate(event.getPlayer(), clicked)) {
            event.setCancelled(true);
        }
    }
}

package com.dragonsblade.abilities;

import com.dragonsblade.DragonsBladePlugin;
import org.bukkit.entity.Player;

/**
 * Dragon Ride: summons a real, rideable Ender Dragon.
 * Activating it again while riding dismisses the dragon (never blocked
 * by the cooldown - only summoning is).
 */
public class DragonRideAbility extends Ability {

    public DragonRideAbility(DragonsBladePlugin plugin) {
        super(plugin, "ride");
    }

    @Override
    public void activate(Player player) {
        // Dismissing an active dragon must always work, even on cooldown.
        if (plugin.getRideManager().isRiding(player.getUniqueId())) {
            plugin.getRideManager().endRide(player.getUniqueId(), "ride-ended");
            return;
        }
        super.activate(player);
    }

    @Override
    protected boolean perform(Player player) {
        return plugin.getRideManager().startRide(player);
    }
}

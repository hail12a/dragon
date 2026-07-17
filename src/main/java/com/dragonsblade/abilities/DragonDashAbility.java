package com.dragonsblade.abilities;

import com.dragonsblade.DragonsBladePlugin;
import org.bukkit.Particle;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Dragon Dash: launches the wielder forward, damaging every enemy they
 * pass through. Fall damage is suppressed for the duration of the dash
 * (and a short grace period while still airborne).
 */
public class DragonDashAbility extends Ability {

    public DragonDashAbility(DragonsBladePlugin plugin) {
        super(plugin, "dash");
    }

    @Override
    protected boolean perform(Player player) {
        double power = cfgDouble("power", 2.4);
        double damage = cfgDouble("damage", 6.0);
        int durationTicks = Math.max(1, cfgInt("duration-ticks", 12));
        Particle particle = plugin.getConfigManager().particle("dash", Particle.DRAGON_BREATH);

        Vector velocity = player.getLocation().getDirection().normalize().multiply(power);
        velocity.setY(Math.max(velocity.getY(), 0.25)); // small upward bias so the dash clears low terrain
        player.setVelocity(velocity);
        plugin.getConfigManager().playSound(player.getLocation(), "dash");

        Set<UUID> alreadyHit = new HashSet<>();
        new BukkitRunnable() {
            int tick = 0;
            static final int MAX_GRACE_TICKS = 60;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead() || tick >= MAX_GRACE_TICKS) {
                    cancel();
                    return;
                }
                // No fall damage during (and shortly after) the dash.
                player.setFallDistance(0f);
                if (tick < durationTicks) {
                    player.getWorld().spawnParticle(particle,
                            player.getLocation().add(0, 1, 0), 8, 0.3, 0.3, 0.3, 0.02);
                    for (LivingEntity entity : player.getLocation().getNearbyLivingEntities(2.0)) {
                        if (entity.equals(player) || entity instanceof ArmorStand
                                || plugin.getRideManager().isRideDragon(entity)
                                || !alreadyHit.add(entity.getUniqueId())) {
                            continue;
                        }
                        entity.damage(damage, player);
                    }
                } else if (hasLanded(player)) {
                    // Dash finished and the player landed - grace period over.
                    cancel();
                    return;
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    /** Server-side landing check (Player#isOnGround is deprecated as client-controlled). */
    private boolean hasLanded(Player player) {
        return player.getLocation().subtract(0, 0.1, 0).getBlock().getType().isSolid()
                && Math.abs(player.getVelocity().getY()) < 0.1;
    }
}

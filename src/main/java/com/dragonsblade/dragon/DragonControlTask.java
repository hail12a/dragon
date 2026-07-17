package com.dragonsblade.dragon;

import com.dragonsblade.DragonsBladePlugin;
import com.dragonsblade.utils.MessageUtil;
import org.bukkit.Input;
import org.bukkit.Particle;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

/**
 * Per-tick flight controller for a ridden dragon.
 *
 * Overrides the vanilla Ender Dragon AI by pinning the HOVER phase and
 * applying our own velocity every tick, computed from the rider's input:
 *   - W/A/S/D  : horizontal movement relative to where the rider looks
 *   - Space    : ascend
 *   - Shift    : descend (the dismount this would normally trigger is
 *                cancelled by DragonListener while a session is active)
 *
 * The rider's keys are read through Paper's Input API
 * ({@link Player#getCurrentInput()}), available since 1.21.2.
 */
public class DragonControlTask extends BukkitRunnable {

    private final DragonsBladePlugin plugin;
    private final Player player;
    private final EnderDragon dragon;
    private final long endTime;
    private int tick;

    public DragonControlTask(DragonsBladePlugin plugin, Player player, EnderDragon dragon, long endTime) {
        this.plugin = plugin;
        this.player = player;
        this.dragon = dragon;
        this.endTime = endTime;
    }

    @Override
    public void run() {
        try {
            if (!player.isOnline() || player.isDead() || !dragon.isValid()
                    || !dragon.getPassengers().contains(player)) {
                plugin.getRideManager().endRide(player.getUniqueId(), "ride-ended");
                return;
            }
            if (System.currentTimeMillis() >= endTime) {
                plugin.getRideManager().endRide(player.getUniqueId(), "ride-time-up");
                return;
            }

            // Keep the vanilla dragon controller passive.
            if (dragon.getPhase() != EnderDragon.Phase.HOVER) {
                dragon.setPhase(EnderDragon.Phase.HOVER);
            }

            dragon.setVelocity(computeVelocity());

            // The Ender Dragon model faces the opposite way of every other
            // entity, hence the +180 to line it up with the rider's view.
            dragon.setRotation(player.getLocation().getYaw() + 180f, 0f);

            if (tick % 4 == 0) {
                dragon.getWorld().spawnParticle(
                        plugin.getConfigManager().particle("ride-trail", Particle.DRAGON_BREATH),
                        dragon.getLocation(), 3, 1.2, 0.4, 1.2, 0.01);
            }
            if (tick % 20 == 0) {
                long secondsLeft = Math.max(0, (endTime - System.currentTimeMillis()) / 1000);
                player.sendActionBar(MessageUtil.color("&5Dragon: &d" + secondsLeft + "s"));
            }
            tick++;
        } catch (Exception ex) {
            plugin.getLogger().warning("Dragon control task failed for " + player.getName()
                    + ": " + ex + " - ending ride.");
            plugin.getRideManager().endRide(player.getUniqueId(), "ride-ended");
        }
    }

    /** Translates the rider's current WASD/Space/Shift input into a velocity vector. */
    private Vector computeVelocity() {
        double speed = plugin.getConfig().getDouble("abilities.ride.speed", 1.6);
        double verticalSpeed = plugin.getConfig().getDouble("abilities.ride.vertical-speed", 0.9);

        Input input = player.getCurrentInput();
        double yawRadians = Math.toRadians(player.getLocation().getYaw());
        // Horizontal basis vectors relative to the rider's view.
        Vector forward = new Vector(-Math.sin(yawRadians), 0, Math.cos(yawRadians));
        Vector left = new Vector(Math.cos(yawRadians), 0, Math.sin(yawRadians));

        Vector movement = new Vector(0, 0, 0);
        if (input.isForward()) {
            movement.add(forward);
        }
        if (input.isBackward()) {
            movement.subtract(forward);
        }
        if (input.isLeft()) {
            movement.add(left);
        }
        if (input.isRight()) {
            movement.subtract(left);
        }
        if (movement.lengthSquared() > 0) {
            movement.normalize().multiply(speed);
        }

        double vertical = 0;
        if (input.isJump()) {
            vertical += verticalSpeed;
        }
        if (input.isSneak()) {
            vertical -= verticalSpeed;
        }
        movement.setY(vertical);

        if (movement.lengthSquared() == 0) {
            // No input: hover in place with a tiny sink so it feels alive.
            movement.setY(-0.01);
        }
        return movement;
    }
}

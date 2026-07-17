package com.dragonsblade.utils;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;

/**
 * Reusable particle shape helpers used by abilities and the altar ritual.
 */
public final class ParticleUtil {

    private ParticleUtil() {
    }

    /** Spawns a flat ring of particles around a center location. */
    public static void ring(Location center, Particle particle, double radius, int points) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double angle = (Math.PI * 2 / points) * i;
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            world.spawnParticle(particle, center.clone().add(x, 0.2, z), 2, 0.05, 0.05, 0.05, 0.01);
        }
    }

    /** Spawns one step of a rising double-helix, used by the altar ritual animation. */
    public static void helixStep(Location center, Particle particle, int tick) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        double angle = tick * 0.35;
        double radius = 1.6;
        double y = tick * 0.035;
        for (int arm = 0; arm < 2; arm++) {
            double a = angle + arm * Math.PI;
            double x = Math.cos(a) * radius;
            double z = Math.sin(a) * radius;
            world.spawnParticle(particle, center.clone().add(x, y, z), 3, 0.02, 0.02, 0.02, 0.01);
        }
    }
}

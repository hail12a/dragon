package com.dragonsblade.abilities;

import com.dragonsblade.DragonsBladePlugin;
import com.dragonsblade.utils.ParticleUtil;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * Dragon Roar: knocks back every nearby enemy and empowers the wielder
 * with Strength and Resistance.
 */
public class DragonRoarAbility extends Ability {

    public DragonRoarAbility(DragonsBladePlugin plugin) {
        super(plugin, "roar");
    }

    @Override
    protected boolean perform(Player player) {
        Location center = player.getLocation();
        double radius = Math.max(1, cfgDouble("radius", 8.0));
        double knockback = cfgDouble("knockback", 2.2);

        plugin.getConfigManager().playSound(center, "roar");

        Particle particle = plugin.getConfigManager().particle("roar", Particle.EXPLOSION);
        ParticleUtil.ring(center, particle, radius * 0.5, 24);
        ParticleUtil.ring(center, particle, radius, 32);
        center.getWorld().spawnParticle(Particle.SONIC_BOOM, center.clone().add(0, 1, 0), 1);

        // Shockwave: push everything living away from the wielder.
        for (LivingEntity entity : center.getNearbyLivingEntities(radius)) {
            if (entity.equals(player) || entity instanceof ArmorStand
                    || plugin.getRideManager().isRideDragon(entity)) {
                continue;
            }
            Vector push = entity.getLocation().toVector().subtract(center.toVector());
            if (push.lengthSquared() < 0.01) {
                push = new Vector(0, 1, 0);
            }
            push.normalize().multiply(knockback).setY(0.5);
            entity.setVelocity(push);
        }

        // Buffs for the owner.
        int strengthDuration = (int) (Math.max(1, cfgDouble("strength-duration", 10)) * 20);
        int strengthAmplifier = cfgInt("strength-amplifier", 1);
        int resistanceDuration = (int) (Math.max(1, cfgDouble("resistance-duration", 10)) * 20);
        int resistanceAmplifier = cfgInt("resistance-amplifier", 0);
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.STRENGTH, strengthDuration, strengthAmplifier, false, true, true));
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.RESISTANCE, resistanceDuration, resistanceAmplifier, false, true, true));
        return true;
    }
}

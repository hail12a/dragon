package com.dragonsblade.abilities;

import com.dragonsblade.DragonsBladePlugin;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

/**
 * Dragon Breath: fires a cone of dragon's breath in the look direction,
 * damaging everything inside the cone and leaving a lingering
 * dragon-breath cloud at the point of impact.
 */
public class DragonBreathAbility extends Ability {

    public DragonBreathAbility(DragonsBladePlugin plugin) {
        super(plugin, "breath");
    }

    @Override
    protected boolean perform(Player player) {
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();

        double range = Math.max(1, cfgDouble("range", 14));
        double damage = cfgDouble("damage", 8.0);
        double coneCos = Math.cos(Math.toRadians(Math.max(1, cfgDouble("angle-degrees", 25))));
        Particle particle = plugin.getConfigManager().particle("breath", Particle.DRAGON_BREATH);

        plugin.getConfigManager().playSound(eye, "breath");

        // Animate the breath stream outward over half a second.
        final int animationTicks = 10;
        final double stepPerTick = range / animationTicks;
        new BukkitRunnable() {
            int tick = 0;

            @Override
            public void run() {
                if (tick >= animationTicks || !player.isOnline()) {
                    cancel();
                    return;
                }
                double from = tick * stepPerTick;
                for (double d = from; d < from + stepPerTick; d += 0.5) {
                    Location point = eye.clone().add(direction.clone().multiply(1 + d));
                    double spread = 0.15 + d * 0.08; // cone widens with distance
                    world.spawnParticle(particle, point, 5, spread, spread, spread, 0.02);
                }
                tick++;
            }
        }.runTaskTimer(plugin, 0L, 1L);

        // Damage every living entity inside the cone.
        for (LivingEntity entity : eye.getNearbyLivingEntities(range)) {
            if (entity.equals(player) || entity instanceof ArmorStand
                    || plugin.getRideManager().isRideDragon(entity)) {
                continue;
            }
            Vector toEntity = entity.getEyeLocation().toVector().subtract(eye.toVector());
            if (toEntity.lengthSquared() < 0.01
                    || toEntity.normalize().dot(direction) >= coneCos) {
                entity.damage(damage, player);
            }
        }

        // Lingering cloud at the first block hit (or at max range).
        RayTraceResult hit = world.rayTraceBlocks(eye, direction, range);
        Location cloudLocation = hit != null
                ? hit.getHitPosition().toLocation(world)
                : eye.clone().add(direction.clone().multiply(range));
        spawnBreathCloud(player, cloudLocation, particle);
        plugin.getConfigManager().playSound(cloudLocation, "breath-impact");
        return true;
    }

    private void spawnBreathCloud(Player source, Location location, Particle particle) {
        World world = location.getWorld();
        int duration = (int) (Math.max(1, cfgDouble("cloud-duration", 6)) * 20);
        float radius = (float) cfgDouble("cloud-radius", 3.0);
        int harmAmplifier = cfgInt("cloud-harm-amplifier", 0);

        world.spawn(location, AreaEffectCloud.class, cloud -> {
            cloud.setSource(source);
            cloud.setParticle(particle);
            cloud.setRadius(radius);
            cloud.setDuration(duration);
            cloud.setRadiusOnUse(0f);
            cloud.setRadiusPerTick(0f);
            cloud.setWaitTime(10);
            cloud.addCustomEffect(
                    new PotionEffect(PotionEffectType.INSTANT_DAMAGE, 1, harmAmplifier), true);
        });
    }
}

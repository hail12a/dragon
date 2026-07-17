package com.dragonsblade.managers;

import com.dragonsblade.DragonsBladePlugin;
import com.dragonsblade.utils.MessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;

/**
 * Central accessor for config-driven messages, sounds and particles.
 * All lookups are defensive: a missing or invalid value never throws,
 * it falls back to a sane default and logs a warning where useful.
 */
public class ConfigManager {

    private final DragonsBladePlugin plugin;

    public ConfigManager(DragonsBladePlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Builds a prefixed, colored message component from {@code messages.<key>},
     * applying pairs of placeholder/value replacements.
     *
     * @return the component, or {@code null} if the message is unset/empty (disabled).
     */
    public Component message(String key, String... replacements) {
        String raw = plugin.getConfig().getString("messages." + key);
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        return MessageUtil.color(prefix + MessageUtil.replace(raw, replacements));
    }

    /** Sends a configured message to a sender; silently skips disabled messages. */
    public void send(CommandSender to, String key, String... replacements) {
        Component component = message(key, replacements);
        if (component != null) {
            to.sendMessage(component);
        }
    }

    /** Broadcasts a configured message to the whole server (players + console). */
    public void broadcast(String key, String... replacements) {
        Component component = message(key, replacements);
        if (component != null) {
            Bukkit.getServer().sendMessage(component);
        }
    }

    /**
     * Plays the sound configured under {@code sounds.<path>} at a location.
     * Sound keys are namespaced strings (e.g. minecraft:entity.ender_dragon.growl),
     * which avoids any dependency on the Sound registry and lets users reference
     * datapack/resource-pack sounds too. Key 'none' disables the sound.
     */
    public void playSound(Location location, String path) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("sounds." + path);
        if (section == null) {
            return;
        }
        String key = section.getString("key");
        if (key == null || key.isBlank() || key.equalsIgnoreCase("none")) {
            return;
        }
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        float volume = (float) section.getDouble("volume", 1.0);
        float pitch = (float) section.getDouble("pitch", 1.0);
        try {
            world.playSound(location, key, SoundCategory.PLAYERS, volume, pitch);
        } catch (Exception ex) {
            plugin.getLogger().warning("Failed to play configured sound '" + key + "' (sounds." + path + "): " + ex.getMessage());
        }
    }

    /** Resolves the particle configured under {@code particles.<path>}, with a fallback. */
    public Particle particle(String path, Particle fallback) {
        String name = plugin.getConfig().getString("particles." + path);
        if (name == null || name.isBlank()) {
            return fallback;
        }
        try {
            return Particle.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Invalid particle '" + name + "' at particles." + path
                    + " - falling back to " + fallback.name());
            return fallback;
        }
    }
}

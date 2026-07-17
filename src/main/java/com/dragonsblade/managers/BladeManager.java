package com.dragonsblade.managers;

import com.dragonsblade.DragonsBladePlugin;
import com.dragonsblade.items.DragonBladeItem;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Owns the persistent state of the one true Dragon Blade.
 *
 * State is written to plugins/DragonsBlade/data.yml immediately after every
 * change, so blade existence and ownership survive restarts and crashes.
 *
 * The canonical blade id is the heart of the duplication protection: only the
 * item whose PDC id matches {@link #bladeId} is treated as real. Re-minting the
 * blade rotates the id, turning every older copy into a powerless counterfeit.
 */
public class BladeManager {

    private final DragonsBladePlugin plugin;
    private final DragonBladeItem itemFactory;
    private final File dataFile;

    private boolean bladeExists;
    private UUID bladeId;
    private UUID ownerId;
    private String ownerName;

    public BladeManager(DragonsBladePlugin plugin) {
        this.plugin = plugin;
        this.itemFactory = new DragonBladeItem(plugin);
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
        load();
    }

    /** Loads persisted state; any corrupt value resets safely to "no blade". */
    public void load() {
        bladeExists = false;
        bladeId = null;
        ownerId = null;
        ownerName = null;
        if (!dataFile.exists()) {
            return;
        }
        try {
            YamlConfiguration data = YamlConfiguration.loadConfiguration(dataFile);
            bladeExists = data.getBoolean("blade.exists", false);
            bladeId = parseUuid(data.getString("blade.id"));
            ownerId = parseUuid(data.getString("owner.uuid"));
            ownerName = data.getString("owner.name");
            if (bladeExists && bladeId == null) {
                plugin.getLogger().warning("data.yml claims the blade exists but its id is missing/corrupt - resetting.");
                bladeExists = false;
            }
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load data.yml - starting with no blade recorded.", ex);
        }
    }

    /** Writes the current state to disk. Called after every mutation. */
    public void save() {
        YamlConfiguration data = new YamlConfiguration();
        data.set("blade.exists", bladeExists);
        data.set("blade.id", bladeId == null ? null : bladeId.toString());
        data.set("owner.uuid", ownerId == null ? null : ownerId.toString());
        data.set("owner.name", ownerName);
        try {
            data.save(dataFile);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save data.yml!", ex);
        }
    }

    private UUID parseUuid(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Blade lifecycle
    // ------------------------------------------------------------------

    /**
     * Mints a brand new canonical blade. Any previously existing blade item
     * (including duplicated copies) immediately stops being "real".
     */
    public ItemStack mintNewBlade() {
        bladeId = UUID.randomUUID();
        bladeExists = true;
        ownerId = null;
        ownerName = null;
        save();
        return itemFactory.create(bladeId);
    }

    /** Marks the blade destroyed (item burned, voided, despawned...). */
    public void markLost() {
        bladeExists = false;
        ownerId = null;
        ownerName = null;
        save();
    }

    public void setOwner(Player player) {
        if (player.getUniqueId().equals(ownerId)) {
            return;
        }
        ownerId = player.getUniqueId();
        ownerName = player.getName();
        save();
    }

    // ------------------------------------------------------------------
    // Queries
    // ------------------------------------------------------------------

    public boolean bladeExists() {
        return bladeExists;
    }

    public UUID getBladeId() {
        return bladeId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    /** True if the item is tagged as a Dragon Blade at all (real or fake). */
    public boolean isBladeItem(ItemStack item) {
        return itemFactory.isBladeItem(item);
    }

    /** True only for the single canonical blade currently recognized by the server. */
    public boolean isRealBlade(ItemStack item) {
        if (!bladeExists || bladeId == null) {
            return false;
        }
        return bladeId.equals(itemFactory.getBladeId(item));
    }
}

package com.dragonsblade.items;

import com.dragonsblade.DragonsBladePlugin;
import com.dragonsblade.utils.MessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Factory + identifier for the Dragon Blade item.
 *
 * Uniqueness system:
 * Every "real" blade carries two PersistentDataContainer entries:
 *   - {@code dragonsblade:dragon_blade}  - marks the item as a Dragon Blade at all
 *   - {@code dragonsblade:blade_id}      - the UUID of the canonical blade
 * The server stores exactly one canonical UUID (see BladeManager). An item is only
 * treated as the real blade when its stored UUID matches the canonical one, so any
 * time the blade is re-minted (give/respawn/altar) every previously existing copy -
 * including NBT-perfect duplicates - instantly becomes powerless.
 */
public class DragonBladeItem {

    private final DragonsBladePlugin plugin;
    private final NamespacedKey bladeKey;
    private final NamespacedKey bladeIdKey;

    public DragonBladeItem(DragonsBladePlugin plugin) {
        this.plugin = plugin;
        this.bladeKey = new NamespacedKey(plugin, "dragon_blade");
        this.bladeIdKey = new NamespacedKey(plugin, "blade_id");
    }

    /** Creates the blade ItemStack carrying the given canonical id. */
    public ItemStack create(UUID bladeId) {
        ItemStack item = new ItemStack(Material.NETHERITE_SWORD);
        item.editMeta(meta -> {
            meta.displayName(MessageUtil.itemText(
                    plugin.getConfig().getString("blade.name", "&5&lDragon Blade")));

            List<Component> lore = new ArrayList<>();
            for (String line : plugin.getConfig().getStringList("blade.lore")) {
                lore.add(MessageUtil.itemText(line));
            }
            if (!lore.isEmpty()) {
                meta.lore(lore);
            }

            // Sharpness X minimum - the enchant also provides the glow.
            int level = Math.max(10, plugin.getConfig().getInt("blade.sharpness-level", 10));
            meta.addEnchant(Enchantment.SHARPNESS, level, true);

            meta.setUnbreakable(true);
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);

            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(bladeKey, PersistentDataType.BYTE, (byte) 1);
            pdc.set(bladeIdKey, PersistentDataType.STRING, bladeId.toString());
        });
        return item;
    }

    /** True if the item is tagged as a Dragon Blade (real or counterfeit copy). */
    public boolean isBladeItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(bladeKey, PersistentDataType.BYTE);
    }

    /** Reads the blade id stored on an item, or null if absent/corrupt. */
    public UUID getBladeId(ItemStack item) {
        if (!isBladeItem(item)) {
            return null;
        }
        String raw = item.getItemMeta().getPersistentDataContainer()
                .get(bladeIdKey, PersistentDataType.STRING);
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}

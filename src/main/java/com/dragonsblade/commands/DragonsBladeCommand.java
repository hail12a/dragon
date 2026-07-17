package com.dragonsblade.commands;

import com.dragonsblade.DragonsBladePlugin;
import com.dragonsblade.altar.AltarManager;
import com.dragonsblade.dragon.DragonRideManager;
import com.dragonsblade.utils.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * /dragonsblade <give|altar|test|respawn|reload>
 */
public class DragonsBladeCommand implements CommandExecutor, TabCompleter {

    private final DragonsBladePlugin plugin;

    public DragonsBladeCommand(DragonsBladePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> give(sender, args);
            case "altar" -> altar(sender);
            case "test" -> test(sender);
            case "respawn" -> respawn(sender);
            case "reload" -> reload(sender);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        for (String line : plugin.getConfig().getStringList("messages.help")) {
            sender.sendMessage(MessageUtil.color(line));
        }
    }

    private boolean denied(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return false;
        }
        plugin.getConfigManager().send(sender, "no-permission");
        return true;
    }

    /** /dragonsblade give <player> - mints the real blade and hands it over. */
    private void give(CommandSender sender, String[] args) {
        if (denied(sender, "dragonsblade.give")) {
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(MessageUtil.color("&cUsage: /dragonsblade give <player>"));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.getConfigManager().send(sender, "player-not-found", "%player%", args[1]);
            return;
        }
        if (plugin.getBladeManager().bladeExists()) {
            plugin.getConfigManager().send(sender, "blade-reminted");
        }
        giveBladeTo(target);
        plugin.getConfigManager().send(sender, "give-success", "%player%", target.getName());
        plugin.getConfigManager().send(target, "give-received");
    }

    /** Mints a fresh canonical blade and puts it in the target's inventory (or drops it). */
    private void giveBladeTo(Player target) {
        ItemStack blade = plugin.getBladeManager().mintNewBlade();
        plugin.getBladeManager().setOwner(target);
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(blade);
        for (ItemStack overflow : leftover.values()) {
            Item drop = target.getWorld().dropItem(target.getLocation(), overflow);
            AltarManager.protectBladeItem(drop);
        }
    }

    /** /dragonsblade altar - builds a completed altar on the block the admin looks at. */
    private void altar(CommandSender sender) {
        if (denied(sender, "dragonsblade.admin")) {
            return;
        }
        if (!(sender instanceof Player player)) {
            plugin.getConfigManager().send(sender, "player-only");
            return;
        }
        Block ground = player.getTargetBlockExact(8);
        if (ground == null) {
            ground = player.getLocation().subtract(0, 1, 0).getBlock();
        }
        Block center = plugin.getAltarManager().buildAltar(ground);
        Location loc = center.getLocation();
        plugin.getConfigManager().send(sender, "altar-built", "%location%",
                loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
    }

    /** /dragonsblade test - dumps live debug state. */
    private void test(CommandSender sender) {
        if (denied(sender, "dragonsblade.test")) {
            return;
        }
        var blades = plugin.getBladeManager();
        var rides = plugin.getRideManager();
        var altar = plugin.getAltarManager();

        List<String> lines = new ArrayList<>();
        lines.add("&5&lDragonsBlade &8- &7debug:");
        lines.add("&7Blade exists: " + yesNo(blades.bladeExists()));
        lines.add("&7Blade id: &d" + (blades.getBladeId() == null ? "-" : blades.getBladeId()));
        lines.add("&7Owner: &d" + (blades.getOwnerName() == null ? "none" : blades.getOwnerName()));
        lines.add("&7Active ride dragons: &d" + rides.activeRideCount());
        if (sender instanceof Player player) {
            DragonRideManager.RideSession session = rides.getSession(player.getUniqueId());
            if (session != null) {
                long left = Math.max(0, session.endTime() - System.currentTimeMillis()) / 1000;
                lines.add("&7Your dragon: &aactive &7(&d" + left + "s &7left)");
            } else {
                lines.add("&7Your dragon: &cnone");
            }
            Map<String, Long> cooldowns = plugin.getCooldownManager().active(player.getUniqueId());
            if (cooldowns.isEmpty()) {
                lines.add("&7Your cooldowns: &anone");
            } else {
                StringBuilder builder = new StringBuilder("&7Your cooldowns: ");
                cooldowns.forEach((ability, millis) -> builder.append("&d").append(ability)
                        .append(" &7").append(String.format(Locale.ROOT, "%.1fs ", millis / 1000.0)));
                lines.add(builder.toString().trim());
            }
        }
        lines.add("&7Altar ritual running: " + yesNo(altar.isRitualRunning()));
        lines.add("&7Altar status: " + (blades.bladeExists()
                ? "&cdormant &7(blade exists)"
                : "&aready &7(blade can be forged)"));
        lines.add("&7Altar structure: &d3x3 " + altar.baseBlock() + " &7+ &d" + altar.centerBlock());
        lines.add("&7Altar recipe: &d" + altar.recipeDescription());
        for (String line : lines) {
            sender.sendMessage(MessageUtil.color(line));
        }
    }

    private String yesNo(boolean value) {
        return value ? "&aYES" : "&cNO";
    }

    /** /dragonsblade respawn - restores the blade after it was lost. */
    private void respawn(CommandSender sender) {
        if (denied(sender, "dragonsblade.admin")) {
            return;
        }
        if (plugin.getBladeManager().bladeExists()) {
            plugin.getConfigManager().send(sender, "blade-reminted");
        }
        if (sender instanceof Player player) {
            giveBladeTo(player);
        } else {
            // Console: drop the fresh blade at the main world spawn.
            ItemStack blade = plugin.getBladeManager().mintNewBlade();
            Location spawn = Bukkit.getWorlds().get(0).getSpawnLocation();
            Item drop = spawn.getWorld().dropItem(spawn.clone().add(0.5, 1, 0.5), blade);
            AltarManager.protectBladeItem(drop);
            sender.sendMessage(MessageUtil.color("&7Blade dropped at spawn of world '&d"
                    + spawn.getWorld().getName() + "&7'."));
        }
        plugin.getConfigManager().send(sender, "respawn-success");
    }

    /** /dragonsblade reload - reloads config.yml and the altar recipe. */
    private void reload(CommandSender sender) {
        if (denied(sender, "dragonsblade.reload")) {
            return;
        }
        plugin.reloadPluginConfig();
        plugin.getConfigManager().send(sender, "reload-success");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subcommands = new ArrayList<>();
            if (sender.hasPermission("dragonsblade.give")) {
                subcommands.add("give");
            }
            if (sender.hasPermission("dragonsblade.admin")) {
                subcommands.add("altar");
                subcommands.add("respawn");
            }
            if (sender.hasPermission("dragonsblade.test")) {
                subcommands.add("test");
            }
            if (sender.hasPermission("dragonsblade.reload")) {
                subcommands.add("reload");
            }
            return filter(subcommands, args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("give")
                && sender.hasPermission("dragonsblade.give")) {
            List<String> names = new ArrayList<>();
            for (Player online : Bukkit.getOnlinePlayers()) {
                names.add(online.getName());
            }
            return filter(names, args[1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower))
                .toList();
    }
}

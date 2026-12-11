package dev.hardrocksmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class HardrockSMP extends JavaPlugin implements CommandExecutor {

    private Data data;
    private GraveManager graves;
    private NamespacedKey liveKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        liveKey = new NamespacedKey(this, "live_block");
        data = new Data(this);
        data.load();
        graves = new GraveManager(this, data);

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new LivesListener(this, data, graves), this);
        pm.registerEvents(new BlockListener(this, data, graves), this);
        pm.registerEvents(new GuiListener(this, data, graves), this);

        for (String name : List.of("grave", "lives", "liveblock")) {
            PluginCommand pc = getCommand(name);
            if (pc != null) pc.setExecutor(this);
        }
    }

    @Override
    public void onDisable() {
        if (data != null) data.save();
    }

    // ------------------------------------------------------------ helpers

    public static Component color(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s);
    }

    /** A message from config.yml. Pass placeholder/value pairs, e.g. "%lives%", "2". */
    public Component msg(String key, String... kv) {
        String raw = getConfig().getString("messages." + key, key);
        for (int i = 0; i + 1 < kv.length; i += 2) raw = raw.replace(kv[i], kv[i + 1]);
        return color(raw);
    }

    public int maxLives() {
        return getConfig().getInt("max-lives", 3);
    }

    public int lifeCost() {
        return getConfig().getInt("life-cost", 5);
    }

    public Component banComponent() {
        Component out = Component.empty();
        List<String> lines = getConfig().getStringList("ban-message");
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) out = out.append(Component.newline());
            out = out.append(color(lines.get(i)));
        }
        return out;
    }

    public ItemStack liveBlockItem(int amount) {
        ItemStack item = new ItemStack(Material.REINFORCED_DEEPSLATE, amount);
        item.editMeta(m -> {
            m.displayName(Component.text("Live Block", NamedTextColor.RED)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            m.lore(List.<Component>of(
                    Component.text("Right click to trade " + lifeCost() + " netherite ingots", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("for one life.", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)));
            m.getPersistentDataContainer().set(liveKey, PersistentDataType.BYTE, (byte) 1);
        });
        return item;
    }

    public boolean isLiveBlockItem(ItemStack item) {
        if (item == null || item.getType() != Material.REINFORCED_DEEPSLATE || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(liveKey, PersistentDataType.BYTE);
    }

    @SuppressWarnings("deprecation")
    private OfflinePlayer lookup(String name) {
        return Bukkit.getOfflinePlayer(name);
    }

    // ----------------------------------------------------------- commands

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        switch (cmd.getName().toLowerCase()) {
            case "grave" -> grave(sender);
            case "lives" -> lives(sender, args);
            case "liveblock" -> liveblock(sender, args);
            default -> {
            }
        }
        return true;
    }

    private void grave(CommandSender sender) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Only players can use /grave.");
            return;
        }
        List<Grave> list = new ArrayList<>(data.graves.values());
        list.sort((a, b) -> Long.compare(b.time(), a.time())); // newest first
        p.openInventory(new ListGui(this, list, 0).getInventory());
    }

    private void lives(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Usage: /lives set <player> <n> | /lives unban <player>");
                return;
            }
            p.sendMessage(msg("lives-status",
                    "%lives%", String.valueOf(data.getLives(p.getUniqueId())),
                    "%max%", String.valueOf(maxLives())));
            return;
        }
        if (!sender.hasPermission("hardrock.admin")) {
            sender.sendMessage(Component.text("You don't have permission.", NamedTextColor.RED));
            return;
        }
        if (args[0].equalsIgnoreCase("set") && args.length >= 3) {
            OfflinePlayer target = lookup(args[1]);
            int n;
            try {
                n = Integer.parseInt(args[2]);
            } catch (NumberFormatException ex) {
                sender.sendMessage(Component.text("That's not a number.", NamedTextColor.RED));
                return;
            }
            n = Math.max(0, Math.min(maxLives(), n));
            data.setLives(target.getUniqueId(), n);
            data.save();
            sender.sendMessage(Component.text("Set " + args[1] + " to " + n + " lives.", NamedTextColor.GREEN));
        } else if (args[0].equalsIgnoreCase("unban") && args.length >= 2) {
            UUID id = lookup(args[1]).getUniqueId();
            data.banned.remove(id);
            data.pendingRevive.remove(id);
            data.setLives(id, 1);
            graves.removeGrave(id);
            data.save();
            sender.sendMessage(Component.text("Unbanned " + args[1] + " (1 life, grave removed).", NamedTextColor.GREEN));
        } else {
            sender.sendMessage(Component.text("Usage: /lives set <player> <n> | /lives unban <player>", NamedTextColor.RED));
        }
    }

    private void liveblock(CommandSender sender, String[] args) {
        if (args.length < 2 || !args[0].equalsIgnoreCase("give")) {
            sender.sendMessage(Component.text("Usage: /liveblock give <player> [amount]", NamedTextColor.RED));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("That player isn't online.", NamedTextColor.RED));
            return;
        }
        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
            } catch (NumberFormatException ignored) {
            }
        }
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(liveBlockItem(amount));
        for (ItemStack extra : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), extra);
        }
        sender.sendMessage(Component.text("Gave " + amount + " Live Block(s) to " + target.getName() + ".", NamedTextColor.GREEN));
    }
}

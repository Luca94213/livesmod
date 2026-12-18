package dev.hardrocksmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.Map;

/** Click handling for the grave slot GUI, the Live Block GUI and the /grave menu. */
public final class GuiListener implements Listener {
    private final HardrockSMP plugin;
    private final Data data;
    private final GraveManager graves;

    public GuiListener(HardrockSMP plugin, Data data, GraveManager graves) {
        this.plugin = plugin;
        this.data = data;
        this.graves = graves;
    }

    /** Empty hand/slot or a netherite ingot are the only things allowed into the slot. */
    private static boolean okItem(ItemStack it) {
        return it == null || it.getType().isAir() || it.getType() == Material.NETHERITE_INGOT;
    }

    // ------------------------------------------------------------ clicks

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();

        if (holder instanceof ListGui lg) {
            onListClick(e, lg, top);
            return;
        }
        if (holder instanceof LeaderboardGui lb) {
            onLeaderboardClick(e, lb, top);
            return;
        }
        if (holder instanceof BountyListGui) {
            e.setCancelled(true);
            return;
        }
        if (holder instanceof BountySetGui bg) {
            onBountySetClick(e, bg, top);
            return;
        }
        if (!(holder instanceof SlotGui sg)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;

        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) { // double-click would grab the glass panes
            e.setCancelled(true);
            return;
        }

        Inventory clicked = e.getClickedInventory();
        if (clicked == null) return;

        if (clicked.equals(top)) {
            if (e.getSlot() != SlotGui.SLOT) {
                e.setCancelled(true);
                return;
            }
            ClickType ct = e.getClick();
            boolean ok;
            if (ct == ClickType.NUMBER_KEY) {
                ok = okItem(p.getInventory().getItem(e.getHotbarButton()));
            } else if (ct == ClickType.SWAP_OFFHAND) {
                ok = okItem(p.getInventory().getItemInOffHand());
            } else {
                ok = okItem(e.getCursor());
            }
            if (!ok) {
                e.setCancelled(true);
                return;
            }
        } else if (e.isShiftClick()) {
            ItemStack cur = e.getCurrentItem();
            if (cur != null && !cur.getType().isAir() && cur.getType() != Material.NETHERITE_INGOT) {
                e.setCancelled(true);
                return;
            }
        }
        Bukkit.getScheduler().runTask(plugin, () -> process(p, sg));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();

        if (holder instanceof ListGui || holder instanceof LeaderboardGui || holder instanceof BountyListGui) {
            for (int raw : e.getRawSlots()) {
                if (raw < top.getSize()) {
                    e.setCancelled(true);
                    return;
                }
            }
            return;
        }
        if (holder instanceof BountySetGui) {
            for (int raw : e.getRawSlots()) {
                if (raw < top.getSize() && raw != BountySetGui.SLOT) {
                    e.setCancelled(true);
                    return;
                }
            }
            return;
        }
        if (!(holder instanceof SlotGui sg)) return;

        boolean touchesTop = false;
        for (int raw : e.getRawSlots()) {
            if (raw < top.getSize()) {
                if (raw != SlotGui.SLOT) {
                    e.setCancelled(true);
                    return;
                }
                touchesTop = true;
            }
        }
        if (!touchesTop) return;
        if (e.getOldCursor().getType() != Material.NETHERITE_INGOT) {
            e.setCancelled(true);
            return;
        }
        if (e.getWhoClicked() instanceof Player p) {
            Bukkit.getScheduler().runTask(plugin, () -> process(p, sg));
        }
    }

    /** Anything left in the slot goes back to the player. */
    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof SlotGui) && !(top.getHolder() instanceof BountySetGui)) return;

        ItemStack left = top.getItem(SlotGui.SLOT);
        if (left == null || left.getType().isAir()) return;
        top.setItem(SlotGui.SLOT, null);

        Player p = (Player) e.getPlayer();
        Map<Integer, ItemStack> over = p.getInventory().addItem(left);
        for (ItemStack extra : over.values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), extra);
        }
    }

    // --------------------------------------------------- slot GUI logic

    private void process(Player p, SlotGui sg) {
        if (!p.isOnline()) return;
        Inventory top = p.getOpenInventory().getTopInventory();
        if (!(top.getHolder() instanceof SlotGui open) || open != sg) return;

        ItemStack in = top.getItem(SlotGui.SLOT);
        if (in == null || in.getType() != Material.NETHERITE_INGOT) return;

        if (sg.kind == SlotGui.Kind.GRAVE) {
            reviveFromGrave(p, sg, top, in);
        } else {
            gainLife(p, top, in);
        }
    }

    private void takeFromSlot(Inventory top, ItemStack in, int amount) {
        int left = in.getAmount() - amount;
        if (left > 0) {
            ItemStack rest = in.clone();
            rest.setAmount(left);
            top.setItem(SlotGui.SLOT, rest);
        } else {
            top.setItem(SlotGui.SLOT, null);
        }
    }

    private void reviveFromGrave(Player p, SlotGui sg, Inventory top, ItemStack in) {
        Grave g = data.graves.get(sg.graveOwner);
        if (g == null) {
            p.closeInventory();
            p.sendMessage(plugin.msg("no-grave"));
            return;
        }

        takeFromSlot(top, in, 1); // only ONE ingot is used; extras are given back on close

        World w = Bukkit.getWorld(g.world());
        if (w != null) {
            Location loc = new Location(w, g.x() + 0.5, g.y() + 0.5, g.z() + 0.5);
            w.playSound(loc, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1f);
            w.spawnParticle(Particle.TOTEM_OF_UNDYING, loc, 80, 0.4, 0.8, 0.4, 0.3);
        }

        graves.removeGrave(g.owner());   // breaks the obsidian + sign
        data.banned.remove(g.owner());   // unbanned
        data.pendingRevive.add(g.owner()); // 1 life + no items on next join
        data.addRevive(p.getUniqueId(), p.getName()); // leaderboard
        data.save();

        p.closeInventory();
        p.showTitle(Title.title(
                Component.empty(),
                plugin.msg("revived"),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(500))));
    }

    private void gainLife(Player p, Inventory top, ItemStack in) {
        int lives = data.getLives(p.getUniqueId());
        int max = plugin.maxLives();
        if (lives >= max) {
            p.closeInventory();
            p.sendMessage(plugin.msg("max-lives", "%max%", String.valueOf(max)));
            return;
        }
        int cost = plugin.lifeCost();
        if (in.getAmount() < cost) return; // keep waiting for more ingots

        takeFromSlot(top, in, cost); // exactly 5 are taken, the rest go back on close
        data.setLives(p.getUniqueId(), lives + 1);
        data.save();

        p.closeInventory();
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        p.sendMessage(plugin.msg("life-gained",
                "%lives%", String.valueOf(lives + 1),
                "%max%", String.valueOf(max)));
    }

    // ------------------------------------------------------ /bounty set

    private void onBountySetClick(InventoryClickEvent e, BountySetGui bg, Inventory top) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            e.setCancelled(true);
            return;
        }
        Inventory clicked = e.getClickedInventory();
        if (clicked == null || !clicked.equals(top)) return;   // own inventory: fine
        if (e.getSlot() == BountySetGui.SLOT) return;          // the reward slot: any item

        e.setCancelled(true);
        if (e.getSlot() == BountySetGui.CONFIRM) {
            Bukkit.getScheduler().runTask(plugin, () -> confirmBounty(p, bg));
        }
    }

    private void confirmBounty(Player p, BountySetGui bg) {
        if (!p.isOnline()) return;
        Inventory top = p.getOpenInventory().getTopInventory();
        if (top.getHolder() != bg) return;

        ItemStack reward = top.getItem(BountySetGui.SLOT);
        if (reward == null || reward.getType().isAir()) {
            p.sendMessage(Component.text("Put the reward item in the slot first.", NamedTextColor.RED));
            return;
        }
        if (data.banned.contains(bg.target)) {
            p.closeInventory(); // gives the item back
            p.sendMessage(Component.text(bg.targetName + " is already banned.", NamedTextColor.RED));
            return;
        }

        top.setItem(BountySetGui.SLOT, null);
        data.addBounty(bg.target, bg.targetName, new BountyEntry(p.getUniqueId(), p.getName(), reward.clone()));
        data.save();

        p.closeInventory();
        p.sendMessage(Component.text("Bounty set on " + bg.targetName + "!", NamedTextColor.GOLD));
    }

    // ------------------------------------------------------ /leaderboards

    private void onLeaderboardClick(InventoryClickEvent e, LeaderboardGui lb, Inventory top) {
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory clicked = e.getClickedInventory();
        if (clicked == null || !clicked.equals(top)) return;

        LeaderboardGui.Mode next = null;
        if (lb.mode == LeaderboardGui.Mode.MENU) {
            if (e.getSlot() == LeaderboardGui.BANNED_SLOT) next = LeaderboardGui.Mode.BANNED;
            if (e.getSlot() == LeaderboardGui.REVIVED_SLOT) next = LeaderboardGui.Mode.REVIVED;
        } else if (e.getSlot() == LeaderboardGui.BACK_SLOT) {
            next = LeaderboardGui.Mode.MENU;
        }
        if (next == null) return;

        LeaderboardGui.Mode target = next;
        Bukkit.getScheduler().runTask(plugin,
                () -> p.openInventory(new LeaderboardGui(data, target).getInventory()));
    }

    // ------------------------------------------------------ /grave menu

    private void onListClick(InventoryClickEvent e, ListGui lg, Inventory top) {
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory clicked = e.getClickedInventory();
        if (clicked == null || !clicked.equals(top)) return;

        int slot = e.getSlot();
        if (slot == ListGui.PREV && lg.page > 0) {
            Bukkit.getScheduler().runTask(plugin,
                    () -> p.openInventory(new ListGui(plugin, lg.graves, lg.page - 1).getInventory()));
            return;
        }
        if (slot == ListGui.NEXT && (lg.page + 1) * ListGui.PAGE_SIZE < lg.graves.size()) {
            Bukkit.getScheduler().runTask(plugin,
                    () -> p.openInventory(new ListGui(plugin, lg.graves, lg.page + 1).getInventory()));
            return;
        }
        if (slot < 0 || slot >= ListGui.PAGE_SIZE) return;

        int idx = lg.page * ListGui.PAGE_SIZE + slot;
        if (idx >= lg.graves.size()) return;
        Grave g = lg.graves.get(idx);

        if (data.graves.get(g.owner()) == null) { // revived since the menu was opened
            p.sendMessage(plugin.msg("no-grave"));
            return;
        }
        if (data.inCombat(p.getUniqueId())) {
            p.closeInventory();
            p.sendMessage(plugin.msg("combat"));
            return;
        }

        Location dest = graves.teleportSpot(g);
        p.closeInventory();
        if (dest == null) {
            p.sendMessage(Component.text("That grave's world isn't loaded.", NamedTextColor.RED));
            return;
        }
        p.teleportAsync(dest);
    }
}

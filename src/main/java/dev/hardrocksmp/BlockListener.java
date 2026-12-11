package dev.hardrocksmp;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Grave protection, grave/Live Block right-clicks, Live Block placing and breaking. */
public final class BlockListener implements Listener {
    private final HardrockSMP plugin;
    private final Data data;
    private final GraveManager graves;

    public BlockListener(HardrockSMP plugin, Data data, GraveManager graves) {
        this.plugin = plugin;
        this.data = data;
        this.graves = graves;
    }

    private boolean isGrave(Block b) {
        Material t = b.getType();
        if (t != Material.OBSIDIAN && !Tag.ALL_SIGNS.isTagged(t)) return false;
        return data.graveAt(b) != null;
    }

    private boolean isLive(Block b) {
        return b.getType() == Material.REINFORCED_DEEPSLATE && data.liveBlocks.contains(Data.key(b));
    }

    // ------------------------------------------------- grave protection

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (isGrave(b)) {
            e.setCancelled(true); // unbreakable, even in creative
            return;
        }
        if (isLive(b)) {
            e.setDropItems(false);
            data.liveBlocks.remove(Data.key(b));
            data.save();
            if (e.getPlayer().getGameMode() != GameMode.CREATIVE) {
                b.getWorld().dropItemNaturally(b.getLocation().add(0.5, 0.5, 0.5), plugin.liveBlockItem(1));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        e.blockList().removeIf(this::isGrave);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(this::isGrave);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        for (Block b : e.getBlocks()) {
            if (isGrave(b)) {
                e.setCancelled(true);
                return;
            }
        }
        // a push can also crush a sign sitting in the line of the piston
        Block front = e.getBlock().getRelative(e.getDirection());
        for (int i = 0; i < 13 && !front.getType().isAir(); i++) {
            if (isGrave(front)) {
                e.setCancelled(true);
                return;
            }
            front = front.getRelative(e.getDirection());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        for (Block b : e.getBlocks()) {
            if (isGrave(b)) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) { // wither, falling blocks, etc.
        if (isGrave(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) { // water/lava washing the sign away
        Block to = e.getToBlock();
        if (Tag.ALL_SIGNS.isTagged(to.getType()) && isGrave(to)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSignChange(SignChangeEvent e) {
        if (isGrave(e.getBlock())) e.setCancelled(true);
    }

    // ------------------------------------------------- live block place

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (plugin.isLiveBlockItem(e.getItemInHand())) {
            data.liveBlocks.add(Data.key(e.getBlockPlaced()));
            data.save();
        }
    }

    // ------------------------------------------------- right clicks

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block b = e.getClickedBlock();
        if (b == null) return;

        Grave grave = isGrave(b) ? data.graveAt(b) : null;
        boolean live = grave == null && isLive(b);
        if (grave == null && !live) return;

        e.setCancelled(true); // never place blocks on / interact with these
        if (e.getHand() != EquipmentSlot.HAND) return;

        Player p = e.getPlayer();
        if (grave != null) {
            p.openInventory(SlotGui.grave(plugin, grave).getInventory());
            return;
        }

        int lives = data.getLives(p.getUniqueId());
        if (lives >= plugin.maxLives()) {
            p.sendMessage(plugin.msg("max-lives", "%max%", String.valueOf(plugin.maxLives())));
            return;
        }
        p.sendMessage(plugin.msg("live-prompt",
                "%cost%", String.valueOf(plugin.lifeCost()),
                "%max%", String.valueOf(plugin.maxLives())));
        p.openInventory(SlotGui.life(plugin).getInventory());
    }
}

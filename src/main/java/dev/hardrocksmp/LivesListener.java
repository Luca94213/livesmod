package dev.hardrocksmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lives, bans, revives and the "hit by a player" combat timer. */
public final class LivesListener implements Listener {
    private final HardrockSMP plugin;
    private final Data data;
    private final GraveManager graves;

    public LivesListener(HardrockSMP plugin, Data data, GraveManager graves) {
        this.plugin = plugin;
        this.data = data;
        this.graves = graves;
    }

    // ------------------------------------------------------------ combat

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;

        Player attacker = null;
        if (e.getDamager() instanceof Player direct) {
            attacker = direct;
        } else if (e.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }

        if (attacker != null && !attacker.getUniqueId().equals(victim.getUniqueId())) {
            data.markHit(victim.getUniqueId());
        }
    }

    // ------------------------------------------------------------ deaths

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        UUID id = p.getUniqueId();
        int left = data.getLives(id) - 1;

        if (left > 0) {
            data.setLives(id, left);
            data.save();
            p.sendMessage(plugin.msg("life-lost", "%lives%", String.valueOf(left)));
            return;
        }

        // Out of lives: ban + grave
        data.setLives(id, 0);
        data.banned.add(id);
        graves.createGrave(p);
        data.save();

        // Whoever killed them gets their head as a collectible (it does nothing)
        Player killer = p.getKiller();
        if (killer != null && !killer.getUniqueId().equals(id)) {
            giveHead(killer, p);
            data.addBan(killer.getUniqueId(), killer.getName());

            List<BountyEntry> reward = data.takeBounties(id);
            for (BountyEntry b : reward) plugin.give(killer, b.item());
            if (!reward.isEmpty()) {
                killer.sendMessage(Component.text("You collected the bounty on " + p.getName() + "!",
                        NamedTextColor.GOLD));
            }
            data.save();
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.isOnline()) p.kick(plugin.banComponent());
        });
    }

    private void giveHead(Player killer, Player victim) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        meta.setOwningPlayer(victim);
        meta.displayName(Component.text(victim.getName() + "'s Head", NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.<Component>of(
                Component.text("Banned from the Hardrock SMP by " + killer.getName(), NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false)));
        head.setItemMeta(meta);

        Map<Integer, ItemStack> over = killer.getInventory().addItem(head);
        for (ItemStack extra : over.values()) {
            killer.getWorld().dropItemNaturally(killer.getLocation(), extra);
        }
    }

    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        if (data.banned.contains(e.getUniqueId())) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, plugin.banComponent());
        }
    }

    // ------------------------------------------------------------ revived

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        if (!data.pendingRevive.remove(id)) return;

        data.setLives(id, 1);
        data.save();

        // Step 1: make sure they're alive. Step 2: wipe items.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player p = Bukkit.getPlayer(id);
            if (p == null) return;
            if (p.isDead()) p.spigot().respawn();

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Player q = Bukkit.getPlayer(id);
                if (q == null) return;
                q.getInventory().clear();
                q.getInventory().setArmorContents(new ItemStack[4]);
                q.getInventory().setItemInOffHand(new ItemStack(Material.AIR));
                q.setLevel(0);
                q.setExp(0f);
                q.sendMessage(plugin.msg("welcome-back"));
            }, 10L);
        }, 5L);
    }
}

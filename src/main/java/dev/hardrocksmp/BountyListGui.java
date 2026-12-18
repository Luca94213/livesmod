package dev.hardrocksmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** /bounty: one head per hunted player. Hover a head to see the reward. */
public final class BountyListGui implements InventoryHolder {
    private final Inventory inventory;

    public BountyListGui(Data data) {
        this.inventory = Bukkit.createInventory(this, 54,
                Component.text("Bounties", NamedTextColor.DARK_GRAY));

        int slot = 0;
        for (Map.Entry<UUID, List<BountyEntry>> en : data.bounties.entrySet()) {
            if (slot >= 54) break;

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(en.getKey()));
            meta.displayName(Component.text(data.nameOf(en.getKey()), NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false));

            List<Component> lore = new ArrayList<>();
            lore.add(Component.text("Ban them to get:", NamedTextColor.YELLOW)
                    .decoration(TextDecoration.ITALIC, false));
            for (BountyEntry b : en.getValue()) {
                lore.add(Component.text("- " + b.item().getAmount() + "x ", NamedTextColor.WHITE)
                        .decoration(TextDecoration.ITALIC, false)
                        .append(b.item().displayName())
                        .append(Component.text(" (from " + b.placer() + ")", NamedTextColor.GRAY)
                                .decoration(TextDecoration.ITALIC, false)));
            }
            meta.lore(lore);
            head.setItemMeta(meta);
            inventory.setItem(slot++, head);
        }
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}

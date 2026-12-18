package dev.hardrocksmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/** /bounty set: put ANY item in the middle slot, then click the green block to confirm. */
public final class BountySetGui implements InventoryHolder {
    public static final int SLOT = 13;
    public static final int CONFIRM = 22;

    public final UUID target;
    public final String targetName;
    private final Inventory inventory;

    public BountySetGui(UUID target, String targetName) {
        this.target = target;
        this.targetName = targetName;
        this.inventory = Bukkit.createInventory(this, 27,
                Component.text("Bounty on " + targetName, NamedTextColor.DARK_RED)
                        .decoration(TextDecoration.BOLD, true));

        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        pane.editMeta(m -> m.displayName(Component.text(" ")));
        for (int i = 0; i < inventory.getSize(); i++) {
            if (i != SLOT) inventory.setItem(i, pane);
        }

        ItemStack confirm = new ItemStack(Material.EMERALD_BLOCK);
        confirm.editMeta(m -> {
            m.displayName(Component.text("Confirm bounty", NamedTextColor.GREEN)
                    .decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            m.lore(List.<Component>of(
                    Component.text("Put the reward in the slot above,", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("then click here. Whoever bans " + targetName, NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("gets it. Close this menu to cancel.", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)));
        });
        inventory.setItem(CONFIRM, confirm);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}

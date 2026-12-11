package dev.hardrocksmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** A small chest GUI with ONE usable slot in the middle (for netherite ingots). */
public final class SlotGui implements InventoryHolder {
    public enum Kind { GRAVE, LIFE }

    public static final int SLOT = 13;

    public final Kind kind;
    public final UUID graveOwner; // only for GRAVE
    private final Inventory inventory;

    private SlotGui(Kind kind, UUID graveOwner, Component title) {
        this.kind = kind;
        this.graveOwner = graveOwner;
        this.inventory = Bukkit.createInventory(this, 27, title);

        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        pane.editMeta(m -> m.displayName(Component.text(" ")));
        for (int i = 0; i < inventory.getSize(); i++) {
            if (i != SLOT) inventory.setItem(i, pane);
        }
    }

    public static SlotGui grave(HardrockSMP plugin, Grave g) {
        return new SlotGui(Kind.GRAVE, g.owner(),
                Component.text("Put a netherite ingot in", NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.BOLD, true));
    }

    public static SlotGui life(HardrockSMP plugin) {
        return new SlotGui(Kind.LIFE, null,
                Component.text("Put in " + plugin.lifeCost() + " netherite ingots", NamedTextColor.DARK_RED)
                        .decoration(TextDecoration.BOLD, true));
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}

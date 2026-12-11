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

import java.util.List;

/** The /grave menu: one player head per grave, 45 per page. */
public final class ListGui implements InventoryHolder {
    public static final int PAGE_SIZE = 45;
    public static final int PREV = 45;
    public static final int NEXT = 53;

    public final List<Grave> graves;
    public final int page;
    private final Inventory inventory;

    public ListGui(HardrockSMP plugin, List<Grave> graves, int page) {
        this.graves = graves;
        this.page = page;
        int pages = Math.max(1, (graves.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        this.inventory = Bukkit.createInventory(this, 54,
                Component.text("Graves (page " + (page + 1) + "/" + pages + ")", NamedTextColor.DARK_GRAY));

        int start = page * PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE && start + i < graves.size(); i++) {
            inventory.setItem(i, head(graves.get(start + i)));
        }

        if (graves.isEmpty()) {
            ItemStack none = new ItemStack(Material.BARRIER);
            none.editMeta(m -> m.displayName(plugin.msg("no-graves").decoration(TextDecoration.ITALIC, false)));
            inventory.setItem(22, none);
        }
        if (page > 0) inventory.setItem(PREV, button("Previous page"));
        if ((page + 1) * PAGE_SIZE < graves.size()) inventory.setItem(NEXT, button("Next page"));
    }

    private static ItemStack head(Grave g) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        meta.setOwningPlayer(Bukkit.getOfflinePlayer(g.owner()));
        meta.displayName(Component.text(g.name(), NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.<Component>of(
                Component.text(g.world() + ": " + g.x() + ", " + g.y() + ", " + g.z(), NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Click to teleport to this grave", NamedTextColor.YELLOW)
                        .decoration(TextDecoration.ITALIC, false)));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack button(String name) {
        ItemStack item = new ItemStack(Material.ARROW);
        item.editMeta(m -> m.displayName(Component.text(name, NamedTextColor.GREEN)
                .decoration(TextDecoration.ITALIC, false)));
        return item;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}

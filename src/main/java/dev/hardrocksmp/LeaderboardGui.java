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
import java.util.Map;
import java.util.UUID;

/** /leaderboards: a menu with 2 categories, each opening a top 10. */
public final class LeaderboardGui implements InventoryHolder {
    public enum Mode { MENU, BANNED, REVIVED }

    public static final int BANNED_SLOT = 11;
    public static final int REVIVED_SLOT = 15;
    public static final int BACK_SLOT = 22;
    private static final int[] RANK_SLOTS = {2, 3, 4, 5, 6, 11, 12, 13, 14, 15};

    public final Mode mode;
    private final Inventory inventory;

    public LeaderboardGui(Data data, Mode mode) {
        this.mode = mode;
        String title = switch (mode) {
            case MENU -> "Leaderboards";
            case BANNED -> "Most Players Banned";
            case REVIVED -> "Most Players Revived";
        };
        this.inventory = Bukkit.createInventory(this, 27, Component.text(title, NamedTextColor.DARK_GRAY));

        if (mode == Mode.MENU) {
            inventory.setItem(BANNED_SLOT, icon(Material.WITHER_SKELETON_SKULL, "Most Players Banned", NamedTextColor.RED));
            inventory.setItem(REVIVED_SLOT, icon(Material.TOTEM_OF_UNDYING, "Most Players Revived", NamedTextColor.GREEN));
            return;
        }

        boolean banned = mode == Mode.BANNED;
        List<Map.Entry<UUID, Integer>> top = data.top(banned, RANK_SLOTS.length);
        for (int i = 0; i < top.size(); i++) {
            UUID id = top.get(i).getKey();
            int count = top.get(i).getValue();

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(id));
            NamedTextColor color = i == 0 ? NamedTextColor.GOLD : i == 1 ? NamedTextColor.GRAY
                    : i == 2 ? NamedTextColor.RED : NamedTextColor.WHITE;
            meta.displayName(Component.text("#" + (i + 1) + " " + data.nameOf(id), color)
                    .decoration(TextDecoration.ITALIC, false));
            meta.lore(List.<Component>of(
                    Component.text((banned ? "Players banned: " : "Players revived: ") + count, NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)));
            head.setItemMeta(meta);
            inventory.setItem(RANK_SLOTS[i], head);
        }
        if (top.isEmpty()) {
            ItemStack none = new ItemStack(Material.BARRIER);
            none.editMeta(m -> m.displayName(Component.text("Nobody yet", NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)));
            inventory.setItem(13, none);
        }

        ItemStack back = new ItemStack(Material.ARROW);
        back.editMeta(m -> m.displayName(Component.text("Back", NamedTextColor.GREEN)
                .decoration(TextDecoration.ITALIC, false)));
        inventory.setItem(BACK_SLOT, back);
    }

    private static ItemStack icon(Material mat, String name, NamedTextColor color) {
        ItemStack item = new ItemStack(mat);
        item.editMeta(m -> {
            m.displayName(Component.text(name, color).decoration(TextDecoration.BOLD, true)
                    .decoration(TextDecoration.ITALIC, false));
            m.lore(List.<Component>of(Component.text("Click to see the top 10", NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)));
        });
        return item;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}

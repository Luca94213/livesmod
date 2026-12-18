package dev.hardrocksmp;

import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** One reward someone put on a player's head. */
public record BountyEntry(UUID placerId, String placer, ItemStack item) {
}

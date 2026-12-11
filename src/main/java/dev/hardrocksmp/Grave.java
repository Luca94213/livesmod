package dev.hardrocksmp;

import java.util.UUID;

/** One grave: the obsidian block (x,y,z) and the sign block (signX,signY,signZ). */
public record Grave(UUID owner, String name, String world,
                    int x, int y, int z,
                    int signX, int signY, int signZ,
                    long time) {
}

package dev.hardrocksmp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Rotatable;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Builds, removes and finds graves. */
public final class GraveManager {
    private static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    private record SignSpot(Block block, BlockFace face, boolean standing) {
    }

    private final HardrockSMP plugin;
    private final Data data;

    public GraveManager(HardrockSMP plugin, Data data) {
        this.plugin = plugin;
        this.data = data;
    }

    // ---------------------------------------------------------- creating

    public void createGrave(Player p) {
        if (data.graves.containsKey(p.getUniqueId())) removeGrave(p.getUniqueId());

        Location death = p.getLocation();
        World world = death.getWorld();
        int x = death.getBlockX();
        int y = death.getBlockY();
        int z = death.getBlockZ();

        if (y < world.getMinHeight() + 1) { // fell into the void -> use world spawn
            Location s = world.getSpawnLocation();
            x = s.getBlockX();
            z = s.getBlockZ();
            y = world.getHighestBlockYAt(x, z) + 1;
        }
        y = Math.min(y, world.getMaxHeight() - 4);

        Block base = null;
        SignSpot spot = null;
        for (int dy = 0; dy < 24 && y + dy < world.getMaxHeight() - 3; dy++) {
            Block b = world.getBlockAt(x, y + dy, z);
            if (!canReplace(b)) continue;
            SignSpot s = signSpot(b);
            if (s != null) {
                base = b;
                spot = s;
                break;
            }
        }
        if (base == null) {
            int top = Math.min(world.getHighestBlockYAt(x, z) + 1, world.getMaxHeight() - 3);
            base = world.getBlockAt(x, top, z);
        }

        base.setType(Material.OBSIDIAN, false);
        int sx = base.getX();
        int sy = base.getY();
        int sz = base.getZ();
        if (spot != null) {
            placeSign(spot);
            sx = spot.block().getX();
            sy = spot.block().getY();
            sz = spot.block().getZ();
        }

        Grave g = new Grave(p.getUniqueId(), p.getName(), world.getName(),
                base.getX(), base.getY(), base.getZ(), sx, sy, sz, System.currentTimeMillis());
        data.addGrave(g);
        plugin.getLogger().info("Grave for " + p.getName() + " created at " + world.getName()
                + " " + base.getX() + " " + base.getY() + " " + base.getZ());
    }

    private boolean canReplace(Block b) {
        if (data.graveAt(b) != null) return false;
        return b.getType().isAir() || b.isLiquid() || b.isReplaceable();
    }

    private SignSpot signSpot(Block base) {
        for (BlockFace f : SIDES) { // dry spots first
            Block n = base.getRelative(f);
            if (canReplace(n) && !n.isLiquid()) return new SignSpot(n, f, false);
        }
        for (BlockFace f : SIDES) {
            Block n = base.getRelative(f);
            if (canReplace(n)) return new SignSpot(n, f, false);
        }
        Block up = base.getRelative(BlockFace.UP);
        if (canReplace(up)) return new SignSpot(up, BlockFace.SOUTH, true);
        return null;
    }

    private void placeSign(SignSpot spot) {
        Block n = spot.block();
        boolean wet = n.getType() == Material.WATER;

        if (spot.standing()) {
            Rotatable r = (Rotatable) Material.OAK_SIGN.createBlockData();
            r.setRotation(BlockFace.SOUTH);
            n.setBlockData(r, false);
        } else {
            WallSign ws = (WallSign) Material.OAK_WALL_SIGN.createBlockData();
            ws.setFacing(spot.face());
            ws.setWaterlogged(wet);
            n.setBlockData(ws, false);
        }

        if (n.getState() instanceof Sign sign) {
            SignSide side = sign.getSide(Side.FRONT);
            List<String> lines = plugin.getConfig().getStringList("grave-sign");
            for (int i = 0; i < 4 && i < lines.size(); i++) {
                side.line(i, HardrockSMP.color(lines.get(i)));
            }
            sign.setWaxed(true); // waxed = cannot be edited
            sign.update(true, false);
        }
    }

    // ---------------------------------------------------------- removing

    /** Removes the grave from the world and from the data. */
    public void removeGrave(UUID owner) {
        Grave g = data.removeGrave(owner);
        if (g == null) return;
        World w = Bukkit.getWorld(g.world());
        if (w == null) return;

        Block sign = w.getBlockAt(g.signX(), g.signY(), g.signZ());
        if (Tag.ALL_SIGNS.isTagged(sign.getType())) sign.setType(Material.AIR, false);
        Block base = w.getBlockAt(g.x(), g.y(), g.z());
        if (base.getType() == Material.OBSIDIAN) base.setType(Material.AIR, false);
    }

    // ------------------------------------------------------- teleporting

    /** A safe place next to (preferably on top of) the grave. */
    public Location teleportSpot(Grave g) {
        World w = Bukkit.getWorld(g.world());
        if (w == null) return null;
        Block base = w.getBlockAt(g.x(), g.y(), g.z());
        Block sign = w.getBlockAt(g.signX(), g.signY(), g.signZ());

        List<Block> candidates = new ArrayList<>();
        candidates.add(base.getRelative(BlockFace.UP));
        for (BlockFace f : SIDES) candidates.add(base.getRelative(f));
        candidates.add(base.getRelative(0, 2, 0));

        for (Block c : candidates) {
            if (c.equals(sign)) continue;
            if (safe(c)) return center(c);
        }
        return center(base.getRelative(BlockFace.UP));
    }

    private boolean safe(Block feet) {
        Block head = feet.getRelative(BlockFace.UP);
        Block below = feet.getRelative(BlockFace.DOWN);
        return feet.isPassable() && !feet.isLiquid()
                && head.isPassable() && !head.isLiquid()
                && below.getType().isSolid() && below.getType() != Material.MAGMA_BLOCK;
    }

    private Location center(Block b) {
        return new Location(b.getWorld(), b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
    }
}

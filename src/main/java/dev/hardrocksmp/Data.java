package dev.hardrocksmp;

import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Everything the plugin remembers. Saved to plugins/HardrockSMP/data.yml. */
public final class Data {
    private final JavaPlugin plugin;
    private final File file;

    private final Map<UUID, Integer> lives = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastHit = new ConcurrentHashMap<>();

    public final Set<UUID> banned = ConcurrentHashMap.newKeySet();
    public final Set<UUID> pendingRevive = ConcurrentHashMap.newKeySet();
    public final Map<UUID, Grave> graves = new LinkedHashMap<>();
    public final Set<String> liveBlocks = new HashSet<>();
    private final Map<String, UUID> graveBlocks = new HashMap<>();

    public Data(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
    }

    public static String key(Block b) {
        return key(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
    }

    public static String key(String world, int x, int y, int z) {
        return world + ";" + x + ";" + y + ";" + z;
    }

    // ------------------------------------------------------------- lives

    public int getLives(UUID id) {
        return lives.getOrDefault(id, plugin.getConfig().getInt("max-lives", 3));
    }

    public void setLives(UUID id, int amount) {
        lives.put(id, amount);
    }

    // ------------------------------------------------------------ combat

    public void markHit(UUID id) {
        lastHit.put(id, System.currentTimeMillis());
    }

    public boolean inCombat(UUID id) {
        Long t = lastHit.get(id);
        if (t == null) return false;
        long window = plugin.getConfig().getLong("combat-seconds", 30) * 1000L;
        return System.currentTimeMillis() - t < window;
    }

    // ------------------------------------------------------------ graves

    public void addGrave(Grave g) {
        graves.put(g.owner(), g);
        graveBlocks.put(key(g.world(), g.x(), g.y(), g.z()), g.owner());
        graveBlocks.put(key(g.world(), g.signX(), g.signY(), g.signZ()), g.owner());
    }

    public Grave removeGrave(UUID owner) {
        Grave g = graves.remove(owner);
        if (g != null) {
            graveBlocks.remove(key(g.world(), g.x(), g.y(), g.z()));
            graveBlocks.remove(key(g.world(), g.signX(), g.signY(), g.signZ()));
        }
        return g;
    }

    /** The grave this block (obsidian or sign) belongs to, or null. */
    public Grave graveAt(Block b) {
        if (graveBlocks.isEmpty()) return null;
        UUID owner = graveBlocks.get(key(b));
        return owner == null ? null : graves.get(owner);
    }

    // ------------------------------------------------------- persistence

    public void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);

        ConfigurationSection ls = y.getConfigurationSection("lives");
        if (ls != null) {
            for (String k : ls.getKeys(false)) {
                try {
                    lives.put(UUID.fromString(k), ls.getInt(k));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        for (String s : y.getStringList("banned")) {
            try {
                banned.add(UUID.fromString(s));
            } catch (IllegalArgumentException ignored) {
            }
        }
        for (String s : y.getStringList("pending-revive")) {
            try {
                pendingRevive.add(UUID.fromString(s));
            } catch (IllegalArgumentException ignored) {
            }
        }
        ConfigurationSection gs = y.getConfigurationSection("graves");
        if (gs != null) {
            for (String k : gs.getKeys(false)) {
                ConfigurationSection g = gs.getConfigurationSection(k);
                if (g == null) continue;
                try {
                    addGrave(new Grave(UUID.fromString(k), g.getString("name", "?"), g.getString("world", "world"),
                            g.getInt("x"), g.getInt("y"), g.getInt("z"),
                            g.getInt("sx"), g.getInt("sy"), g.getInt("sz"),
                            g.getLong("time")));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        liveBlocks.addAll(y.getStringList("live-blocks"));
    }

    public synchronized void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Integer> en : lives.entrySet()) {
            y.set("lives." + en.getKey(), en.getValue());
        }
        y.set("banned", banned.stream().map(UUID::toString).toList());
        y.set("pending-revive", pendingRevive.stream().map(UUID::toString).toList());
        for (Grave g : graves.values()) {
            String p = "graves." + g.owner() + ".";
            y.set(p + "name", g.name());
            y.set(p + "world", g.world());
            y.set(p + "x", g.x());
            y.set(p + "y", g.y());
            y.set(p + "z", g.z());
            y.set(p + "sx", g.signX());
            y.set(p + "sy", g.signY());
            y.set(p + "sz", g.signZ());
            y.set(p + "time", g.time());
        }
        y.set("live-blocks", new ArrayList<>(liveBlocks));
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not save data.yml: " + ex.getMessage());
        }
    }
}
